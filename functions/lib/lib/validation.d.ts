export type PlanTier = 'FREE' | 'TRIAL' | 'PRO' | 'ENTERPRISE';
export type PaidPlanTier = 'PRO' | 'ENTERPRISE' | 'TRIAL';
export declare const DAY_MS = 86400000;
export declare function parsePlanTier(input: unknown): PlanTier;
/** Admin subscription creation: PRO/ENTERPRISE, or a trial entitlement via `isTrial`. */
export declare function parsePaidPlan(input: {
    planTier?: unknown;
    isTrial?: unknown;
}): PaidPlanTier;
export declare function validateMinorAmount(input: unknown, field?: string): number;
export declare function parseCurrencyCode(input: unknown, defaultCode?: string): string;
export declare function parseDurationDays(input: unknown): number;
export declare function parseTimestampMs(input: unknown, field: string): number;
export declare function resolveTerm(input: {
    startsAt?: unknown;
    durationDays?: unknown;
    expiresAt?: unknown;
}, nowMs: number): {
    startsAtMs: number;
    expiresAtMs: number;
};
