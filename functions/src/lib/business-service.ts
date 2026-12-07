import {
  BusinessAccessOverrides,
  BusinessDeviceDoc,
  BusinessDoc,
  BusinessMemberDoc,
  ClientAppPolicyDoc,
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

/**
 * Archive business permanently (status = ARCHIVED, revokes active client tokens)
 */
export async function archiveBusiness(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<BusinessDoc> {
  const businessRef = db.collection('businesses').doc(businessId);
  const doc = await businessRef.get();
  if (!doc.exists) {
    throw new Error('Business not found');
  }
  const before = doc.data() as BusinessDoc;
  if (before.status === 'ARCHIVED') {
    throw new Error('Business is already archived');
  }

  const now = new Date().toISOString();
  await businessRef.update({
    status: 'ARCHIVED',
    forceReauthAt: now,
    updatedAt: now,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.archive',
    resourceType: 'business',
    resourceId: businessId,
    before,
    after: { ...before, status: 'ARCHIVED', updatedAt: now },
  });

  const updatedSnap = await businessRef.get();
  return normalizeBusiness(updatedSnap.id, updatedSnap.data());
}

/**
 * List team members & synced/registered devices for a business
 */
export async function listBusinessControls(businessId: string): Promise<{
  members: BusinessMemberDoc[];
  devices: BusinessDeviceDoc[];
  forceReauthAt?: string;
}> {
  const bizRef = db.collection('businesses').doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }

  const bizRaw = bizSnap.data() as any;
  const [membersSnap, devicesSnap] = await Promise.all([
    bizRef.collection('members').get(),
    bizRef.collection('devices').get(),
  ]);

  const members: BusinessMemberDoc[] = membersSnap.docs.map((d) => {
    const m = d.data() as any;
    return {
      uid: d.id,
      email: typeof m.email === 'string' ? m.email : undefined,
      phone: typeof m.phone === 'string' ? m.phone : undefined,
      displayName: typeof m.displayName === 'string' ? m.displayName : undefined,
      role: String(m.role || 'STAFF'),
      status: m.status === 'REVOKED' ? 'REVOKED' : 'ACTIVE',
      joinedAt: m.createdAt ? toIsoString(m.createdAt) : undefined,
    };
  });

  const ownerUid = String(bizRaw?.ownerUserId || bizRaw?.ownerUid || '').trim();
  if (ownerUid && !members.some((m) => m.uid === ownerUid)) {
    const contacts = await resolveOwnerContacts([ownerUid]);
    const c = contacts.get(ownerUid);
    members.unshift({
      uid: ownerUid,
      email: c?.email || bizRaw?.ownerEmail || undefined,
      phone: c?.phone || bizRaw?.businessPhone || bizRaw?.phone || undefined,
      displayName: bizRaw?.displayName || bizRaw?.name || 'Owner',
      role: 'OWNER',
      status: 'ACTIVE',
      joinedAt: toIsoString(bizRaw?.createdAt),
    });
  }

  const devices: BusinessDeviceDoc[] = devicesSnap.docs.map((d) => {
    const dev = d.data() as any;
    return {
      deviceId: d.id,
      uid: String(dev.uid || ''),
      email: typeof dev.email === 'string' ? dev.email : undefined,
      appVersion: typeof dev.appVersion === 'string' ? dev.appVersion : undefined,
      lastSyncAt: toIsoString(dev.lastSyncAt),
      status: dev.status === 'REVOKED' ? 'REVOKED' : 'ACTIVE',
      revokedAt: typeof dev.revokedAt === 'string' ? dev.revokedAt : undefined,
      revokedBy: typeof dev.revokedBy === 'string' ? dev.revokedBy : undefined,
    };
  });

  const syncDevId = typeof bizRaw?.lastClientSync?.deviceId === 'string'
    ? bizRaw.lastClientSync.deviceId.trim()
    : '';
  if (syncDevId && !devices.some((d) => d.deviceId === syncDevId)) {
    devices.push({
      deviceId: syncDevId,
      uid: String(bizRaw.lastClientSync.uid || ownerUid || ''),
      email: bizRaw.lastClientSync.email || undefined,
      appVersion: bizRaw.lastClientSync.appVersion || undefined,
      lastSyncAt: String(bizRaw.lastClientSync.at || new Date().toISOString()),
      status: 'ACTIVE',
    });
  }

  devices.sort((a, b) => new Date(b.lastSyncAt).getTime() - new Date(a.lastSyncAt).getTime());

  return {
    members,
    devices,
    forceReauthAt: typeof bizRaw?.forceReauthAt === 'string' ? bizRaw.forceReauthAt : undefined,
  };
}

/**
 * Revoke or restore a business team member & immediately revoke Firebase Auth refresh tokens
 */
export async function setBusinessMemberStatus(
  businessId: string,
  uid: string,
  status: 'ACTIVE' | 'REVOKED',
  adminUid: string,
  adminEmail: string,
): Promise<BusinessMemberDoc> {
  const bizRef = db.collection('businesses').doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }

  const memberRef = bizRef.collection('members').doc(uid);
  const memberSnap = await memberRef.get();
  if (!memberSnap.exists) {
    throw new Error('Member not found');
  }

  const before = memberSnap.data() as any;
  const now = new Date().toISOString();
  await memberRef.update({
    status,
    updatedAt: now,
  });

  if (status === 'REVOKED') {
    await auth.revokeRefreshTokens(uid).catch(() => undefined);
  }

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.member_status',
    resourceType: 'business',
    resourceId: businessId,
    before: { uid, status: before.status || 'ACTIVE' },
    after: { uid, status },
  });

  return {
    uid,
    email: typeof before.email === 'string' ? before.email : undefined,
    phone: typeof before.phone === 'string' ? before.phone : undefined,
    displayName: typeof before.displayName === 'string' ? before.displayName : undefined,
    role: String(before.role || 'STAFF'),
    status,
    joinedAt: before.createdAt ? toIsoString(before.createdAt) : undefined,
  };
}

