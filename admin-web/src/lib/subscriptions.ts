export type PlanTier = 'FREE' | 'TRIAL' | 'PRO' | 'ENTERPRISE';
export type SubscriptionStatus =
  | 'PENDING_CLAIM'
  | 'PENDING_BUSINESS'
  | 'TRIAL'
  | 'ACTIVE'
  | 'EXPIRED'
  | 'SUSPENDED'
  | 'CANCELLED';

export interface SubscriptionLike {
  planTier: string;
  status: string;
  startsAtMs: number;
  expiresAtMs: number;
}

const DAY_MS = 86_400_000;
const ENTITLED_STATUSES = new Set(['ACTIVE', 'TRIAL']);

/** Server time and status both decide access; a browser-cached status never grants it. */
export function isEntitled(subscription: SubscriptionLike, nowMs: number): boolean {
  if (!ENTITLED_STATUSES.has(subscription.status)) return false;
  return nowMs >= subscription.startsAtMs && nowMs < subscription.expiresAtMs;
}

export function deriveDisplayStatus(subscription: SubscriptionLike, nowMs: number): SubscriptionStatus {
  if (ENTITLED_STATUSES.has(subscription.status) && nowMs >= subscription.expiresAtMs) {
    return 'EXPIRED';
  }
  return subscription.status as SubscriptionStatus;
}

/** Renewal extends the later of now and the existing expiry, so paid time is never lost. */
export function extendExpiry(currentExpiryMs: number, nowMs: number, durationDays: number): number {
  const base = Math.max(currentExpiryMs, nowMs);
  return base + Math.max(0, Math.floor(durationDays)) * DAY_MS;
}
