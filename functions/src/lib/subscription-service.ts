import {
  SubscriptionDoc,
  SubscriptionStatus,
  AssignSubscriptionPayload,
  ChangeSubscriptionPlanPayload,
  RenewSubscriptionPayload,
  ListResponse,
  PaginationParams,
  FilterParams,
} from '../types';
import { writeAuditLog } from './audit-service';
import { toIsoString } from './business-service';
import { createAdminNotification } from './notification-service';
import { assertPlanAccessibleForBusiness } from './plan-service';
import { invalidateStatsCache } from './stats-cache';
import { FieldValue } from 'firebase-admin/firestore';
import { db } from './firebase-admin';
import { sendBusinessSyncPush } from './broadcast-push-service';
import { subscriptionRuleFields } from './subscription-rule-fields';

export async function ruleReadySubscription(value: SubscriptionDoc): Promise<Record<string, unknown>> {
  const plan = value.planId ? (await db.collection('plans').doc(value.planId).get()).data() : null;
  const version = plan?.versions?.find((item: any) => item.version === value.planVersion);
  const capabilities = version?.capabilities ?? plan?.capabilities;
  const fields: Record<string, unknown> = subscriptionRuleFields(value);
  if (capabilities && typeof capabilities === 'object') {
    fields.capabilities = Array.isArray(capabilities) ? capabilities : Object.keys(capabilities).filter(key => capabilities[key] === true);
  }
  if (version?.limits || plan?.limits) fields.limits = version?.limits || plan?.limits;
  return fields;
}

const BUILTIN_PLAN_NAMES: Record<string, string> = {
  MONTHLY: 'Monthly Plan',
  QUARTERLY: 'Quarterly Plan',
  YEARLY: 'Yearly Plan',
  FREE: 'Free Trial',
};

let cachedPlanNames: { map: Map<string, string>; expiresAtMs: number } | null = null;

async function getPlanNameMap(): Promise<Map<string, string>> {
  const now = Date.now();
  if (cachedPlanNames && now < cachedPlanNames.expiresAtMs) {
    return cachedPlanNames.map;
  }

  const map = new Map<string, string>(Object.entries(BUILTIN_PLAN_NAMES));
  try {
    const snap = await db.collection('plans').select('planId', 'name').get();
    for (const doc of snap.docs) {
      const d = doc.data() as any;
      const key = String(d.planId || doc.id);
      if (typeof d.name === 'string' && d.name.trim()) {
        map.set(key, d.name.trim());
      }
    }
    cachedPlanNames = { map, expiresAtMs: now + 30_000 };
  } catch {
    // Fallback to built-in names if plans query fails
  }
  return map;
}

export function buildUnassignedTrialSubscription(
  businessId: string,
  rawBiz: any,
): SubscriptionDoc & { status: SubscriptionStatus } {
  // Never start a fresh trial from login/ticket issue time. Keep the same
  // millisecond boundary for Firestore Timestamps and serialized exports.
  const raw = rawBiz?.createdAt;
  const seconds = raw?._seconds ?? raw?.seconds;
  const nanos = raw?._nanoseconds ?? raw?.nanoseconds ?? 0;
  const startMs = typeof raw?.toMillis === 'function' ? Math.floor(raw.toMillis())
    : Number.isSafeInteger(seconds) && Number.isInteger(nanos) && nanos >= 0 && nanos < 1e9
      ? seconds * 1000 + Math.floor(nanos / 1e6)
      : typeof raw === 'string' ? Date.parse(raw) : raw ?? rawBiz?.createdAtMs;
  const duration = 7 * 24 * 60 * 60 * 1000;
  const safeStartMs = Number.isSafeInteger(startMs) && startMs > 0 && startMs <= Date.now() ? startMs : 0;
  const createdIso = new Date(safeStartMs).toISOString();
  const updatedIso = toIsoString(rawBiz?.updatedAt ?? createdIso, rawBiz?.updatedAtMs);
  const trialEndsIso = new Date(safeStartMs + duration).toISOString();
  const planTier =
    typeof rawBiz?.planTier === 'string' && rawBiz.planTier.trim()
      ? rawBiz.planTier.trim()
      : 'FREE';

  return {
    id: businessId,
    businessId,
    planId: planTier,
    planName: 'Free Trial (No Plan Assigned)',
    planVersion: 1,
    startsAt: new Date(safeStartMs).toISOString(),
    expiresAt: trialEndsIso,
    trialEndsAt: trialEndsIso,
    status: Date.now() >= Date.parse(trialEndsIso) ? 'FROZEN' : 'TRIAL',
    isUnassignedTrial: true,
    createdAt: createdIso,
    updatedAt: updatedIso,
    createdBy: String(rawBiz?.ownerUserId || rawBiz?.ownerUid || 'system'),
  };
}

