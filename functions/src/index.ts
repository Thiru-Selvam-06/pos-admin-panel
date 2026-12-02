import { randomUUID } from 'node:crypto';
import { getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, Timestamp, type Query, type Transaction } from 'firebase-admin/firestore';
import { HttpsError, onCall, type CallableRequest } from 'firebase-functions/v2/https';
import { defineSecret } from 'firebase-functions/params';
import { getVerifiedPhone, requireAdmin, type AuthContextLike } from './lib/adminAuth';
import { buildDashboardMetrics, isValidTimeZone, type BusinessRecord, type PaymentRecord, type SubscriptionRecord } from './lib/dashboard';
import { adaptTransaction } from './lib/firestoreAdapter';
import { isEntitled } from './lib/lifecycle';
import { hashPhoneE164, legacyHashPhoneE164, normalizePhoneE164, validatePhoneHashSecret, phoneIndexId, legacyPhoneIndexId, PHONE_HASH_ALGORITHM, PHONE_HASH_KEY_VERSION } from './lib/phone';
import { buildBusinessSummary, buildPaymentSummary, type SummaryPayment } from './lib/summaries';
import {
  claimSubscriptionTx,
  correctPaymentTx,
  createSubscriptionTx,
  manageSubscriptionTx,
  recordPaymentTx,
} from './lib/transactions';
import type { TxDeps } from './lib/tx';
import {
  parseCurrencyCode,
  parsePaidPlan,
  resolveTerm,
  validateMinorAmount,
} from './lib/validation';

if (getApps().length === 0) initializeApp();

/** Must match the Android app's CloudRegionPolicy.functionsRegion and the web getFunctions region. */
const FUNCTIONS_REGION = 'asia-south1';

/** Phone hash HMAC secret. Must be set in Firebase Secret Manager. */
export const PHONE_HASH_SECRET = defineSecret('PHONE_HASH_SECRET');

const MAX_QUERY_LIMIT = 500;
const REPORT_TIME_ZONE = process.env['ADMIN_REPORT_TIME_ZONE'] || 'Asia/Kolkata';
const DEFAULT_CURRENCY = process.env['ADMIN_CURRENCY_CODE'] || 'INR';

type Data = Record<string, unknown>;
interface StoredDoc { id: string; data: Data }

function body(request: CallableRequest<unknown>): Data {
  const value = request.data;
  if (typeof value === 'object' && value !== null && !Array.isArray(value)) return value as Data;
  throw new HttpsError('invalid-argument', 'request body must be an object');
}

function text(data: Data, ...keys: string[]): string | undefined {
  for (const key of keys) {
    const value = data[key];
    if (typeof value === 'string' && value.trim()) return value.trim().slice(0, 500);
  }
  return undefined;
}

function optionalMinor(data: Data, ...keys: string[]): number {
  for (const key of keys) if (data[key] !== undefined && data[key] !== null) return validateMinorAmount(data[key], key);
  return 0;
}

function limitedInt(value: unknown, fallback: number, min: number, max: number): number {
  if (value === undefined || value === null) return fallback;
  if (typeof value !== 'number' || !Number.isFinite(value)) throw new HttpsError('invalid-argument', 'invalid limit');
  return Math.max(min, Math.min(max, Math.floor(value)));
}

function deps(): TxDeps {
  return { nowMs: Date.now(), newId: () => randomUUID() };
}

async function verifiedPhone(request: CallableRequest<unknown>): Promise<string> {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError('unauthenticated', 'Sign-in required');
  let userRecord: { phoneNumber?: string | null } | null = null;
  try {
    userRecord = await getAuth().getUser(uid);
  } catch {
    userRecord = null;
  }
  const phone = getVerifiedPhone(request as unknown as AuthContextLike, userRecord);
  if (!phone) throw new HttpsError('failed-precondition', 'A Firebase-verified phone number is required');
  return phone;
}

