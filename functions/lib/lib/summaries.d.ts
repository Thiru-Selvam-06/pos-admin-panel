import { type DashboardMetrics } from './dashboard';
import { type RevenueCorrection, type RevenuePayment } from './revenue';
export interface SummaryPayment extends RevenuePayment {
    amountChargedMinor?: number | null;
}
export interface BusinessSummary {
    total: number;
    active: number;
    freePlan: number;
    paidPlans: number;
}
export interface PaymentSummary {
    collectedThisMonth: number;
    collectedThisWeek: number;
    outstanding: number;
    paymentRecords: number;
}
export declare function buildBusinessSummary(metrics: Pick<DashboardMetrics, 'registeredBusinesses' | 'activeSubscriptions' | 'freeBusinesses'>): BusinessSummary;
/** Bounded, trusted summary for the Payments page. No POS/merchant records are read. */
export declare function buildPaymentSummary(input: {
    payments: readonly SummaryPayment[];
    corrections?: readonly RevenueCorrection[];
    nowMs: number;
    timeZone: string;
    defaultCurrencyCode?: string;
}): PaymentSummary;
