"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.legacyPhoneLookupId = exports.phoneLookupId = exports.listAdminData = exports.getAdminActivity = exports.getAdminPaymentSummary = exports.getAdminBusinessSummary = exports.getAdminDashboard = exports.correctSubscriptionPayment = exports.recordSubscriptionPayment = exports.manageSubscription = exports.linkMySubscription = exports.getMyEntitlement = exports.claimSubscription = exports.createSubscription = exports.PHONE_HASH_SECRET = void 0;
const node_crypto_1 = require("node:crypto");
const app_1 = require("firebase-admin/app");
const auth_1 = require("firebase-admin/auth");
const firestore_1 = require("firebase-admin/firestore");
const https_1 = require("firebase-functions/v2/https");
const params_1 = require("firebase-functions/params");
const adminAuth_1 = require("./lib/adminAuth");
const dashboard_1 = require("./lib/dashboard");
const firestoreAdapter_1 = require("./lib/firestoreAdapter");
const lifecycle_1 = require("./lib/lifecycle");
const phone_1 = require("./lib/phone");
const summaries_1 = require("./lib/summaries");
const transactions_1 = require("./lib/transactions");
const validation_1 = require("./lib/validation");
if ((0, app_1.getApps)().length === 0)
    (0, app_1.initializeApp)();
