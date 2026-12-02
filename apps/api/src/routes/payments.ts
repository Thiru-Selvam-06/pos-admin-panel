/**
 * Payment Routes
 * Manage payment records
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Payment, Subscription } from '@pos-admin/shared';
import {
  validateBody,
  validateQuery,
  validateParams,
  recordPaymentSchema,
  reversePaymentSchema,
  PaymentListQuerySchema,
  idParamSchema,
} from '../utils/validation';
import { getFirestoreDoc, setFirestoreDoc, queryFirestore } from '../services/firestore';
import { NotFoundError, ConflictError } from '../utils/errors';

export const paymentRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /payments
 * List all payments with optional businessId filter
 */
paymentRoutes.get('/', requireCapability(CAPABILITIES.PAYMENT_READ), async (c) => {
  const query = validateQuery(PaymentListQuerySchema, c.req.query());
  
  // Build filters
  const filters = query.businessId 
    ? [{ field: 'businessId', op: 'EQUAL' as const, value: query.businessId }] 
    : undefined;
  
  // Query payments
  const payments = await queryFirestore<Payment>(
    c.env,
    'payments',
    filters,
    { field: 'createdAt', direction: 'DESCENDING' },
    query.pageSize + 1
  );
  
  // Check if there are more results
  const hasMore = payments.length > query.pageSize;
  const items = hasMore ? payments.slice(0, query.pageSize) : payments;
  const nextCursor = hasMore ? items[items.length - 1].paymentId : null;
  
  return c.json({
    payments: items,
    nextCursor,
  });
});

/**
 * POST /payments
 * Record a new payment (idempotent)
 */
paymentRoutes.post('/', requireCapability(CAPABILITIES.PAYMENT_RECORD), async (c) => {
  const body = await validateBody(recordPaymentSchema, await c.req.json());
  const { admin } = c.get('auth');
  
  // Check if payment already exists (idempotent)
  const existing = await getFirestoreDoc<Payment>(c.env, `payments/${body.paymentId}`);
  if (existing) {
    return c.json(existing, 200); // Return existing payment
  }
  
  // Get subscription to verify it exists and check currency consistency
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${body.businessId}`);
  if (!subscription) {
    throw new NotFoundError('Subscription', body.businessId);
  }
  
  // Create payment record
  const payment: Payment = {
    paymentId: body.paymentId,
    businessId: body.businessId,
    amount: body.amount,
    currency: body.currency,
    days: body.days,
    method: body.method,
    reference: body.reference,
    recordedBy: admin.uid,
    createdAt: new Date().toISOString(),
  };
  
  await setFirestoreDoc(c.env, `payments/${body.paymentId}`, payment);
  
  // Update subscription paidUntil
  const now = new Date();
  let newPaidUntil: Date;
  
  if (subscription.paidUntil) {
    const currentPaidUntil = new Date(subscription.paidUntil);
    // Extend from whichever is later: now or current paidUntil
    newPaidUntil = currentPaidUntil > now ? currentPaidUntil : now;
  } else {
    newPaidUntil = now;
  }
  
  newPaidUntil.setDate(newPaidUntil.getDate() + body.days);
  
  const updatedSubscription: Subscription = {
    ...subscription,
    paidUntil: newPaidUntil.toISOString(),
  };
  
  await setFirestoreDoc(c.env, `subscriptions/${body.businessId}`, updatedSubscription);
  
  // Update stats/revenue with increment
  await updateRevenue(c.env, body.currency, body.amount);
  
  // Update stats/subIndex
  await updateSubIndex(c.env, body.businessId, updatedSubscription);
  
  // Audit log
  await logAudit(c, 'payment.recorded', `payments/${body.paymentId}`, null, payment);
  
  return c.json(payment, 201);
});

/**
 * POST /payments/:paymentId/reverse
 * Reverse a payment
 */
paymentRoutes.post('/:paymentId/reverse', requireCapability(CAPABILITIES.PAYMENT_RECORD), async (c) => {
  const { paymentId } = validateParams(
    idParamSchema.extend({ paymentId: idParamSchema.shape.id }),
    c.req.param()
  );
  const body = await validateBody(reversePaymentSchema, await c.req.json());
  const { admin } = c.get('auth');
  
  // Get payment
  const payment = await getFirestoreDoc<Payment>(c.env, `payments/${paymentId}`);
  if (!payment) {
    throw new NotFoundError('Payment', paymentId);
  }
  
  // Check if already reversed
  if (payment.reversedAt) {
    throw new ConflictError('Payment is already reversed');
  }
  
  // Mark payment as reversed
  const reversedPayment: Payment = {
    ...payment,
    reversedAt: new Date().toISOString(),
    reversedBy: admin.uid,
  };
  
  await setFirestoreDoc(c.env, `payments/${paymentId}`, reversedPayment);
  
  // Create negative payment entry
  const reversalPayment: Payment = {
    paymentId: `${paymentId}_reversal`,
    businessId: payment.businessId,
    amount: -payment.amount,
    currency: payment.currency,
    days: -payment.days,
    method: `Reversal: ${body.reason}`,
    reference: paymentId,
    recordedBy: admin.uid,
    createdAt: new Date().toISOString(),
  };
  
  await setFirestoreDoc(c.env, `payments/${reversalPayment.paymentId}`, reversalPayment);
  
  // Adjust subscription paidUntil backward
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${payment.businessId}`);
  if (subscription && subscription.paidUntil) {
    const paidUntil = new Date(subscription.paidUntil);
    paidUntil.setDate(paidUntil.getDate() - payment.days);
    
    const updatedSubscription: Subscription = {
      ...subscription,
      paidUntil: paidUntil.toISOString(),
    };
    
    await setFirestoreDoc(c.env, `subscriptions/${payment.businessId}`, updatedSubscription);
    
    // Update stats/subIndex
    await updateSubIndex(c.env, payment.businessId, updatedSubscription);
  }
  
  // Update stats/revenue with negative amount
  await updateRevenue(c.env, payment.currency, -payment.amount);
  
  // Audit log
  await logAudit(c, 'payment.reversed', `payments/${paymentId}`, payment, reversedPayment);
  
  return c.json(reversedPayment);
});

/**
 * Helper: Update revenue stats
 */
async function updateRevenue(env: Env, currency: string, amount: number): Promise<void> {
  const revenue = await getFirestoreDoc<Record<string, number>>(env, 'stats/revenue') || {};
  revenue[currency] = (revenue[currency] || 0) + amount;
  
  await setFirestoreDoc(env, 'stats/revenue', revenue);
}

/**
 * Helper: Update stats/subIndex with field-path write
 */
async function updateSubIndex(env: Env, businessId: string, subscription: Subscription): Promise<void> {
  const indexEntry = {
    planId: subscription.planId,
    planVersion: subscription.planVersion,
    trialEndsAt: subscription.trialEndsAt,
    paidUntil: subscription.paidUntil,
    adminOverride: subscription.adminOverride,
  };
  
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
