import { describe, expect, it } from 'vitest';
import { buildDashboardMetrics, percentChange, zonedDayStart } from './metrics';
import type { PaymentRecord } from './metrics';

const DAY = 86_400_000;

const payment = (id: string, amountReceivedMinor: number, confirmed: boolean, receivedAtMs: number): PaymentRecord => ({
  id,
  amountReceivedMinor,
  confirmed,
  receivedAtMs,
});

describe('percentChange', () => {
  it('returns null instead of Infinity when the previous period is zero', () => {
    expect(percentChange(10, 0)).toBeNull();
    expect(percentChange(0, 0)).toBeNull();
  });

  it('computes a symmetric percentage', () => {
    expect(percentChange(10, 5)).toBe(100);
    expect(percentChange(5, 10)).toBe(-50);
  });
});

describe('zonedDayStart', () => {
  it('uses Asia/Kolkata calendar day boundaries', () => {
    const instant = Date.parse('2026-01-15T18:30:00Z');
    expect(new Date(zonedDayStart(instant, 'Asia/Kolkata')).toISOString()).toBe('2026-01-15T18:30:00.000Z');
  });
});

describe('buildDashboardMetrics', () => {
  const now = Date.parse('2026-01-15T12:00:00Z');
  const todayStart = zonedDayStart(now, 'Asia/Kolkata');

  it('counts registered businesses and today/yesterday using day boundaries', () => {
    const result = buildDashboardMetrics({
      nowMs: now,
      timeZone: 'Asia/Kolkata',
      businesses: [
        { id: 'b1', createdAtMs: todayStart + 1000, planTier: 'FREE' },
        { id: 'b2', createdAtMs: todayStart - DAY + 1000, planTier: 'FREE' },
        { id: 'b3', createdAtMs: todayStart - 10 * DAY, planTier: 'PRO' },
      ],
      subscriptions: [],
      payments: [],
    });
    expect(result.registeredBusinesses).toBe(3);
    expect(result.newBusinessesToday).toBe(1);
    expect(result.newBusinessesYesterday).toBe(1);
  });

  it('counts only confirmed subscription payments as platform revenue', () => {
    const result = buildDashboardMetrics({
      nowMs: now,
      timeZone: 'Asia/Kolkata',
      businesses: [],
      subscriptions: [],
      payments: [
        payment('p1', 50000, true, now - 1000),
        payment('p2', 90000, false, now - 2000),
      ],
    });
    expect(result.revenueMinor).toBe(50000);
  });

  it('keeps legitimate zero distinct from a fetch failure', () => {
    const result = buildDashboardMetrics({
      nowMs: now,
      timeZone: 'Asia/Kolkata',
      businesses: [],
      subscriptions: [],
      payments: [],
    });
    expect(result.revenueMinor).toBe(0);
    expect(result.businessGrowthPercent).toBeNull();
  });
});