/** Must match the Android app's CloudRegionPolicy.functionsRegion and the web getFunctions region. */
const FUNCTIONS_REGION = 'asia-south1';
/** Phone hash HMAC secret. Must be set in Firebase Secret Manager. */
exports.PHONE_HASH_SECRET = (0, params_1.defineSecret)('PHONE_HASH_SECRET');
const MAX_QUERY_LIMIT = 500;
const REPORT_TIME_ZONE = process.env['ADMIN_REPORT_TIME_ZONE'] || 'Asia/Kolkata';
const DEFAULT_CURRENCY = process.env['ADMIN_CURRENCY_CODE'] || 'INR';
function body(request) {
    const value = request.data;
    if (typeof value === 'object' && value !== null && !Array.isArray(value))
        return value;
    throw new https_1.HttpsError('invalid-argument', 'request body must be an object');
}
function text(data, ...keys) {
    for (const key of keys) {
        const value = data[key];
        if (typeof value === 'string' && value.trim())
            return value.trim().slice(0, 500);
    }
    return undefined;
}
function optionalMinor(data, ...keys) {
    for (const key of keys)
        if (data[key] !== undefined && data[key] !== null)
            return (0, validation_1.validateMinorAmount)(data[key], key);
    return 0;
}
function limitedInt(value, fallback, min, max) {
    if (value === undefined || value === null)
        return fallback;
    if (typeof value !== 'number' || !Number.isFinite(value))
        throw new https_1.HttpsError('invalid-argument', 'invalid limit');
    return Math.max(min, Math.min(max, Math.floor(value)));
}
function deps() {
    return { nowMs: Date.now(), newId: () => (0, node_crypto_1.randomUUID)() };
}
async function verifiedPhone(request) {
    const uid = request.auth?.uid;
    if (!uid)
        throw new https_1.HttpsError('unauthenticated', 'Sign-in required');
    let userRecord = null;
    try {
        userRecord = await (0, auth_1.getAuth)().getUser(uid);
    }
    catch {
        userRecord = null;
    }
    const phone = (0, adminAuth_1.getVerifiedPhone)(request, userRecord);
    if (!phone)
        throw new https_1.HttpsError('failed-precondition', 'A Firebase-verified phone number is required');
    return phone;
}
function fieldValueMs(value) {
    if (typeof value === 'number' && Number.isFinite(value))
        return value < 100_000_000_000 ? value * 1000 : value;
    if (typeof value === 'string') {
        const parsed = Date.parse(value);
        return Number.isNaN(parsed) ? 0 : parsed;
    }
    if (value instanceof firestore_1.Timestamp)
        return value.toMillis();
    if (value && typeof value.toMillis === 'function') {
        return value.toMillis();
    }
    return 0;
}
async function fetchDocs(collectionName, options = {}) {
    const db = (0, firestore_1.getFirestore)();
    let query = db.collection(collectionName);
    if (options.filter)
        query = query.where(options.filter.field, '==', options.filter.value);
    if (options.order)
        query = query.orderBy(options.order.field, options.order.direction);
    const snapshot = await query.limit(options.limit ?? MAX_QUERY_LIMIT).get();
    return snapshot.docs.map((doc) => ({ id: doc.id, data: doc.data() }));
}
function mapSubscription(doc) {
    return {
        id: doc.id,
        planTier: String(doc.data['planTier'] ?? 'FREE'),
        status: String(doc.data['status'] ?? 'PENDING_CLAIM'),
        startsAtMs: fieldValueMs(doc.data['startsAtMs'] ?? doc.data['startsAt']),
        expiresAtMs: fieldValueMs(doc.data['expiresAtMs'] ?? doc.data['expiresAt']),
        ownerUid: typeof doc.data['ownerUid'] === 'string' ? doc.data['ownerUid'] : null,
        businessId: typeof doc.data['businessId'] === 'string' ? doc.data['businessId'] : null,
    };
}
function mapBusiness(doc) {
    return {
        id: doc.id,
        createdAtMs: fieldValueMs(doc.data['createdAtMs'] ?? doc.data['createdAt'] ?? doc.data['registeredAt']),
        planTier: typeof doc.data['planTier'] === 'string' ? doc.data['planTier'] : 'FREE',
        status: typeof doc.data['status'] === 'string' ? doc.data['status'] : undefined,
        deletedAtMs: doc.data['deletedAtMs'] ? fieldValueMs(doc.data['deletedAtMs']) : null,
        archived: doc.data['archived'] === true,
    };
}
/** Trusted admin creation: the phone is taken from admin input and normalized server-side. */
exports.createSubscription = (0, https_1.onCall)({ region: FUNCTIONS_REGION, secrets: [exports.PHONE_HASH_SECRET] }, async (request) => {
    const secret = (0, phone_1.validatePhoneHashSecret)(exports.PHONE_HASH_SECRET.value());
    const adminUid = (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const phone = (0, phone_1.normalizePhoneE164)(data['phone'] ?? data['phoneE164'] ?? data['phoneNumber']);
    if (!phone)
        throw new https_1.HttpsError('invalid-argument', 'Enter a valid mobile number');
    const planTier = (0, validation_1.parsePaidPlan)({ planTier: data['planTier'], isTrial: data['isTrial'] });
    const clock = deps();
    const term = (0, validation_1.resolveTerm)({
        startsAt: data['startsAt'] ?? data['startDate'],
        durationDays: data['durationDays'],
        expiresAt: data['expiresAt'] ?? data['expiryDate'],
    }, clock.nowMs);
    const currencyCode = (0, validation_1.parseCurrencyCode)(data['currencyCode'], DEFAULT_CURRENCY);
    const input = {
        phoneE164: phone,
        planTier,
        startsAtMs: term.startsAtMs,
        expiresAtMs: term.expiresAtMs,
        amountChargedMinor: optionalMinor(data, 'amountChargedMinor'),
        amountReceivedMinor: optionalMinor(data, 'amountReceivedMinor'),
        currencyCode,
        paymentMethod: text(data, 'paymentMethod'),
        paymentReference: text(data, 'paymentReference'),
        note: text(data, 'note'),
        actorUid: adminUid,
        phoneHashSecret: secret,
    };
    return await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.createSubscriptionTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), input, clock));
});
/**
 * Mobile-app claim. The phone comes only from the verified Firebase token / Admin SDK user
 * record; any phone in the request body is deliberately ignored.
 */
