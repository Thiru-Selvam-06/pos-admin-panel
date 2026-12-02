import { Hono } from 'hono';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { 
  createPayment, listPayments, getSubscription, updateSubscription,
  getPlan
} from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';
import { validate, recordPaymentSchema, reversePaymentSchema } from '../utils/validation';
import { Timestamp } from 'firebase-admin/firestore';
import { computeSubscriptionStatus, createPaymentRef, addPaymentToHistory, getEffectiveExpiry } from '../services/subscriptions';

const payments = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/payments - List payments
payments.get('/', authMiddleware, requireCapability(CAPABILITIES.PAYMENT_LIST), async (c) => {
  const query = c.req.query();
  const limit = parseInt(query.limit || '20');
  const offset = parseInt(query.offset || '0');
  const businessId = query.businessId;
  
  const { payments: paymentList, total } = await listPayments({ limit, offset, businessId });
  
  return c.json({
    data: paymentList,
    pagination: { limit, offset, total }
  });
});

// POST /api/v1/payments - Record payment
payments.post('/', authMiddleware, requireCapability(CAPABILITIES.PAYMENT_RECORD), async (c) => {
  const currentAdmin = c.get('admin');
  const body = await c.req.json();
  const data = validate(recordPaymentSchema, body);
  
  // Check subscription exists
  const sub = await getSubscription(data.businessId);
  if (!sub) {
    return c.json({ error: 'Subscription not found for this business' }, 404);
  }
  
  // Get plan for price validation
  const plan = await getPlan(sub.planId);
  const planVersion = plan?.versions.find(v => v.version === sub.planVersion);
  
  const now = data.paidAt ? Timestamp.fromDate(new Date(data.paidAt as string)) : Timestamp.now();
  
  const payment = await createPayment({
    businessId: data.businessId,
    subscriptionId: sub.id,
    amountMinor: data.amountMinor,
    currency: data.currency as string, // Schema has default 'INR'
    paidAt: now,
    recordedBy: currentAdmin.id,
    note: data.note as string | undefined, // Optional field
    isReversal: false
  });
  
  // Update subscription with payment history
  const paymentRef = createPaymentRef({
    paymentId: payment.id,
    amountMinor: data.amountMinor,
    currency: data.currency as string,
    paidAt: now,
    recordedBy: currentAdmin.id
  });
  
  const updatedSub = addPaymentToHistory(sub, paymentRef);
  
  // Extend expiry by billing cycle
  const billingCycleDays = planVersion?.billingCycleDays || 30;
  updatedSub.expiresAt = getEffectiveExpiry(updatedSub, billingCycleDays);
  updatedSub.status = 'paid';
  updatedSub.updatedAt = Timestamp.now();
  
  await updateSubscription(data.businessId, updatedSub);
  
  await logAudit(c, 'payment.record', 'payment', payment.id, undefined, payment, { 
    businessId: data.businessId,
    subscriptionId: sub.id
  });
  
  return c.json({ data: payment }, 201);
});

// POST /api/v1/payments/:id/reverse - Reverse payment
payments.post('/:id/reverse', authMiddleware, requireCapability(CAPABILITIES.PAYMENT_REVERSE), async (c) => {
  const currentAdmin = c.get('admin');
  const paymentId = c.req.param('id');
  if (!paymentId) {
    return c.json({ error: 'Payment ID required' }, 400);
  }
  const body = await c.req.json().catch(() => ({}));
  const reason = body.reason;
  
  // Find the payment
  const paymentList = await listPayments({ limit: 100 });
  const payment = paymentList.payments.find(p => p.id === paymentId);
  
  if (!payment) {
    return c.json({ error: 'Payment not found' }, 404);
  }
  
  if (payment.isReversal) {
    return c.json({ error: 'Cannot reverse a reversal payment' }, 400);
  }
  
  // Create reversal payment
  const now = Timestamp.now();
  const reversalPayment = await createPayment({
    businessId: payment.businessId,
    subscriptionId: payment.subscriptionId,
    amountMinor: -payment.amountMinor, // Negative amount
    currency: payment.currency,
    paidAt: now,
    recordedBy: currentAdmin.id,
    note: `Reversal of ${paymentId}: ${reason || 'No reason provided'}`,
    reversalOf: paymentId,
    isReversal: true
  });
  
  // Update subscription payment history
  const sub = await getSubscription(payment.businessId);
  if (sub) {
    const reversalRef = createPaymentRef({
      paymentId: reversalPayment.id,
      amountMinor: -payment.amountMinor,
      currency: payment.currency,
      paidAt: now,
      recordedBy: currentAdmin.id,
      reversalOf: paymentId
    });
    
    const updatedSub = addPaymentToHistory(sub, reversalRef);
    updatedSub.updatedAt = now;
    
    // Recompute status
    const plan = await getPlan(sub.planId);
    const planVersion = plan?.versions.find(v => v.version === sub.planVersion);
    const billingCycleDays = planVersion?.billingCycleDays || 30;
    updatedSub.expiresAt = getEffectiveExpiry(updatedSub, billingCycleDays);
    updatedSub.status = computeSubscriptionStatus(updatedSub);
    
    await updateSubscription(payment.businessId, updatedSub);
  }
  
  await logAudit(c, 'payment.reverse', 'payment', paymentId, payment, reversalPayment, { reason });
  
  return c.json({ data: reversalPayment });
});

export default payments;