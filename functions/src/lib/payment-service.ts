import { 
  PaymentDoc,
  RecordPaymentPayload,
  ReversePaymentPayload,
  ListResponse,
  PaginationParams,
  FilterParams,
  SubscriptionDoc,
} from '../types';
import { writeAuditLog } from './audit-service';
import { db } from './firebase-admin';
import { assertPlanAccessibleForBusiness } from './plan-service';
import { invalidateStatsCache } from './stats-cache';
import { ensureBusinessRulePolicy, ruleReadySubscription } from './subscription-service';

/**
 * List payments with pagination and filters
 */
export async function listPayments(params: PaginationParams & FilterParams): Promise<ListResponse<PaymentDoc>> {
  const { limit = 50, cursor, businessId, currency, isReversal } = params;

  let query = db.collection('subscriptionPayments').orderBy('paidAt', 'desc');

  // Apply filters
  if (businessId) {
    query = query.where('businessId', '==', businessId) as any;
  }
  if (currency) {
    query = query.where('currency', '==', currency) as any;
  }
  if (isReversal !== undefined) {
    query = query.where('isReversal', '==', isReversal === 'true') as any;
  }

  // Apply pagination
  if (cursor) {
    const cursorDoc = await db.collection('subscriptionPayments').doc(cursor).get();
    if (cursorDoc.exists) {
      query = query.startAfter(cursorDoc) as any;
    }
  }

  query = query.limit(limit + 1) as any;

  const snapshot = await query.get();
  const items = snapshot.docs.slice(0, limit).map(doc => ({
    id: doc.id,
    ...doc.data()
  } as PaymentDoc));

  const hasMore = snapshot.docs.length > limit;
  const nextCursor = hasMore ? snapshot.docs[limit - 1].id : undefined;

  return { items, hasMore, cursor: nextCursor };
}

/**
 * Record payment and extend subscription
 * Uses Firestore transaction for atomicity
 */
export async function recordPayment(
  payload: RecordPaymentPayload,
  adminUid: string,
  adminEmail: string
): Promise<PaymentDoc> {
  const { businessId, amountMinor, currency, paidAt, note, planId, planVersion, extensionDays: rawExtensionDays } = payload;

  // Validate
  if (!businessId || !amountMinor || !currency) {
    throw new Error('businessId, amountMinor, and currency are required');
  }

  if (amountMinor <= 0) {
    throw new Error('amountMinor must be positive');
  }

  const businessDoc = await db.collection('businesses').doc(businessId).get();
  if (!businessDoc.exists) {
    throw new Error('Business not found');
  }

  const subDoc = await db.collection('subscriptions').doc(businessId).get();
  if (!subDoc.exists && !planId) {
    throw new Error('Select a subscription plan or assign a subscription before recording a payment');
  }

  let resolvedPlanDoc: any = null;
  if (planId) {
    await assertPlanAccessibleForBusiness(planId, businessId);
    const planSnap = await db.collection('plans').doc(planId).get();
    if (!planSnap.exists) {
      throw new Error(`Plan "${planId}" not found`);
    }
    resolvedPlanDoc = planSnap.data();
  }

  const parsedDays = Number(rawExtensionDays);
  const planCycleDays = Number(resolvedPlanDoc?.billingCycleDays);
  const extensionDays =
    Number.isFinite(parsedDays) && parsedDays >= 1 && parsedDays <= 3650
      ? Math.round(parsedDays)
      : Number.isFinite(planCycleDays) && planCycleDays >= 1
        ? Math.round(planCycleDays)
        : 30;

  const existingSub = subDoc.exists ? (subDoc.data() as SubscriptionDoc) : null;
  const resolvedPlanId = planId || existingSub?.planId || 'MONTHLY';
  const resolvedPlanName = resolvedPlanDoc?.name || existingSub?.planName || resolvedPlanId;
  const resolvedPlanVersion =
    planVersion ||
    (planId ? Number(resolvedPlanDoc?.currentVersion || 1) : existingSub?.planVersion || 1);

  const paymentRef = db.collection('subscriptionPayments').doc();
  const now = new Date().toISOString();

  const payment: PaymentDoc = {
    id: paymentRef.id,
    businessId,
    subscriptionId: businessId,
    amountMinor,
    currency,
    paidAt: paidAt || now,
    recordedBy: adminUid,
    ...(planId ? { planId: resolvedPlanId, planVersion: resolvedPlanVersion } : {}),
    extensionDays,
    note,
    isReversal: false,
    createdAt: now,
  };

  const currentExpiry = existingSub?.expiresAt ? new Date(existingSub.expiresAt).getTime() : 0;
  const nowMs = Date.now();
  const baseTime = Number.isFinite(currentExpiry) && currentExpiry > nowMs ? currentExpiry : nowMs;
  const newExpiry = new Date(baseTime + extensionDays * 24 * 60 * 60 * 1000).toISOString();

  const nextSubscription: SubscriptionDoc = existingSub
    ? {
        ...existingSub,
        id: businessId,
        businessId,
        planId: resolvedPlanId,
        planName: resolvedPlanName,
        planVersion: resolvedPlanVersion,
        expiresAt: newExpiry,
        updatedAt: now,
      }
    : {
        id: businessId,
        businessId,
        planId: resolvedPlanId,
        planName: resolvedPlanName,
        planVersion: resolvedPlanVersion,
        startsAt: now,
        expiresAt: newExpiry,
        createdAt: now,
        updatedAt: now,
        createdBy: adminUid,
      };
  const ruleFields = await ruleReadySubscription(nextSubscription);

  await db.runTransaction(async (transaction) => {
    transaction.set(paymentRef, payment);
    transaction.set(
      db.collection('subscriptions').doc(businessId),
      { ...nextSubscription, ...ruleFields },
      { merge: true },
    );
  });

  await ensureBusinessRulePolicy(businessId, true);
  invalidateStatsCache();

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'payment.record',
    resourceType: 'payment',
    resourceId: payment.id,
    after: payment,
    metadata: {
      businessId,
      subscriptionId: businessId,
      planId: resolvedPlanId,
      extensionDays,
    },
  });

  return payment;
}

