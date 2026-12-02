/**
 * Subscription Routes
 * Manage business subscriptions
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES, computeSubscriptionState } from '@pos-admin/shared';
import type { Subscription, Plan, PlanVersion } from '@pos-admin/shared';
import {
  validateBody,
  validateParams,
  assignPlanSchema,
  suspendSubscriptionSchema,
  idParamSchema,
} from '../utils/validation';
import { getFirestoreDoc, setFirestoreDoc } from '../services/firestore';
import { NotFoundError } from '../utils/errors';

export const subscriptionRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /subscriptions/:businessId
 * Get subscription with computed state
 */
subscriptionRoutes.get('/:businessId', requireCapability(CAPABILITIES.SUBSCRIPTION_READ), async (c) => {
  const { businessId } = validateParams(
    idParamSchema.extend({ businessId: idParamSchema.shape.id }),
    c.req.param()
  );
  
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${businessId}`);
  if (!subscription) {
    throw new NotFoundError('Subscription', businessId);
  }
  
  // Compute current state
  const now = new Date();
  const state = computeSubscriptionState(
    now,
    subscription.trialEndsAt,
    subscription.paidUntil,
    subscription.adminOverride
  );
  
  return c.json({
    ...subscription,
    state,
    stateComputedAt: now.toISOString(),
  });
});

/**
 * POST /subscriptions/:businessId/assign
 * Assign plan to business
 */
subscriptionRoutes.post('/:businessId/assign', requireCapability(CAPABILITIES.SUBSCRIPTION_ASSIGN), async (c) => {
  const { businessId } = validateParams(
    idParamSchema.extend({ businessId: idParamSchema.shape.id }),
    c.req.param()
  );
  const body = await validateBody(assignPlanSchema, await c.req.json());
  
  // Verify plan and version exist
  const plan = await getFirestoreDoc<Plan>(c.env, `plans/${body.planId}`);
  if (!plan) {
    throw new NotFoundError('Plan', body.planId);
  }
  
  const planVersion = await getFirestoreDoc<PlanVersion>(
    c.env,
    `plans/${body.planId}/versions/${body.planVersion}`
  );
  if (!planVersion) {
    throw new NotFoundError('Plan version', `${body.planId}/v${body.planVersion}`);
  }
  
  // Get or create subscription
  let subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${businessId}`);
  
  const now = new Date().toISOString();
  if (subscription) {
    // Update existing subscription
    subscription = {
      ...subscription,
      planId: body.planId,
      planVersion: body.planVersion,
    };
  } else {
    // Create new subscription with trial
    const trialEndsAt = new Date();
    trialEndsAt.setDate(trialEndsAt.getDate() + 14); // 14-day trial
    
    subscription = {
      businessId,
      planId: body.planId,
      planVersion: body.planVersion,
      trialEndsAt: trialEndsAt.toISOString(),
      paidUntil: null,
      adminOverride: null,
    };
  }
  
  await setFirestoreDoc(c.env, `subscriptions/${businessId}`, subscription);
  
  // Update stats/subIndex with field-path write for the specific businessId
  await updateSubIndex(c.env, businessId, subscription);
  
  // Audit log
  await logAudit(c, 'subscription.assigned', `subscriptions/${businessId}`, null, subscription);
  
  // Compute state for response
  const state = computeSubscriptionState(
    new Date(),
    subscription.trialEndsAt,
    subscription.paidUntil,
    subscription.adminOverride
  );
  
  return c.json({
    ...subscription,
    state,
    stateComputedAt: now,
  });
});

/**
 * POST /subscriptions/:businessId/suspend
 * Suspend subscription
 */
subscriptionRoutes.post('/:businessId/suspend', requireCapability(CAPABILITIES.SUBSCRIPTION_ASSIGN), async (c) => {
  const { businessId } = validateParams(
    idParamSchema.extend({ businessId: idParamSchema.shape.id }),
    c.req.param()
  );
  const body = await validateBody(suspendSubscriptionSchema, await c.req.json());
  
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${businessId}`);
  if (!subscription) {
    throw new NotFoundError('Subscription', businessId);
  }
  
  // Set admin override
  const before = { ...subscription };
  const updated: Subscription = {
    ...subscription,
    adminOverride: 'SUSPENDED',
  };
  
  await setFirestoreDoc(c.env, `subscriptions/${businessId}`, updated);
  
  // Update stats/subIndex
  await updateSubIndex(c.env, businessId, updated);
  
  // Audit log
  await logAudit(c, 'subscription.suspended', `subscriptions/${businessId}`, before, updated);
  
  const now = new Date();
  const state = computeSubscriptionState(
    now,
    updated.trialEndsAt,
    updated.paidUntil,
    updated.adminOverride
  );
  
  return c.json({
    ...updated,
    state,
    stateComputedAt: now.toISOString(),
  });
});

/**
 * POST /subscriptions/:businessId/resume
 * Resume suspended subscription
 */
subscriptionRoutes.post('/:businessId/resume', requireCapability(CAPABILITIES.SUBSCRIPTION_ASSIGN), async (c) => {
  const { businessId } = validateParams(
    idParamSchema.extend({ businessId: idParamSchema.shape.id }),
    c.req.param()
  );
  
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${businessId}`);
  if (!subscription) {
    throw new NotFoundError('Subscription', businessId);
  }
  
  // Clear admin override
  const before = { ...subscription };
  const updated: Subscription = {
    ...subscription,
    adminOverride: null,
  };
  
  await setFirestoreDoc(c.env, `subscriptions/${businessId}`, updated);
  
  // Update stats/subIndex
  await updateSubIndex(c.env, businessId, updated);
  
  // Audit log
  await logAudit(c, 'subscription.resumed', `subscriptions/${businessId}`, before, updated);
  
  const now = new Date();
  const state = computeSubscriptionState(
    now,
    updated.trialEndsAt,
    updated.paidUntil,
    updated.adminOverride
  );
  
  return c.json({
    ...updated,
    state,
    stateComputedAt: now.toISOString(),
  });
});

/**
 * Helper: Update stats/subIndex with field-path write
 */
async function updateSubIndex(env: Env, businessId: string, subscription: Subscription): Promise<void> {
  // Field-path update to avoid contention
  const indexEntry = {
    planId: subscription.planId,
    planVersion: subscription.planVersion,
    trialEndsAt: subscription.trialEndsAt,
    paidUntil: subscription.paidUntil,
    adminOverride: subscription.adminOverride,
  };
  
  // Note: This should use FieldPath in production Firestore SDK
  // For REST API, we update the entire subIndex map
  const subIndex = await getFirestoreDoc<Record<string, any>>(env, 'stats/subIndex') || {};
  subIndex[businessId] = indexEntry;
  
  await setFirestoreDoc(env, 'stats/subIndex', subIndex);
}

/**
 * Helper: Log audit event
 */
async function logAudit(
  c: any,
  action: string,
  target: string,
  before: any,
  after: any
): Promise<void> {
  const { admin } = c.get('auth');
  const requestId = c.get('requestId');
  
  const logId = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
  const auditLog = {
    logId,
    actor: admin.uid,
    action,
    target,
    before,
    after,
    requestId,
    createdAt: new Date().toISOString(),
  };
  
  await setFirestoreDoc(c.env, `audit_logs/${logId}`, auditLog);
}
