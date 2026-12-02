import { Hono } from 'hono';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { 
  createSubscription, getSubscription, listSubscriptions, updateSubscription,
  getBusiness, getPlan
} from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';
import { validate, assignSubscriptionSchema, suspendSubscriptionSchema, resumeSubscriptionSchema, renewSubscriptionSchema } from '../utils/validation';
import { Timestamp } from 'firebase-admin/firestore';
import { computeSubscriptionStatus, createPaymentRef, addPaymentToHistory } from '../services/subscriptions';
import { createPayment } from '../services/firestore';

const subscriptions = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/subscriptions - List subscriptions
subscriptions.get('/', authMiddleware, requireCapability(CAPABILITIES.SUB_LIST), async (c) => {
  const query = c.req.query();
  const limit = parseInt(query.limit || '20');
  const offset = parseInt(query.offset || '0');
  const status = query.status;
  
  const { subscriptions: subList, total } = await listSubscriptions({ limit, offset, status });
  
  // Compute status for each subscription
  const now = new Date();
  const subsWithStatus = subList.map(sub => ({
    ...sub,
    computedStatus: computeSubscriptionStatus(sub, now)
  }));
  
  return c.json({
    data: subsWithStatus,
    pagination: { limit, offset, total }
  });
});

// GET /api/v1/subscriptions/:businessId - Get subscription for business
subscriptions.get('/:businessId', authMiddleware, requireCapability(CAPABILITIES.SUB_READ), async (c) => {
  const businessId = c.req.param('businessId');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const sub = await getSubscription(businessId);
  
  if (!sub) {
    return c.json({ error: 'Subscription not found' }, 404);
  }
  
  // Get plan for billing cycle info
  const plan = await getPlan(sub.planId);
  const billingCycleDays = plan?.versions.find(v => v.version === sub.planVersion)?.billingCycleDays || 30;
  
  const computedStatus = computeSubscriptionStatus(sub);
  const effectiveExpiry = getEffectiveExpiry(sub, billingCycleDays);
  
  return c.json({ 
    data: {
      ...sub,
      computedStatus,
      effectiveExpiry: effectiveExpiry.toISOString(),
      billingCycleDays
    }
  });
});

// POST /api/v1/subscriptions - Assign subscription to business
subscriptions.post('/', authMiddleware, requireCapability(CAPABILITIES.SUB_ASSIGN), async (c) => {
  const currentAdmin = c.get('admin');
  const body = await c.req.json();
  const data = validate(assignSubscriptionSchema, body);
  
  // Check business exists
  const business = await getBusiness(data.businessId);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  // Check if business already has a subscription
  const existingSub = await getSubscription(data.businessId);
  if (existingSub) {
    return c.json({ error: 'Business already has a subscription' }, 409);
  }
  
  // Get plan and version
  const plan = await getPlan(data.planId);
  if (!plan) {
    return c.json({ error: 'Plan not found' }, 404);
  }
  
  const planVersion = plan.versions.find(v => v.version === data.planVersion);
  if (!planVersion) {
    return c.json({ error: 'Plan version not found' }, 404);
  }
  
  if (planVersion.deprecatedAt && planVersion.deprecatedAt.toMillis() < Date.now()) {
    return c.json({ error: 'Plan version is deprecated' }, 400);
  }
  
  const now = Timestamp.now();
  const startsAt = data.startsAt ? Timestamp.fromDate(new Date(data.startsAt)) : now;
  const trialDays = data.trialDays || 0;
  const trialEndsAt = trialDays > 0 ? Timestamp.fromMillis(startsAt.toMillis() + trialDays * 24 * 60 * 60 * 1000) : undefined;
  const expiresAt = Timestamp.fromMillis(startsAt.toMillis() + planVersion.billingCycleDays * 24 * 60 * 60 * 1000);
  
  // Initial status: trial if trialDays > 0, else paid
  const initialStatus = trialDays > 0 ? 'trial' : 'paid';
  
  const subscription = await createSubscription({
    id: data.businessId, // Subscription ID = Business ID
    businessId: data.businessId,
    planId: data.planId,
    planVersion: data.planVersion,
    status: initialStatus,
    startsAt,
    expiresAt,
    trialEndsAt,
    paymentHistory: [],
    createdBy: currentAdmin.id
  });
  
  await logAudit(c, 'sub.assign', 'subscription', data.businessId, undefined, subscription);
  
  return c.json({ data: subscription }, 201);
});

