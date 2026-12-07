import {
  BusinessAccessOverrides,
  BusinessDoc,
  CreateBusinessPayload,
  UpdateBusinessPayload,
  TransferBusinessPayload,
  ListResponse,
  PaginationParams,
  FilterParams,
} from '../types';
import { writeAuditLog } from './audit-service';
import { createAdminNotification } from './notification-service';
import { auth, db } from './firebase-admin';

export function toIsoString(value: any, fallbackMs?: any): string {
  if (typeof value === 'string' && value.trim()) return value;
  if (value && typeof value.toDate === 'function') {
    return value.toDate().toISOString();
  }
  if (value && typeof value._seconds === 'number') {
    return new Date(value._seconds * 1000).toISOString();
  }
  if (typeof value === 'number' && Number.isFinite(value)) {
    return new Date(value).toISOString();
  }
  if (typeof fallbackMs === 'number' && Number.isFinite(fallbackMs)) {
    return new Date(fallbackMs).toISOString();
  }
  return new Date(0).toISOString();
}

async function resolveOwnerContacts(
  uids: string[],
): Promise<Map<string, { email?: string; phone?: string }>> {
  const unique = Array.from(new Set(uids.filter(Boolean)));
  const result = new Map<string, { email?: string; phone?: string }>();
  if (unique.length === 0) return result;

  // Batch fetch Firebase Auth records (100 per call)
  for (let i = 0; i < unique.length; i += 100) {
    const chunk = unique.slice(i, i + 100);
    try {
      const authRes = await auth.getUsers(chunk.map((uid) => ({ uid })));
      for (const user of authRes.users) {
        result.set(user.uid, {
          email: user.email || undefined,
          phone: user.phoneNumber || undefined,
        });
      }
    } catch (err) {
      console.warn('resolveOwnerContacts auth lookup failed:', err);
    }
  }

  // Fallback to /users/{uid}/private/contact for any owner still missing phone or email
  const missing = unique.filter((uid) => {
    const cur = result.get(uid);
    return !cur?.phone || !cur?.email;
  });

  if (missing.length > 0) {
    await Promise.all(
      missing.map(async (uid) => {
        try {
          const contactSnap = await db
            .collection('users')
            .doc(uid)
            .collection('private')
            .doc('contact')
            .get();
          if (contactSnap.exists) {
            const c = contactSnap.data() as any;
            const prev = result.get(uid) ?? {};
            result.set(uid, {
              email: prev.email || c.email || undefined,
              phone: prev.phone || c.phone || undefined,
            });
          }
        } catch {
          // Ignore individual contact read failure
        }
      }),
    );
  }

  return result;
}

function normalizeBusiness(
  id: string,
  raw: any,
  ownerContacts?: Map<string, { email?: string; phone?: string }>,
): BusinessDoc {
  const ownerUid = raw.ownerUid || raw.ownerUserId || undefined;
  const contact = ownerUid ? ownerContacts?.get(ownerUid) : undefined;

  const displayName =
    (typeof raw.displayName === 'string' && raw.displayName.trim()) ||
    (typeof raw.name === 'string' && raw.name.trim()) ||
    (typeof raw.legalName === 'string' && raw.legalName.trim()) ||
    '';

  const phone =
    (typeof raw.phone === 'string' && raw.phone.trim()) ||
    (typeof raw.businessPhone === 'string' && raw.businessPhone.trim()) ||
    (typeof raw.ownerPhone === 'string' && raw.ownerPhone.trim()) ||
    contact?.phone ||
    '';

  const ownerEmail =
    (typeof raw.ownerEmail === 'string' && raw.ownerEmail.trim()) ||
    (typeof raw.businessEmail === 'string' && raw.businessEmail.trim()) ||
    contact?.email ||
    '';

  return {
    ...raw,
    id,
    name: displayName || phone || ownerEmail || id,
    displayName: displayName || undefined,
    legalName: raw.legalName || undefined,
    phone: phone || undefined,
    ownerEmail,
    ownerUid,
    accountId: raw.accountId || undefined,
    planTier: typeof raw.planTier === 'string' && raw.planTier.trim() ? raw.planTier.trim() : undefined,
    status: raw.status || 'ACTIVE',
    createdAt: toIsoString(raw.createdAt, raw.createdAtMs),
    updatedAt: toIsoString(raw.updatedAt ?? raw.createdAt, raw.updatedAtMs ?? raw.createdAtMs),
    createdBy: raw.createdBy || ownerUid || '',
  };
}

/**
 * List businesses with pagination and filters
 */
