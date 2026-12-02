import { isEntitled, type EntitlementWindow } from './lifecycle';
import {
  confirmedRevenueMinor,
  revenueByCurrency,
  type RevenueCorrection,
  type RevenuePayment,
} from './revenue';
import { DAY_MS } from './validation';

export interface BusinessRecord {
  id: string;
  createdAtMs: number;
  planTier?: string;
  status?: string;
  deletedAtMs?: number | null;
  archived?: boolean;
}

export interface SubscriptionRecord extends EntitlementWindow {
  id: string;
  planTier: string;
  ownerUid?: string | null;
  businessId?: string | null;
}

export interface PaymentRecord extends RevenuePayment {
  /** Corrections are separate append-only records, never edits to a payment. */
  type?: 'VOID' | 'ADJUSTMENT';
  paymentId?: string;
  amountDeltaMinor?: number;
}

export interface DashboardInput {
  businesses: readonly BusinessRecord[];
  subscriptions: readonly SubscriptionRecord[];
  payments: readonly PaymentRecord[];
  nowMs: number;
  timeZone: string;
  defaultCurrencyCode?: string;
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
  revenueByCurrency: { currencyCode: string; minor: number }[];
  revenueChangePercent: number | null;
  businessGrowthPercent: number | null;
  distribution: { label: string; count: number }[];
}

/** Returns null instead of NaN/Infinity when there is no comparable previous value. */
export function percentChange(current: number, previous: number): number | null {
  if (!Number.isFinite(current) || !Number.isFinite(previous) || previous <= 0) return null;
  return Math.round(((current - previous) / previous) * 10_000) / 100;
}

export function isValidTimeZone(timeZone: string): boolean {
  try {
    new Intl.DateTimeFormat('en-US', { timeZone });
    return true;
  } catch {
    return false;
  }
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

function isLiveBusiness(business: BusinessRecord): boolean {
  return business.status !== 'DELETED' && business.archived !== true && business.deletedAtMs == null;
}

export function buildDashboardMetrics(input: DashboardInput): DashboardMetrics {
  const { businesses, subscriptions, payments, nowMs, timeZone } = input;
  const activeBusinesses = businesses.filter(isLiveBusiness);
  const todayStart = zonedDayStart(nowMs, timeZone);
  const yesterdayStart = todayStart - DAY_MS;
  const weekStart = nowMs - 7 * DAY_MS;
  const previousWeekStart = weekStart - 7 * DAY_MS;
  const soonLimit = nowMs + 7 * DAY_MS;

  const newToday = activeBusinesses.filter((b) => b.createdAtMs >= todayStart && b.createdAtMs < todayStart + DAY_MS).length;
  const newYesterday = activeBusinesses.filter((b) => b.createdAtMs >= yesterdayStart && b.createdAtMs < todayStart).length;

  const valid = subscriptions.filter((s) => isEntitled(s, nowMs));
  const active = valid.filter((s) => s.planTier !== 'TRIAL' && s.status !== 'TRIAL');
  const trial = valid.filter((s) => s.status === 'TRIAL');
  const expiringSoon = valid.filter((s) => s.expiresAtMs >= nowMs && s.expiresAtMs <= soonLimit).length;
  const free = activeBusinesses.filter((b) => (b.planTier ?? 'FREE') === 'FREE').length;

  const corrections = payments.filter((p) => p.type === 'VOID' || p.type === 'ADJUSTMENT') as RevenueCorrection[];
  const actualPayments = payments.filter((p) => p.type !== 'VOID' && p.type !== 'ADJUSTMENT');
  const defaultCurrency = input.defaultCurrencyCode ?? 'INR';
  // Comparisons use the configured reporting currency so mixed currencies never produce a misleading percentage.
  const revenueThisWeek = confirmedRevenueMinor(
    actualPayments.filter((p) => p.currencyCode === defaultCurrency && p.receivedAtMs >= weekStart && p.receivedAtMs <= nowMs),
    corrections,
  );
  const revenuePreviousWeek = confirmedRevenueMinor(
    actualPayments.filter((p) => p.currencyCode === defaultCurrency && p.receivedAtMs >= previousWeekStart && p.receivedAtMs < weekStart),
    corrections,
  );
  const perCurrency = revenueByCurrency(actualPayments, corrections);

  return {
    registeredBusinesses: activeBusinesses.length,
    newBusinessesToday: newToday,
    newBusinessesYesterday: newYesterday,
    activeSubscriptions: active.length,
    trialSubscriptions: trial.length,
    freeBusinesses: free,
    expiringSoon,
    revenueMinor: perCurrency.find((entry) => entry.currencyCode === defaultCurrency)?.minor ?? 0,
    revenueByCurrency: perCurrency,
    revenueChangePercent: percentChange(revenueThisWeek, revenuePreviousWeek),
    businessGrowthPercent: percentChange(newToday, newYesterday),
    distribution: [
      { label: 'FREE', count: free },
      { label: 'TRIAL', count: trial.length },
      { label: 'PRO', count: valid.filter((s) => s.planTier === 'PRO' && s.status !== 'TRIAL').length },
      { label: 'ENTERPRISE', count: valid.filter((s) => s.planTier === 'ENTERPRISE' && s.status !== 'TRIAL').length },
    ],
  };
}
