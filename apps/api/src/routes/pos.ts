/**
 * POS Routes
 * Issue entitlement tickets for POS devices
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { computeSubscriptionState } from '@pos-admin/shared';
import type { Subscription, Business, Plan, PlanVersion, Ticket } from '@pos-admin/shared';
import {
  validateBody,
  issueTicketSchema,
} from '../utils/validation';
import { getFirestoreDoc } from '../services/firestore';
import { NotFoundError, ForbiddenError } from '../utils/errors';

export const posRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * POST /pos/ticket
 * Issue a signed entitlement ticket
 * Caller must be the business owner or a member (no admin capability required).
 */
posRoutes.post('/ticket', async (c) => {
  const body = await validateBody(issueTicketSchema, await c.req.json());
  const { admin } = c.get('auth');
  
  // Get business
  const business = await getFirestoreDoc<Business>(c.env, `businesses/${body.businessId}`);
  if (!business) {
    throw new NotFoundError('Business', body.businessId);
  }
  
  // Verify caller is owner or member of this business
  const isOwner = business.ownerUid === admin.uid;
  const isMember = business.memberUids?.includes(admin.uid);
  
  if (!isOwner && !isMember) {
    throw new ForbiddenError('Not authorized for this business');
  }
  
  // Get subscription
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${body.businessId}`);
  if (!subscription) {
    throw new NotFoundError('Subscription', body.businessId);
  }
  
  // Get plan and version
  const plan = await getFirestoreDoc<Plan>(c.env, `plans/${subscription.planId}`);
  if (!plan) {
    throw new NotFoundError('Plan', subscription.planId);
  }
  
  const planVersion = await getFirestoreDoc<PlanVersion>(
    c.env,
    `plans/${subscription.planId}/versions/${subscription.planVersion}`
  );
  if (!planVersion) {
    throw new NotFoundError('Plan version', `${subscription.planId}/v${subscription.planVersion}`);
  }
  
  // Compute subscription state
  const now = new Date();
  const state = computeSubscriptionState(
    now,
    subscription.trialEndsAt,
    subscription.paidUntil,
    subscription.adminOverride
  );
  
  // Calculate ticket validity
  const issuedAt = now.toISOString();
  const validUntil = new Date(now.getTime() + 24 * 60 * 60 * 1000).toISOString(); // 24 hours
  const mustSyncBefore = new Date(now.getTime() + 72 * 60 * 60 * 1000).toISOString(); // 72 hours
  
  // Calculate freezeAt if in EXPIRING state
  let freezeAt: string | null = null;
  if (state === 'EXPIRING' && subscription.paidUntil) {
    freezeAt = subscription.paidUntil;
  }
  
  // Generate nonce
  const nonce = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
  
  // Create ticket payload
  const ticketPayload = {
    v: 1 as const,
    kid: c.env.TICKET_SIGNING_KEY_ID || 'default', // Key ID for signature verification
    bid: body.businessId,
    planId: subscription.planId,
    planVersion: subscription.planVersion,
    state,
    capabilities: planVersion.capabilities,
    limits: planVersion.limits,
    issuedAt,
    validUntil,
    mustSyncBefore,
    freezeAt,
    nonce,
  };
  
  // Sign ticket using ES256
  const signature = await signTicket(c.env, ticketPayload);
  
  const ticket: Ticket = {
    ...ticketPayload,
    signature,
  };
  
  return c.json(ticket);
});

/**
 * Helper: Sign ticket with ES256
 */
async function signTicket(env: Env, payload: any): Promise<string> {
  // Import private key from JWK
  const jwk = JSON.parse(env.TICKET_SIGNING_PRIVATE_KEY_JWK);
  const privateKey = await crypto.subtle.importKey(
    'jwk',
    jwk,
    { name: 'ECDSA', namedCurve: 'P-256' },
    false,
    ['sign']
  );
  
  // Create signature
  const data = new TextEncoder().encode(JSON.stringify(payload));
  const signatureBuffer = await crypto.subtle.sign(
    { name: 'ECDSA', hash: 'SHA-256' },
    privateKey,
    data
  );
  
  // Convert to base64url
  return base64UrlEncode(signatureBuffer);
}

/**
 * Helper: Base64 URL encode
 */
function base64UrlEncode(data: ArrayBuffer): string {
  const bytes = new Uint8Array(data);
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  const base64 = btoa(binary);
  return base64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=/g, '');
}