/** Keep rule enforcement aligned with the authoritative trial/subscription response. */
export function buildBusinessRulePolicy(businessId: string, business: any, subscription: SubscriptionDoc | null) {
  const value = subscription || buildUnassignedTrialSubscription(businessId, business);
  const expires = subscriptionRuleFields(value).expiresAtMs;
  if (typeof expires !== 'number' || !Number.isSafeInteger(expires)) throw new Error('Invalid subscription expiry');
  return {subscriptionEnforcementEnabled: true, subscriptionRequired: subscription !== null,
    subscriptionStatus: computeStatus(value), subscriptionExpiresAtMs: expires};
}

export async function ensureBusinessRulePolicy(businessId: string, forceTouchUpdatedAt = false): Promise<void> {
  const business = db.collection('businesses').doc(businessId);
  const subscription = db.collection('subscriptions').doc(businessId);
  await db.runTransaction(async tx => {
    const [biz, sub] = await tx.getAll(business, subscription);
    if (!biz.exists) throw new Error('Business not found');
    const raw = biz.data() as any;
    const policy = buildBusinessRulePolicy(businessId, raw, sub.exists ? sub.data() as SubscriptionDoc : null);
    if (forceTouchUpdatedAt || Object.entries(policy).some(([key, val]) => raw[key] !== val)) {
      tx.update(business, {
        ...policy,
        ...(forceTouchUpdatedAt && { updatedAt: FieldValue.serverTimestamp() }),
      });
    }
  });
}

/**
 * Compute subscription status dynamically
 */
export function computeStatus(sub: SubscriptionDoc): SubscriptionStatus {
  const now = Date.now();
  const startsAt = sub.startsAt ? new Date(sub.startsAt).getTime() : NaN;
  const expiresAt = new Date(sub.expiresAt).getTime();
  if (!Number.isFinite(expiresAt) || now >= expiresAt) return 'FROZEN';
  const trialEndsAt = sub.trialEndsAt ? new Date(sub.trialEndsAt).getTime() : null;

  // If subscription is scheduled for a future start time, keep inactive until startsAt
  if (Number.isFinite(startsAt) && now < startsAt) {
    return 'FROZEN';
  }

  // If trial period is active
  // If subscription has expired
  if (now >= expiresAt) {
    return 'FROZEN';
  }

  if (trialEndsAt && now < trialEndsAt) {
    return 'TRIAL';
  }

  // Standard 3-day EXPIRING window for normal plans; proportional last 25% window for short custom test schedules (< 6 days total)
  const threeDaysMs = 3 * 24 * 60 * 60 * 1000;
  const totalDurationMs = Number.isFinite(startsAt) ? expiresAt - startsAt : NaN;
  const expiringThresholdMs =
    Number.isFinite(totalDurationMs) && totalDurationMs > 0 && totalDurationMs < 6 * 24 * 60 * 60 * 1000
      ? Math.min(threeDaysMs, totalDurationMs * 0.25)
      : threeDaysMs;

  if (expiresAt - now <= expiringThresholdMs) {
    return 'EXPIRING';
  }

  // Active and paid
  return 'PAID';
}

/**
 * List subscriptions with pagination and filters.
 * Includes businesses without an explicit subscription doc as TRIAL entries.
 */