export async function listBusinesses(params: PaginationParams & FilterParams): Promise<ListResponse<BusinessDoc>> {
  const { limit = 50, cursor, status } = params;

  let query = db.collection('businesses').orderBy('createdAt', 'desc');

  // Apply status filter
  if (status) {
    query = query.where('status', '==', status) as any;
  }

  // Apply pagination
  if (cursor) {
    const cursorDoc = await db.collection('businesses').doc(cursor).get();
    if (cursorDoc.exists) {
      query = query.startAfter(cursorDoc) as any;
    }
  }

  query = query.limit(limit + 1) as any;

  const snapshot = await query.get();
  const rawDocs = snapshot.docs.slice(0, limit);
  const ownerUids = rawDocs
    .map((doc) => {
      const d = doc.data() as any;
      return d.ownerUid || d.ownerUserId || '';
    })
    .filter(Boolean);
  const ownerContacts = await resolveOwnerContacts(ownerUids);

  const items = rawDocs.map((doc) => normalizeBusiness(doc.id, doc.data(), ownerContacts));

  const hasMore = snapshot.docs.length > limit;
  const nextCursor = hasMore ? snapshot.docs[limit - 1].id : undefined;

  return { items, hasMore, cursor: nextCursor };
}

/**
 * Get business by ID
 */
export async function getBusiness(businessId: string): Promise<BusinessDoc | null> {
  const doc = await db.collection('businesses').doc(businessId).get();
  
  if (!doc.exists) {
    return null;
  }

  const raw = doc.data() as any;
  const ownerUid = raw.ownerUid || raw.ownerUserId;
  const ownerContacts = ownerUid ? await resolveOwnerContacts([ownerUid]) : undefined;
  return normalizeBusiness(doc.id, raw, ownerContacts);
}

/**
 * Create new business
 */
export async function createBusiness(
  payload: CreateBusinessPayload,
  adminUid: string,
  adminEmail: string
): Promise<BusinessDoc> {
  const { name, ownerEmail } = payload;

  // Validate
  if (!name || name.length < 1 || name.length > 100) {
    throw new Error('Business name must be 1-100 characters');
  }

  if (!ownerEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(ownerEmail)) {
    throw new Error('Valid owner email is required');
  }

  const businessRef = db.collection('businesses').doc();
  const now = new Date().toISOString();

  const business: BusinessDoc = {
    id: businessRef.id,
    name,
    ownerEmail,
    status: 'ACTIVE',
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  await businessRef.set(business);

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.create',
    resourceType: 'business',
    resourceId: business.id,
    after: business,
  });

  return business;
}

/**
 * Update business
 */
export async function updateBusiness(
  businessId: string,
  payload: UpdateBusinessPayload,
  adminUid: string,
  adminEmail: string
): Promise<BusinessDoc> {
  const businessRef = db.collection('businesses').doc(businessId);
  const doc = await businessRef.get();

  if (!doc.exists) {
    throw new Error('Business not found');
  }

  const before = doc.data() as BusinessDoc;

  // Validate
  if (payload.name !== undefined) {
    if (payload.name.length < 1 || payload.name.length > 100) {
      throw new Error('Business name must be 1-100 characters');
    }
  }

  if (payload.ownerEmail !== undefined) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(payload.ownerEmail)) {
      throw new Error('Valid owner email is required');
    }
  }

  const updates: Partial<BusinessDoc> = {
    ...payload,
    updatedAt: new Date().toISOString(),
  };

  await businessRef.update(updates);

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.update',
    resourceType: 'business',
    resourceId: businessId,
    before,
    after,
  });

  return after as BusinessDoc;
}

/**
 * Suspend business
 */
export async function suspendBusiness(
  businessId: string,
  adminUid: string,
  adminEmail: string
): Promise<BusinessDoc> {
  const businessRef = db.collection('businesses').doc(businessId);
  const doc = await businessRef.get();

  if (!doc.exists) {
    throw new Error('Business not found');
  }

  const before = doc.data() as BusinessDoc;

  if (before.status === 'SUSPENDED') {
    throw new Error('Business is already suspended');
  }

  if (before.status === 'ARCHIVED') {
    throw new Error('Cannot suspend archived business');
  }

  const updates = {
    status: 'SUSPENDED' as const,
    updatedAt: new Date().toISOString(),
  };

  await businessRef.update(updates);

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.suspend',
    resourceType: 'business',
    resourceId: businessId,
    before,
    after,
  });

  return after as BusinessDoc;
}

/**
 * Resume business
 */
