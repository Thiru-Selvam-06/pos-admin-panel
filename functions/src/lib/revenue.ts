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
export function confirmedRevenueMinor(
  payments: readonly RevenuePayment[],
  corrections: readonly RevenueCorrection[] = [],
): number {
  const remaining = new Map<string, number>();
  let total = 0;
  for (const payment of payments) {
    if (!payment.confirmed || !Number.isFinite(payment.amountReceivedMinor)) continue;
    const amount = Math.max(0, payment.amountReceivedMinor);
    remaining.set(payment.id, amount);
    total += amount;
  }
  for (const correction of corrections) {
    const current = remaining.get(correction.paymentId);
    if (current === undefined || !Number.isFinite(correction.amountDeltaMinor) || correction.amountDeltaMinor >= 0) continue;
    const reduction = Math.min(current, -correction.amountDeltaMinor);
    remaining.set(correction.paymentId, current - reduction);
    total -= reduction;
  }
  return total;
}

export function revenueByCurrency(
  payments: readonly RevenuePayment[],
  corrections: readonly RevenueCorrection[] = [],
): CurrencyRevenue[] {
  const firstSeen: string[] = [];
  const byCurrency = new Map<string, RevenuePayment[]>();
  for (const payment of payments) {
    if (!byCurrency.has(payment.currencyCode)) {
      byCurrency.set(payment.currencyCode, []);
      firstSeen.push(payment.currencyCode);
    }
    byCurrency.get(payment.currencyCode)!.push(payment);
  }
  return firstSeen
    .map((currencyCode) => ({
      currencyCode,
      minor: confirmedRevenueMinor(byCurrency.get(currencyCode)!, corrections),
    }))
    .filter((entry) => entry.minor > 0);
}

/** Only explicitly recorded charged AND received amounts produce an outstanding balance. */
export function outstandingMinor(chargedMinor: number | null | undefined, receivedMinor: number): number {
  if (chargedMinor === null || chargedMinor === undefined || !Number.isFinite(chargedMinor)) return 0;
  return Math.max(0, chargedMinor - receivedMinor);
}
