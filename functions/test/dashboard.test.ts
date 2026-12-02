import { describe, expect, it } from 'vitest';
import {
  buildDashboardMetrics,
  percentChange,
  zonedDayStart,
  type BusinessRecord,
  type DashboardInput,
  type PaymentRecord,
  type SubscriptionRecord,
} from '../src/lib/dashboard';

const DAY = 86_400_000;
const NOW = Date.parse('2026-01-02T10:00:00.000Z');
const TODAY_IST_START = Date.parse('2026-01-01T18:30:00.000Z');
const YESTERDAY_IST_START = Date.parse('2025-12-31T18:30:00.000Z');

const businesses: BusinessRecord[] = [
  { id: 'b1', createdAtMs: Date.parse('2026-01-02T00:00:00.000Z'), planTier: 'FREE' },
  { id: 'b2', createdAtMs: Date.parse('2026-01-01T12:00:00.000Z'), planTier: 'FREE' },
  { id: 'b3', createdAtMs: Date.parse('2025-12-01T00:00:00.000Z'), planTier: 'PRO' },
  { id: 'b4', createdAtMs: NOW - DAY, planTier: 'FREE', status: 'DELETED' },
];

const subscriptions: SubscriptionRecord[] = [
  { id: 's1', planTier: 'PRO', status: 'ACTIVE', startsAtMs: NOW - DAY, expiresAtMs: NOW + 3 * DAY },
  { id: 's2', planTier: 'TRIAL', status: 'TRIAL', startsAtMs: NOW - DAY, expiresAtMs: NOW + 30 * DAY },
  { id: 's3', planTier: 'PRO', status: 'ACTIVE', startsAtMs: NOW - 40 * DAY, expiresAtMs: NOW - DAY },
  { id: 's4', planTier: 'PRO', status: 'SUSPENDED', startsAtMs: NOW - DAY, expiresAtMs: NOW + 10 * DAY },
  { id: 's5', planTier: 'ENTERPRISE', status: 'ACTIVE', startsAtMs: NOW - DAY, expiresAtMs: NOW + 30 * DAY },
];

const payments: PaymentRecord[] = [
  { id: 'p1', amountReceivedMinor: 1500, currencyCode: 'INR', confirmed: true, receivedAtMs: NOW - DAY },
  { id: 'p2', amountReceivedMinor: 500, currencyCode: 'INR', confirmed: true, receivedAtMs: NOW - 8 * DAY },
  { id: 'p3', amountReceivedMinor: 999, currencyCode: 'INR', confirmed: false, receivedAtMs: NOW - DAY },
  { id: 'p4', amountReceivedMinor: 200, currencyCode: 'EUR', confirmed: true, receivedAtMs: NOW - DAY },
];

const baseInput: DashboardInput = {
  businesses,
  subscriptions,
  payments,
  nowMs: NOW,
  timeZone: 'Asia/Kolkata',
  defaultCurrencyCode: 'INR',
};

describe('zonedDayStart', () => {
  it('uses Asia/Kolkata day boundaries, not UTC midnight', () => {
    expect(zonedDayStart(NOW, 'Asia/Kolkata')).toBe(TODAY_IST_START);
    expect(zonedDayStart(TODAY_IST_START - 1, 'Asia/Kolkata')).toBe(YESTERDAY_IST_START);
  });

  it('uses UTC midnight for UTC', () => {
    expect(zonedDayStart(NOW, 'UTC')).toBe(Date.parse('2026-01-02T00:00:00.000Z'));
  });
});

describe('percentChange', () => {
  it.each([
    [150, 100, 50],
    [80, 100, -20],
    [1, 1, 0],
  ])('computes (%s, %s) as %s', (current, previous, expected) => {
    expect(percentChange(current, previous)).toBe(expected);
  });

  it.each([
    [0, 0],
    [10, 0],
    [1, -5],
    [NaN, 1],
  ])('returns null for (%s, %s) instead of NaN or Infinity', (current, previous) => {
    expect(percentChange(current, previous)).toBeNull();
  });
});

describe('buildDashboardMetrics', () => {
  it('counts real businesses, valid entitlements and confirmed platform revenue only', () => {
    const metrics = buildDashboardMetrics(baseInput);
    expect(metrics).toMatchObject({
      registeredBusinesses: 3,
      newBusinessesToday: 1,
      newBusinessesYesterday: 1,
      activeSubscriptions: 2,
      trialSubscriptions: 1,
      freeBusinesses: 2,
      expiringSoon: 1,
      revenueMinor: 2000,
      revenueChangePercent: 200,
      businessGrowthPercent: 0,
    });
    expect(metrics.distribution).toEqual([
      { label: 'FREE', count: 2 },
      { label: 'TRIAL', count: 1 },
      { label: 'PRO', count: 1 },
      { label: 'ENTERPRISE', count: 1 },
    ]);
    expect(metrics.revenueByCurrency).toEqual([
      { currencyCode: 'INR', minor: 2000 },
      { currencyCode: 'EUR', minor: 200 },
    ]);
  });

  it('excludes archived businesses and applies audited payment corrections', () => {
    const metrics = buildDashboardMetrics({
      ...baseInput,
      payments: [...payments.slice(0, 2), { id: 'c1', type: 'VOID', paymentId: 'p2', amountDeltaMinor: -500 } as unknown as PaymentRecord],
    });
    expect(metrics.registeredBusinesses).toBe(3);
    expect(metrics.revenueMinor).toBe(1500);
    expect(metrics.revenueChangePercent).toBeNull();
  });

  it('reports honest zeros and null percentages for empty data', () => {
    const metrics = buildDashboardMetrics({ ...baseInput, businesses: [], subscriptions: [], payments: [] });
    expect(metrics.registeredBusinesses).toBe(0);
    expect(metrics.revenueMinor).toBe(0);
    expect(metrics.revenueChangePercent).toBeNull();
    expect(metrics.businessGrowthPercent).toBeNull();
    expect(metrics.distribution).toEqual([
      { label: 'FREE', count: 0 },
      { label: 'TRIAL', count: 0 },
      { label: 'PRO', count: 0 },
      { label: 'ENTERPRISE', count: 0 },
    ]);
  });

  it('uses equal-length rolling seven-day comparison windows', () => {
    const metrics = buildDashboardMetrics({
      ...baseInput,
      payments: [
        { id: 'p1', amountReceivedMinor: 100, currencyCode: 'INR', confirmed: true, receivedAtMs: NOW - DAY },
        { id: 'p2', amountReceivedMinor: 300, currencyCode: 'INR', confirmed: true, receivedAtMs: NOW - 9 * DAY },
      ],
    });
    expect(metrics.revenueChangePercent).toBe(-66.67);
  });
});