/**
 * Revoke a POS device ID so it loses entitlement access and frees device slots
 */
export async function revokeBusinessDevice(
  businessId: string,
  deviceId: string,
  adminUid: string,
  adminEmail: string,
): Promise<BusinessDeviceDoc> {
  const bizRef = db.collection('businesses').doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }

  const trimmedDev = deviceId.trim();
  const devRef = bizRef.collection('devices').doc(trimmedDev);
  const devSnap = await devRef.get();
  const existing = devSnap.exists ? (devSnap.data() as any) : {};
  const now = new Date().toISOString();

  const nextDoc: BusinessDeviceDoc = {
    deviceId: trimmedDev,
    uid: String(existing.uid || (bizSnap.data() as any)?.lastClientSync?.uid || ''),
    email: existing.email || (bizSnap.data() as any)?.lastClientSync?.email || undefined,
    appVersion: existing.appVersion || (bizSnap.data() as any)?.lastClientSync?.appVersion || undefined,
    lastSyncAt: existing.lastSyncAt ? toIsoString(existing.lastSyncAt) : now,
    status: 'REVOKED',
    revokedAt: now,
    revokedBy: adminEmail,
  };

  await Promise.all([
    devRef.set(nextDoc, { merge: true }),
    bizRef.update({ forceReauthAt: now, updatedAt: now }),
  ]);

  if (nextDoc.uid) {
    await auth.revokeRefreshTokens(nextDoc.uid).catch(() => undefined);
  }

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.device_revoke',
    resourceType: 'business',
    resourceId: businessId,
    after: { deviceId: trimmedDev, revokedBy: adminEmail },
  });

  return nextDoc;
}

/**
 * Force logout all POS users for a business by revoking Firebase refresh tokens
 */
