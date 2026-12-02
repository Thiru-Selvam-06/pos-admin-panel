import { type PlanTier } from './validation';
export type SubscriptionStatus = 'PENDING_CLAIM' | 'PENDING_BUSINESS' | 'TRIAL' | 'ACTIVE' | 'EXPIRED' | 'SUSPENDED' | 'CANCELLED';
export type LifecycleAction = 'RENEW' | 'EXTEND' | 'CHANGE_PLAN' | 'SUSPEND' | 'REACTIVATE' | 'CANCEL';
export interface EntitlementWindow {
    status: string;
    startsAtMs: number;
    expiresAtMs: number;
}
export interface SubscriptionForLifecycle extends EntitlementWindow {
    id: string;
    planTier: string;
    history?: readonly unknown[];
}
export interface LifecycleInput {
    action: unknown;
    planTier?: unknown;
    durationDays?: unknown;
    expiresAt?: unknown;
    expiresAtMs?: unknown;
    note?: unknown;
}
export interface LifecycleResult {
    planTier: PlanTier;
    status: SubscriptionStatus;
    startsAtMs: number;
    expiresAtMs: number;
    historyEntry: Record<string, unknown>;
}
/** Server time and status both decide access; a browser-cached status never grants it. */
export declare function isEntitled(subscription: EntitlementWindow, nowMs: number): boolean;
export declare function deriveDisplayStatus(subscription: EntitlementWindow, nowMs: number): SubscriptionStatus;
/** Renewal extends the later of now and the existing expiry, so paid time is never lost. */
export declare function extendExpiry(currentExpiryMs: number, nowMs: number, durationDays: number): number;
export declare function applyLifecycleAction(subscription: SubscriptionForLifecycle, input: LifecycleInput, nowMs: number): LifecycleResult;