function fieldValueMs(value: unknown): number {
  if (typeof value === 'number' && Number.isFinite(value)) return value < 100_000_000_000 ? value * 1000 : value;
  if (typeof value === 'string') {
    const parsed = Date.parse(value);
    return Number.isNaN(parsed) ? 0 : parsed;
  }
  if (value instanceof Timestamp) return value.toMillis();
  if (value && typeof (value as { toMillis?: unknown }).toMillis === 'function') {
    return (value as { toMillis: () => number }).toMillis();
  }
  return 0;
}

async function fetchDocs(
  collectionName: string,
  options: { filter?: { field: string; value: unknown }; order?: { field: string; direction: 'asc' | 'desc' }; limit?: number } = {},
): Promise<StoredDoc[]> {
  const db = getFirestore();
  let query: Query = db.collection(collectionName);
  if (options.filter) query = query.where(options.filter.field, '==', options.filter.value) as typeof query;
  if (options.order) query = query.orderBy(options.order.field, options.order.direction) as typeof query;
  const snapshot = await query.limit(options.limit ?? MAX_QUERY_LIMIT).get();
  return snapshot.docs.map((doc) => ({ id: doc.id, data: doc.data() as Data }));
}

function mapSubscription(doc: StoredDoc): SubscriptionRecord {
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

function mapBusiness(doc: StoredDoc): BusinessRecord {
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
export const createSubscription = onCall({ region: FUNCTIONS_REGION, secrets: [PHONE_HASH_SECRET] }, async (request: CallableRequest<unknown>) => {
  const secret = validatePhoneHashSecret(PHONE_HASH_SECRET.value());
  const adminUid = requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const phone = normalizePhoneE164(data['phone'] ?? data['phoneE164'] ?? data['phoneNumber']);
  if (!phone) throw new HttpsError('invalid-argument', 'Enter a valid mobile number');
  const planTier = parsePaidPlan({ planTier: data['planTier'], isTrial: data['isTrial'] });
  const clock = deps();
  const term = resolveTerm(
    {
      startsAt: data['startsAt'] ?? data['startDate'],
      durationDays: data['durationDays'],
      expiresAt: data['expiresAt'] ?? data['expiryDate'],
    },
    clock.nowMs,
  );
  const currencyCode = parseCurrencyCode(data['currencyCode'], DEFAULT_CURRENCY);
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
  return await getFirestore().runTransaction((transaction: Transaction) => createSubscriptionTx(adaptTransaction(transaction), input, clock));
});

/**
 * Mobile-app claim. The phone comes only from the verified Firebase token / Admin SDK user
 * record; any phone in the request body is deliberately ignored.
 */
export const claimSubscription = onCall({ region: FUNCTIONS_REGION, secrets: [PHONE_HASH_SECRET] }, async (request: CallableRequest<unknown>) => {
  const secret = validatePhoneHashSecret(PHONE_HASH_SECRET.value());
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError('unauthenticated', 'Sign-in required');
  const data = body(request);
  const phone = await verifiedPhone(request);
  const clock = deps();
  const input = {
    verifiedPhoneE164: phone,
    uid,
    businessId: text(data, 'businessId'),
    phoneHashSecret: secret,
  };
  return await getFirestore().runTransaction((transaction: Transaction) => claimSubscriptionTx(adaptTransaction(transaction), input, clock));
});

/** One-call entitlement refresh used by the app; preserves FREE when nothing is assigned. */
export const getMyEntitlement = onCall({ region: FUNCTIONS_REGION, secrets: [PHONE_HASH_SECRET] }, async (request: CallableRequest<unknown>) => {
  const secret = validatePhoneHashSecret(PHONE_HASH_SECRET.value());
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError('unauthenticated', 'Sign-in required');
  const phone = await verifiedPhone(request);
  const clock = deps();
  const result = await getFirestore().runTransaction((transaction: Transaction) =>
    claimSubscriptionTx(adaptTransaction(transaction), { verifiedPhoneE164: phone, uid, phoneHashSecret: secret }, clock),
  );
  if (result.status === 'NO_SUBSCRIPTION') {
    return { status: 'NO_SUBSCRIPTION', planTier: 'FREE', entitled: false, businessId: null };
  }
  const snapshot = await getFirestore().doc(`subscriptions/${result.subscriptionId}`).get();
  const stored = snapshot.data() ?? {};
  const mapped = mapSubscription({ id: snapshot.id, data: stored });
  const entitled = isEntitled(mapped, clock.nowMs) && (!mapped.businessId || result.status !== 'PENDING_BUSINESS');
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
export const linkMySubscription = onCall({ region: FUNCTIONS_REGION, secrets: [PHONE_HASH_SECRET] }, async (request: CallableRequest<unknown>) => {
  const secret = validatePhoneHashSecret(PHONE_HASH_SECRET.value());
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError('unauthenticated', 'Sign-in required');
  const data = body(request);
  const businessId = text(data, 'businessId');
  if (!businessId) throw new HttpsError('invalid-argument', 'businessId is required');
  const phone = await verifiedPhone(request);
  const clock = deps();
  return await getFirestore().runTransaction((transaction: Transaction) =>
    claimSubscriptionTx(adaptTransaction(transaction), { verifiedPhoneE164: phone, uid, businessId, isBusinessLink: true, phoneHashSecret: secret }, clock),
  );
});

/** Renew/extend, change plan, suspend, reactivate and cancel; history is append-only. */
export const manageSubscription = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  const adminUid = requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const subscriptionId = text(data, 'subscriptionId');
  if (!subscriptionId) throw new HttpsError('invalid-argument', 'subscriptionId is required');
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
  return await getFirestore().runTransaction((transaction: Transaction) => manageSubscriptionTx(adaptTransaction(transaction), input, clock));
});

/** Manual ledger: only confirmed collections are recorded, never silently edited. */
export const recordSubscriptionPayment = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  const adminUid = requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const subscriptionId = text(data, 'subscriptionId');
  if (!subscriptionId) throw new HttpsError('invalid-argument', 'subscriptionId is required');
  const clock = deps();
  const input = {
    subscriptionId,
    amountReceivedMinor: optionalMinor(data, 'amountReceivedMinor', 'amountPaidMinor'),
    currencyCode: parseCurrencyCode(data['currencyCode'], DEFAULT_CURRENCY),
    paymentMethod: text(data, 'paymentMethod'),
    paymentReference: text(data, 'paymentReference'),
    receivedAtMs: data['receivedAtMs'] !== undefined ? fieldValueMs(data['receivedAtMs']) : undefined,
    note: text(data, 'note'),
    actorUid: adminUid,
  };
  return await getFirestore().runTransaction((transaction: Transaction) => recordPaymentTx(adaptTransaction(transaction), input, clock));
});

