import { HttpsError } from 'firebase-functions/v2/https';
import { applyLifecycleAction, deriveDisplayStatus, type SubscriptionStatus } from './lifecycle';
import { hashPhoneE164, legacyHashPhoneE164, normalizePhoneE164, phoneIndexId, legacyPhoneIndexId, PHONE_HASH_ALGORITHM, PHONE_HASH_KEY_VERSION } from './phone';
import type { TxDeps, TxReader } from './tx';
import { parseCurrencyCode, validateMinorAmount, type PlanTier } from './validation';

export interface PhoneHashSecretInput {
  phoneHashSecret: string;
}

const LIVE_STATUSES: SubscriptionStatus[] = ['PENDING_CLAIM', 'PENDING_BUSINESS', 'TRIAL', 'ACTIVE', 'SUSPENDED'];
const AUDIT_ACTIONS: Record<string, string> = {
  RENEW: 'SUBSCRIPTION_RENEWED',
  EXTEND: 'SUBSCRIPTION_EXTENDED',
  CHANGE_PLAN: 'SUBSCRIPTION_PLAN_CHANGED',
  SUSPEND: 'SUBSCRIPTION_SUSPENDED',
  REACTIVATE: 'SUBSCRIPTION_REACTIVATED',
  CANCEL: 'SUBSCRIPTION_CANCELLED',
};

export interface CreateSubscriptionInput extends PhoneHashSecretInput {
  phoneE164: string;
  planTier: PlanTier;
  startsAtMs: number;
  expiresAtMs: number;
  amountChargedMinor: number;
  amountReceivedMinor?: number | null;
  currencyCode: string;
  paymentMethod?: string;
  paymentReference?: string;
  note?: string;
  actorUid: string;
}

export interface ClaimInput extends PhoneHashSecretInput {
  verifiedPhoneE164: string;
  uid: string;
  businessId?: string | null;
  /** Called after business registration to bind an already-claimed entitlement. */
  isBusinessLink?: boolean;
}

export interface ClaimResult {
  subscriptionId: string | null;
  status: SubscriptionStatus | 'NO_SUBSCRIPTION';
  businessId: string | null;
  alreadyClaimed: boolean;
}

export interface ManageSubscriptionInput {
  subscriptionId: string;
  action: string;
  planTier?: unknown;
  durationDays?: unknown;
  expiresAtMs?: unknown;
  expiresAt?: unknown;
  note?: unknown;
  actorUid: string;
}

export interface RecordPaymentInput {
  subscriptionId: string;
  amountReceivedMinor: number;
  currencyCode?: string;
  paymentMethod?: string;
  paymentReference?: string;
  receivedAtMs?: number;
  note?: string;
  actorUid: string;
}

export interface CorrectPaymentInput {
  paymentId: string;
  type: 'VOID' | 'ADJUSTMENT';
  amountDeltaMinor?: number;
  reason?: string;
  actorUid: string;
}

function fail(code: 'invalid-argument' | 'failed-precondition' | 'already-exists' | 'not-found' | 'permission-denied', message: string): never {
  throw new HttpsError(code, message);
}

function asText(value: unknown): string | null {
  return typeof value === 'string' && value.trim() ? value.trim() : null;
}

function asNumber(value: unknown): number | null {
  return typeof value === 'number' && Number.isFinite(value) ? value : null;
}

/** Supports the existing business owner field conventions without granting access to members. */
function businessOwnerUid(data: Record<string, unknown>): string | null {
  return asText(data['ownerUid']) ?? asText(data['ownerId']) ?? asText(data['owner']) ?? null;
}

function auditLog(
  deps: TxDeps,
  entry: {
    action: string;
    actorUid: string;
    actorAdminUid?: string | null;
    actorRole?: 'ADMIN' | 'CUSTOMER';
    summary: string;
    targetSubscriptionId?: string | null;
    targetBusinessId?: string | null;
    targetPaymentId?: string | null;
    targetPhoneHash?: string | null;
    changes?: Record<string, unknown>;
  },
): { id: string; data: Record<string, unknown> } {
  const id = deps.newId();
  return {
    id,
    data: {
      id,
      action: entry.action,
      actorUid: entry.actorUid,
      actorAdminUid: entry.actorAdminUid ?? ((entry.actorRole ?? 'ADMIN') === 'ADMIN' ? entry.actorUid : null),
      actorRole: entry.actorRole ?? 'ADMIN',
      summary: entry.summary,
      targetSubscriptionId: entry.targetSubscriptionId ?? null,
      targetBusinessId: entry.targetBusinessId ?? null,
      targetPaymentId: entry.targetPaymentId ?? null,
      targetPhoneHash: entry.targetPhoneHash ?? null,
      changes: entry.changes ?? {},
      timestampMs: deps.nowMs,
      timestamp: new Date(deps.nowMs).toISOString(),
    },
  };
}

