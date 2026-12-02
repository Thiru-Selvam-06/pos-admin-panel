import { type EntitlementWindow } from './lifecycle';
import { type RevenuePayment } from './revenue';
export interface BusinessRecord {
    id: string;
    createdAtMs: number;
    planTier?: string;
    status?: string;
    deletedAtMs?: number | null;
    archived?: boolean;
}
export interface SubscriptionRecord extends EntitlementWindow {
    id: string;
    planTier: string;
    ownerUid?: string | null;
    businessId?: string | null;
}
export interface PaymentRecord extends RevenuePayment {
    /** Corrections are separate append-only records, never edits to a payment. */
    type?: 'VOID' | 'ADJUSTMENT';
    paymentId?: string;
    amountDeltaMinor?: number;
}
export interface DashboardInput {
    businesses: readonly BusinessRecord[];
    subscriptions: readonly SubscriptionRecord[];
    payments: readonly PaymentRecord[];
    nowMs: number;
    timeZone: string;
    defaultCurrencyCode?: string;
}
export interface DashboardMetrics {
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
}
/** Returns null instead of NaN/Infinity when there is no comparable previous value. */
export declare function percentChange(current: number, previous: number): number | null;
export declare function isValidTimeZone(timeZone: string): boolean;
/** Start of the calendar day in the given IANA timezone, as epoch milliseconds. */
export declare function zonedDayStart(epochMs: number, timeZone: string): number;
export declare function buildDashboardMetrics(input: DashboardInput): DashboardMetrics;
