import { 
  PaymentDoc,
  RecordPaymentPayload,
  ReversePaymentPayload,
  ListResponse,
  PaginationParams,
  FilterParams 
} from '../types';
import { writeAuditLog } from './audit-service';
import { db } from './firebase-admin';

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
  const { businessId, amountMinor, currency, paidAt, note } = payload;

  // Validate
  if (!businessId || !amountMinor || !currency) {
    throw new Error('businessId, amountMinor, and currency are required');
  }

  if (amountMinor <= 0) {
    throw new Error('amountMinor must be positive');
  }

  // Check if subscription exists
  const subDoc = await db.collection('subscriptions').doc(businessId).get();
  if (!subDoc.exists) {
    throw new Error('Subscription not found for this business');
  }

  const subscription = subDoc.data();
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
    note,
    isReversal: false,
    createdAt: now,
  };

  // Use transaction to create payment and extend subscription
  await db.runTransaction(async (transaction) => {
    // Create payment
    transaction.set(paymentRef, payment);

    // Extend subscription expiry
    // Assuming plan has 30-day billing cycle (we'd fetch this from plans collection in production)
    const extensionDays = 30;
    const currentExpiry = new Date(subscription!.expiresAt).getTime();
    const now = Date.now();
    
    // If subscription is expired, extend from now; otherwise extend from current expiry
    const baseTime = currentExpiry > now ? currentExpiry : now;
    const newExpiry = new Date(baseTime + extensionDays * 24 * 60 * 60 * 1000).toISOString();

    transaction.update(db.collection('subscriptions').doc(businessId), {
      expiresAt: newExpiry,
      updatedAt: new Date().toISOString(),
    });
  });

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
      const extensionDays = 30; // Should match the extension from original payment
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