export async function forceLogoutBusiness(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<{ revokedUidsCount: number; forceReauthAt: string }> {
  const bizRef = db.collection('businesses').doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }

  const bizRaw = bizSnap.data() as any;
  const [membersSnap, accSnap] = await Promise.all([
    bizRef.collection('members').get(),
    db.collection('accounts').where('businessId', '==', businessId).limit(5).get(),
  ]);

  const uids = new Set<string>();
  const ownerUid = String(bizRaw?.ownerUserId || bizRaw?.ownerUid || '').trim();
  if (ownerUid) uids.add(ownerUid);
  for (const m of membersSnap.docs) {
    uids.add(m.id);
  }
  for (const a of accSnap.docs) {
    const fuid = String((a.data() as any)?.firebaseUid || '').trim();
    if (fuid) uids.add(fuid);
  }

  let revokedUidsCount = 0;
  for (const uid of uids) {
    try {
      await auth.revokeRefreshTokens(uid);
      revokedUidsCount += 1;
    } catch {
      // Ignore deleted/non-existent auth UIDs
    }
  }

  const forceReauthAt = new Date().toISOString();
  await bizRef.update({
    forceReauthAt,
    updatedAt: forceReauthAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.force_logout',
    resourceType: 'business',
    resourceId: businessId,
    after: { revokedUidsCount, forceReauthAt },
  });

  return { revokedUidsCount, forceReauthAt };
}

const DEFAULT_CLIENT_POLICY: ClientAppPolicyDoc = {
  minSupportedAppVersion: '1.0.0',
  latestAppVersion: '1.0.0',
  forceUpdate: false,
  maintenanceMode: false,
  maintenanceMessage: '',
};

let clientPolicyCache: { value: ClientAppPolicyDoc; expiresAtMs: number } | null = null;

export async function getClientAppPolicy(): Promise<ClientAppPolicyDoc> {
  const now = Date.now();
  if (clientPolicyCache && now < clientPolicyCache.expiresAtMs) {
    return clientPolicyCache.value;
  }

  const snap = await db.collection('platformConfig').doc('clientPolicy').get();
  if (!snap.exists) {
    clientPolicyCache = { value: DEFAULT_CLIENT_POLICY, expiresAtMs: now + 15_000 };
    return DEFAULT_CLIENT_POLICY;
  }
  const raw = snap.data() as Partial<ClientAppPolicyDoc>;
  const policy: ClientAppPolicyDoc = {
    minSupportedAppVersion: raw.minSupportedAppVersion || '1.0.0',
    latestAppVersion: raw.latestAppVersion || '1.0.0',
    forceUpdate: Boolean(raw.forceUpdate),
    maintenanceMode: Boolean(raw.maintenanceMode),
    maintenanceMessage: typeof raw.maintenanceMessage === 'string' ? raw.maintenanceMessage : '',
    updatedAt: raw.updatedAt,
    updatedBy: raw.updatedBy,
  };
  clientPolicyCache = { value: policy, expiresAtMs: now + 15_000 };
  return policy;
}

export async function updateClientAppPolicy(
  payload: Partial<ClientAppPolicyDoc>,
  adminUid: string,
  adminEmail: string,
): Promise<ClientAppPolicyDoc> {
  const semverRe = /^\d+\.\d+\.\d+$/;
  const minVer = String(payload.minSupportedAppVersion || '1.0.0').trim();
  const latestVer = String(payload.latestAppVersion || minVer).trim();
  if (!semverRe.test(minVer) || !semverRe.test(latestVer)) {
    throw new Error('App versions must be in semantic X.Y.Z format (e.g., 1.4.0)');
  }

  const now = new Date().toISOString();
  const next: ClientAppPolicyDoc = {
    minSupportedAppVersion: minVer,
    latestAppVersion: latestVer,
    forceUpdate: Boolean(payload.forceUpdate),
    maintenanceMode: Boolean(payload.maintenanceMode),
    maintenanceMessage: typeof payload.maintenanceMessage === 'string'
      ? payload.maintenanceMessage.trim().slice(0, 300)
      : '',
    updatedAt: now,
    updatedBy: adminEmail,
  };

  const before = await getClientAppPolicy();
  await db.collection('platformConfig').doc('clientPolicy').set(next);
  clientPolicyCache = { value: next, expiresAtMs: Date.now() + 15_000 };

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'config.app_policy.update',
    resourceType: 'config',
    resourceId: 'clientPolicy',
    before,
    after: next,
  });

  return next;
}

