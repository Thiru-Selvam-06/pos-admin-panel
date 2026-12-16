import { reportLabels, resolveReports } from './report-policy';
import { activeAccessOverrides } from './access-overrides';
import * as crypto from 'crypto';
import * as functions from 'firebase-functions';
import { OfflineTicketPayload, OfflineTicketResponse, PlanDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { db } from './firebase-admin';
import { computeStatus, buildUnassignedTrialSubscription } from './subscription-service';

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

export async function buildSignedTicketForBusiness(
  businessId: string,
  options?: { adminUid?: string; adminEmail?: string; writeAudit?: boolean; uid?: string; deviceId?: string },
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

  const bizData = bizDoc.data() as any;
  const isBusinessBlocked = bizData?.status === 'SUSPENDED' || bizData?.status === 'ARCHIVED';
  const nowMs = Date.now();

  let planId = String(bizData?.planTier || 'FREE');
  let planVersion = 1;
  let state: 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN';
  let capabilities: Record<string, boolean | number | string>;
  let limits: Record<string, number> = {
    businessLimit: 1,
    deviceLimit: 3,
    userLimit: 5,
  };
  let subExpiryIso: string | null = null;
  let hasPlanReportRules = false;
  let hasExplicitPlanPolicy = false;

  const DEFAULT_POS_CAPABILITY_KEYS = [
    'pos.billing',
    'pos.inventory',
    'pos.offline',
    'pos.reports',
    'pos.multiOutlet',
    'pos.loyalty',
    'pos.apiAccess',
  ];

  if (subDoc.exists) {
    const subData = subDoc.data() as any;
    planId = String(subData.planId || planId);
    planVersion = Number(subData.planVersion || 1);
    state = isBusinessBlocked ? 'FROZEN' : computeStatus(subData);
    subExpiryIso = subData.expiresAt || null;

    const isAllowed = !isBusinessBlocked && state !== 'FROZEN';
    capabilities = Object.fromEntries(DEFAULT_POS_CAPABILITY_KEYS.map((k) => [k, isAllowed]));

    let rawPolicy = subData.capabilities ?? bizData.entitlementCapabilities;
    if (subData.planId) {
      const planDoc = await db.collection('plans').doc(String(subData.planId)).get();
      if (planDoc.exists) {
        const plan = planDoc.data() as PlanDoc;
        const versionObj = (plan.versions || []).find((v) => v.version === planVersion);
        rawPolicy ??= versionObj?.capabilities ?? (plan as any).capabilities;
        if (versionObj) {
          hasPlanReportRules = Object.keys(versionObj.capabilities || {}).some((key) =>
            Object.prototype.hasOwnProperty.call(reportLabels, key),
          );
          capabilities = isAllowed
            ? { ...capabilities, ...(versionObj.capabilities || {}) }
            : Object.fromEntries(
                Object.keys({ ...capabilities, ...(versionObj.capabilities || {}) }).map((k) => [k, false]),
              );
          limits = versionObj.limits || limits;
        }
      }
    }
    // An absent legacy policy retains its existing defaults. An explicit policy,
    // including an empty one, is the plan ceiling for owners and staff alike.
    if (rawPolicy != null) {
      hasExplicitPlanPolicy = true;
      const policy: Record<string, boolean> = Array.isArray(rawPolicy)
        ? Object.fromEntries(rawPolicy.filter((key: unknown) => typeof key === 'string').map((key: string) => [key, true]))
        : Object.fromEntries(Object.entries(rawPolicy).filter(([, value]) => typeof value === 'boolean')) as Record<string, boolean>;
      capabilities = Object.fromEntries(Object.entries(policy).map(([key, value]) => [key, isAllowed && value]));
      for (const key of DEFAULT_POS_CAPABILITY_KEYS) {
        capabilities[key] = isAllowed && policy[key] !== false && policy['pos.*'] !== false && policy['*'] !== false &&
          (policy[key] === true || policy['pos.*'] === true || policy['*'] === true);
      }
    }
  } else {
    // Unassigned Android business starts in default 7-day trial
    const trial = buildUnassignedTrialSubscription(trimmedId, bizData);
    subExpiryIso = trial.expiresAt;
    state = isBusinessBlocked || trial.status !== 'TRIAL' ? 'FROZEN' : 'TRIAL';
    const isAllowed = state !== 'FROZEN';
    capabilities = {
      ...Object.fromEntries(DEFAULT_POS_CAPABILITY_KEYS.map((k) => [k, isAllowed])),
      'pos.*': isAllowed,
    };
  }

  const subExpiryMs = subExpiryIso ? new Date(subExpiryIso).getTime() : NaN;
  const overrides = activeAccessOverrides(bizData?.accessOverrides, nowMs);
  const overrideExpiry = overrides?.expiresAt ? Date.parse(overrides.expiresAt) : Infinity;
  const maxAllowedMs = Math.min(nowMs + MAX_OFFLINE_MS, overrideExpiry);
  const validUntilMs =
    isBusinessBlocked || state === 'FROZEN'
      ? nowMs
      : Number.isFinite(subExpiryMs)
        ? Math.max(nowMs, Math.min(subExpiryMs, maxAllowedMs))
        : maxAllowedMs;

  // Apply per-business admin access overrides (extend or restrict features/limits)
  if (overrides && !isBusinessBlocked && state !== 'FROZEN') {
    if (overrides.capabilities && typeof overrides.capabilities === 'object') {
      capabilities = {
        ...capabilities,
        ...overrides.capabilities,
      };
    }
    if (overrides.limits && typeof overrides.limits === 'object') {
      limits = {
        ...limits,
        ...overrides.limits,
      };
    }
  }

  // Resolve descendants after merging settings for this business (applies equally to owner and all staff).
  capabilities = { ...capabilities };
  const resolved = resolveReports(capabilities);
  for (const [key, setting] of Object.entries(resolved)) {
    capabilities[key] = !isBusinessBlocked && state !== 'FROZEN' && setting.allowed;
  }
  const hasOverrideReportRules = Boolean(
    overrides?.capabilities &&
      Object.keys(overrides.capabilities).some((key) =>
        Object.prototype.hasOwnProperty.call(reportLabels, key),
      ),
  );
  const hasBlockedReportSection =
    !isBusinessBlocked && state !== 'FROZEN' && Object.values(resolved).some((setting) => !setting.allowed);
  const requiresReportPolicy = hasPlanReportRules || hasOverrideReportRules || hasBlockedReportSection;
  const policyVersion = crypto.createHash('sha256').update(JSON.stringify(Object.keys(reportLabels).map(k => capabilities[k]))).digest('hex').slice(0, 16);
  capabilities[`reportPolicy.v1.${policyVersion}`] = true;

  const { kid } = getTicketSigningConfig();
  const hasExplicitFalseRestriction = Object.entries(capabilities).some(
    ([k, v]) => k !== 'pos.*' && k !== '*' && v === false,
  );
  // Allow all features by default for both Owner and Staff until Admin blocks something;
  // when anything is blocked, omit pos.* so non-blocked features stay true while blocked
  // features/reports remain false across the entire business.
  if (!hasExplicitPlanPolicy && !isBusinessBlocked && state !== 'FROZEN' && capabilities['pos.*'] !== false) {
    if (hasExplicitFalseRestriction) {
      delete capabilities['pos.*'];
      for (const key of DEFAULT_POS_CAPABILITY_KEYS) {
        if (capabilities[key] === undefined) capabilities[key] = true;
      }
    } else {
      capabilities['pos.*'] = true;
    }
  }
  const issuedAt = new Date(nowMs).toISOString();
  const validUntil = new Date(validUntilMs).toISOString();
  const mustSyncBefore = validUntil;
  const nonce = crypto.randomBytes(12).toString('hex');

  const payload: OfflineTicketPayload = {
    v: 1,
    kid,
    bid: trimmedId,
    businessId: trimmedId,
    iss: 'markos-admin',
    aud: 'markos-pos',
    sub: options?.uid || bizData?.ownerUserId || bizData?.ownerUid || trimmedId,
    ...(options?.deviceId ? {deviceId:options.deviceId} : {}),
    iat: Math.floor(nowMs / 1000),
    exp: Math.floor(validUntilMs / 1000),
    planId,
    planVersion,
    state,
    capabilities,
    limits,
    issuedAt,
    validUntil,
    mustSyncBefore,
    freezeAt: isBusinessBlocked ? issuedAt : subExpiryIso,
    nonce,
  };

  const ticket = signJwt(payload);

  if (options?.writeAudit && options.adminUid && options.adminEmail) {
    await writeAuditLog({
      adminUid: options.adminUid,
      adminEmail: options.adminEmail,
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
  }

  return {
    ticket,
    policyVersion,
    requiresReportPolicy,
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

export async function issueOfflineTicket(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<OfflineTicketResponse> {
  return buildSignedTicketForBusiness(businessId, {
    adminUid,
    adminEmail,
    writeAudit: true,
  });
}