/**
 * Creates an entitlement before the customer has an account. All writes share one transaction:
 * subscription, private hashed phone index, confirmed payment (if any) and audit log.
 * New subscriptions always use HMAC-SHA256 with versioned index IDs.
 */
export async function createSubscriptionTx(tx: TxReader, input: CreateSubscriptionInput, deps: TxDeps) {
  const phone = normalizePhoneE164(input.phoneE164);
  if (!phone) fail('invalid-argument', 'phoneE164 must be a valid E.164 number');
  const phoneHash = hashPhoneE164(phone, input.phoneHashSecret);
  const indexId = phoneIndexId(phone, input.phoneHashSecret);
  const currencyCode = parseCurrencyCode(input.currencyCode);
  const received = input.amountReceivedMinor ?? 0;
  if (received !== 0) validateMinorAmount(received, 'amountReceivedMinor');

  // Check for existing active entitlement using HMAC index
  const index = await tx.getDoc(`subscriptionPhoneIndex/${indexId}`);
  if (index?.data['subscriptionId']) {
    const existing = await tx.getDoc(`subscriptions/${String(index.data['subscriptionId'])}`);
    if (existing && LIVE_STATUSES.includes(existing.data['status'] as SubscriptionStatus) && existing.data['phoneHash'] === phoneHash) {
      fail('already-exists', 'an active entitlement already exists for this phone');
    }
  }
  // Also check legacy index for conflicts during migration period
  const legacyIndexId = legacyPhoneIndexId(phone);
  const legacyIndex = await tx.getDoc(`subscriptionPhoneIndex/${legacyIndexId}`);
  if (legacyIndex?.data['subscriptionId']) {
    const existing = await tx.getDoc(`subscriptions/${String(legacyIndex.data['subscriptionId'])}`);
    if (existing && LIVE_STATUSES.includes(existing.data['status'] as SubscriptionStatus)) {
      fail('already-exists', 'an active entitlement already exists for this phone');
    }
  }
  const conflicts = await tx.getDocs({
    collection: 'subscriptions',
    where: [
      { field: 'phoneHash', op: '==', value: phoneHash },
      { field: 'status', op: 'in', value: LIVE_STATUSES },
    ],
    limit: 10,
  });
  if (conflicts.length > 0) fail('already-exists', 'an active entitlement already exists for this phone');

  const id = deps.newId();
  const paymentId = received > 0 ? deps.newId() : null;
  const status: SubscriptionStatus = input.expiresAtMs <= deps.nowMs ? 'EXPIRED' : 'PENDING_CLAIM';
  const iso = (ms: number) => new Date(ms).toISOString();
  const subscription = {
    id,
    phoneE164: phone,
    phoneHash,
    phoneHashAlgorithm: PHONE_HASH_ALGORITHM,
    phoneHashKeyVersion: PHONE_HASH_KEY_VERSION,
    phoneIndexId: indexId,
    ownerUid: null,
    businessId: null,
    planTier: input.planTier,
    status,
    startsAtMs: input.startsAtMs,
    expiresAtMs: input.expiresAtMs,
    startsAt: iso(input.startsAtMs),
    expiresAt: iso(input.expiresAtMs),
    amountChargedMinor: input.amountChargedMinor,
    currencyCode,
    paymentMethod: input.paymentMethod ?? null,
    paymentReference: input.paymentReference ?? null,
    note: input.note ?? null,
    createdByAdminUid: input.actorUid,
    createdAtMs: deps.nowMs,
    createdAt: iso(deps.nowMs),
    updatedAtMs: deps.nowMs,
    updatedAt: iso(deps.nowMs),
    history: [{ action: 'CREATED', atMs: deps.nowMs, at: iso(deps.nowMs), byAdminUid: input.actorUid }],
  };
  tx.setDoc(`subscriptions/${id}`, subscription);
  tx.setDoc(`subscriptionPhoneIndex/${indexId}`, {
    phoneHash,
    subscriptionId: id,
    status,
    updatedAtMs: deps.nowMs,
  });

  if (paymentId) {
    tx.setDoc(`subscriptionPayments/${paymentId}`, {
      id: paymentId,
      subscriptionId: id,
      phoneHash,
      amountReceivedMinor: received,
      currencyCode,
      paymentMethod: input.paymentMethod ?? null,
      paymentReference: input.paymentReference ?? null,
      receivedAtMs: deps.nowMs,
      receivedAt: iso(deps.nowMs),
      recordedByAdminUid: input.actorUid,
      confirmed: true,
      status: 'CONFIRMED',
      createdAtMs: deps.nowMs,
      createdAt: iso(deps.nowMs),
    });
  }

  const log = auditLog(deps, {
    action: 'SUBSCRIPTION_CREATED',
    actorUid: input.actorUid,
    summary: `Subscription ${id} created for ${phone} (${input.planTier})`,
    targetSubscriptionId: id,
    targetPhoneHash: phoneHash,
    changes: {
      status,
      planTier: input.planTier,
      startsAtMs: input.startsAtMs,
      expiresAtMs: input.expiresAtMs,
      amountChargedMinor: input.amountChargedMinor,
      amountReceivedMinor: received,
      ...(paymentId ? { paymentId } : {}),
    },
  });
  tx.setDoc(`adminAuditLogs/${log.id}`, log.data);
  return { subscriptionId: id, status, paymentId, phoneHash };
}