export async function listSubscriptions(
  params: PaginationParams & FilterParams,
): Promise<ListResponse<SubscriptionDoc & { status: SubscriptionStatus }>> {
  const { limit = 50, cursor, status } = params;
  const planNames = await getPlanNameMap();

  if (cursor) {
    let query = db.collection('subscriptions').orderBy('createdAt', 'desc');
    const cursorDoc = await db.collection('subscriptions').doc(cursor).get();
    if (cursorDoc.exists) {
      query = query.startAfter(cursorDoc) as any;
    }
    query = query.limit(limit + 1) as any;

    const snapshot = await query.get();
    let items = snapshot.docs.slice(0, limit).map((doc) => {
      const data = doc.data() as SubscriptionDoc;
      return {
        ...data,
        id: doc.id,
        planName: data.planName || planNames.get(data.planId) || data.planId,
        isUnassignedTrial: false,
        status: computeStatus(data),
      };
    });

    if (status) {
      items = items.filter((item) => item.status === status);
    }

    const hasMore = snapshot.docs.length > limit;
    const nextCursor = hasMore ? snapshot.docs[limit - 1].id : undefined;
    return { items, hasMore, cursor: nextCursor };
  }

  const [subSnap, bizSnap] = await Promise.all([
    db.collection('subscriptions').orderBy('createdAt', 'desc').get(),
    !status || status === 'TRIAL'
      ? db.collection('businesses').get()
      : Promise.resolve(null),
  ]);

  const existingIds = new Set<string>();
  const realSubs: (SubscriptionDoc & { status: SubscriptionStatus })[] = subSnap.docs.map((doc) => {
    const data = doc.data() as SubscriptionDoc;
    existingIds.add(doc.id);
    return {
      ...data,
      id: doc.id,
      planName: data.planName || planNames.get(data.planId) || data.planId,
      isUnassignedTrial: false,
      status: computeStatus(data),
    };
  });

  const unassignedTrials: (SubscriptionDoc & { status: SubscriptionStatus })[] = [];
  if (bizSnap) {
    for (const bizDoc of bizSnap.docs) {
      if (existingIds.has(bizDoc.id)) continue;
      const raw = bizDoc.data() as any;
      if (raw?.status === 'ARCHIVED') continue;
      unassignedTrials.push(buildUnassignedTrialSubscription(bizDoc.id, raw));
    }
  }

  let combined = [...realSubs, ...unassignedTrials].sort(
    (a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime(),
  );

  if (status) {
    combined = combined.filter((item) => item.status === status);
  }

  const items = combined.slice(0, limit);
  const hasMore = realSubs.length > limit;
  const nextCursor = hasMore && subSnap.docs[limit - 1] ? subSnap.docs[limit - 1].id : undefined;

  return { items, hasMore, cursor: nextCursor };
}

/**
 * Get subscription by business ID (falls back to virtual TRIAL if business has no subscription doc yet)
 */
export async function getSubscription(businessId: string): Promise<(SubscriptionDoc & { status: SubscriptionStatus }) | null> {
  const [doc, planNames] = await Promise.all([
    db.collection('subscriptions').doc(businessId).get(),
    getPlanNameMap(),
  ]);

  if (!doc.exists) {
    const bizDoc = await db.collection('businesses').doc(businessId).get();
    if (!bizDoc.exists) {
      return null;
    }
    const raw = bizDoc.data() as any;
    if (raw?.status === 'ARCHIVED') {
      return null;
    }
    return buildUnassignedTrialSubscription(bizDoc.id, raw);
  }

  const data = doc.data() as SubscriptionDoc;
  return {
    ...data,
    id: doc.id,
    planName: data.planName || planNames.get(data.planId) || data.planId,
    isUnassignedTrial: false,
    status: computeStatus(data),
  };
}

/**
 * Assign subscription to a business
 */
export async function assignSubscription(
  payload: AssignSubscriptionPayload,
  adminUid: string,
  adminEmail: string
): Promise<SubscriptionDoc & { status: SubscriptionStatus }> {
  const { businessId, planId, planVersion, startsAt, expiresAt, trialEndsAt } = payload;

  // Validate
  if (!businessId || !planId || !planVersion || !expiresAt) {
    throw new Error('businessId, planId, planVersion, and expiresAt are required');
  }

  // Check if business exists
  const businessDoc = await db.collection('businesses').doc(businessId).get();
  if (!businessDoc.exists) {
    throw new Error('Business not found');
  }

  // Check if subscription already exists
  const existingDoc = await db.collection('subscriptions').doc(businessId).get();
  if (existingDoc.exists) {
    throw new Error('Subscription already exists for this business');
  }

  // Enforce plan availability & exclusivity
  await assertPlanAccessibleForBusiness(planId, businessId);

  const planNames = await getPlanNameMap();
  const planName = planNames.get(planId) || planId;

  const effectiveStart = startsAt || new Date().toISOString();
  const startMs = new Date(effectiveStart).getTime();
  const expiresMs = new Date(expiresAt).getTime();
  if (!Number.isFinite(startMs) || !Number.isFinite(expiresMs) || expiresMs <= startMs) {
    throw new Error('expiresAt must be a valid timestamp strictly after startsAt');
  }

  const now = new Date().toISOString();
  const subscription: SubscriptionDoc = {
    id: businessId,
    businessId,
    planId,
    planName,
    planVersion,
    startsAt: new Date(startMs).toISOString(),
    expiresAt: new Date(expiresMs).toISOString(),
    trialEndsAt,
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  await db.collection('subscriptions').doc(businessId).set({...subscription, ...await ruleReadySubscription(subscription)});
  await ensureBusinessRulePolicy(businessId, true);
  invalidateStatsCache();
  void sendBusinessSyncPush(businessId, 'subscription_assigned');

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.assign',
    resourceType: 'subscription',
    resourceId: businessId,
    after: subscription,
  });

  const bizRaw = businessDoc.data() as any;
  const bizName = bizRaw?.displayName || bizRaw?.name || bizRaw?.businessPhone || businessId;
  await createAdminNotification({
    type: 'PLAN_ASSIGNED',
    title: `Plan assigned: ${planName}`,
    message: `${bizName} was assigned to ${planName} (${planId} v${planVersion}) until ${new Date(expiresAt).toLocaleDateString('en-IN')}.`,
    link: `/businesses/${businessId}`,
    actorEmail: adminEmail,
    metadata: { businessId, planId, planName, planVersion },
  });

  return {
    ...subscription,
    isUnassignedTrial: false,
    status: computeStatus(subscription),
  };
}

