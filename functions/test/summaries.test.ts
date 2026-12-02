import { describe, expect, it } from 'vitest';
import { buildBusinessSummary, buildPaymentSummary, type SummaryPayment } from '../src/lib/summaries';

const now = Date.parse('2026-01-15T12:00:00Z');

describe('buildBusinessSummary', () => {
  it('derives paid plans without inventing data', () => {
    expect(buildBusinessSummary({
      registeredBusinesses: 10,
      activeSubscriptions: 4,
      freeBusinesses: 6,
    })).toEqual({ total: 10, active: 4, freePlan: 6, paidPlans: 4 });
  });
});

describe('buildPaymentSummary', () => {
  const payment = (overrides: Partial<SummaryPayment>): SummaryPayment => ({
    id: 'p',
    amountReceivedMinor: 1000,
    currencyCode: 'INR',
    confirmed: true,
    receivedAtMs: now - 1000,
    ...overrides,
  });

  it('counts only confirmed collections in the reporting currency', () => {
    const result = buildPaymentSummary({
      payments: [
        payment({ id: 'p1' }),
        payment({ id: 'p2', confirmed: false }),
        payment({ id: 'p3', currencyCode: 'USD' }),
      ],
      corrections: [],
      nowMs: now,
      timeZone: 'Asia/Kolkata',
      defaultCurrencyCode: 'INR',
    });
    expect(result.paymentRecords).toBe(3);
    expect(result.collectedThisWeek).toBe(1000);
    expect(result.collectedThisMonth).toBe(1000);
  });

  it('computes outstanding only from explicitly charged amounts and honours VOID corrections', () => {
    const result = buildPaymentSummary({
      payments: [payment({ id: 'p1', amountChargedMinor: 5000, amountReceivedMinor: 2000 })],
      corrections: [{ paymentId: 'p1', type: 'VOID', amountDeltaMinor: -2000 }],
      nowMs: now,
      timeZone: 'Asia/Kolkata',
      defaultCurrencyCode: 'INR',
    });
    expect(result.collectedThisWeek).toBe(0);
    expect(result.outstanding).toBe(5000);
  });

  it('returns zeros instead of fabricated revenue for an empty ledger', () => {
    const result = buildPaymentSummary({ payments: [], corrections: [], nowMs: now, timeZone: 'Asia/Kolkata' });
    expect(result).toEqual({ collectedThisMonth: 0, collectedThisWeek: 0, outstanding: 0, paymentRecords: 0 });
  });
});
