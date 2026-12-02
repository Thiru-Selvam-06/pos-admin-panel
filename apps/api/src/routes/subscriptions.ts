/**
 * Subscription Routes
 * Manage business subscriptions
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { requireRecentAuth } from '../middleware/auth';
import { CAPABILITIES, computeSubscriptionState } from '@pos-admin/shared';
import type { Subscription, Plan, PlanVersion, Business } from '@pos-admin/shared';
import {
  validateBody,
  validateParams,
  assignPlanSchema,
  suspendSubscriptionSchema,
  idParamSchema,
} from '../utils/validation';
import {
  getFirestoreDoc,
  setFirestoreDoc,
  patchFirestoreDoc,
  beginTransaction,
  commitTransaction,
  rollbackTransaction,
  toFirestoreFields,
} from '../services/firestore';
import { NotFoundError, ConflictError } from '../utils/errors';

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
  const isNewSubscription = !subscription;
  
  // Get business to check trialUsed
  const business = await getFirestoreDoc<Business>(c.env, `businesses/${businessId}`);
  if (!business) {
    throw new NotFoundError('Business', businessId);
  }
  
  const now = new Date().toISOString();
  if (subscription) {
    // Update existing subscription
    subscription = {
      ...subscription,
      planId: body.planId,
      planVersion: body.planVersion,
    };
  } else {
    // Create new subscription with trial (7 days, once per business)
    if (business.trialUsed) {
      throw new ConflictError('Trial already used for this business', {
        businessId,
        trialUsed: true,
      });
    }
    
    const trialEndsAt = new Date();
    trialEndsAt.setDate(trialEndsAt.getDate() + 7); // 7-day trial
    
    subscription = {
      businessId,
      planId: body.planId,
      planVersion: body.planVersion,
      trialEndsAt: trialEndsAt.toISOString(),
      paidUntil: null,
      adminOverride: null,
    };
  }
  
  // Write subscription + mark trialUsed atomically via Firestore transaction
  const txId = await beginTransaction(c.env);
  try {
    const writes: Array<{
      update?: { name: string; fields: any };
      delete?: { name: string };
      transform?: { name: string; fieldUpdates: any[] };
    }> = [
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/subscriptions/${businessId}`,
          fields: toFirestoreFields(subscription),
        },
      },
    ];
    
    // If this is a new subscription, mark business trialUsed = true
    if (isNewSubscription) {
      writes.push({
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/businesses/${businessId}`,
          fields: toFirestoreFields({ ...business, trialUsed: true }),
        },
      });
    }
    
    await commitTransaction(c.env, txId, writes);
  } catch (error) {
    await rollbackTransaction(c.env, txId);
    throw error;
  }
  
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
 * Updates only subIndex.{businessId} to avoid read-modify-write contention
 */
async function updateSubIndex(env: Env, businessId: string, subscription: Subscription): Promise<void> {
  const indexEntry = {
    planId: subscription.planId,
    planVersion: subscription.planVersion,
    trialEndsAt: subscription.trialEndsAt,
    paidUntil: subscription.paidUntil,
    adminOverride: subscription.adminOverride,
  };

  await patchFirestoreDoc(
    env,
    'stats/subIndex',
    {
      [businessId]: indexEntry,
    },
    [`subIndex.${businessId}`]
  );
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
  const ip = c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown';

  const logId = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
  const auditLog = {
    logId,
    actor: admin.uid,
    action,
    target,
    before,
    after,
    ip,
    requestId,
    createdAt: new Date().toISOString(),
  };

  await setFirestoreDoc(c.env, `audit_logs/${logId}`, auditLog);
}
