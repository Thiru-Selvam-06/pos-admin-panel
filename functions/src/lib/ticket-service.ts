import * as crypto from 'crypto';
import * as functions from 'firebase-functions';
import { OfflineTicketPayload, OfflineTicketResponse, PlanDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { db } from './firebase-admin';
import { computeStatus } from './subscription-service';

const MAX_OFFLINE_MS = 72 * 60 * 60 * 1000; // 72 hours per Blueprint V3.2

function base64UrlEncode(input: Buffer | string): string {
  const buf = typeof input === 'string' ? Buffer.from(input, 'utf8') : input;
  return buf.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

function isCloudRuntime(): boolean {
  return Boolean(process.env.FUNCTION_TARGET || process.env.K_SERVICE);
}

function getTicketSigningConfig(): {
  alg: 'ES256' | 'HS256';
  key: string;
  kid: string;
} {
  const ecPrivateKey = process.env.TICKET_ES256_PRIVATE_KEY;
  if (ecPrivateKey) {
    return {
      alg: 'ES256',
      key: ecPrivateKey.replace(/\\n/g, '\n'),
      kid: process.env.TICKET_KID || '2026-12-v1',
    };
  }

  let secret = process.env.TICKET_SIGNING_SECRET || process.env.PHONE_HASH_SECRET;
  if (!secret) {
    try {
      const cfg = functions.config();
      secret = cfg?.ticket?.secret || cfg?.phone?.secret;
    } catch {
      // Ignore if functions.config() is unavailable
    }
  }

  if (isCloudRuntime() && !secret) {
    throw new Error('TICKET_ES256_PRIVATE_KEY is not configured in Firebase Secrets');
  }

  return {
    alg: 'HS256',
    key: secret || 'markos-ticket-signing-secret',
    kid: process.env.TICKET_KID || 'hs256-v1',
  };
}

export function getPublicTicketJwks(): {
  keys: Record<string, { kty: string; crv: string; x: string; y: string; kid: string; alg: string; use: string }>;
  jwks: Array<{ kty: string; crv: string; x: string; y: string; kid: string; alg: string; use: string }>;
} {
  const cfg = getTicketSigningConfig();
  if (cfg.alg !== 'ES256') {
    return { keys: {}, jwks: [] };
  }

  const publicKey = crypto.createPublicKey(cfg.key);
  const exported = publicKey.export({ format: 'jwk' }) as {
    kty?: string;
    crv?: string;
    x?: string;
    y?: string;
  };

  if (exported.kty !== 'EC' || exported.crv !== 'P-256' || !exported.x || !exported.y) {
    throw new Error('TICKET_ES256_PRIVATE_KEY must be an EC P-256 private key');
  }

  const jwk = {
    kty: 'EC',
    crv: 'P-256',
    x: exported.x,
    y: exported.y,
    kid: cfg.kid,
    alg: 'ES256',
    use: 'sig',
  };

  return {
    keys: { [cfg.kid]: jwk },
    jwks: [jwk],
  };
}

function signJwt(payload: OfflineTicketPayload): string {
  const { alg, key, kid } = getTicketSigningConfig();
  const header = base64UrlEncode(JSON.stringify({ alg, typ: 'JWT', kid }));
  const body = base64UrlEncode(JSON.stringify(payload));
  const signingInput = `${header}.${body}`;

  if (alg === 'ES256') {
    const signer = crypto.createSign('SHA256');
    signer.update(signingInput);
    signer.end();
    const signature = signer.sign({ key, dsaEncoding: 'ieee-p1363' });
    return `${signingInput}.${base64UrlEncode(signature)}`;
  }

  const signature = crypto.createHmac('sha256', key).update(signingInput).digest();
  return `${signingInput}.${base64UrlEncode(signature)}`;
}

export async function issueOfflineTicket(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<OfflineTicketResponse> {
  const trimmedId = businessId?.trim();
  if (!trimmedId) {
    throw new Error('businessId is required');
  }

  const [bizDoc, subDoc] = await Promise.all([
    db.collection('businesses').doc(trimmedId).get(),
    db.collection('subscriptions').doc(trimmedId).get(),
  ]);

  if (!bizDoc.exists) {
    throw new Error('Business not found');
  }
  if (!subDoc.exists) {
    throw new Error('Subscription not found for this business');
  }

  const subData = subDoc.data() as any;
  const state = computeStatus(subData);

  // Load plan version capabilities & limits if plan exists in Firestore
  let capabilities: Record<string, boolean | number | string> = {
    'pos.billing': state !== 'FROZEN',
    'pos.offline': state !== 'FROZEN',
  };
  let limits: Record<string, number> = {
    businessLimit: 1,
    deviceLimit: 1,
    userLimit: 5,
  };

  if (subData.planId) {
    const planDoc = await db.collection('plans').doc(String(subData.planId)).get();
    if (planDoc.exists) {
      const plan = planDoc.data() as PlanDoc;
      const versionObj =
        (plan.versions || []).find((v) => v.version === subData.planVersion) ||
        (plan.versions || [])[0];
      if (versionObj) {
        capabilities = versionObj.capabilities || capabilities;
        limits = versionObj.limits || limits;
      }
    }
  }

  const nowMs = Date.now();
  const subExpiryMs = new Date(subData.expiresAt).getTime();
  const maxAllowedMs = nowMs + MAX_OFFLINE_MS;
  const validUntilMs = Number.isFinite(subExpiryMs)
    ? Math.max(nowMs, Math.min(subExpiryMs, maxAllowedMs))
    : maxAllowedMs;

  const { kid } = getTicketSigningConfig();
  const issuedAt = new Date(nowMs).toISOString();
  const validUntil = new Date(validUntilMs).toISOString();
  const mustSyncBefore = validUntil;
  const nonce = crypto.randomBytes(12).toString('hex');

  const payload: OfflineTicketPayload = {
    v: 1,
    kid,
    bid: trimmedId,
    planId: String(subData.planId || 'STANDARD'),
    planVersion: Number(subData.planVersion || 1),
    state,
    capabilities,
    limits,
    issuedAt,
    validUntil,
    mustSyncBefore,
    freezeAt: subData.expiresAt || null,
    nonce,
  };

  const ticket = signJwt(payload);

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'ticket.issue',
    resourceType: 'ticket',
    resourceId: trimmedId,
    metadata: {
      planId: payload.planId,
      planVersion: payload.planVersion,
      state,
      validUntil,
      kid,
    },
  });

  return {
    ticket,
    expiresAt: validUntil,
    mustSyncBefore,
    businessId: trimmedId,
    planId: payload.planId,
    planVersion: payload.planVersion,
    state,
    capabilities,
    limits,
  };
}
