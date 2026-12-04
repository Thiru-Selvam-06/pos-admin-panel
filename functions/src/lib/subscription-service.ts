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
import { createAdminNotification } from './notification-service';
import { assertPlanAccessibleForBusiness } from './plan-service';
import { db } from './firebase-admin';

/**
 * Compute subscription status dynamically
 */
export function computeStatus(sub: SubscriptionDoc): SubscriptionStatus {
  const now = Date.now();
  const expiresAt = new Date(sub.expiresAt).getTime();
  const trialEndsAt = sub.trialEndsAt ? new Date(sub.trialEndsAt).getTime() : null;

  // If trial period is active
  if (trialEndsAt && now < trialEndsAt) {
    return 'TRIAL';
  }

  // If subscription has expired
  if (now > expiresAt) {
    return 'FROZEN';
  }

  // If expiring within 7 days
  const daysUntilExpiry = (expiresAt - now) / (24 * 60 * 60 * 1000);
  if (daysUntilExpiry <= 7) {
    return 'EXPIRING';
  }

  // Active and paid
  return 'PAID';
}

/**
 * List subscriptions with pagination and filters
 */
export async function listSubscriptions(params: PaginationParams & FilterParams): Promise<ListResponse<SubscriptionDoc & { status: SubscriptionStatus }>> {
  const { limit = 50, cursor, status } = params;

  let query = db.collection('subscriptions').orderBy('createdAt', 'desc');

  // Apply pagination
  if (cursor) {
    const cursorDoc = await db.collection('subscriptions').doc(cursor).get();
    if (cursorDoc.exists) {
      query = query.startAfter(cursorDoc) as any;
    }
  }

  query = query.limit(limit + 1) as any;

  const snapshot = await query.get();
  let items = snapshot.docs.slice(0, limit).map(doc => {
    const data = doc.data() as SubscriptionDoc;
    return {
      ...data,
      id: doc.id,
      status: computeStatus(data),
    };
  });

  // Apply status filter (client-side since status is computed)
  if (status) {
    items = items.filter(item => item.status === status);
  }

  const hasMore = snapshot.docs.length > limit;
  const nextCursor = hasMore ? snapshot.docs[limit - 1].id : undefined;

  return { items, hasMore, cursor: nextCursor };
}

/**
 * Get subscription by business ID
 */
export async function getSubscription(businessId: string): Promise<(SubscriptionDoc & { status: SubscriptionStatus }) | null> {
  const doc = await db.collection('subscriptions').doc(businessId).get();
  
  if (!doc.exists) {
    return null;
  }

  const data = doc.data() as SubscriptionDoc;
  return {
    ...data,
    id: doc.id,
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

  const now = new Date().toISOString();
  const subscription: SubscriptionDoc = {
    id: businessId,
    businessId,
    planId,
    planVersion,
    startsAt: startsAt || now,
    expiresAt,
    trialEndsAt,
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  await db.collection('subscriptions').doc(businessId).set(subscription);

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.assign',
    resourceType: 'subscription',
    resourceId: businessId,
    after: subscription,
  });

  const bizName = (businessDoc.data()?.name as string) || businessId;
  await createAdminNotification({
    type: 'PLAN_ASSIGNED',
    title: `Plan assigned: ${planId}`,
    message: `${bizName} was assigned to ${planId} (v${planVersion}) until ${new Date(expiresAt).toLocaleDateString('en-IN')}.`,
    link: `/businesses/${businessId}`,
    actorEmail: adminEmail,
    metadata: { businessId, planId, planVersion },
  });

  return {
    ...subscription,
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

  await subRef.update(updates);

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

  await subRef.update(updates);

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

  await subRef.update(updates);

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
  const { planId, planVersion, extensionDays, note } = payload;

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
  let newExpiresAt = before.expiresAt;

  if (extensionDays && extensionDays > 0) {
    const baseMs = Math.max(now, new Date(before.expiresAt).getTime());
    newExpiresAt = new Date(baseMs + extensionDays * 24 * 60 * 60 * 1000).toISOString();
  }

  const updates = {
    planId,
    planVersion,
    expiresAt: newExpiresAt,
    updatedAt: new Date(now).toISOString(),
  };

  await subRef.update(updates);
  const after = { ...before, ...updates };

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'sub.change_plan',
    resourceType: 'subscription',
    resourceId: businessId,
    before,
    after,
    metadata: { planId, planVersion, extensionDays, note },
  });

  const bizSnap = await db.collection('businesses').doc(businessId).get();
  const bizName = (bizSnap.data()?.name as string) || businessId;
  await createAdminNotification({
    type: 'PLAN_CHANGED',
    title: `Plan changed: ${bizName}`,
    message: `Moved from ${before.planId} to ${planId} (v${planVersion}).`,
    link: `/businesses/${businessId}`,
    actorEmail: adminEmail,
    metadata: { businessId, fromPlan: before.planId, toPlan: planId, planVersion },
  });

  return {
    ...after,
    status: computeStatus(after),
  };
}
