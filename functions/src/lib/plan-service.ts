import { PlanDoc, PlanVersionDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { createAdminNotification } from './notification-service';
import { computeStatus } from './subscription-service';
import { db } from './firebase-admin';

const DEFAULT_CATALOG = {
  version: '1.0.0',
  groups: [
    {
      id: 'core',
      label: 'Core POS',
      capabilities: [
        { key: 'pos.billing', label: 'Billing & Invoices', type: 'boolean', defaultValue: true },
        { key: 'pos.offline', label: 'Offline Sync', type: 'boolean', defaultValue: true },
        { key: 'pos.reports', label: 'Analytics & GST Reports', type: 'boolean', defaultValue: false },
        { key: 'pos.multiOutlet', label: 'Multi-Outlet Management', type: 'boolean', defaultValue: false },
      ],
    },
    {
      id: 'deferred',
      label: 'Deferred / Future Modules',
      capabilities: [
        { key: 'pos.loyalty', label: 'Customer Loyalty', type: 'boolean', defaultValue: false },
        { key: 'pos.apiAccess', label: 'External API Access', type: 'boolean', defaultValue: false },
      ],
    },
  ],
};

function normalizePlan(id: string, data: any): PlanDoc {
  return {
    id,
    ...data,
    visibility: data.visibility === 'EXCLUSIVE' ? 'EXCLUSIVE' : 'PUBLIC',
    exclusiveBusinessIds: Array.isArray(data.exclusiveBusinessIds) ? data.exclusiveBusinessIds : [],
  } as PlanDoc;
}

export async function listPlans(): Promise<PlanDoc[]> {
  const snapshot = await db.collection('plans').orderBy('createdAt', 'desc').get();
  const plans = snapshot.docs.map((doc) => normalizePlan(doc.id, doc.data()));
  
  // Fetch active subscription counts for all plans in parallel
  const countsPromises = plans.map(async (plan) => {
    const subsSnap = await db.collection('subscriptions').where('planId', '==', plan.planId).get();
    const activeCount = subsSnap.docs.filter((doc) => computeStatus(doc.data() as any) !== 'FROZEN').length;
    return { planId: plan.planId, activeCount };
  });
  
  const counts = await Promise.all(countsPromises);
  const countMap = Object.fromEntries(counts.map((c) => [c.planId, c.activeCount]));
  
  // Add activeSubscriptionCount to each plan
  return plans.map((plan) => ({
    ...plan,
    activeSubscriptionCount: countMap[plan.planId] || 0,
  } as any));
}

export async function getPlan(planId: string): Promise<PlanDoc | null> {
  const doc = await db.collection('plans').doc(planId).get();
  if (!doc.exists) return null;
  return normalizePlan(doc.id, doc.data());
}

export async function assertPlanAccessibleForBusiness(
  planId: string,
  businessId: string,
): Promise<void> {
  const plan = await getPlan(planId);
  if (!plan) return; // Built-in preset plans (MONTHLY/QUARTERLY/YEARLY) without catalog doc are public
  if (plan.status === 'DEPRECATED') {
    throw new Error(`Plan "${planId}" is deprecated`);
  }
  if (plan.visibility === 'EXCLUSIVE' && !plan.exclusiveBusinessIds.includes(businessId)) {
    throw new Error(`Plan "${planId}" is exclusive and not enabled for business "${businessId}"`);
  }
}

export async function createPlan(
  payload: {
    planId: string;
    name: string;
    description: string;
    currency?: string;
    billingCycleDays?: number;
    priceMinor?: number;
    features?: string[];
    visibility?: 'PUBLIC' | 'EXCLUSIVE';
    exclusiveBusinessIds?: string[];
    scheduledStartAt?: string | null;
    scheduledEndAt?: string | null;
    durationMinutes?: number | null;
    version: Partial<PlanVersionDoc> & {
      version: number;
      limits: { businessLimit: number; deviceLimit: number; userLimit: number };
      priceDisplay: string;
    };
  },
  adminUid: string,
  adminEmail: string,
): Promise<PlanDoc> {
  const planId = payload.planId?.trim().toUpperCase();
  if (!planId || !/^[A-Z0-9_-]{2,40}$/.test(planId)) {
    throw new Error('planId must be 2-40 uppercase alphanumeric characters, hyphens, or underscores');
  }
  if (!payload.name?.trim()) {
    throw new Error('Plan name is required');
  }

  const existing = await db.collection('plans').doc(planId).get();
  if (existing.exists) {
    throw new Error(`Plan "${planId}" already exists`);
  }

  const now = new Date().toISOString();
  const billingCycleDays = payload.billingCycleDays ?? payload.version.billingCycleDays ?? 30;
  const priceMinor = payload.priceMinor ?? payload.version.priceMinor ?? 0;
  const visibility = payload.visibility === 'EXCLUSIVE' ? 'EXCLUSIVE' : 'PUBLIC';
  const exclusiveBusinessIds = Array.isArray(payload.exclusiveBusinessIds)
    ? Array.from(new Set(payload.exclusiveBusinessIds.map((id) => id.trim()).filter(Boolean)))
    : [];

  let scheduledStartAt: string | null = null;
  let scheduledEndAt: string | null = null;
  let durationMinutes: number | null =
    payload.durationMinutes !== undefined && payload.durationMinutes !== null && Number(payload.durationMinutes) > 0
      ? Math.round(Number(payload.durationMinutes))
      : null;

  if (payload.scheduledStartAt || payload.scheduledEndAt) {
    if (!payload.scheduledStartAt || !payload.scheduledEndAt) {
      throw new Error('Both start date/time and end date/time must be specified when setting a custom schedule');
    }
    const startMs = new Date(payload.scheduledStartAt).getTime();
    const endMs = new Date(payload.scheduledEndAt).getTime();
    if (!Number.isFinite(startMs) || !Number.isFinite(endMs)) {
      throw new Error('Invalid scheduled start or end date/time');
    }
    if (endMs <= startMs) {
      throw new Error('Plan scheduled end time must be after start time');
    }
    scheduledStartAt = new Date(startMs).toISOString();
    scheduledEndAt = new Date(endMs).toISOString();
    durationMinutes = Math.max(1, Math.round((endMs - startMs) / 60_000));
  }

  const initialVersion: PlanVersionDoc = {
    version: payload.version.version || 1,
    capabilities: payload.version.capabilities || {},
    limits: payload.version.limits || { businessLimit: 1, deviceLimit: 1, userLimit: 1 },
    priceMinor,
    priceDisplay: payload.version.priceDisplay || '₹0',
    billingCycleDays,
    status: 'PUBLISHED',
    createdAt: payload.version.createdAt || now,
    publishedAt: now,
    deprecatedAt: null,
  };

  const plan: PlanDoc = {
    id: planId,
    planId,
    name: payload.name.trim(),
    description: payload.description?.trim() || '',
    currency: (payload.currency || 'INR').toUpperCase(),
    billingCycleDays,
    priceMinor,
    currentVersion: initialVersion.version,
    versions: [initialVersion],
    features: payload.features || [],
    visibility,
    exclusiveBusinessIds,
    ...(scheduledStartAt ? { scheduledStartAt } : {}),
    ...(scheduledEndAt ? { scheduledEndAt } : {}),
    ...(durationMinutes !== null ? { durationMinutes } : {}),
    status: 'ACTIVE',
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  await db.collection('plans').doc(planId).set(plan);

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.create',
    resourceType: 'plan',
    resourceId: planId,
    after: plan,
  });

  await createAdminNotification({
    type: 'PLAN_CREATED',
    title: `New plan created: ${plan.name}`,
    message: `Plan ${planId} (${initialVersion.priceDisplay} / ${billingCycleDays}d, ${visibility}) was created by ${adminEmail}.`,
    link: '/plan-editor',
    actorEmail: adminEmail,
    metadata: { planId, visibility, billingCycleDays },
  });

  return plan;
}