/**
 * Permanently Remove & Terminate a business and all its associated records
 * (business doc, members, devices, subscription, payments, error logs, linked POS account & memberships).
 * Separate from suspendBusiness (Block), which only restricts access and preserves all data.
 */
export async function terminateBusiness(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<{
  businessId: string;
  deletedMembers: number;
  deletedDevices: number;
  deletedPayments: number;
  deletedErrors: number;
  deletedAccount: boolean;
}> {
  const bizRef = db.collection('businesses').doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }
  const before = bizSnap.data() as any;

  const [membersSnap, devicesSnap, accSnap, paymentsSnap, errorsSnap] = await Promise.all([
    bizRef.collection('members').get(),
    bizRef.collection('devices').get(),
    db.collection('accounts').where('businessId', '==', businessId).get(),
    db.collection('subscriptionPayments').where('businessId', '==', businessId).get(),
    db.collection('businessErrors').where('businessId', '==', businessId).get(),
  ]);

  const ownerUid = String(before?.ownerUid || before?.ownerUserId || '').trim();
  const refsToDelete: FirebaseFirestore.DocumentReference[] = [];

  for (const m of membersSnap.docs) {
    refsToDelete.push(m.ref);
    refsToDelete.push(
      db.collection('users').doc(m.id).collection('businessMemberships').doc(businessId),
    );
  }
  if (ownerUid) {
    refsToDelete.push(
      db.collection('users').doc(ownerUid).collection('businessMemberships').doc(businessId),
    );
  }
  for (const d of devicesSnap.docs) refsToDelete.push(d.ref);
  for (const p of paymentsSnap.docs) refsToDelete.push(p.ref);
  for (const e of errorsSnap.docs) refsToDelete.push(e.ref);

  let deletedAccount = false;
  for (const a of accSnap.docs) {
    refsToDelete.push(a.ref);
    deletedAccount = true;
    const fuid = String((a.data() as any)?.firebaseUid || '').trim();
    if (fuid) {
      await auth.revokeRefreshTokens(fuid).catch(() => undefined);
      await auth.deleteUser(fuid).catch(() => undefined);
    }
  }

  refsToDelete.push(db.collection('subscriptions').doc(businessId));
  refsToDelete.push(bizRef);

  // Deduplicate refs by path and commit in batches of 200
  const uniqueRefs = Array.from(new Map(refsToDelete.map((r) => [r.path, r])).values());
  for (let i = 0; i < uniqueRefs.length; i += 200) {
    const batch = db.batch();
    for (const ref of uniqueRefs.slice(i, i + 200)) {
      batch.delete(ref);
    }
    await batch.commit();
  }

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.terminate',
    resourceType: 'business',
    resourceId: businessId,
    before: {
      id: businessId,
      name: before?.displayName || before?.name || businessId,
      ownerEmail: before?.ownerEmail || null,
      status: before?.status || 'ACTIVE',
    },
    after: {
      terminated: true,
      deletedMembers: membersSnap.size,
      deletedDevices: devicesSnap.size,
      deletedPayments: paymentsSnap.size,
      deletedErrors: errorsSnap.size,
      deletedAccount,
    },
  });

  return {
    businessId,
    deletedMembers: membersSnap.size,
    deletedDevices: devicesSnap.size,
    deletedPayments: paymentsSnap.size,
    deletedErrors: errorsSnap.size,
    deletedAccount,
  };
}
