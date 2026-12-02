/** Phone hash HMAC secret. Must be set in Firebase Secret Manager. */
export declare const PHONE_HASH_SECRET: import("firebase-functions/lib/params/types").SecretParam;
type Data = Record<string, unknown>;
/** Trusted admin creation: the phone is taken from admin input and normalized server-side. */
export declare const createSubscription: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    subscriptionId: string;
    status: "PENDING_CLAIM" | "EXPIRED";
    paymentId: string | null;
    phoneHash: string;
}>, unknown>;
/**
 * Mobile-app claim. The phone comes only from the verified Firebase token / Admin SDK user
 * record; any phone in the request body is deliberately ignored.
 */
export declare const claimSubscription: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<import("./lib/transactions").ClaimResult>, unknown>;
/** One-call entitlement refresh used by the app; preserves FREE when nothing is assigned. */
export declare const getMyEntitlement: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    status: string;
    planTier: string;
    entitled: boolean;
    businessId: null;
    startsAtMs?: undefined;
    expiresAtMs?: undefined;
} | {
    status: import("./lib/lifecycle").SubscriptionStatus;
    planTier: string;
    entitled: boolean;
    businessId: string | null | undefined;
    startsAtMs: number;
    expiresAtMs: number;
}>, unknown>;
/** Explicit business selection after registration, including multi-business accounts. */
export declare const linkMySubscription: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<import("./lib/transactions").ClaimResult>, unknown>;
/** Renew/extend, change plan, suspend, reactivate and cancel; history is append-only. */
export declare const manageSubscription: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<import("./lib/lifecycle").LifecycleResult>, unknown>;
/** Manual ledger: only confirmed collections are recorded, never silently edited. */
export declare const recordSubscriptionPayment: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    paymentId: string;
}>, unknown>;
/** Append-only void/correction; the original payment document is never modified. */
export declare const correctSubscriptionPayment: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    correctionId: string;
    amountDeltaMinor: number;
}>, unknown>;
/** Bounded, admin-only dashboard metrics from real Firestore records only. */
export declare const getAdminDashboard: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    generatedAt: string;
    timeZone: string;
    currencyCode: string;
    pendingClaim: number;
    pendingBusiness: number;
    suspended: number;
    cancelled: number;
    queryLimit: number;
    registeredBusinesses: number;
    newBusinessesToday: number;
    newBusinessesYesterday: number;
    activeSubscriptions: number;
    trialSubscriptions: number;
    freeBusinesses: number;
    expiringSoon: number;
    revenueMinor: number;
    revenueByCurrency: {
        currencyCode: string;
        minor: number;
    }[];
    revenueChangePercent: number | null;
    businessGrowthPercent: number | null;
    distribution: {
        label: string;
        count: number;
    }[];
}>, unknown>;
/** Bounded summary used by the Businesses page. Derived from the same trusted metrics. */
export declare const getAdminBusinessSummary: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<import("./lib/summaries").BusinessSummary>, unknown>;
/** Bounded payment-page summary. Confirmed subscription collections only; never POS records. */
export declare const getAdminPaymentSummary: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<import("./lib/summaries").PaymentSummary>, unknown>;
/** Append-only audit feed, admin only. */
export declare const getAdminActivity: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    logs: Data[];
    hasMore: boolean;
    limit: number;
}>, unknown>;
/** Bounded admin tables; no POS/merchant collections are accessible through this endpoint. */
export declare const listAdminData: import("firebase-functions/v2/https").CallableFunction<unknown, Promise<{
    items: {
        id: string;
    }[];
    hasMore: boolean;
    offset: number;
    limit: number;
    phoneHashReady: boolean;
}>, unknown>;
/** Exported for tests and for future trusted provisioning scripts: hash is never client-provided. */
export declare const phoneLookupId: (phone: unknown, secret: string) => string | null;
/** Legacy phone lookup for migration: uses plain SHA-256 (no secret). */
export declare const legacyPhoneLookupId: (phone: unknown) => string | null;
export {};