/** Append-only void/correction; the original payment document is never modified. */
export const correctSubscriptionPayment = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  const adminUid = requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const paymentId = text(data, 'paymentId');
  if (!paymentId) throw new HttpsError('invalid-argument', 'paymentId is required');
  const type = String(data['type'] ?? '').toUpperCase();
  if (type !== 'VOID' && type !== 'ADJUSTMENT') throw new HttpsError('invalid-argument', 'type must be VOID or ADJUSTMENT');
  const clock = deps();
  const input = {
    paymentId,
    type: type as 'VOID' | 'ADJUSTMENT',
    amountDeltaMinor: data['amountDeltaMinor'] === undefined ? undefined : validateMinorAmount(data['amountDeltaMinor'], 'amountDeltaMinor'),
    reason: text(data, 'reason'),
    actorUid: adminUid,
  };
  return await getFirestore().runTransaction((transaction: Transaction) => correctPaymentTx(adaptTransaction(transaction), input, clock));
});

/** Bounded, admin-only dashboard metrics from real Firestore records only. */
export const getAdminDashboard = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const timeZone = typeof data['timeZone'] === 'string' && data['timeZone'].trim() ? data['timeZone'].trim() : REPORT_TIME_ZONE;
  if (!isValidTimeZone(timeZone)) throw new HttpsError('invalid-argument', 'invalid timeZone');
  const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
  const [businessDocs, subscriptionDocs, paymentDocs, correctionDocs] = await Promise.all([
    fetchDocs('businesses', { limit }),
    fetchDocs('subscriptions', { limit }),
    fetchDocs('subscriptionPayments', { limit }),
    fetchDocs('subscriptionPaymentCorrections', { limit }),
  ]);
  const nowMs = Date.now();
  const payments: PaymentRecord[] = paymentDocs.map((doc) => ({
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
  const metrics = buildDashboardMetrics({
    businesses: businessDocs.map(mapBusiness),
    subscriptions: subscriptionDocs.map(mapSubscription),
    payments,
    nowMs,
    timeZone,
    defaultCurrencyCode: DEFAULT_CURRENCY,
  });
  const byStatus = (status: string) => subscriptionDocs.filter((doc) => doc.data['status'] === status).length;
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
export const getAdminBusinessSummary = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const timeZone = typeof data['timeZone'] === 'string' && data['timeZone'].trim() ? data['timeZone'].trim() : REPORT_TIME_ZONE;
  if (!isValidTimeZone(timeZone)) throw new HttpsError('invalid-argument', 'invalid timeZone');
  const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
  const [businessDocs, subscriptionDocs] = await Promise.all([
    fetchDocs('businesses', { limit }),
    fetchDocs('subscriptions', { limit }),
  ]);
  const metrics = buildDashboardMetrics({
    businesses: businessDocs.map(mapBusiness),
    subscriptions: subscriptionDocs.map(mapSubscription),
    payments: [],
    nowMs: Date.now(),
    timeZone,
    defaultCurrencyCode: DEFAULT_CURRENCY,
  });
  return buildBusinessSummary(metrics);
});

/** Bounded payment-page summary. Confirmed subscription collections only; never POS records. */
export const getAdminPaymentSummary = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const timeZone = typeof data['timeZone'] === 'string' && data['timeZone'].trim() ? data['timeZone'].trim() : REPORT_TIME_ZONE;
  if (!isValidTimeZone(timeZone)) throw new HttpsError('invalid-argument', 'invalid timeZone');
  const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
  const [paymentDocs, correctionDocs] = await Promise.all([
    fetchDocs('subscriptionPayments', { limit }),
    fetchDocs('subscriptionPaymentCorrections', { limit }),
  ]);
  const summaries: SummaryPayment[] = paymentDocs.map((doc) => ({
    id: doc.id,
    amountReceivedMinor: typeof doc.data['amountReceivedMinor'] === 'number' ? doc.data['amountReceivedMinor'] : 0,
    amountChargedMinor: typeof doc.data['amountChargedMinor'] === 'number' ? doc.data['amountChargedMinor'] : null,
    currencyCode: String(doc.data['currencyCode'] ?? DEFAULT_CURRENCY),
    confirmed: doc.data['confirmed'] === true || doc.data['status'] === 'CONFIRMED',
    receivedAtMs: fieldValueMs(doc.data['receivedAtMs'] ?? doc.data['receivedAt']),
  }));
  const corrections = correctionDocs.map((doc) => ({
    paymentId: String(doc.data['paymentId'] ?? ''),
    type: (doc.data['type'] === 'VOID' ? 'VOID' : 'ADJUSTMENT') as 'VOID' | 'ADJUSTMENT',
    amountDeltaMinor: typeof doc.data['amountDeltaMinor'] === 'number' ? doc.data['amountDeltaMinor'] : 0,
  }));
  return buildPaymentSummary({
    payments: summaries,
    corrections,
    nowMs: Date.now(),
    timeZone,
    defaultCurrencyCode: DEFAULT_CURRENCY,
  });
});

