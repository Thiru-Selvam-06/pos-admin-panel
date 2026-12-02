"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.getVerifiedPhone = getVerifiedPhone;
exports.requireAdmin = requireAdmin;
const https_1 = require("firebase-functions/v2/https");
const phone_1 = require("./phone");
/** Firebase only sets `phone_number` in the ID token after phone verification/linking. */
function getVerifiedPhone(context, userRecord) {
    const tokenPhone = context.auth?.token?.['phone_number'];
    if (typeof tokenPhone !== 'string')
        return null;
    const normalized = (0, phone_1.normalizePhoneE164)(tokenPhone);
    if (!normalized)
        return null;
    if (userRecord && userRecord.phoneNumber && (0, phone_1.normalizePhoneE164)(userRecord.phoneNumber) !== normalized) {
        return null;
    }
    return normalized;
}
/**
 * Every privileged callable calls this first. A browser route guard is not an authorization boundary.
 * Strict boolean check prevents a spoofed string claim from being accepted.
 */
function requireAdmin(context) {
    const auth = context.auth;
    if (!auth || !auth.uid || auth.token?.['admin'] !== true) {
        throw new https_1.HttpsError('permission-denied', 'Administrator access required');
    }
    return auth.uid;
}
//# sourceMappingURL=adminAuth.js.map