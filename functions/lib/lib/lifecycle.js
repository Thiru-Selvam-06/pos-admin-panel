"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.isEntitled = isEntitled;
exports.deriveDisplayStatus = deriveDisplayStatus;
exports.extendExpiry = extendExpiry;
exports.applyLifecycleAction = applyLifecycleAction;
const https_1 = require("firebase-functions/v2/https");
const validation_1 = require("./validation");
const ENTITLED_STATUSES = new Set(['ACTIVE', 'TRIAL']);
const ACTIONS = new Set(['RENEW', 'EXTEND', 'CHANGE_PLAN', 'SUSPEND', 'REACTIVATE', 'CANCEL']);
function fail(code, message) {
    throw new https_1.HttpsError(code, message);
}
/** Server time and status both decide access; a browser-cached status never grants it. */
function isEntitled(subscription, nowMs) {
    return ENTITLED_STATUSES.has(subscription.status) && nowMs >= subscription.startsAtMs && nowMs < subscription.expiresAtMs;
}
function deriveDisplayStatus(subscription, nowMs) {
    if (ENTITLED_STATUSES.has(subscription.status) && nowMs >= subscription.expiresAtMs)
        return 'EXPIRED';
    return subscription.status;
}
/** Renewal extends the later of now and the existing expiry, so paid time is never lost. */
function extendExpiry(currentExpiryMs, nowMs, durationDays) {
    return Math.max(currentExpiryMs, nowMs) + Math.max(0, Math.floor(durationDays)) * validation_1.DAY_MS;
}
function statusForPlan(planTier, expiresAtMs, nowMs) {
    if (expiresAtMs <= nowMs)
        return 'EXPIRED';
    return planTier === 'TRIAL' ? 'TRIAL' : 'ACTIVE';
}
function targetExpiry(subscription, input, nowMs) {
    const hasDuration = input.durationDays !== undefined && input.durationDays !== null;
    const rawExpiry = input.expiresAtMs !== undefined && input.expiresAtMs !== null ? input.expiresAtMs : input.expiresAt;
    const hasExpiry = rawExpiry !== undefined && rawExpiry !== null;
    if (hasDuration === hasExpiry)
        fail('invalid-argument', 'provide exactly one of durationDays or expiresAtMs');
    const next = hasDuration
        ? extendExpiry(subscription.expiresAtMs, nowMs, (0, validation_1.parseDurationDays)(input.durationDays))
        : (0, validation_1.parseTimestampMs)(rawExpiry, 'expiresAtMs');
    if (next <= Math.max(subscription.expiresAtMs, nowMs)) {
        fail('failed-precondition', 'renewal must not shorten the current paid term');
    }
    return next;
}
function applyLifecycleAction(subscription, input, nowMs) {
    if (typeof input.action !== 'string' || !ACTIONS.has(input.action))
        fail('invalid-argument', 'unknown lifecycle action');
    const action = input.action;
    const fromStatus = deriveDisplayStatus(subscription, nowMs);
    let planTier = (0, validation_1.parsePlanTier)(subscription.planTier);
    let status = fromStatus;
    let expiresAtMs = subscription.expiresAtMs;
    switch (action) {
        case 'RENEW':
        case 'EXTEND':
            if (fromStatus === 'CANCELLED')
                fail('failed-precondition', 'a cancelled subscription cannot be renewed');
            expiresAtMs = targetExpiry(subscription, input, nowMs);
            status = fromStatus === 'SUSPENDED' ? 'SUSPENDED' : statusForPlan(planTier, expiresAtMs, nowMs);
            break;
        case 'CHANGE_PLAN': {
            if (fromStatus === 'CANCELLED')
                fail('failed-precondition', 'a cancelled subscription cannot be changed');
            const requested = input.planTier === undefined || input.planTier === null ? undefined : (0, validation_1.parsePlanTier)(input.planTier);
            if (!requested || requested === 'FREE')
                fail('invalid-argument', 'planTier must be TRIAL, PRO or ENTERPRISE');
            planTier = requested;
            const hasDuration = input.durationDays !== undefined && input.durationDays !== null;
            const hasExpiry = input.expiresAtMs !== undefined || input.expiresAt !== undefined;
            if (hasDuration || hasExpiry)
                expiresAtMs = targetExpiry(subscription, input, nowMs);
            status = fromStatus === 'SUSPENDED' ? 'SUSPENDED' : statusForPlan(planTier, expiresAtMs, nowMs);
            break;
        }
        case 'SUSPEND':
            if (fromStatus !== 'ACTIVE' && fromStatus !== 'TRIAL')
                fail('failed-precondition', 'only a live entitlement can be suspended');
            status = 'SUSPENDED';
            break;
        case 'REACTIVATE':
            if (fromStatus !== 'SUSPENDED')
                fail('failed-precondition', 'only a suspended subscription can be reactivated');
            if (expiresAtMs <= nowMs)
                fail('failed-precondition', 'renew the expired subscription before reactivating');
            status = statusForPlan(planTier, expiresAtMs, nowMs);
            break;
        case 'CANCEL':
            if (fromStatus === 'CANCELLED')
                fail('failed-precondition', 'subscription is already cancelled');
            status = 'CANCELLED';
            break;
    }
    const note = typeof input.note === 'string' && input.note.trim() ? input.note.trim().slice(0, 500) : undefined;
    return {
        planTier,
        status,
        startsAtMs: subscription.startsAtMs,
        expiresAtMs,
        historyEntry: {
            action,
            atMs: nowMs,
            at: new Date(nowMs).toISOString(),
            fromStatus,
            toStatus: status,
            ...(planTier !== subscription.planTier ? { planTier } : {}),
            ...(expiresAtMs !== subscription.expiresAtMs ? { expiresAtMs } : {}),
            ...(note ? { note } : {}),
        },
    };
}
//# sourceMappingURL=lifecycle.js.map