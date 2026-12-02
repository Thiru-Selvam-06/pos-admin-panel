"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.buildBusinessSummary = buildBusinessSummary;
exports.buildPaymentSummary = buildPaymentSummary;
const dashboard_1 = require("./dashboard");
const revenue_1 = require("./revenue");
const validation_1 = require("./validation");
function buildBusinessSummary(metrics) {
    const paidPlans = Math.max(0, metrics.registeredBusinesses - metrics.freeBusinesses);
    return {
        total: metrics.registeredBusinesses,
        active: metrics.activeSubscriptions,
        freePlan: metrics.freeBusinesses,
        paidPlans,
    };
}
function monthStart(nowMs, timeZone) {
    const startOfToday = (0, dashboard_1.zonedDayStart)(nowMs, timeZone);
    const values = new Intl.DateTimeFormat('en-US', {
        timeZone,
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hourCycle: 'h23',
    }).formatToParts(new Date(nowMs));
    const read = (type) => Number(values.find((part) => part.type === type)?.value ?? 0);
    const year = read('year');
    const month = read('month') - 1;
    const day = read('day');
    const offsetMs = Date.UTC(year, month, day) - startOfToday;
    return Date.UTC(year, month, 1) - offsetMs;
}
/** Bounded, trusted summary for the Payments page. No POS/merchant records are read. */
function buildPaymentSummary(input) {
    const { payments, corrections = [], nowMs } = input;
    const timeZone = (0, dashboard_1.isValidTimeZone)(input.timeZone) ? input.timeZone : 'Asia/Kolkata';
    const currencyCode = input.defaultCurrencyCode ?? 'INR';
    const inCurrency = payments.filter((payment) => payment.currencyCode === currencyCode);
    const weekStart = nowMs - 7 * validation_1.DAY_MS;
    const monthStartMs = monthStart(nowMs, timeZone);
    const inRange = (from) => inCurrency.filter((payment) => payment.receivedAtMs >= from && payment.receivedAtMs <= nowMs);
    const outstanding = inCurrency.reduce((total, payment) => {
        const effectiveReceived = (0, revenue_1.confirmedRevenueMinor)([payment], corrections.filter((c) => c.paymentId === payment.id));
        return total + (0, revenue_1.outstandingMinor)(payment.amountChargedMinor, effectiveReceived);
    }, 0);
    return {
        collectedThisMonth: (0, revenue_1.confirmedRevenueMinor)(inRange(monthStartMs), corrections),
        collectedThisWeek: (0, revenue_1.confirmedRevenueMinor)(inRange(weekStart), corrections),
        outstanding,
        paymentRecords: payments.length,
    };
}
//# sourceMappingURL=summaries.js.map