/**
 * Claims only with the phone verified by Firebase Authentication. The request body is never
 * consulted for the phone. Two UIDs racing on one index serialize on the same document.
 * Implements dual-read compatibility: checks HMAC index first, then legacy SHA-256 index.
 * If legacy index found, creates HMAC index in the same transaction (auto-migration).
 */
export async function claimSubscriptionTx(tx: TxReader, input: ClaimInput, deps: TxDeps): Promise<ClaimResult> {
  const verifiedPhone = normalizePhoneE164(input.verifiedPhoneE164);
  if (!verifiedPhone) fail('invalid-argument', 'a verified phone number is required');

  const phoneHash = hashPhoneE164(verifiedPhone, input.phoneHashSecret);
  const hmacIndexId = phoneIndexId(verifiedPhone, input.phoneHashSecret);
  const legacyIndexId = legacyPhoneIndexId(verifiedPhone);
  const legacyPhoneHash = legacyHashPhoneE164(verifiedPhone);

  // Dual-read: try HMAC index first, also read legacy index for conflict detection
  const [hmacIndex, legacyIndex] = await Promise.all([
    tx.getDoc(`subscriptionPhoneIndex/${hmacIndexId}`),
    tx.getDoc(`subscriptionPhoneIndex/${legacyIndexId}`),
  ]);

  let index = hmacIndex;
  let usedLegacyIndex = false;

  // Conflict detection: if both indexes exist and point to different subscriptions, reject
  if (hmacIndex && legacyIndex) {
    const hmacSubId = asText(hmacIndex.data['subscriptionId']);
    const legacySubId = asText(legacyIndex.data['subscriptionId']);
    if (hmacSubId && legacySubId && hmacSubId !== legacySubId) {
      fail('failed-precondition', 'conflicting phone indexes found');
    }
  }

  if (!index) {
    // Fallback to legacy index during migration period
    index = legacyIndex;
    if (index) {
      usedLegacyIndex = true;
    }
  }

  if (!index) {
    return { subscriptionId: null, status: 'NO_SUBSCRIPTION', businessId: null, alreadyClaimed: false };
  }

  const subscriptionId = asText(index.data['subscriptionId']);
  if (!subscriptionId) fail('failed-precondition', 'phone index is inconsistent');
  const snapshot = await tx.getDoc(`subscriptions/${subscriptionId}`);
  if (!snapshot) fail('failed-precondition', 'phone index points to a missing subscription');
  const subscription = snapshot.data;

  // Verify phone matches the subscription
  const storedPhoneHash = subscription['phoneHash'] as string | undefined;
  const storedPhoneE164 = subscription['phoneE164'] as string | undefined;

  if (usedLegacyIndex) {
    // Legacy index found: verify against legacy hash
    if (storedPhoneHash !== legacyPhoneHash || storedPhoneE164 !== verifiedPhone) {
      fail('failed-precondition', 'verified phone does not match the entitlement');
    }
  } else {
    // HMAC index found: verify against HMAC hash
    if (storedPhoneHash !== phoneHash || storedPhoneE164 !== verifiedPhone) {
      fail('failed-precondition', 'verified phone does not match the entitlement');
    }
  }

  const ownerUid = asText(subscription['ownerUid']);
  if (ownerUid && ownerUid !== input.uid) fail('failed-precondition', 'this entitlement is already linked to another account');

  const linkedBusinessId = asText(subscription['businessId']);
  const shouldLink = input.isBusinessLink === true && asText(input.businessId) !== linkedBusinessId;
  if (ownerUid === input.uid && !shouldLink) {
    return {
      subscriptionId,
      status: deriveDisplayStatus(
        {
          status: String(subscription['status']),
          startsAtMs: asNumber(subscription['startsAtMs']) ?? deps.nowMs,
          expiresAtMs: asNumber(subscription['expiresAtMs']) ?? deps.nowMs,
        },
        deps.nowMs,
      ),
      businessId: linkedBusinessId,
      alreadyClaimed: true,
    };
  }

  let businessId: string | null = linkedBusinessId;
  const requestedBusinessId = asText(input.businessId);
  if (requestedBusinessId) {
    const business = await tx.getDoc(`businesses/${requestedBusinessId}`);
    if (!business) fail('not-found', 'business not found');
    if (businessOwnerUid(business.data) !== input.uid) fail('permission-denied', 'only the business owner can link this entitlement');
    businessId = requestedBusinessId;
  } else if (!businessId) {
    const [byOwnerUid, byOwnerId] = await Promise.all([
      tx.getDocs({ collection: 'businesses', where: [{ field: 'ownerUid', op: '==', value: input.uid }], limit: 2 }),
      tx.getDocs({ collection: 'businesses', where: [{ field: 'ownerId', op: '==', value: input.uid }], limit: 2 }),
    ]);
    const candidates = [...new Map([...byOwnerUid, ...byOwnerId].map((doc) => [doc.id, doc])).values()];
    if (candidates.length > 1) fail('invalid-argument', 'multiple businesses require an explicit businessId');
    if (candidates.length === 1) {
      if (businessOwnerUid(candidates[0]!.data) !== input.uid) fail('permission-denied', 'only the business owner can link this entitlement');
      businessId = candidates[0]!.id;
    }
  }

  if (linkedBusinessId && linkedBusinessId !== businessId) {
    fail('failed-precondition', 'entitlement is already linked to a different business');
  }
  if (businessId) {
    const linked = await tx.getDoc(`businesses/${businessId}`);
    if (!linked || businessOwnerUid(linked.data) !== input.uid) fail('permission-denied', 'only the business owner can link this entitlement');
  }

  const startsAtMs = asNumber(subscription['startsAtMs']) ?? deps.nowMs;
  const expiresAtMs = asNumber(subscription['expiresAtMs']) ?? deps.nowMs;
  const plan = String(subscription['planTier']);
  const status: SubscriptionStatus =
    expiresAtMs <= deps.nowMs
      ? 'EXPIRED'
      : !businessId
        ? 'PENDING_BUSINESS'
        : plan === 'TRIAL'
          ? 'TRIAL'
          : 'ACTIVE';

  const iso = new Date(deps.nowMs).toISOString();

  // Prepare subscription updates
  const subscriptionUpdates: Record<string, unknown> = {
    ownerUid: input.uid,
    businessId,
    status,
    startsAtMs,
    expiresAtMs,
    startsAt: new Date(startsAtMs).toISOString(),
    expiresAt: new Date(expiresAtMs).toISOString(),
    claimedAtMs: deps.nowMs,
    updatedAtMs: deps.nowMs,
    updatedAt: iso,
    ...(input.isBusinessLink === true ? { linkedAtMs: deps.nowMs } : {}),
  };

  // If we used a legacy index, auto-migrate: update subscription hash metadata and create HMAC index
  if (usedLegacyIndex) {
    subscriptionUpdates.phoneHash = phoneHash;
    subscriptionUpdates.phoneHashAlgorithm = PHONE_HASH_ALGORITHM;
    subscriptionUpdates.phoneHashKeyVersion = PHONE_HASH_KEY_VERSION;
    subscriptionUpdates.phoneIndexId = hmacIndexId;

    // Create HMAC index in the same transaction
    tx.setDoc(`subscriptionPhoneIndex/${hmacIndexId}`, {
      phoneHash,
      subscriptionId: subscriptionId,
      status,
      updatedAtMs: deps.nowMs,
    });
    // Note: We intentionally KEEP the legacy index for the verification period
  }

  tx.updateDoc(`subscriptions/${subscriptionId}`, subscriptionUpdates);

  const log = auditLog(deps, {
    action: input.isBusinessLink === true ? 'SUBSCRIPTION_BUSINESS_LINKED' : 'SUBSCRIPTION_CLAIMED',
    actorUid: input.uid,
    actorRole: 'CUSTOMER',
    summary: input.isBusinessLink === true ? `Subscription ${subscriptionId} linked to business ${businessId}` : `Subscription ${subscriptionId} claimed`,
    targetSubscriptionId: subscriptionId,
    targetBusinessId: businessId,
    targetPhoneHash: phoneHash,
    changes: { fromStatus: subscription['status'], toStatus: status, ownerUid: input.uid, businessId, autoMigrated: usedLegacyIndex },
  });
  tx.setDoc(`adminAuditLogs/${log.id}`, log.data);

  // Also update the HMAC index status if we created it
  if (usedLegacyIndex) {
    tx.updateDoc(`subscriptionPhoneIndex/${hmacIndexId}`, { status, updatedAtMs: deps.nowMs });
  } else if (subscription['phoneHash']) {
    tx.updateDoc(`subscriptionPhoneIndex/${hmacIndexId}`, { status, updatedAtMs: deps.nowMs });
  }

  return { subscriptionId, status, businessId, alreadyClaimed: false };
}

