export interface RevenuePayment {
    id: string;
    amountReceivedMinor: number;
    currencyCode: string;
    confirmed: boolean;
    receivedAtMs: number;
}
export interface RevenueCorrection {
    paymentId: string;
    type: 'VOID' | 'ADJUSTMENT';
    amountDeltaMinor: number;
}
export interface CurrencyRevenue {
    currencyCode: string;
    minor: number;
}
/**
 * Platform revenue is only confirmed Mark OS subscription collections.
 * Audited corrections reduce the affected payment but can never make it negative.
 * Merchant POS records are never passed to this function.
 */
export declare function confirmedRevenueMinor(payments: readonly RevenuePayment[], corrections?: readonly RevenueCorrection[]): number;
export declare function revenueByCurrency(payments: readonly RevenuePayment[], corrections?: readonly RevenueCorrection[]): CurrencyRevenue[];
/** Only explicitly recorded charged AND received amounts produce an outstanding balance. */
export declare function outstandingMinor(chargedMinor: number | null | undefined, receivedMinor: number): number;
