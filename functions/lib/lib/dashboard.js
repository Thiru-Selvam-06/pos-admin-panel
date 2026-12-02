"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.percentChange = percentChange;
exports.isValidTimeZone = isValidTimeZone;
exports.zonedDayStart = zonedDayStart;
exports.buildDashboardMetrics = buildDashboardMetrics;
const lifecycle_1 = require("./lifecycle");
const revenue_1 = require("./revenue");
const validation_1 = require("./validation");
/** Returns null instead of NaN/Infinity when there is no comparable previous value. */
function percentChange(current, previous) {
    if (!Number.isFinite(current) || !Number.isFinite(previous) || previous <= 0)
        return null;
    return Math.round(((current - previous) / previous) * 10_000) / 100;
}
function isValidTimeZone(timeZone) {
    try {
        new Intl.DateTimeFormat('en-US', { timeZone });
        return true;
    }
    catch {
        return false;
    }
}
/** Start of the calendar day in the given IANA timezone, as epoch milliseconds. */
function zonedDayStart(epochMs, timeZone) {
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
    const p = {};
    for (const part of parts)
        if (part.type !== 'literal')
            p[part.type] = part.value;
    const year = Number(p.year);
    const month = Number(p.month) - 1;
    const day = Number(p.day);
    const wallClockAsUtc = Date.UTC(year, month, day, Number(p.hour), Number(p.minute), Number(p.second));
    const offsetMs = wallClockAsUtc - Math.floor(epochMs / 1000) * 1000;
    return Date.UTC(year, month, day) - offsetMs;
}
function isLiveBusiness(business) {
    return business.status !== 'DELETED' && business.archived !== true && business.deletedAtMs == null;
}
function buildDashboardMetrics(input) {
    const { businesses, subscriptions, payments, nowMs, timeZone } = input;
    const activeBusinesses = businesses.filter(isLiveBusiness);
    const todayStart = zonedDayStart(nowMs, timeZone);
    const yesterdayStart = todayStart - validation_1.DAY_MS;
    const weekStart = nowMs - 7 * validation_1.DAY_MS;
    const previousWeekStart = weekStart - 7 * validation_1.DAY_MS;
    const soonLimit = nowMs + 7 * validation_1.DAY_MS;
    const newToday = activeBusinesses.filter((b) => b.createdAtMs >= todayStart && b.createdAtMs < todayStart + validation_1.DAY_MS).length;
    const newYesterday = activeBusinesses.filter((b) => b.createdAtMs >= yesterdayStart && b.createdAtMs < todayStart).length;
    const valid = subscriptions.filter((s) => (0, lifecycle_1.isEntitled)(s, nowMs));
    const active = valid.filter((s) => s.planTier !== 'TRIAL' && s.status !== 'TRIAL');
    const trial = valid.filter((s) => s.status === 'TRIAL');
    const expiringSoon = valid.filter((s) => s.expiresAtMs >= nowMs && s.expiresAtMs <= soonLimit).length;
    const free = activeBusinesses.filter((b) => (b.planTier ?? 'FREE') === 'FREE').length;
    const corrections = payments.filter((p) => p.type === 'VOID' || p.type === 'ADJUSTMENT');
    const actualPayments = payments.filter((p) => p.type !== 'VOID' && p.type !== 'ADJUSTMENT');
    const defaultCurrency = input.defaultCurrencyCode ?? 'INR';
    // Comparisons use the configured reporting currency so mixed currencies never produce a misleading percentage.
    const revenueThisWeek = (0, revenue_1.confirmedRevenueMinor)(actualPayments.filter((p) => p.currencyCode === defaultCurrency && p.receivedAtMs >= weekStart && p.receivedAtMs <= nowMs), corrections);
    const revenuePreviousWeek = (0, revenue_1.confirmedRevenueMinor)(actualPayments.filter((p) => p.currencyCode === defaultCurrency && p.receivedAtMs >= previousWeekStart && p.receivedAtMs < weekStart), corrections);
    const perCurrency = (0, revenue_1.revenueByCurrency)(actualPayments, corrections);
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
//# sourceMappingURL=dashboard.js.map