export async function resumeBusiness(
  businessId: string,
  adminUid: string,
  adminEmail: string
): Promise<BusinessDoc> {
  const businessRef = db.collection('businesses').doc(businessId);
  const doc = await businessRef.get();

  if (!doc.exists) {
    throw new Error('Business not found');
  }

  const before = doc.data() as BusinessDoc;

  if (before.status !== 'SUSPENDED') {
    throw new Error('Business is not suspended');
  }

  const updates = {
    status: 'ACTIVE' as const,
    updatedAt: new Date().toISOString(),
  };

  await businessRef.update(updates);

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.resume',
    resourceType: 'business',
    resourceId: businessId,
    before,
    after,
  });

  return after as BusinessDoc;
}

/**
 * Transfer business ownership
 */
export async function transferBusiness(
  businessId: string,
  payload: TransferBusinessPayload,
  adminUid: string,
  adminEmail: string
): Promise<BusinessDoc> {
  const { newOwnerEmail } = payload;

  // Validate
  if (!newOwnerEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(newOwnerEmail)) {
    throw new Error('Valid new owner email is required');
  }

  const businessRef = db.collection('businesses').doc(businessId);
  const doc = await businessRef.get();

  if (!doc.exists) {
    throw new Error('Business not found');
  }

  const before = doc.data() as BusinessDoc;

  if (before.ownerEmail === newOwnerEmail) {
    throw new Error('New owner is the same as current owner');
  }

  const updates = {
    ownerEmail: newOwnerEmail,
    ownerUid: undefined, // Clear UID, needs to be re-linked
    updatedAt: new Date().toISOString(),
  };

  await businessRef.update(updates);

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.transfer',
    resourceType: 'business',
    resourceId: businessId,
    before,
    after,
    metadata: {
      oldOwnerEmail: before.ownerEmail,
      newOwnerEmail,
    },
  });

  return after as BusinessDoc;
}

/**
 * Extend or restrict feature capabilities & operational limits per business on top of its plan.
 */
export async function updateBusinessAccessOverrides(
  businessId: string,
  payload: BusinessAccessOverrides,
  adminUid: string,
  adminEmail: string,
): Promise<BusinessDoc> {
  const businessRef = db.collection('businesses').doc(businessId);
  const doc = await businessRef.get();
  if (!doc.exists) {
    throw new Error('Business not found');
  }

  const raw = doc.data() as any;
  const beforeOverrides = raw?.accessOverrides || null;
  const now = new Date().toISOString();

  const sanitizedCaps: Record<string, boolean> = {};
  if (payload.capabilities && typeof payload.capabilities === 'object') {
    for (const [key, val] of Object.entries(payload.capabilities)) {
      if (typeof key === 'string' && key.trim() && typeof val === 'boolean') {
        sanitizedCaps[key.trim()] = val;
      }
    }
  }

  const sanitizedLimits: NonNullable<BusinessAccessOverrides['limits']> = {};
  if (payload.limits && typeof payload.limits === 'object') {
    for (const field of ['businessLimit', 'deviceLimit', 'userLimit'] as const) {
      const n = Number((payload.limits as any)[field]);
      if (Number.isFinite(n) && n >= 1) {
        sanitizedLimits[field] = Math.floor(n);
      }
    }
  }

  const nextOverrides: BusinessAccessOverrides = {
    capabilities: sanitizedCaps,
    limits: sanitizedLimits,
    note: typeof payload.note === 'string' && payload.note.trim() ? payload.note.trim() : undefined,
    updatedAt: now,
    updatedBy: adminEmail,
  };

  await businessRef.update({
    accessOverrides: nextOverrides,
    updatedAt: now,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.access_override',
    resourceType: 'business',
    resourceId: businessId,
    before: beforeOverrides,
    after: nextOverrides,
  });

  const bizName = raw?.displayName || raw?.name || raw?.businessPhone || businessId;
  await createAdminNotification({
    type: 'SYSTEM',
    title: `Access overrides updated: ${bizName}`,
    message: `Per-business access overrides updated by ${adminEmail}.`,
    link: `/businesses/${businessId}`,
    actorEmail: adminEmail,
    metadata: { businessId, overrides: nextOverrides },
  });

  const updatedSnap = await businessRef.get();
  const contacts = raw?.ownerUserId || raw?.ownerUid
    ? await resolveOwnerContacts([String(raw.ownerUserId || raw.ownerUid)])
    : undefined;
  return normalizeBusiness(updatedSnap.id, updatedSnap.data(), contacts);
}