// POST /api/v1/subscriptions/:businessId/suspend - Suspend subscription
subscriptions.post('/:businessId/suspend', authMiddleware, requireCapability(CAPABILITIES.SUB_SUSPEND), async (c) => {
  const currentAdmin = c.get('admin');
  const businessId = c.req.param('businessId');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json().catch(() => ({}));
  const reason = body.reason;
  
  const sub = await getSubscription(businessId);
  if (!sub) {
    return c.json({ error: 'Subscription not found' }, 404);
  }
  
  const beforeState = { ...sub };
  const updatedSub = await updateSubscription(businessId, { 
    status: 'frozen',
    updatedAt: Timestamp.now()
  });
  
  await logAudit(c, 'sub.suspend', 'subscription', businessId, beforeState, updatedSub, { reason });
  
  return c.json({ data: updatedSub });
});

// POST /api/v1/subscriptions/:businessId/resume - Resume subscription
subscriptions.post('/:businessId/resume', authMiddleware, requireCapability(CAPABILITIES.SUB_RESUME), async (c) => {
  const currentAdmin = c.get('admin');
  const businessId = c.req.param('businessId');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  
  const sub = await getSubscription(businessId);
  if (!sub) {
    return c.json({ error: 'Subscription not found' }, 404);
  }
  
  // Resume means set status back to paid (will be computed on read)
  const beforeState = { ...sub };
  const updatedSub = await updateSubscription(businessId, { 
    status: 'paid',
    updatedAt: Timestamp.now()
  });
  
  await logAudit(c, 'sub.resume', 'subscription', businessId, beforeState, updatedSub);
  
  return c.json({ data: updatedSub });
});

// POST /api/v1/subscriptions/:businessId/renew - Manual renewal
subscriptions.post('/:businessId/renew', authMiddleware, requireCapability(CAPABILITIES.SUB_RENEW), async (c) => {
  const currentAdmin = c.get('admin');
  const businessId = c.req.param('businessId');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(renewSubscriptionSchema, body);
  
  const sub = await getSubscription(businessId);
  if (!sub) {
    return c.json({ error: 'Subscription not found' }, 404);
  }
  
  const plan = await getPlan(sub.planId);
  if (!plan) {
    return c.json({ error: 'Plan not found' }, 404);
  }
  
  const planVersion = plan.versions.find(v => v.version === sub.planVersion);
  const billingCycleDays = data.billingCycleDays || planVersion?.billingCycleDays || 30;
  
  const beforeState = { ...sub };
  
  // Extend expiry
  const currentExpiry = sub.expiresAt.toMillis();
  const newExpiry = Timestamp.fromMillis(currentExpiry + billingCycleDays * 24 * 60 * 60 * 1000);
  
  // Add payment record to history (simulating a payment for renewal)
  const paymentRef = createPaymentRef({
    paymentId: `renewal_${Date.now()}`,
    amountMinor: planVersion?.priceMinor || 0,
    currency: plan.currency,
    paidAt: Timestamp.now(),
    recordedBy: currentAdmin.id
  });
  
  const updatedSub = addPaymentToHistory(sub, paymentRef);
  updatedSub.expiresAt = newExpiry;
  updatedSub.status = 'paid';
  updatedSub.updatedAt = Timestamp.now();
  
  await updateSubscription(businessId, updatedSub);
  
  await logAudit(c, 'sub.renew', 'subscription', businessId, beforeState, updatedSub, { billingCycleDays });
  
  return c.json({ data: updatedSub });
});

// Helper function (duplicate from subscriptions.ts to avoid circular import)
function getEffectiveExpiry(sub: any, planBillingCycleDays: number): Date {
  let expiryMs = sub.expiresAt.toMillis();
  for (const payment of sub.paymentHistory) {
    if (!payment.reversalOf) {
      expiryMs += planBillingCycleDays * 24 * 60 * 60 * 1000;
    }
  }
  return new Date(expiryMs);
}

export default subscriptions;