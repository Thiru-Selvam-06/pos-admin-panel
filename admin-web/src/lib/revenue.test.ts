import { describe, expect, it } from 'vitest';
import { confirmedRevenueMinor, outstandingMinor, toRevenuePayments, type RevenuePayment } from './revenue';

const row = (amountReceivedMinor: number, confirmed: boolean): RevenuePayment => ({
  amountReceivedMinor,
  confirmed,
});

describe('confirmedRevenueMinor', () => {
  it('sums only confirmed collections', () => {
    expect(confirmedRevenueMinor([row(1000, true), row(2500, false), row(500, true)])).toBe(1500);
  });

  it('returns zero for an empty ledger', () => {
    expect(confirmedRevenueMinor([])).toBe(0);
  });
});

describe('toRevenuePayments', () => {
  it('maps callable rows to a flat list of confirmed collections', () => {
    const rows = [
      { id: 'p1', amountReceivedMinor: 1000, confirmed: true },
      { id: 'p2', amountReceivedMinor: 500, status: 'CONFIRMED' },
      { id: 'p3', amountReceivedMinor: 900, confirmed: false },
      { id: 'p4', amountReceivedMinor: 'bad' },
    ];
    const mapped = toRevenuePayments(rows);
    expect(mapped).toHaveLength(3);
    expect(mapped.every((payment) => !Array.isArray(payment))).toBe(true);
    expect(confirmedRevenueMinor(mapped)).toBe(1500);
  });
});

describe('outstandingMinor', () => {
  it('is zero when no amount was charged', () => {
    expect(outstandingMinor(null, 0)).toBe(0);
  });

  it('is the uncollected part of an explicitly charged amount', () => {
    expect(outstandingMinor(10000, 4000)).toBe(6000);
  });

  it('never reports a negative balance for overpayment', () => {
    expect(outstandingMinor(1000, 1200)).toBe(0);
  });
});
