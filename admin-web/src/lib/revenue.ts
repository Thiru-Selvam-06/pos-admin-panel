export interface RevenuePayment {
  amountReceivedMinor: number;
  confirmed: boolean;
}

/** Platform revenue is only confirmed Mark OS subscription collections. */
export function confirmedRevenueMinor(payments: readonly RevenuePayment[]): number {
  return payments.reduce(
    (total, payment) => total + (payment.confirmed ? payment.amountReceivedMinor : 0),
    0,
  );
}

export function outstandingMinor(chargedMinor: number | null, receivedMinor: number): number {
  if (chargedMinor === null || !Number.isFinite(chargedMinor)) return 0;
  return Math.max(0, chargedMinor - receivedMinor);
}

/**
 * Flattens callable rows into one revenue record per payment. `flatMap` returns a
 * flat list here (never an array of arrays), so it can be passed straight to
 * `confirmedRevenueMinor`. Rows without a numeric received amount are ignored.
 */
export function toRevenuePayments(
  rows: readonly Record<string, unknown>[],
): readonly RevenuePayment[] {
  return rows.flatMap((row) => {
    const amount = row['amountReceivedMinor'];
    if (typeof amount !== 'number' || !Number.isFinite(amount)) return [];
    return [{
      amountReceivedMinor: amount,
      confirmed: row['confirmed'] === true || row['status'] === 'CONFIRMED',
    }];
  });
}
