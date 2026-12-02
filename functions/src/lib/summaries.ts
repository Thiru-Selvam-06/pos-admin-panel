import { type DashboardMetrics, isValidTimeZone, zonedDayStart } from './dashboard';
import { confirmedRevenueMinor, outstandingMinor, type RevenueCorrection, type RevenuePayment } from './revenue';
import { DAY_MS } from './validation';

export interface SummaryPayment extends RevenuePayment {
  amountChargedMinor?: number | null;
}

export interface BusinessSummary {
  total: number;
  active: number;
  freePlan: number;
  paidPlans: number;
}

export interface PaymentSummary {
  collectedThisMonth: number;
  collectedThisWeek: number;
  outstanding: number;
  paymentRecords: number;
}

export function buildBusinessSummary(metrics: Pick<DashboardMetrics, 'registeredBusinesses' | 'activeSubscriptions' | 'freeBusinesses'>): BusinessSummary {
  const paidPlans = Math.max(0, metrics.registeredBusinesses - metrics.freeBusinesses);
  return {
    total: metrics.registeredBusinesses,
    active: metrics.activeSubscriptions,
    freePlan: metrics.freeBusinesses,
    paidPlans,
  };
}

function monthStart(nowMs: number, timeZone: string): number {
  const startOfToday = zonedDayStart(nowMs, timeZone);
  const values = new Intl.DateTimeFormat('en-US', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hourCycle: 'h23',
  }).formatToParts(new Date(nowMs));
  const read = (type: string): number => Number(values.find((part) => part.type === type)?.value ?? 0);
  const year = read('year');
  const month = read('month') - 1;
  const day = read('day');
  const offsetMs = Date.UTC(year, month, day) - startOfToday;
  return Date.UTC(year, month, 1) - offsetMs;
}

/** Bounded, trusted summary for the Payments page. No POS/merchant records are read. */
export function buildPaymentSummary(input: {
  payments: readonly SummaryPayment[];
  corrections?: readonly RevenueCorrection[];
  nowMs: number;
  timeZone: string;
  defaultCurrencyCode?: string;
}): PaymentSummary {
  const { payments, corrections = [], nowMs } = input;
  const timeZone = isValidTimeZone(input.timeZone) ? input.timeZone : 'Asia/Kolkata';
  const currencyCode = input.defaultCurrencyCode ?? 'INR';
  const inCurrency = payments.filter((payment) => payment.currencyCode === currencyCode);
  const weekStart = nowMs - 7 * DAY_MS;
  const monthStartMs = monthStart(nowMs, timeZone);
  const inRange = (from: number) => inCurrency.filter((payment) => payment.receivedAtMs >= from && payment.receivedAtMs <= nowMs);

  const outstanding = inCurrency.reduce((total, payment) => {
    const effectiveReceived = confirmedRevenueMinor([payment], corrections.filter((c) => c.paymentId === payment.id));
    return total + outstandingMinor(payment.amountChargedMinor, effectiveReceived);
  }, 0);

  return {
    collectedThisMonth: confirmedRevenueMinor(inRange(monthStartMs), corrections),
    collectedThisWeek: confirmedRevenueMinor(inRange(weekStart), corrections),
    outstanding,
    paymentRecords: payments.length,
  };
}