/**
 * Suspend subscription
 */
export async function suspendSubscription(
  businessId: string,
  adminUid: string,
  adminEmail: string
): Promise<SubscriptionDoc & { status: SubscriptionStatus }> {
  const subRef = db.collection('subscriptions').doc(businessId);
  const doc = await subRef.get();

  if (!doc.exists) {
    throw new Error('Subscription not found');
  }

  const before = doc.data() as SubscriptionDoc;
  const now = new Date().toISOString();

  const updates = {
    expiresAt: now, // Set expiry to now = immediate suspension
    updatedAt: now,
  };

  await subRef.update({...updates, ...await ruleReadySubscription({...before, ...updates})});
  await ensureBusinessRulePolicy(businessId, true);
  invalidateStatsCache();

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.suspend',
    resourceType: 'subscription',
    resourceId: businessId,
    before,
    after,
  });

  void sendBusinessSyncPush(businessId, 'subscription_suspended');
  return {
    ...after,
    status: 'FROZEN',
  };
}

/**
 * Resume subscription
 */
export async function resumeSubscription(
  businessId: string,
  extensionDays: number,
  adminUid: string,
  adminEmail: string
): Promise<SubscriptionDoc & { status: SubscriptionStatus }> {
  const subRef = db.collection('subscriptions').doc(businessId);
  const doc = await subRef.get();

  if (!doc.exists) {
    throw new Error('Subscription not found');
  }

  const before = doc.data() as SubscriptionDoc;
  const now = Date.now();
  const newExpiry = new Date(now + extensionDays * 24 * 60 * 60 * 1000).toISOString();

  const updates = {
    expiresAt: newExpiry,
    updatedAt: new Date().toISOString(),
  };

  await subRef.update({...updates, ...await ruleReadySubscription({...before, ...updates})});
  await ensureBusinessRulePolicy(businessId, true);
  invalidateStatsCache();

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.resume',
    resourceType: 'subscription',
    resourceId: businessId,
    before,
    after,
    metadata: {
      extensionDays,
    },
  });

  void sendBusinessSyncPush(businessId, 'subscription_resumed');
  return {
    ...after,
    status: computeStatus(after),
  };
}

/**
 * Manual renewal - extend expiry date
 */