exports.claimSubscription = (0, https_1.onCall)({ region: FUNCTIONS_REGION, secrets: [exports.PHONE_HASH_SECRET] }, async (request) => {
    const secret = (0, phone_1.validatePhoneHashSecret)(exports.PHONE_HASH_SECRET.value());
    const uid = request.auth?.uid;
    if (!uid)
        throw new https_1.HttpsError('unauthenticated', 'Sign-in required');
    const data = body(request);
    const phone = await verifiedPhone(request);
    const clock = deps();
    const input = {
        verifiedPhoneE164: phone,
        uid,
        businessId: text(data, 'businessId'),
        phoneHashSecret: secret,
    };
    return await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.claimSubscriptionTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), input, clock));
});
/** One-call entitlement refresh used by the app; preserves FREE when nothing is assigned. */
exports.getMyEntitlement = (0, https_1.onCall)({ region: FUNCTIONS_REGION, secrets: [exports.PHONE_HASH_SECRET] }, async (request) => {
    const secret = (0, phone_1.validatePhoneHashSecret)(exports.PHONE_HASH_SECRET.value());
    const uid = request.auth?.uid;
    if (!uid)
        throw new https_1.HttpsError('unauthenticated', 'Sign-in required');
    const phone = await verifiedPhone(request);
    const clock = deps();
    const result = await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.claimSubscriptionTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), { verifiedPhoneE164: phone, uid, phoneHashSecret: secret }, clock));
    if (result.status === 'NO_SUBSCRIPTION') {
        return { status: 'NO_SUBSCRIPTION', planTier: 'FREE', entitled: false, businessId: null };
    }
    const snapshot = await (0, firestore_1.getFirestore)().doc(`subscriptions/${result.subscriptionId}`).get();
    const stored = snapshot.data() ?? {};
    const mapped = mapSubscription({ id: snapshot.id, data: stored });
    const entitled = (0, lifecycle_1.isEntitled)(mapped, clock.nowMs) && (!mapped.businessId || result.status !== 'PENDING_BUSINESS');
    return {
        status: result.status,
        planTier: mapped.planTier,
        entitled,
        businessId: mapped.businessId,
        startsAtMs: mapped.startsAtMs,
        expiresAtMs: mapped.expiresAtMs,
    };
});
/** Explicit business selection after registration, including multi-business accounts. */
exports.linkMySubscription = (0, https_1.onCall)({ region: FUNCTIONS_REGION, secrets: [exports.PHONE_HASH_SECRET] }, async (request) => {
    const secret = (0, phone_1.validatePhoneHashSecret)(exports.PHONE_HASH_SECRET.value());
    const uid = request.auth?.uid;
    if (!uid)
        throw new https_1.HttpsError('unauthenticated', 'Sign-in required');
    const data = body(request);
    const businessId = text(data, 'businessId');
    if (!businessId)
        throw new https_1.HttpsError('invalid-argument', 'businessId is required');
    const phone = await verifiedPhone(request);
    const clock = deps();
    return await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.claimSubscriptionTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), { verifiedPhoneE164: phone, uid, businessId, isBusinessLink: true, phoneHashSecret: secret }, clock));
});
/** Renew/extend, change plan, suspend, reactivate and cancel; history is append-only. */
exports.manageSubscription = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    const adminUid = (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const subscriptionId = text(data, 'subscriptionId');
    if (!subscriptionId)
        throw new https_1.HttpsError('invalid-argument', 'subscriptionId is required');
    const clock = deps();
    const input = {
        subscriptionId,
        action: String(data['action'] ?? '').trim().toUpperCase(),
        planTier: data['planTier'],
        durationDays: data['durationDays'],
        expiresAtMs: data['expiresAtMs'] ?? data['expiresAt'],
        expiresAt: data['expiresAt'],
        note: text(data, 'note'),
        actorUid: adminUid,
    };
    return await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.manageSubscriptionTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), input, clock));
});
/** Manual ledger: only confirmed collections are recorded, never silently edited. */
exports.recordSubscriptionPayment = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    const adminUid = (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const subscriptionId = text(data, 'subscriptionId');
    if (!subscriptionId)
        throw new https_1.HttpsError('invalid-argument', 'subscriptionId is required');
    const clock = deps();
    const input = {
        subscriptionId,
        amountReceivedMinor: optionalMinor(data, 'amountReceivedMinor', 'amountPaidMinor'),
        currencyCode: (0, validation_1.parseCurrencyCode)(data['currencyCode'], DEFAULT_CURRENCY),
        paymentMethod: text(data, 'paymentMethod'),
        paymentReference: text(data, 'paymentReference'),
        receivedAtMs: data['receivedAtMs'] !== undefined ? fieldValueMs(data['receivedAtMs']) : undefined,
        note: text(data, 'note'),
        actorUid: adminUid,
    };
    return await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.recordPaymentTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), input, clock));
});
/** Append-only void/correction; the original payment document is never modified. */
exports.correctSubscriptionPayment = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    const adminUid = (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const paymentId = text(data, 'paymentId');
    if (!paymentId)
        throw new https_1.HttpsError('invalid-argument', 'paymentId is required');
    const type = String(data['type'] ?? '').toUpperCase();
    if (type !== 'VOID' && type !== 'ADJUSTMENT')
        throw new https_1.HttpsError('invalid-argument', 'type must be VOID or ADJUSTMENT');
    const clock = deps();
    const input = {
        paymentId,
        type: type,
        amountDeltaMinor: data['amountDeltaMinor'] === undefined ? undefined : (0, validation_1.validateMinorAmount)(data['amountDeltaMinor'], 'amountDeltaMinor'),
        reason: text(data, 'reason'),
        actorUid: adminUid,
    };
    return await (0, firestore_1.getFirestore)().runTransaction((transaction) => (0, transactions_1.correctPaymentTx)((0, firestoreAdapter_1.adaptTransaction)(transaction), input, clock));
});
/** Bounded, admin-only dashboard metrics from real Firestore records only. */
exports.getAdminDashboard = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const timeZone = typeof data['timeZone'] === 'string' && data['timeZone'].trim() ? data['timeZone'].trim() : REPORT_TIME_ZONE;
    if (!(0, dashboard_1.isValidTimeZone)(timeZone))
        throw new https_1.HttpsError('invalid-argument', 'invalid timeZone');
    const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
    const [businessDocs, subscriptionDocs, paymentDocs, correctionDocs] = await Promise.all([
        fetchDocs('businesses', { limit }),
        fetchDocs('subscriptions', { limit }),
        fetchDocs('subscriptionPayments', { limit }),
        fetchDocs('subscriptionPaymentCorrections', { limit }),
    ]);
    const nowMs = Date.now();
    const payments = paymentDocs.map((doc) => ({
        id: doc.id,
        amountReceivedMinor: typeof doc.data['amountReceivedMinor'] === 'number' ? doc.data['amountReceivedMinor'] : 0,
        currencyCode: String(doc.data['currencyCode'] ?? DEFAULT_CURRENCY),
        confirmed: doc.data['confirmed'] === true || doc.data['status'] === 'CONFIRMED',
        receivedAtMs: fieldValueMs(doc.data['receivedAtMs'] ?? doc.data['receivedAt']),
    }));
    for (const doc of correctionDocs) {
        payments.push({
            id: doc.id,
            amountReceivedMinor: 0,
            currencyCode: String(doc.data['currencyCode'] ?? DEFAULT_CURRENCY),
            confirmed: false,
            receivedAtMs: 0,
            type: doc.data['type'] === 'VOID' ? 'VOID' : 'ADJUSTMENT',
            paymentId: String(doc.data['paymentId'] ?? ''),
            amountDeltaMinor: typeof doc.data['amountDeltaMinor'] === 'number' ? doc.data['amountDeltaMinor'] : 0,
        });
    }
    const metrics = (0, dashboard_1.buildDashboardMetrics)({
        businesses: businessDocs.map(mapBusiness),
        subscriptions: subscriptionDocs.map(mapSubscription),
        payments,
        nowMs,
        timeZone,
        defaultCurrencyCode: DEFAULT_CURRENCY,
    });
    const byStatus = (status) => subscriptionDocs.filter((doc) => doc.data['status'] === status).length;
    return {
        ...metrics,
        generatedAt: new Date(nowMs).toISOString(),
        timeZone,
        currencyCode: DEFAULT_CURRENCY,
        pendingClaim: byStatus('PENDING_CLAIM'),
        pendingBusiness: byStatus('PENDING_BUSINESS'),
        suspended: byStatus('SUSPENDED'),
        cancelled: byStatus('CANCELLED'),
        queryLimit: limit,
    };
});
/** Bounded summary used by the Businesses page. Derived from the same trusted metrics. */
exports.getAdminBusinessSummary = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const timeZone = typeof data['timeZone'] === 'string' && data['timeZone'].trim() ? data['timeZone'].trim() : REPORT_TIME_ZONE;
    if (!(0, dashboard_1.isValidTimeZone)(timeZone))
        throw new https_1.HttpsError('invalid-argument', 'invalid timeZone');
    const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
    const [businessDocs, subscriptionDocs] = await Promise.all([
        fetchDocs('businesses', { limit }),
        fetchDocs('subscriptions', { limit }),
    ]);
    const metrics = (0, dashboard_1.buildDashboardMetrics)({
        businesses: businessDocs.map(mapBusiness),
        subscriptions: subscriptionDocs.map(mapSubscription),
        payments: [],
        nowMs: Date.now(),
        timeZone,
        defaultCurrencyCode: DEFAULT_CURRENCY,
    });
    return (0, summaries_1.buildBusinessSummary)(metrics);
});
/** Bounded payment-page summary. Confirmed subscription collections only; never POS records. */
exports.getAdminPaymentSummary = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const timeZone = typeof data['timeZone'] === 'string' && data['timeZone'].trim() ? data['timeZone'].trim() : REPORT_TIME_ZONE;
    if (!(0, dashboard_1.isValidTimeZone)(timeZone))
        throw new https_1.HttpsError('invalid-argument', 'invalid timeZone');
    const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
    const [paymentDocs, correctionDocs] = await Promise.all([
        fetchDocs('subscriptionPayments', { limit }),
        fetchDocs('subscriptionPaymentCorrections', { limit }),
    ]);
    const summaries = paymentDocs.map((doc) => ({
        id: doc.id,
        amountReceivedMinor: typeof doc.data['amountReceivedMinor'] === 'number' ? doc.data['amountReceivedMinor'] : 0,
        amountChargedMinor: typeof doc.data['amountChargedMinor'] === 'number' ? doc.data['amountChargedMinor'] : null,
        currencyCode: String(doc.data['currencyCode'] ?? DEFAULT_CURRENCY),
        confirmed: doc.data['confirmed'] === true || doc.data['status'] === 'CONFIRMED',
        receivedAtMs: fieldValueMs(doc.data['receivedAtMs'] ?? doc.data['receivedAt']),
    }));
    const corrections = correctionDocs.map((doc) => ({
        paymentId: String(doc.data['paymentId'] ?? ''),
        type: (doc.data['type'] === 'VOID' ? 'VOID' : 'ADJUSTMENT'),
        amountDeltaMinor: typeof doc.data['amountDeltaMinor'] === 'number' ? doc.data['amountDeltaMinor'] : 0,
    }));
    return (0, summaries_1.buildPaymentSummary)({
        payments: summaries,
        corrections,
        nowMs: Date.now(),
        timeZone,
        defaultCurrencyCode: DEFAULT_CURRENCY,
    });
});
/** Append-only audit feed, admin only. */
exports.getAdminActivity = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
    const docs = await fetchDocs('adminAuditLogs', { order: { field: 'timestampMs', direction: 'desc' }, limit: limit + 1 });
    const search = typeof data['search'] === 'string' ? data['search'].toLowerCase() : '';
    const action = typeof data['action'] === 'string' ? data['action'].toUpperCase() : '';
    const actorAdminUid = typeof data['actorAdminUid'] === 'string' ? data['actorAdminUid'] : '';
    const filtered = docs
        .map((doc) => ({ id: doc.id, ...doc.data }))
        .filter((log) => !action || String(log['action'] ?? '').toUpperCase() === action)
        .filter((log) => !actorAdminUid || log['actorAdminUid'] === actorAdminUid)
        .filter((log) => !search || JSON.stringify(log).toLowerCase().includes(search));
    const hasMore = filtered.length > limit;
    return { logs: filtered.slice(0, limit), hasMore, limit };
});
/** Bounded admin tables; no POS/merchant collections are accessible through this endpoint. */
exports.listAdminData = (0, https_1.onCall)({ region: FUNCTIONS_REGION }, async (request) => {
    (0, adminAuth_1.requireAdmin)(request);
    const data = body(request);
    const kind = String(data['kind'] ?? '');
    const configs = {
        businesses: { collection: 'businesses', orderField: 'createdAtMs', searchable: ['name', 'businessName', 'ownerUid', 'ownerPhone', 'phoneE164', 'id'] },
        subscriptions: { collection: 'subscriptions', orderField: 'createdAtMs', searchable: ['phoneE164', 'id', 'businessId', 'ownerUid', 'planTier'] },
        payments: { collection: 'subscriptionPayments', orderField: 'receivedAtMs', searchable: ['id', 'subscriptionId', 'paymentReference', 'recordedByAdminUid'] },
        activity: { collection: 'adminAuditLogs', orderField: 'timestampMs', searchable: ['action', 'actorAdminUid', 'targetSubscriptionId', 'targetBusinessId', 'summary'] },
        corrections: { collection: 'subscriptionPaymentCorrections', orderField: 'createdAtMs', searchable: ['paymentId', 'subscriptionId', 'recordedByAdminUid'] },
    };
    const config = configs[kind];
    if (!config)
        throw new https_1.HttpsError('invalid-argument', 'unsupported data kind');
    const limit = limitedInt(data['limit'], 50, 1, MAX_QUERY_LIMIT);
    const offset = limitedInt(data['offset'], 0, 0, MAX_QUERY_LIMIT);
    const docs = await fetchDocs(config.collection, {
        order: { field: config.orderField, direction: 'desc' },
        limit: Math.min(MAX_QUERY_LIMIT, offset + limit + 1),
    });
    const search = typeof data['search'] === 'string' ? data['search'].toLowerCase() : '';
    const status = typeof data['status'] === 'string' ? data['status'].toUpperCase() : '';
    const planTier = typeof data['planTier'] === 'string' ? data['planTier'].toUpperCase() : '';
    const filtered = docs.filter((doc) => {
        if (status && String(doc.data['status'] ?? '').toUpperCase() !== status)
            return false;
        if (planTier && String(doc.data['planTier'] ?? '').toUpperCase() !== planTier)
            return false;
        if (!search)
            return true;
        return config.searchable.some((field) => String(doc.data[field] ?? doc.id ?? '').toLowerCase().includes(search));
    });
    const items = filtered.slice(offset, offset + limit).map((doc) => ({ id: doc.id, ...doc.data }));
    return { items, hasMore: filtered.length > offset + limit, offset, limit, phoneHashReady: kind === 'subscriptions' };
});
/** Exported for tests and for future trusted provisioning scripts: hash is never client-provided. */
const phoneLookupId = (phone, secret) => {
    const normalized = (0, phone_1.normalizePhoneE164)(phone);
    return normalized ? (0, phone_1.hashPhoneE164)(normalized, secret) : null;
};
exports.phoneLookupId = phoneLookupId;
/** Legacy phone lookup for migration: uses plain SHA-256 (no secret). */
const legacyPhoneLookupId = (phone) => {
    const normalized = (0, phone_1.normalizePhoneE164)(phone);
    return normalized ? (0, phone_1.legacyHashPhoneE164)(normalized) : null;
};
exports.legacyPhoneLookupId = legacyPhoneLookupId;
//# sourceMappingURL=index.js.map