/**
 * Reverse payment
 * Creates negative payment entry and reduces subscription expiry
 */
export async function reversePayment(
  paymentId: string,
  payload: ReversePaymentPayload,
  adminUid: string,
  adminEmail: string
): Promise<PaymentDoc> {
  const { reason } = payload;

  if (!reason) {
    throw new Error('Reason for reversal is required');
  }

  // Get original payment
  const originalDoc = await db.collection('subscriptionPayments').doc(paymentId).get();
  if (!originalDoc.exists) {
    throw new Error('Payment not found');
  }

  const originalPayment = originalDoc.data() as PaymentDoc;

  if (originalPayment.isReversal) {
    throw new Error('Cannot reverse a reversal payment');
  }

  if (originalPayment.reversalOf) {
    throw new Error('This payment is already a reversal');
  }

  // Check if already reversed
  const existingReversalSnap = await db.collection('subscriptionPayments')
    .where('reversalOf', '==', paymentId)
    .limit(1)
    .get();

  if (!existingReversalSnap.empty) {
    throw new Error('Payment has already been reversed');
  }

  const reversalRef = db.collection('subscriptionPayments').doc();
  const now = new Date().toISOString();

  const reversalPayment: PaymentDoc = {
    id: reversalRef.id,
    businessId: originalPayment.businessId,
    subscriptionId: originalPayment.subscriptionId,
    amountMinor: -originalPayment.amountMinor, // Negative amount
    currency: originalPayment.currency,
    paidAt: now,
    recordedBy: adminUid,
    note: `Reversal of payment ${paymentId}: ${reason}`,
    reversalOf: paymentId,
    isReversal: true,
    createdAt: now,
  };

  // Use transaction to create reversal and reduce subscription expiry
  await db.runTransaction(async (transaction) => {
    // Create reversal payment
    transaction.set(reversalRef, reversalPayment);

    // Reduce subscription expiry
    const subDoc = await transaction.get(db.collection('subscriptions').doc(originalPayment.businessId));
    if (subDoc.exists) {
      const subscription = subDoc.data();
      const extensionDays = Number(originalPayment.extensionDays) > 0 ? Number(originalPayment.extensionDays) : 30;
      const currentExpiry = new Date(subscription!.expiresAt).getTime();
      const newExpiry = new Date(currentExpiry - extensionDays * 24 * 60 * 60 * 1000).toISOString();

      transaction.update(db.collection('subscriptions').doc(originalPayment.businessId), {
        expiresAt: newExpiry,
        updatedAt: new Date().toISOString(),
      });
    }
  });

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'payment.reverse',
    resourceType: 'payment',
    resourceId: reversalPayment.id,
    after: reversalPayment,
    metadata: {
      originalPaymentId: paymentId,
      reason,
    },
  });

  return reversalPayment;
}
