import { confirmedRevenueMinor } from './revenue';
import { isEntitled } from './subscriptions';

const DAY_MS = 86_400_000;

export interface BusinessRecord {
  id: string;
  createdAtMs: number;
  planTier?: string;
  status?: string;
}

export interface SubscriptionRecord {
  id: string;
  planTier: string;
  status: string;
  startsAtMs: number;
  expiresAtMs: number;
  ownerUid?: string | null;
  businessId?: string | null;
}

export interface PaymentRecord {
  id: string;
  amountReceivedMinor: number;
  confirmed: boolean;
  receivedAtMs: number;
}

export interface DashboardInput {
  businesses: readonly BusinessRecord[];
  subscriptions: readonly SubscriptionRecord[];
  payments: readonly PaymentRecord[];
  nowMs: number;
  timeZone: string;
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
  revenueChangePercent: number | null;
  businessGrowthPercent: number | null;
  distribution: { label: string; count: number }[];
}

/** Returns null instead of NaN/Infinity when there is no comparable previous value. */
export function percentChange(current: number, previous: number): number | null {
  if (!Number.isFinite(current) || !Number.isFinite(previous) || previous <= 0) return null;
  return Math.round(((current - previous) / previous) * 10_000) / 100;
}

/** Start of the calendar day in the given IANA timezone, as epoch milliseconds. */
export function zonedDayStart(epochMs: number, timeZone: string): number {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date(epochMs));
  const p: Record<string, string> = {};
  for (const part of parts) if (part.type !== 'literal') p[part.type] = part.value;
  const year = Number(p.year);
  const month = Number(p.month) - 1;
  const day = Number(p.day);
  const wallClockAsUtc = Date.UTC(year, month, day, Number(p.hour), Number(p.minute), Number(p.second));
  const offsetMs = wallClockAsUtc - Math.floor(epochMs / 1000) * 1000;
  return Date.UTC(year, month, day) - offsetMs;
}

export function buildDashboardMetrics(input: DashboardInput): DashboardMetrics {
  const { businesses, subscriptions, payments, nowMs, timeZone } = input;
  const todayStart = zonedDayStart(nowMs, timeZone);
  const yesterdayStart = todayStart - DAY_MS;
  const weekStart = nowMs - 7 * DAY_MS;
  const previousWeekStart = weekStart - 7 * DAY_MS;
  const soonLimit = nowMs + 7 * DAY_MS;

  const newToday = businesses.filter((b) => b.createdAtMs >= todayStart && b.createdAtMs < todayStart + DAY_MS).length;
  const newYesterday = businesses.filter((b) => b.createdAtMs >= yesterdayStart && b.createdAtMs < todayStart).length;
  const valid = subscriptions.filter((s) => isEntitled(s, nowMs));
  const active = valid.filter((s) => s.planTier === 'PRO' || s.planTier === 'ENTERPRISE').length;
  const trial = valid.filter((s) => s.status === 'TRIAL').length;
  const expiringSoon = valid.filter((s) => s.expiresAtMs >= nowMs && s.expiresAtMs <= soonLimit).length;
  const free = businesses.filter((b) => (b.planTier ?? 'FREE') === 'FREE').length;

  const revenueThisWeek = confirmedRevenueMinor(
    payments.filter((p) => p.receivedAtMs >= weekStart && p.receivedAtMs <= nowMs),
  );
  const revenuePreviousWeek = confirmedRevenueMinor(
    payments.filter((p) => p.receivedAtMs >= previousWeekStart && p.receivedAtMs < weekStart),
  );

  return {
    registeredBusinesses: businesses.length,
    newBusinessesToday: newToday,
    newBusinessesYesterday: newYesterday,
    activeSubscriptions: active,
    trialSubscriptions: trial,
    freeBusinesses: free,
    expiringSoon,
    revenueMinor: confirmedRevenueMinor(payments),
    revenueChangePercent: percentChange(revenueThisWeek, revenuePreviousWeek),
    businessGrowthPercent: percentChange(newToday, newYesterday),
    distribution: [
      { label: 'FREE', count: free },
      { label: 'TRIAL', count: trial },
      { label: 'PRO', count: valid.filter((s) => s.planTier === 'PRO' && s.status !== 'TRIAL').length },
      { label: 'ENTERPRISE', count: valid.filter((s) => s.planTier === 'ENTERPRISE' && s.status !== 'TRIAL').length },
    ],
  };
}
