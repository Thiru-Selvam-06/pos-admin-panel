import { type SubscriptionStatus } from './lifecycle';
import type { TxDeps, TxReader } from './tx';
import { type PlanTier } from './validation';
export interface PhoneHashSecretInput {
    phoneHashSecret: string;
}
export interface CreateSubscriptionInput extends PhoneHashSecretInput {
    phoneE164: string;
    planTier: PlanTier;
    startsAtMs: number;
    expiresAtMs: number;
    amountChargedMinor: number;
    amountReceivedMinor?: number | null;
    currencyCode: string;
    paymentMethod?: string;
    paymentReference?: string;
    note?: string;
    actorUid: string;
}
export interface ClaimInput extends PhoneHashSecretInput {
    verifiedPhoneE164: string;
    uid: string;
    businessId?: string | null;
    /** Called after business registration to bind an already-claimed entitlement. */
    isBusinessLink?: boolean;
}
export interface ClaimResult {
    subscriptionId: string | null;
    status: SubscriptionStatus | 'NO_SUBSCRIPTION';
    businessId: string | null;
    alreadyClaimed: boolean;
}
export interface ManageSubscriptionInput {
    subscriptionId: string;
    action: string;
    planTier?: unknown;
    durationDays?: unknown;
    expiresAtMs?: unknown;
    expiresAt?: unknown;
    note?: unknown;
    actorUid: string;
}
export interface RecordPaymentInput {
    subscriptionId: string;
    amountReceivedMinor: number;
    currencyCode?: string;
    paymentMethod?: string;
    paymentReference?: string;
    receivedAtMs?: number;
    note?: string;
    actorUid: string;
}
export interface CorrectPaymentInput {
    paymentId: string;
    type: 'VOID' | 'ADJUSTMENT';
    amountDeltaMinor?: number;
    reason?: string;
    actorUid: string;
}
/**
 * Creates an entitlement before the customer has an account. All writes share one transaction:
 * subscription, private hashed phone index, confirmed payment (if any) and audit log.
 * New subscriptions always use HMAC-SHA256 with versioned index IDs.
 */
export declare function createSubscriptionTx(tx: TxReader, input: CreateSubscriptionInput, deps: TxDeps): Promise<{
    subscriptionId: string;
    status: "PENDING_CLAIM" | "EXPIRED";
    paymentId: string | null;
    phoneHash: string;
}>;
/**
 * Claims only with the phone verified by Firebase Authentication. The request body is never
 * consulted for the phone. Two UIDs racing on one index serialize on the same document.
 * Implements dual-read compatibility: checks HMAC index first, then legacy SHA-256 index.
 * If legacy index found, creates HMAC index in the same transaction (auto-migration).
 */
export declare function claimSubscriptionTx(tx: TxReader, input: ClaimInput, deps: TxDeps): Promise<ClaimResult>;
/** Every lifecycle change appends history and an audit record; payments are never rewritten. */
export declare function manageSubscriptionTx(tx: TxReader, input: ManageSubscriptionInput, deps: TxDeps): Promise<import("./lifecycle").LifecycleResult>;
/** Records a confirmed collection only. Historical payments are never edited here. */
export declare function recordPaymentTx(tx: TxReader, input: RecordPaymentInput, deps: TxDeps): Promise<{
    paymentId: string;
}>;
/** Void/correction is append-only: the original payment document is never modified. */
export declare function correctPaymentTx(tx: TxReader, input: CorrectPaymentInput, deps: TxDeps): Promise<{
    correctionId: string;
    amountDeltaMinor: number;
}>;