export async function updatePlan(
  planId: string,
  payload: {
    name?: string;
    description?: string;
    currency?: string;
    billingCycleDays?: number;
    priceMinor?: number;
    features?: string[];
    visibility?: 'PUBLIC' | 'EXCLUSIVE';
    exclusiveBusinessIds?: string[];
    scheduledStartAt?: string | null;
    scheduledEndAt?: string | null;
    durationMinutes?: number | null;
    status?: 'ACTIVE' | 'DEPRECATED';
  },
  adminUid: string,
  adminEmail: string,
): Promise<PlanDoc> {
  const planRef = db.collection('plans').doc(planId);
  const snap = await planRef.get();
  if (!snap.exists) {
    throw new Error('Plan not found');
  }

  const before = normalizePlan(snap.id, snap.data());
  const now = new Date().toISOString();

  let scheduledStartAt = before.scheduledStartAt ?? null;
  let scheduledEndAt = before.scheduledEndAt ?? null;
  let durationMinutes = before.durationMinutes ?? null;

  if (payload.scheduledStartAt === null || payload.scheduledEndAt === null) {
    scheduledStartAt = null;
    scheduledEndAt = null;
    durationMinutes = payload.durationMinutes ?? null;
  } else if (payload.scheduledStartAt !== undefined || payload.scheduledEndAt !== undefined) {
    const rawStart = payload.scheduledStartAt ?? before.scheduledStartAt;
    const rawEnd = payload.scheduledEndAt ?? before.scheduledEndAt;
    if (!rawStart || !rawEnd) {
      throw new Error('Both start date/time and end date/time must be specified when setting a custom schedule');
    }
    const startMs = new Date(rawStart).getTime();
    const endMs = new Date(rawEnd).getTime();
    if (!Number.isFinite(startMs) || !Number.isFinite(endMs)) {
      throw new Error('Invalid scheduled start or end date/time');
    }
    if (endMs <= startMs) {
      throw new Error('Plan scheduled end time must be after start time');
    }
    scheduledStartAt = new Date(startMs).toISOString();
    scheduledEndAt = new Date(endMs).toISOString();
    durationMinutes = Math.max(1, Math.round((endMs - startMs) / 60_000));
  } else if (payload.durationMinutes !== undefined) {
    durationMinutes =
      payload.durationMinutes !== null && Number(payload.durationMinutes) > 0
        ? Math.round(Number(payload.durationMinutes))
        : null;
  }

  const updated: PlanDoc = {
    ...before,
    name: payload.name !== undefined ? payload.name.trim() : before.name,
    description: payload.description !== undefined ? payload.description.trim() : before.description,
    currency: payload.currency !== undefined ? payload.currency.trim().toUpperCase() : before.currency,
    billingCycleDays:
      payload.billingCycleDays !== undefined ? Number(payload.billingCycleDays) : before.billingCycleDays,
    priceMinor: payload.priceMinor !== undefined ? Number(payload.priceMinor) : before.priceMinor,
    features: payload.features !== undefined ? payload.features : before.features,
    visibility: payload.visibility !== undefined ? payload.visibility : before.visibility,
    exclusiveBusinessIds:
      payload.exclusiveBusinessIds !== undefined
        ? Array.from(new Set(payload.exclusiveBusinessIds.map((id) => id.trim()).filter(Boolean)))
        : before.exclusiveBusinessIds,
    scheduledStartAt,
    scheduledEndAt,
    durationMinutes,
    status: payload.status !== undefined ? payload.status : before.status,
    updatedAt: now,
  };

  if (!updated.name) {
    throw new Error('Plan name cannot be empty');
  }

  await planRef.update({
    name: updated.name,
    description: updated.description,
    currency: updated.currency,
    billingCycleDays: updated.billingCycleDays,
    priceMinor: updated.priceMinor,
    features: updated.features,
    visibility: updated.visibility,
    exclusiveBusinessIds: updated.exclusiveBusinessIds,
    scheduledStartAt,
    scheduledEndAt,
    durationMinutes,
    status: updated.status,
    updatedAt: updated.updatedAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.update',
    resourceType: 'plan',
    resourceId: planId,
    before,
    after: updated,
  });

  return updated;
}