/** Append-only audit feed, admin only. */
export const getAdminActivity = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const limit = limitedInt(data['limit'], MAX_QUERY_LIMIT, 1, MAX_QUERY_LIMIT);
  const docs = await fetchDocs('adminAuditLogs', { order: { field: 'timestampMs', direction: 'desc' }, limit: limit + 1 });
  const search = typeof data['search'] === 'string' ? data['search'].toLowerCase() : '';
  const action = typeof data['action'] === 'string' ? data['action'].toUpperCase() : '';
  const actorAdminUid = typeof data['actorAdminUid'] === 'string' ? data['actorAdminUid'] : '';
  const filtered = docs
    .map((doc): Data => ({ id: doc.id, ...doc.data }))
    .filter((log) => !action || String(log['action'] ?? '').toUpperCase() === action)
    .filter((log) => !actorAdminUid || log['actorAdminUid'] === actorAdminUid)
    .filter((log) => !search || JSON.stringify(log).toLowerCase().includes(search));
  const hasMore = filtered.length > limit;
  return { logs: filtered.slice(0, limit), hasMore, limit };
});

/** Bounded admin tables; no POS/merchant collections are accessible through this endpoint. */
export const listAdminData = onCall({ region: FUNCTIONS_REGION }, async (request: CallableRequest<unknown>) => {
  requireAdmin(request as unknown as AuthContextLike);
  const data = body(request);
  const kind = String(data['kind'] ?? '');
  const configs: Record<string, { collection: string; orderField: string; searchable: string[] }> = {
    businesses: { collection: 'businesses', orderField: 'createdAtMs', searchable: ['name', 'businessName', 'ownerUid', 'ownerPhone', 'phoneE164', 'id'] },
    subscriptions: { collection: 'subscriptions', orderField: 'createdAtMs', searchable: ['phoneE164', 'id', 'businessId', 'ownerUid', 'planTier'] },
    payments: { collection: 'subscriptionPayments', orderField: 'receivedAtMs', searchable: ['id', 'subscriptionId', 'paymentReference', 'recordedByAdminUid'] },
    activity: { collection: 'adminAuditLogs', orderField: 'timestampMs', searchable: ['action', 'actorAdminUid', 'targetSubscriptionId', 'targetBusinessId', 'summary'] },
    corrections: { collection: 'subscriptionPaymentCorrections', orderField: 'createdAtMs', searchable: ['paymentId', 'subscriptionId', 'recordedByAdminUid'] },
  };
  const config = configs[kind];
  if (!config) throw new HttpsError('invalid-argument', 'unsupported data kind');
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
    if (status && String(doc.data['status'] ?? '').toUpperCase() !== status) return false;
    if (planTier && String(doc.data['planTier'] ?? '').toUpperCase() !== planTier) return false;
    if (!search) return true;
    return config.searchable.some((field) => String(doc.data[field] ?? doc.id ?? '').toLowerCase().includes(search));
  });
  const items = filtered.slice(offset, offset + limit).map((doc) => ({ id: doc.id, ...doc.data }));
  return { items, hasMore: filtered.length > offset + limit, offset, limit, phoneHashReady: kind === 'subscriptions' };
});

/** Exported for tests and for future trusted provisioning scripts: hash is never client-provided. */
export const phoneLookupId = (phone: unknown, secret: string): string | null => {
  const normalized = normalizePhoneE164(phone);
  return normalized ? hashPhoneE164(normalized, secret) : null;
};

/** Legacy phone lookup for migration: uses plain SHA-256 (no secret). */
export const legacyPhoneLookupId = (phone: unknown): string | null => {
  const normalized = normalizePhoneE164(phone);
  return normalized ? legacyHashPhoneE164(normalized) : null;
};