/** Every lifecycle change appends history and an audit record; payments are never rewritten. */
export async function manageSubscriptionTx(tx: TxReader, input: ManageSubscriptionInput, deps: TxDeps) {
  const snapshot = await tx.getDoc(`subscriptions/${input.subscriptionId}`);
  if (!snapshot) fail('not-found', 'subscription not found');
  const current = snapshot.data;
  const result = applyLifecycleAction(
    {
      id: input.subscriptionId,
      planTier: String(current['planTier']),
      status: String(current['status']),
      startsAtMs: asNumber(current['startsAtMs']) ?? deps.nowMs,
      expiresAtMs: asNumber(current['expiresAtMs']) ?? deps.nowMs,
      history: Array.isArray(current['history']) ? current['history'] : [],
    },
    input,
    deps.nowMs,
  );
  const history = Array.isArray(current['history']) ? [...current['history'], result.historyEntry] : [result.historyEntry];
  tx.updateDoc(`subscriptions/${input.subscriptionId}`, {
    planTier: result.planTier,
    status: result.status,
    startsAtMs: result.startsAtMs,
    expiresAtMs: result.expiresAtMs,
    startsAt: new Date(result.startsAtMs).toISOString(),
    expiresAt: new Date(result.expiresAtMs).toISOString(),
    updatedAtMs: deps.nowMs,
    updatedAt: new Date(deps.nowMs).toISOString(),
    history,
  });
  const indexId = (current['phoneIndexId'] as string | undefined) ?? String(current['phoneHash']);
  if (current['phoneHash']) {
    tx.updateDoc(`subscriptionPhoneIndex/${indexId}`, { status: result.status, updatedAtMs: deps.nowMs });
  }
  const log = auditLog(deps, {
    action: AUDIT_ACTIONS[input.action] ?? 'SUBSCRIPTION_UPDATED',
    actorUid: input.actorUid,
    summary: `${input.action} on subscription ${input.subscriptionId}`,
    targetSubscriptionId: input.subscriptionId,
    targetBusinessId: asText(current['businessId']),
    changes: { ...result.historyEntry },
  });
  tx.setDoc(`adminAuditLogs/${log.id}`, log.data);
  return result;
}