export async function createPlanVersion(
  planId: string,
  versionInput: Partial<PlanVersionDoc> & {
    version: number;
    limits: { businessLimit: number; deviceLimit: number; userLimit: number };
    priceDisplay: string;
  },
  adminUid: string,
  adminEmail: string,
): Promise<PlanDoc> {
  const planRef = db.collection('plans').doc(planId);
  const snap = await planRef.get();
  if (!snap.exists) {
    throw new Error('Plan not found');
  }

  const before = normalizePlan(snap.id, snap.data());
  const versions = Array.isArray(before.versions) ? [...before.versions] : [];

  if (versions.some((v) => v.version === versionInput.version)) {
    throw new Error(`Version ${versionInput.version} already exists on plan ${planId}`);
  }

  const now = new Date().toISOString();
  const newVersion: PlanVersionDoc = {
    version: versionInput.version,
    capabilities: versionInput.capabilities || {},
    limits: versionInput.limits || { businessLimit: 1, deviceLimit: 1, userLimit: 1 },
    priceMinor: versionInput.priceMinor ?? before.priceMinor ?? 0,
    priceDisplay: versionInput.priceDisplay || '₹0',
    billingCycleDays: versionInput.billingCycleDays ?? before.billingCycleDays ?? 30,
    status: versionInput.status === 'DRAFT' ? 'DRAFT' : 'PUBLISHED',
    createdAt: versionInput.createdAt || now,
    publishedAt: versionInput.status === 'DRAFT' ? undefined : now,
    deprecatedAt: null,
  };

  versions.push(newVersion);
  const updated: PlanDoc = {
    ...before,
    currentVersion:
      newVersion.status === 'PUBLISHED'
        ? Math.max(before.currentVersion || 1, newVersion.version)
        : before.currentVersion,
    versions,
    updatedAt: now,
  };

  await planRef.update({
    currentVersion: updated.currentVersion,
    versions: updated.versions,
    updatedAt: updated.updatedAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.version.create',
    resourceType: 'plan',
    resourceId: planId,
    before,
    after: updated,
    metadata: { version: newVersion.version },
  });

  return updated;
}

