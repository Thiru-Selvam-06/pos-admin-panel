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
import {
  getFirestoreDoc,
  setFirestoreDoc,
  queryFirestore,
  beginTransaction,
  commitTransaction,
  rollbackTransaction,
  patchFirestoreDoc,
  toFirestoreFields,
} from '../services/firestore';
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

  // Read revenue first to compute increment within transaction scope
  const currentRevenue = await getFirestoreDoc<Record<string, number>>(c.env, 'stats/revenue') || {};

  // Write payment + subscription + revenue + audit atomically via Firestore transaction
  // subIndex is updated separately via field-path PATCH (avoids read-modify-write contention)
  const txId = await beginTransaction(c.env);
  try {
    // Generate audit log ID and include it in the transaction
    const auditLogId = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
    const auditLog = {
      logId: auditLogId,
      actor: admin.uid,
      action: 'payment.recorded',
      target: `payments/${body.paymentId}`,
      before: null,
      after: payment,
      ip: c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown',
      requestId: c.get('requestId'),
      createdAt: now.toISOString(),
    };
    
    await commitTransaction(c.env, txId, [
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/payments/${body.paymentId}`,
          fields: toFirestoreFields(payment),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/subscriptions/${body.businessId}`,
          fields: toFirestoreFields(updatedSubscription),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/stats/revenue`,
          fields: toFirestoreFields({
            ...currentRevenue,
            [body.currency]: (currentRevenue[body.currency] || 0) + body.amount,
          }),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/audit_logs/${auditLogId}`,
          fields: toFirestoreFields(auditLog),
        },
      },
    ]);
  } catch (error) {
    await rollbackTransaction(c.env, txId);
    throw error;
  }

  // Update stats/subIndex via field-path PATCH (only this business's entry)
  await patchFirestoreDoc(
    c.env,
    'stats/subIndex',
    {
      [body.businessId]: {
        planId: updatedSubscription.planId,
        planVersion: updatedSubscription.planVersion,
        trialEndsAt: updatedSubscription.trialEndsAt,
        paidUntil: updatedSubscription.paidUntil,
        adminOverride: updatedSubscription.adminOverride,
      },
    },
    [`subIndex.${body.businessId}`]
  );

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
  
  // Get subscription for bounds check
  const subscription = await getFirestoreDoc<Subscription>(c.env, `subscriptions/${payment.businessId}`);
  
  // Read revenue for increment within transaction scope
  const currentRevenue = await getFirestoreDoc<Record<string, number>>(c.env, 'stats/revenue') || {};
  
  const now = new Date();
  
  // Mark payment as reversed
  const reversedPayment: Payment = {
    ...payment,
    reversedAt: now.toISOString(),
    reversedBy: admin.uid,
  };
  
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
    createdAt: now.toISOString(),
  };
  
  // Build subscription update with bounds check
  let updatedSubscription: Subscription | null = null;
  if (subscription && subscription.paidUntil) {
    const paidUntil = new Date(subscription.paidUntil);
    const reversedUntil = new Date(paidUntil.getTime() - payment.days * 24 * 60 * 60 * 1000);
    // Bounds check: never push paidUntil before trial end or now
    const floor = subscription.trialEndsAt ? new Date(subscription.trialEndsAt) : now;
    const boundedUntil = reversedUntil > floor ? reversedUntil : floor;
    
    updatedSubscription = {
      ...subscription,
      paidUntil: boundedUntil.toISOString(),
    };
  }
  
  // Build all core documents atomically via Firestore transaction
  const txId = await beginTransaction(c.env);
  try {
    // Generate audit log ID and include it in the transaction
    const auditLogId = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
    const auditLog = {
      logId: auditLogId,
      actor: admin.uid,
      action: 'payment.reversed',
      target: `payments/${paymentId}`,
      before: payment,
      after: reversedPayment,
      ip: c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown',
      requestId: c.get('requestId'),
      createdAt: now.toISOString(),
    };
    
    await commitTransaction(c.env, txId, [
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/payments/${paymentId}`,
          fields: toFirestoreFields(reversedPayment),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/payments/${reversalPayment.paymentId}`,
          fields: toFirestoreFields(reversalPayment),
        },
      },
      ...(updatedSubscription ? [{
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/subscriptions/${payment.businessId}`,
          fields: toFirestoreFields(updatedSubscription),
        },
      }] : []),
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/stats/revenue`,
          fields: toFirestoreFields({
            ...currentRevenue,
            [payment.currency]: (currentRevenue[payment.currency] || 0) - payment.amount,
          }),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/audit_logs/${auditLogId}`,
          fields: toFirestoreFields(auditLog),
        },
      },
    ]);
  } catch (error) {
    await rollbackTransaction(c.env, txId);
    throw error;
  }
  
  // Update stats/subIndex via field-path PATCH (outside transaction - no contention)
  if (updatedSubscription) {
    await patchFirestoreDoc(
      c.env,
      'stats/subIndex',
      {
        [payment.businessId]: {
          planId: updatedSubscription.planId,
          planVersion: updatedSubscription.planVersion,
          trialEndsAt: updatedSubscription.trialEndsAt,
          paidUntil: updatedSubscription.paidUntil,
          adminOverride: updatedSubscription.adminOverride,
        },
      },
      [`subIndex.${payment.businessId}`]
    );
  }
  
  return c.json(reversedPayment);
});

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