/** Records a confirmed collection only. Historical payments are never edited here. */
export async function recordPaymentTx(tx: TxReader, input: RecordPaymentInput, deps: TxDeps) {
  const amount = validateMinorAmount(input.amountReceivedMinor, 'amountReceivedMinor');
  if (amount <= 0) fail('invalid-argument', 'a confirmed payment must be greater than zero');
  const currencyCode = parseCurrencyCode(input.currencyCode);
  const snapshot = await tx.getDoc(`subscriptions/${input.subscriptionId}`);
  if (!snapshot) fail('not-found', 'subscription not found');
  const existingCurrency = asText(snapshot.data['currencyCode']);
  if (existingCurrency && existingCurrency !== currencyCode) fail('failed-precondition', 'payment currency does not match the subscription');

  const id = deps.newId();
  const receivedAtMs = input.receivedAtMs !== undefined && input.receivedAtMs !== null
    ? (Number.isFinite(input.receivedAtMs) ? input.receivedAtMs : fail('invalid-argument', 'invalid receivedAtMs'))
    : deps.nowMs;
  tx.setDoc(`subscriptionPayments/${id}`, {
    id,
    subscriptionId: input.subscriptionId,
    phoneHash: snapshot.data['phoneHash'] ?? null,
    amountReceivedMinor: amount,
    currencyCode,
    paymentMethod: input.paymentMethod ?? null,
    paymentReference: input.paymentReference ?? null,
    note: input.note ?? null,
    receivedAtMs,
    receivedAt: new Date(receivedAtMs).toISOString(),
    recordedByAdminUid: input.actorUid,
    confirmed: true,
    status: 'CONFIRMED',
    createdAtMs: deps.nowMs,
    createdAt: new Date(deps.nowMs).toISOString(),
  });
  const log = auditLog(deps, {
    action: 'PAYMENT_RECORDED',
    actorUid: input.actorUid,
    summary: `Confirmed ${currencyCode} ${amount} payment for ${input.subscriptionId}`,
    targetSubscriptionId: input.subscriptionId,
    targetPaymentId: id,
    changes: { amountReceivedMinor: amount, currencyCode, receivedAtMs },
  });
  tx.setDoc(`adminAuditLogs/${log.id}`, log.data);
  return { paymentId: id };
}

