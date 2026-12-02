import { Timestamp } from 'firebase-admin/firestore';
import { SubscriptionDoc, PaymentRef } from './firestore';

export type ComputedStatus = 'trial' | 'paid' | 'expiring' | 'frozen';

/**
 * Computes the subscription status from dates and payment history.
 * No cron jobs - status is computed on read.
 */
export function computeSubscriptionStatus(sub: SubscriptionDoc, now: Date = new Date()): ComputedStatus {
  const nowMs = now.getTime();
  const startsAtMs = sub.startsAt.toMillis();
  const expiresAtMs = sub.expiresAt.toMillis();
  const trialEndsAtMs = sub.trialEndsAt?.toMillis();
  
  // If trial hasn't ended yet
  if (trialEndsAtMs && nowMs < trialEndsAtMs) {
    return 'trial';
  }
  
  // If trial ended but no payment recorded, check if expired
  if (trialEndsAtMs && nowMs >= trialEndsAtMs) {
    const hasPayment = sub.paymentHistory.some(p => !p.reversalOf);
    if (!hasPayment) {
      return nowMs < expiresAtMs ? 'expiring' : 'frozen';
    }
  }
  
  // For paid subscriptions
  const hasValidPayment = sub.paymentHistory.some(p => !p.reversalOf);
  if (!hasValidPayment) {
    return nowMs < expiresAtMs ? 'expiring' : 'frozen';
  }
  
  // Check if expiring (within 7 days of expiry)
  const sevenDaysMs = 7 * 24 * 60 * 60 * 1000;
  if (nowMs >= expiresAtMs - sevenDaysMs && nowMs < expiresAtMs) {
    return 'expiring';
  }
  
  // Check if expired
  if (nowMs >= expiresAtMs) {
    return 'frozen';
  }
  
  // Active paid subscription
  return 'paid';
}

/**
 * Gets the effective expiration date considering payments.
 * Each payment extends the subscription by the plan's billing cycle.
 */
export function getEffectiveExpiry(sub: SubscriptionDoc, planBillingCycleDays: number): Timestamp {
  let expiryMs = sub.expiresAt.toMillis();
  
  // Each non-reversed payment extends the expiry
  for (const payment of sub.paymentHistory) {
    if (!payment.reversalOf) {
      expiryMs += planBillingCycleDays * 24 * 60 * 60 * 1000;
    }
  }
  
  return Timestamp.fromMillis(expiryMs);
}

/**
 * Checks if a subscription can be renewed (not frozen permanently)
 */
export function canRenew(sub: SubscriptionDoc): boolean {
  const status = computeSubscriptionStatus(sub);
  return status !== 'frozen' || sub.paymentHistory.length === 0;
}

/**
 * Creates a new payment reference for the subscription history
 */
export function createPaymentRef(payment: {
  paymentId: string;
  amountMinor: number;
  currency: string;
  paidAt: Timestamp;
  recordedBy: string;
  reversalOf?: string;
}): PaymentRef {
  return {
    paymentId: payment.paymentId,
    amountMinor: payment.amountMinor,
    currency: payment.currency,
    paidAt: payment.paidAt,
    recordedBy: payment.recordedBy,
    reversalOf: payment.reversalOf
  };
}

/**
 * Adds a payment to subscription history
 */
export function addPaymentToHistory(sub: SubscriptionDoc, paymentRef: PaymentRef): SubscriptionDoc {
  return {
    ...sub,
    paymentHistory: [...sub.paymentHistory, paymentRef],
    updatedAt: Timestamp.now()
  };
}

/**
 * Computes dashboard counts by status
 */
export function computeDashboardCounts(subscriptions: SubscriptionDoc[]): Record<ComputedStatus, number> {
  const counts: Record<ComputedStatus, number> = {
    trial: 0,
    paid: 0,
    expiring: 0,
    frozen: 0
  };
  
  for (const sub of subscriptions) {
    const status = computeSubscriptionStatus(sub);
    counts[status]++;
  }
  
  return counts;
}