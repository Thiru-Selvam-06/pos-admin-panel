"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.DAY_MS = void 0;
exports.parsePlanTier = parsePlanTier;
exports.parsePaidPlan = parsePaidPlan;
exports.validateMinorAmount = validateMinorAmount;
exports.parseCurrencyCode = parseCurrencyCode;
exports.parseDurationDays = parseDurationDays;
exports.parseTimestampMs = parseTimestampMs;
exports.resolveTerm = resolveTerm;
const https_1 = require("firebase-functions/v2/https");
exports.DAY_MS = 86_400_000;
const MAX_DURATION_DAYS = 3650;
function invalid(message) {
    throw new https_1.HttpsError('invalid-argument', message);
}
function parsePlanTier(input) {
    if (typeof input !== 'string')
        invalid('planTier is required');
    const normalized = input.trim().toUpperCase();
    if (normalized === 'FREE' || normalized === 'TRIAL' || normalized === 'PRO' || normalized === 'ENTERPRISE') {
        return normalized;
    }
    invalid('planTier must be FREE, TRIAL, PRO or ENTERPRISE');
}
/** Admin subscription creation: PRO/ENTERPRISE, or a trial entitlement via `isTrial`. */
function parsePaidPlan(input) {
    const requestedTier = input.planTier === undefined || input.planTier === null ? undefined : parsePlanTier(input.planTier);
    if (input.isTrial === true) {
        if (requestedTier && requestedTier !== 'TRIAL')
            invalid('isTrial conflicts with a paid planTier');
        return 'TRIAL';
    }
    if (input.isTrial !== undefined && input.isTrial !== false && input.isTrial !== null) {
        invalid('isTrial must be a boolean');
    }
    if (!requestedTier)
        invalid('planTier is required');
    if (requestedTier === 'FREE')
        invalid('FREE is the default tier and cannot be assigned as a paid subscription');
    return requestedTier;
}
function validateMinorAmount(input, field = 'amount') {
    if (typeof input !== 'number' || !Number.isSafeInteger(input) || input < 0) {
        invalid(`${field} must be a non-negative integer in minor units`);
    }
    return input;
}
function parseCurrencyCode(input, defaultCode = 'INR') {
    if (input === undefined || input === null)
        return defaultCode;
    if (typeof input !== 'string')
        invalid('currencyCode must be a three-letter code');
    const code = input.trim().toUpperCase();
    if (!/^[A-Z]{3}$/.test(code))
        invalid('currencyCode must be a three-letter code');
    return code;
}
function parseDurationDays(input) {
    if (typeof input !== 'number' || !Number.isSafeInteger(input) || input < 1 || input > MAX_DURATION_DAYS) {
        invalid(`durationDays must be a whole number between 1 and ${MAX_DURATION_DAYS}`);
    }
    return input;
}
function parseTimestampMs(input, field) {
    if (typeof input === 'number' && Number.isSafeInteger(input))
        return input;
    if (typeof input === 'string') {
        const parsed = Date.parse(input);
        if (!Number.isNaN(parsed))
            return parsed;
    }
    invalid(`${field} must be an ISO date string or epoch milliseconds`);
}
function resolveTerm(input, nowMs) {
    const startsAtMs = input.startsAt === undefined || input.startsAt === null ? nowMs : parseTimestampMs(input.startsAt, 'startsAt');
    const hasDuration = input.durationDays !== undefined && input.durationDays !== null;
    const hasExpiry = input.expiresAt !== undefined && input.expiresAt !== null;
    if (hasDuration === hasExpiry)
        invalid('provide exactly one of durationDays or expiresAt');
    const expiresAtMs = hasDuration ? startsAtMs + parseDurationDays(input.durationDays) * exports.DAY_MS : parseTimestampMs(input.expiresAt, 'expiresAt');
    if (!Number.isSafeInteger(expiresAtMs) || expiresAtMs <= startsAtMs)
        invalid('expiresAt must be after startsAt');
    return { startsAtMs, expiresAtMs };
}
//# sourceMappingURL=validation.js.map