/** Void/correction is append-only: the original payment document is never modified. */
export async function correctPaymentTx(tx: TxReader, input: CorrectPaymentInput, deps: TxDeps) {
  if (input.type !== 'VOID' && input.type !== 'ADJUSTMENT') fail('invalid-argument', 'unknown correction type');
  const snapshot = await tx.getDoc(`subscriptionPayments/${input.paymentId}`);
  if (!snapshot) fail('not-found', 'payment not found');
  const original = asNumber(snapshot.data['amountReceivedMinor']);
  if (original === null || original <= 0) fail('failed-precondition', 'payment has no confirmed amount');

  const existing = await tx.getDocs({
    collection: 'subscriptionPaymentCorrections',
    where: [{ field: 'paymentId', op: '==', value: input.paymentId }],
    limit: 10,
  });
  if (input.type === 'VOID' && existing.some((doc) => doc.data['type'] === 'VOID')) {
    fail('failed-precondition', 'payment is already voided');
  }
  const delta = input.type === 'VOID' ? -original : -validateMinorAmount(input.amountDeltaMinor, 'amountDeltaMinor');
  if (delta >= 0 || -delta > original) fail('invalid-argument', 'correction must reduce the payment amount');

  const id = deps.newId();
  tx.setDoc(`subscriptionPaymentCorrections/${id}`, {
    id,
    paymentId: input.paymentId,
    subscriptionId: snapshot.data['subscriptionId'] ?? null,
    type: input.type,
    amountDeltaMinor: delta,
    reason: input.reason ?? null,
    recordedByAdminUid: input.actorUid,
    createdAtMs: deps.nowMs,
    createdAt: new Date(deps.nowMs).toISOString(),
  });
  const log = auditLog(deps, {
    action: 'PAYMENT_CORRECTED',
    actorUid: input.actorUid,
    summary: `${input.type} correction on payment ${input.paymentId}`,
    targetPaymentId: input.paymentId,
    targetSubscriptionId: asText(snapshot.data['subscriptionId']),
    changes: { type: input.type, amountDeltaMinor: delta, reason: input.reason ?? null },
  });
  tx.setDoc(`adminAuditLogs/${log.id}`, log.data);
  return { correctionId: id, amountDeltaMinor: delta };
}