export async function updatePlanVersion(
  planId: string,
  versionNumber: number,
  updates: Partial<PlanVersionDoc>,
  adminUid: string,
  adminEmail: string,
): Promise<PlanDoc> {
  const planRef = db.collection('plans').doc(planId);
  const snap = await planRef.get();
  if (!snap.exists) {
    throw new Error('Plan not found');
  }

  const before = normalizePlan(snap.id, snap.data());
  const now = new Date().toISOString();
  let found = false;

  const versions = (before.versions || []).map((v) => {
    if (v.version === versionNumber) {
      found = true;
      return {
        ...v,
        capabilities: updates.capabilities ?? v.capabilities,
        limits: updates.limits ?? v.limits,
        priceMinor: updates.priceMinor ?? v.priceMinor,
        priceDisplay: updates.priceDisplay ?? v.priceDisplay,
        billingCycleDays: updates.billingCycleDays ?? v.billingCycleDays,
      };
    }
    return v;
  });

  if (!found) {
    throw new Error(`Version ${versionNumber} not found`);
  }

  const updated: PlanDoc = {
    ...before,
    versions,
    updatedAt: now,
  };

  await planRef.update({
    versions: updated.versions,
    updatedAt: updated.updatedAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.version.update',
    resourceType: 'plan',
    resourceId: planId,
    before,
    after: updated,
    metadata: { version: versionNumber },
  });

  return updated;
}

export async function publishPlanVersion(
  planId: string,
  versionNumber: number,
  adminUid: string,
  adminEmail: string,
): Promise<PlanDoc> {
  const planRef = db.collection('plans').doc(planId);
  const snap = await planRef.get();
  if (!snap.exists) {
    throw new Error('Plan not found');
  }

  const before = normalizePlan(snap.id, snap.data());
  const now = new Date().toISOString();
  let found = false;

  const versions = (before.versions || []).map((v) => {
    if (v.version === versionNumber) {
      found = true;
      return { ...v, status: 'PUBLISHED' as const, publishedAt: now, deprecatedAt: null };
    }
    return v;
  });

  if (!found) {
    throw new Error(`Version ${versionNumber} not found`);
  }

  const updated: PlanDoc = {
    ...before,
    currentVersion: versionNumber,
    versions,
    status: 'ACTIVE',
    updatedAt: now,
  };

  await planRef.update({
    currentVersion: updated.currentVersion,
    versions: updated.versions,
    status: updated.status,
    updatedAt: updated.updatedAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.version.publish',
    resourceType: 'plan',
    resourceId: planId,
    before,
    after: updated,
    metadata: { version: versionNumber },
  });

  await createAdminNotification({
    type: 'PLAN_PUBLISHED',
    title: `Plan version published: ${planId} v${versionNumber}`,
    message: `${before.name} v${versionNumber} is now live and ready for assignment.`,
    link: '/plan-editor',
    actorEmail: adminEmail,
    metadata: { planId, version: versionNumber },
  });

  return updated;
}