export async function renewSubscription(
  businessId: string,
  payload: RenewSubscriptionPayload,
  adminUid: string,
  adminEmail: string
): Promise<SubscriptionDoc & { status: SubscriptionStatus }> {
  const { extensionDays, note } = payload;

  if (!extensionDays || extensionDays <= 0) {
    throw new Error('extensionDays must be positive');
  }

  const subRef = db.collection('subscriptions').doc(businessId);
  const doc = await subRef.get();

  if (!doc.exists) {
    throw new Error('Subscription not found');
  }

  const before = doc.data() as SubscriptionDoc;
  const currentExpiry = new Date(before.expiresAt).getTime();
  const baseTime = Math.max(Date.now(), Number.isFinite(currentExpiry) ? currentExpiry : Date.now());
  const newExpiry = new Date(baseTime + extensionDays * 24 * 60 * 60 * 1000).toISOString();

  const updates = {
    expiresAt: newExpiry,
    updatedAt: new Date().toISOString(),
  };

  await subRef.update({...updates, ...await ruleReadySubscription({...before, ...updates})});
  await ensureBusinessRulePolicy(businessId, true);
  invalidateStatsCache();

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.renew',
    resourceType: 'subscription',
    resourceId: businessId,
    before,
    after,
    metadata: {
      extensionDays,
      note,
    },
  });

  void sendBusinessSyncPush(businessId, 'subscription_renewed');
  return {
    ...after,
    status: computeStatus(after),
  };
}

/**
 * Change subscription plan (upgrade/downgrade) with optional expiry extension
 */
export async function changeSubscriptionPlan(
  businessId: string,
  payload: ChangeSubscriptionPlanPayload,
  adminUid: string,
  adminEmail: string,
): Promise<SubscriptionDoc & { status: SubscriptionStatus }> {
  const { planId, planVersion, startsAt, expiresAt, extensionDays, note } = payload;

  if (!planId || !planVersion) {
    throw new Error('planId and planVersion are required');
  }

  await assertPlanAccessibleForBusiness(planId, businessId);

  const subRef = db.collection('subscriptions').doc(businessId);
  const doc = await subRef.get();
  if (!doc.exists) {
    throw new Error('Subscription not found');
  }

  const before = doc.data() as SubscriptionDoc;
  const now = Date.now();
  let newStartsAt = before.startsAt;
  let newExpiresAt = before.expiresAt;

  if (expiresAt) {
    const startMs = startsAt ? new Date(startsAt).getTime() : now;
    const expMs = new Date(expiresAt).getTime();
    if (!Number.isFinite(startMs) || !Number.isFinite(expMs) || expMs <= startMs) {
      throw new Error('expiresAt must be a valid timestamp strictly after startsAt');
    }
    newStartsAt = new Date(startMs).toISOString();
    newExpiresAt = new Date(expMs).toISOString();
  } else if (extensionDays && extensionDays > 0) {
    const baseMs = Math.max(now, new Date(before.expiresAt).getTime());
    newExpiresAt = new Date(baseMs + extensionDays * 24 * 60 * 60 * 1000).toISOString();
  }

  const planNames = await getPlanNameMap();
  const planName = planNames.get(planId) || planId;

  const updates = {
    planId,
    planName,
    planVersion,
    startsAt: newStartsAt,
    expiresAt: newExpiresAt,
    updatedAt: new Date(now).toISOString(),
  };

  await subRef.update({...updates, ...await ruleReadySubscription({...before, ...updates})});
  await ensureBusinessRulePolicy(businessId, true);
  invalidateStatsCache();
  const after = { ...before, ...updates };

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.change_plan',
    resourceType: 'subscription',
    resourceId: businessId,
    before,
    after,
    metadata: { planId, planName, planVersion, extensionDays, note },
  });

  const bizSnap = await db.collection('businesses').doc(businessId).get();
  const bizRaw = bizSnap.data() as any;
  const bizName = bizRaw?.displayName || bizRaw?.name || bizRaw?.businessPhone || businessId;
  await createAdminNotification({
    type: 'PLAN_CHANGED',
    title: `Plan changed: ${bizName}`,
    message: `Moved from ${before.planName || before.planId} to ${planName} (${planId} v${planVersion}).`,
    link: `/businesses/${businessId}`,
    actorEmail: adminEmail,
    metadata: { businessId, fromPlan: before.planId, toPlan: planId, planName, planVersion },
  });

  void sendBusinessSyncPush(businessId, 'subscription_plan_changed');
  return {
    ...after,
    isUnassignedTrial: false,
    status: computeStatus(after),
  };
}
