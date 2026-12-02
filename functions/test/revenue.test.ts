import { describe, expect, it } from 'vitest';
import {
  confirmedRevenueMinor,
  outstandingMinor,
  revenueByCurrency,
  type RevenueCorrection,
  type RevenuePayment,
} from '../src/lib/revenue';

const payment = (overrides: Partial<RevenuePayment> = {}): RevenuePayment => ({
  id: 'p1',
  amountReceivedMinor: 1000,
  currencyCode: 'INR',
  confirmed: true,
  receivedAtMs: 0,
  ...overrides,
});

describe('confirmedRevenueMinor', () => {
  it('counts only confirmed platform subscription collections', () => {
    expect(
      confirmedRevenueMinor([
        payment({ id: 'p1', amountReceivedMinor: 1000 }),
        payment({ id: 'p2', amountReceivedMinor: 5000, confirmed: false }),
        payment({ id: 'p3', amountReceivedMinor: 250 }),
      ]),
    ).toBe(1250);
  });

  it('applies audited void and correction deltas without mutating the original payment', () => {
    const payments = [payment({ id: 'p1', amountReceivedMinor: 1000 })];
    const corrections: RevenueCorrection[] = [
      { paymentId: 'p1', type: 'ADJUSTMENT', amountDeltaMinor: -200 },
      { paymentId: 'p1', type: 'VOID', amountDeltaMinor: -800 },
    ];
    expect(confirmedRevenueMinor(payments, corrections)).toBe(0);
    expect(payments[0]?.amountReceivedMinor).toBe(1000);
  });

  it('never lets a correction make a payment negative', () => {
    expect(
      confirmedRevenueMinor([payment({ amountReceivedMinor: 100 })], [
        { paymentId: 'p1', type: 'ADJUSTMENT', amountDeltaMinor: -500 },
      ]),
    ).toBe(0);
  });

  it('ignores corrections for unknown or unconfirmed payments', () => {
    expect(
      confirmedRevenueMinor([payment({ id: 'p1', confirmed: false })], [
        { paymentId: 'p1', type: 'VOID', amountDeltaMinor: -1000 },
        { paymentId: 'missing', type: 'VOID', amountDeltaMinor: -5 },
      ]),
    ).toBe(0);
  });
});

describe('revenueByCurrency', () => {
  it('groups confirmed collections by explicit currency code', () => {
    expect(
      revenueByCurrency([
        payment({ id: 'p1', amountReceivedMinor: 100, currencyCode: 'INR' }),
        payment({ id: 'p2', amountReceivedMinor: 50, currencyCode: 'USD' }),
        payment({ id: 'p3', amountReceivedMinor: 10, currencyCode: 'INR' }),
        payment({ id: 'p4', amountReceivedMinor: 999, currencyCode: 'EUR', confirmed: false }),
      ]),
    ).toEqual([
      { currencyCode: 'INR', minor: 110 },
      { currencyCode: 'USD', minor: 50 },
    ]);
  });
});

describe('outstandingMinor', () => {
  it('uses only explicitly recorded charged and received amounts', () => {
    expect(outstandingMinor(1000, 250)).toBe(750);
    expect(outstandingMinor(null, 250)).toBe(0);
    expect(outstandingMinor(100, 250)).toBe(0);
  });
});