export async function rolloutPlanVersion(
  planId: string,
  versionNumber: number,
  adminUid: string,
  adminEmail: string,
): Promise<{ updatedCount: number }> {
  const plan = await getPlan(planId);
  if (!plan) {
    throw new Error('Plan not found');
  }
  const targetVersion = (plan.versions || []).find((v) => v.version === versionNumber);
  if (!targetVersion || targetVersion.status === 'DEPRECATED') {
    throw new Error(`Version ${versionNumber} is missing or deprecated`);
  }

  const subsSnap = await db.collection('subscriptions').where('planId', '==', planId).get();
  const docsToUpdate = subsSnap.docs.filter((d) => Number(d.data().planVersion) !== versionNumber);
  const now = new Date().toISOString();

  const CHUNK_SIZE = 50;
  for (let i = 0; i < docsToUpdate.length; i += CHUNK_SIZE) {
    const chunk = docsToUpdate.slice(i, i + CHUNK_SIZE);
    const batch = db.batch();
    for (const d of chunk) {
      batch.update(d.ref, { planVersion: versionNumber, updatedAt: now });
    }
    await batch.commit();
  }

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.version.rollout',
    resourceType: 'plan',
    resourceId: planId,
    metadata: { version: versionNumber, updatedCount: docsToUpdate.length },
  });

  return { updatedCount: docsToUpdate.length };
}

export async function deprecatePlanVersion(
  planId: string,
  versionNumber: number,
  adminUid: string,
  adminEmail: string,
): Promise<PlanDoc> {
  const planRef = db.collection('plans').doc(planId);
  const snap = await planRef.get();
  if (!snap.exists) {
    throw new Error('Plan not found');
  }

  const before = normalizePlan(snap.id, snap.data());
  const now = new Date().toISOString();
  let found = false;

  const versions = (before.versions || []).map((v) => {
    if (v.version === versionNumber) {
      found = true;
      return { ...v, status: 'DEPRECATED' as const, deprecatedAt: now };
    }
    return v;
  });

  if (!found) {
    throw new Error(`Version ${versionNumber} not found`);
  }

  const allDeprecated = versions.every((v) => v.status === 'DEPRECATED');
  const updated: PlanDoc = {
    ...before,
    versions,
    status: allDeprecated ? 'DEPRECATED' : before.status,
    updatedAt: now,
  };

  await planRef.update({
    versions: updated.versions,
    status: updated.status,
    updatedAt: updated.updatedAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.version.deprecate',
    resourceType: 'plan',
    resourceId: planId,
    before,
    after: updated,
    metadata: { version: versionNumber },
  });

  return updated;
}

export async function getEntitlementCatalog(): Promise<Record<string, any>> {
  const doc = await db.collection('platformConfig').doc('entitlementCatalog').get();
  if (!doc.exists) {
    return DEFAULT_CATALOG;
  }
  return doc.data() as Record<string, any>;
}

export async function updateEntitlementCatalog(
  catalog: Record<string, any>,
  adminUid: string,
  adminEmail: string,
): Promise<Record<string, any>> {
  const ref = db.collection('platformConfig').doc('entitlementCatalog');
  const prev = await ref.get();
  const next = {
    ...catalog,
    updatedAt: new Date().toISOString(),
    updatedBy: adminUid,
  };

  await ref.set(next);

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'config.catalog.update',
    resourceType: 'config',
    resourceId: 'entitlementCatalog',
    before: prev.exists ? prev.data() : undefined,
    after: next,
  });

  return next;
}

export async function deletePlan(
  planId: string,
  adminUid: string,
  adminEmail: string,
): Promise<void> {
  const planRef = db.collection('plans').doc(planId);
  const snap = await planRef.get();
  if (!snap.exists) {
    throw new Error('Plan not found');
  }

  const plan = normalizePlan(snap.id, snap.data());

  // Check if plan has active/trial/expiring subscriptions (status is computed dynamically)
  const subsSnap = await db.collection('subscriptions').where('planId', '==', planId).get();
  const activeCount = subsSnap.docs.filter((doc) => computeStatus(doc.data() as any) !== 'FROZEN').length;

  if (activeCount > 0) {
    throw new Error(
      `Cannot delete plan "${planId}": ${activeCount} active subscription(s) exist. Please change or suspend them first.`,
    );
  }

  // Delete the plan
  await planRef.delete();

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'plan.delete',
    resourceType: 'plan',
    resourceId: planId,
    before: plan,
  });

  // Create notification
  await createAdminNotification({
    type: 'PLAN_DELETED',
    title: `Plan deleted: ${plan.name}`,
    message: `Plan ${planId} was permanently deleted by ${adminEmail}.`,
    link: '/plan-editor',
    actorEmail: adminEmail,
    metadata: { planId },
  });
}
