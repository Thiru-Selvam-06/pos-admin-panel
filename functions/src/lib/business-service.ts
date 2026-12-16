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
import { FieldValue } from 'firebase-admin/firestore';
import { buildAuditLogEntry, writeAuditLog } from './audit-service';
import { createAdminNotification } from './notification-service';
import { checkMemberCapacity } from './member-capacity';
import { auth, db } from './firebase-admin';
import { sendBusinessSyncPush } from './broadcast-push-service';
import { appUpdateUrl, validVersionCode } from './client-app-policy';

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
): Promise<Map<string, { email?: string; phone?: string; displayName?: string }>> {
  const unique = Array.from(new Set(uids.filter(Boolean)));
  const result = new Map<string, { email?: string; phone?: string; displayName?: string }>();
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
          displayName: user.displayName || undefined,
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
              ...prev,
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
  const pageSize = Number.isInteger(limit) ? Math.max(1, Math.min(200, limit)) : 50;
  const inTrash = status === 'TRASH';
  const businesses = db.collection('businesses');
  let query = businesses.orderBy(inTrash ? 'trash.movedAt' : 'createdAt', 'desc');
  if (status && !inTrash) query = query.where('status', '==', status);
  if (cursor) {
    const cursorDoc = await businesses.doc(cursor).get();
    if (cursorDoc.exists && (!inTrash || cursorDoc.get('trash.movedAt'))) query = query.startAfter(cursorDoc);
  }

  const docs: FirebaseFirestore.QueryDocumentSnapshot[] = [];
  const batchSize = pageSize + 1;
  // Legacy active/archived businesses have no trash field. Fill the requested page
  // after excluding trash instead of returning a short or empty page.
  while (docs.length < batchSize) {
    const batch = await query.limit(batchSize).get();
    docs.push(...batch.docs.filter(doc => inTrash || !doc.get('trash')));
    if (batch.size < batchSize) break;
    query = query.startAfter(batch.docs[batch.size - 1]);
  }
  const rawDocs = docs.slice(0, pageSize);
  const ownerUids = rawDocs
    .map((doc) => {
      const d = doc.data() as any;
      return d.ownerUid || d.ownerUserId || '';
    })
    .filter(Boolean);
  const ownerContacts = await resolveOwnerContacts(ownerUids);

  const items = rawDocs.map((doc) => normalizeBusiness(doc.id, doc.data(), ownerContacts));

  const hasMore = docs.length > pageSize;
  const nextCursor = hasMore ? rawDocs[pageSize - 1].id : undefined;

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

async function lookupAuthUserByEmail(email: string): Promise<import('firebase-admin/auth').UserRecord | null> {
  const candidates = Array.from(new Set([email.trim(), email.trim().toLowerCase()].filter(Boolean)));
  for (const candidate of candidates) {
    try {
      return await auth.getUserByEmail(candidate);
    } catch (error: any) {
      if (error?.code !== 'auth/user-not-found') {
        console.warn('lookupAuthUserByEmail failed:', error);
        return null;
      }
    }
  }
  return null;
}

async function linkOwnerToUnclaimedBusiness(
  businessRef: FirebaseFirestore.DocumentReference,
  displayName: string,
  ownerEmail: string,
  ownerUser: import('firebase-admin/auth').UserRecord,
): Promise<void> {
  const uid = ownerUser.uid;
  const businessId = businessRef.id;
  await db.runTransaction(async (tx) => {
    const bizSnap = await tx.get(businessRef);
    if (!bizSnap.exists) return;
    const data = bizSnap.data() as any;
    if (data?.ownerUserId || data?.ownerUid) return;

    const outletsSnap = await tx.get(businessRef.collection('outlets'));
    const memberRef = businessRef.collection('members').doc(uid);
    const indexRef = db.collection('users').doc(uid).collection('businessMemberships').doc(businessId);
    const [memberSnap, indexSnap] = await Promise.all([tx.get(memberRef), tx.get(indexRef)]);
    if (memberSnap.exists && memberSnap.get('adminRevoked') === true) return;

    const outlet = outletsSnap.docs.find((d) => d.get('status') === 'ACTIVE')?.ref || businessRef.collection('outlets').doc();
    if (outletsSnap.empty) {
      tx.set(outlet, {
        businessId,
        outletId: outlet.id,
        ownerUserId: uid,
        authorizedMemberUids: [uid],
        status: 'ACTIVE',
        name: 'Main Outlet',
        code: 'MAIN',
        timezone: 'Asia/Kolkata',
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else {
      for (const existingOutlet of outletsSnap.docs) {
        tx.update(existingOutlet.ref, {
          ownerUserId: uid,
          authorizedMemberUids: FieldValue.arrayUnion(uid),
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
    }

    tx.set(
      memberRef,
      {
        businessId,
        userId: uid,
        role: 'OWNER',
        status: 'ACTIVE',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        invitedByUserId: uid,
        ...(memberSnap.exists ? {} : { createdAt: FieldValue.serverTimestamp() }),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );

    tx.set(
      indexRef,
      {
        businessId,
        userId: uid,
        businessDisplayName: displayName,
        role: 'OWNER',
        status: 'ACTIVE',
        ...(indexSnap.exists ? {} : { createdAt: FieldValue.serverTimestamp() }),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );

    tx.update(businessRef, {
      businessId,
      ownerUid: uid,
      ownerUserId: uid,
      ownerEmail,
      businessEmail: ownerEmail,
      primaryOutletId: data?.primaryOutletId || outlet.id,
      currencyCode: data?.currencyCode || 'INR',
      countryCode: data?.countryCode || 'IN',
      planTier: data?.planTier || 'FREE',
      updatedAt: FieldValue.serverTimestamp(),
    });
  });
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

  const trimmedName = name.trim();
  const trimmedEmail = ownerEmail.trim();
  const existingOwner = await lookupAuthUserByEmail(trimmedEmail);
  const businessRef = db.collection('businesses').doc();
  const now = new Date().toISOString();

  const business: BusinessDoc & { displayName?: string } = {
    id: businessRef.id,
    name: trimmedName,
    displayName: trimmedName,
    ownerEmail: trimmedEmail,
    ...(existingOwner && !existingOwner.disabled ? { ownerUid: existingOwner.uid } : {}),
    status: 'ACTIVE',
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  await businessRef.set({
    ...business,
    businessId: businessRef.id,
    businessEmail: trimmedEmail,
    currencyCode: 'INR',
    countryCode: 'IN',
    planTier: 'FREE',
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });

  if (existingOwner && !existingOwner.disabled) {
    await businessRef.update({ ownerUid: FieldValue.delete() });
    await linkOwnerToUnclaimedBusiness(businessRef, trimmedName, trimmedEmail, existingOwner);
  }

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

  const before = doc.data() as any;

  // Validate
  const trimmedName = payload.name !== undefined ? payload.name.trim() : undefined;
  if (trimmedName !== undefined) {
    if (trimmedName.length < 1 || trimmedName.length > 100) {
      throw new Error('Business name must be 1-100 characters');
    }
  }

  const trimmedEmail = payload.ownerEmail !== undefined ? payload.ownerEmail.trim() : undefined;
  if (trimmedEmail !== undefined && trimmedEmail !== '') {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      throw new Error('Valid owner email is required');
    }
  }

  const rawPhone = payload.ownerPhoneE164 ?? payload.phone;
  const trimmedPhone = rawPhone !== undefined ? rawPhone.trim() : undefined;
  if (trimmedPhone !== undefined && trimmedPhone !== '') {
    if (!/^\+[1-9]\d{6,14}$/.test(trimmedPhone)) {
      throw new Error('Valid owner phone number in E.164 format is required (e.g. +919876543210)');
    }
  }

  const updates: Record<string, unknown> = {
    ...(trimmedName !== undefined && { name: trimmedName, displayName: trimmedName }),
    ...(trimmedEmail !== undefined && trimmedEmail !== '' && { ownerEmail: trimmedEmail, businessEmail: trimmedEmail }),
    ...(trimmedPhone !== undefined && trimmedPhone !== '' && { ownerPhoneE164: trimmedPhone, phone: trimmedPhone }),
    updatedAt: FieldValue.serverTimestamp(),
  };

  await businessRef.update(updates);

  if (trimmedEmail && !before?.ownerUserId && !before?.ownerUid) {
    const matchedOwner = await lookupAuthUserByEmail(trimmedEmail);
    if (matchedOwner && !matchedOwner.disabled) {
      await linkOwnerToUnclaimedBusiness(
        businessRef,
        trimmedName || before?.displayName || before?.name || businessId,
        trimmedEmail,
        matchedOwner,
      );
    }
  }

  if (trimmedName !== undefined) {
    // Propagate updated displayName to member workspace switcher entries (preserving Firestore Timestamp)
    const membersSnap = await businessRef.collection('members').get();
    const uids = new Set<string>(membersSnap.docs.map((d) => d.id));
    const ownerUid = String(before?.ownerUserId || before?.ownerUid || '').trim();
    if (ownerUid) uids.add(ownerUid);
    if (uids.size > 0) {
      const batch = db.batch();
      let hasBatchWrites = false;
      const membershipSnaps = await Promise.all(
        Array.from(uids).map((uid) =>
          db.collection('users').doc(uid).collection('businessMemberships').doc(businessId).get(),
        ),
      );
      for (const mSnap of membershipSnaps) {
        if (mSnap.exists) {
          batch.update(mSnap.ref, {
            businessDisplayName: trimmedName,
            updatedAt: FieldValue.serverTimestamp(),
          });
          hasBatchWrites = true;
        }
      }
      if (hasBatchWrites) {
        await batch.commit();
      }
    }
  }

  const updatedSnap = await businessRef.get();
  const updatedRaw = updatedSnap.data() as any;
  const ownerUid = updatedRaw?.ownerUid || updatedRaw?.ownerUserId;
  const contacts = ownerUid ? await resolveOwnerContacts([ownerUid]) : undefined;
  const normalizedAfter = normalizeBusiness(updatedSnap.id, updatedRaw, contacts);

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.update',
    resourceType: 'business',
    resourceId: businessId,
    before,
    after: normalizedAfter,
  });

  void sendBusinessSyncPush(businessId, 'business_updated');
  return normalizedAfter;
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

  const nowIso = new Date().toISOString();
  await businessRef.update({
    status: 'SUSPENDED',
    updatedAt: FieldValue.serverTimestamp(),
  });

  const after = { ...before, status: 'SUSPENDED' as const, updatedAt: nowIso };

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

  void sendBusinessSyncPush(businessId, 'business_suspended');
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

  const beforeAny = before as any;
  const shouldClearArchiveReauth =
    Boolean(beforeAny?.forceReauthAt) && beforeAny?.forceReauthSource !== 'manual_logout';
  const nowIso = new Date().toISOString();
  await businessRef.update({
    status: 'ACTIVE',
    ...(shouldClearArchiveReauth && {
      forceReauthAt: FieldValue.delete(),
      forceReauthSource: FieldValue.delete(),
    }),
    updatedAt: FieldValue.serverTimestamp(),
  });

  const { forceReauthAt: _prevReauth, forceReauthSource: _prevSource, ...beforeRest } = beforeAny;
  const after = shouldClearArchiveReauth
    ? { ...beforeRest, status: 'ACTIVE' as const, updatedAt: nowIso }
    : { ...before, status: 'ACTIVE' as const, updatedAt: nowIso };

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

  void sendBusinessSyncPush(businessId, 'business_resumed');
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

  return changeBusinessOwner(businessId, await auth.getUserByEmail(newOwnerEmail.trim()), adminUid, adminEmail);
}

export async function restorePreviousOwner(businessId: string, adminUid: string, adminEmail: string): Promise<BusinessDoc> {
  const business = await db.collection('businesses').doc(businessId).get();
  const previousOwner = business.get('previousOwner') as BusinessDoc['previousOwner'];
  if (!previousOwner) throw new Error('No recorded previous owner is available for recovery');
  const owner = await auth.getUser(previousOwner.uid);
  return changeBusinessOwner(businessId, owner, adminUid, adminEmail, previousOwner.transferredAt);
}

async function changeBusinessOwner(
  businessId: string,
  newOwner: import('firebase-admin/auth').UserRecord,
  adminUid: string,
  adminEmail: string,
  recoveryOf?: string,
): Promise<BusinessDoc> {
  if (newOwner.disabled) throw new Error('The new owner account is disabled');
  const businessRef = db.collection('businesses').doc(businessId);
  const ownerUid = newOwner.uid;
  const now = new Date().toISOString();

  return db.runTransaction(async tx => {
    const doc = await tx.get(businessRef);
    if (!doc.exists) throw new Error('Business not found');
    const before = doc.data()!;
    if (before.trash) throw new Error('Restore the business from Trash before changing ownership');
    if (recoveryOf && (before.previousOwner?.uid !== ownerUid || before.previousOwner?.transferredAt !== recoveryOf)) {
      throw new Error('Ownership changed. Refresh the business before restoring its previous owner.');
    }
    const currentOwnerUid = before.ownerUserId || before.ownerUid;
    if (currentOwnerUid === ownerUid && !recoveryOf) return normalizeBusiness(doc.id, before);
    const previousUids = new Set([before.ownerUserId, before.ownerUid].filter(uid => typeof uid === 'string' && uid !== ownerUid));
    const newMember = businessRef.collection('members').doc(ownerUid);
    const [member, outlets, previousMembers] = await Promise.all([
      tx.get(newMember), tx.get(businessRef.collection('outlets')),
      Promise.all([...previousUids].map(uid => tx.get(businessRef.collection('members').doc(uid)))),
    ]);
    if (member.get('adminRevoked') === true && (!recoveryOf || member.get('ownerTransferRevocationAt') !== recoveryOf)) {
      throw new Error('Restore the new owner’s business access before transfer');
    }
    const replacesSeat = previousMembers.some(previous => previous.get('status') === 'ACTIVE' ||
      (!previous.exists && previous.id === (before.ownerUserId || before.ownerUid)));
    if (!(member.get('status') === 'ACTIVE' || replacesSeat)) await checkMemberCapacity(tx, businessRef);

    const previousOwner = currentOwnerUid ? { uid: currentOwnerUid, email: before.ownerEmail || '', transferredAt: now } : null;
    const changes = { ownerEmail: newOwner.email || '', previousOwner, ownerUid, ownerUserId: ownerUid, updatedAt: now };
    const membership = { role: 'OWNER', status: 'ACTIVE', updatedAt: FieldValue.serverTimestamp() };
    tx.update(businessRef, { ...changes, updatedAt: FieldValue.serverTimestamp() });
    tx.set(newMember, {
      businessId, userId: ownerUid, ...membership, outletScope: 'ALL_OUTLETS', assignedOutletIds: [],
      adminRevoked: false, ownerTransferRevocationAt: FieldValue.delete(),
      invitedByUserId: ownerUid, ...(!member.exists && { createdAt: FieldValue.serverTimestamp() }),
    }, { merge: true });
    tx.set(db.collection('users').doc(ownerUid).collection('businessMemberships').doc(businessId), {
      businessId, userId: ownerUid, businessDisplayName: before.displayName || before.name || businessId,
      ...membership, createdAt: FieldValue.serverTimestamp(),
    }, { merge: true });

    for (const oldUid of previousUids) {
      const formerMember = {
        businessId, userId: oldUid, role: 'MANAGER', status: 'REVOKED', updatedAt: FieldValue.serverTimestamp(),
      };
      tx.set(businessRef.collection('members').doc(oldUid), {
        ...formerMember, adminRevoked: true,
        ...(previousMembers.find(snapshot => snapshot.id === oldUid)?.get('adminRevoked') !== true
          && { ownerTransferRevocationAt: now }),
      }, { merge: true });
      tx.set(db.collection('users').doc(oldUid).collection('businessMemberships').doc(businessId), {
        ...formerMember, businessDisplayName: before.displayName || before.name || businessId,
      }, { merge: true });
    }
    for (const outlet of outlets.docs) {
      const members: string[] = outlet.get('authorizedMemberUids') || [];
      tx.update(outlet.ref, {
        ownerUserId: ownerUid,
        authorizedMemberUids: [...new Set([ownerUid, ...members.filter(uid => !previousUids.has(uid))])],
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
    const audit = buildAuditLogEntry({
      adminUid, adminEmail, action: recoveryOf ? 'biz.owner.restore' : 'biz.transfer', resourceType: 'business', resourceId: businessId,
      before: { ownerUid: before.ownerUserId || before.ownerUid || null, ownerEmail: before.ownerEmail || null },
      after: { ownerUid, ownerEmail: changes.ownerEmail },
    });
    tx.set(db.collection('adminAuditLogs').doc(audit.id), audit);
    return normalizeBusiness(businessId, { ...before, ...changes });
  });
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

  const hasException = Object.keys(sanitizedCaps).length > 0 || Object.keys(sanitizedLimits).length > 0;
  let expiresAt: string | undefined;
  if (hasException && payload.expiresAt) {
    const expiration = Date.parse(payload.expiresAt);
    if (!Number.isFinite(expiration) || expiration <= Date.now()) throw new Error('Choose a future exception expiration');
    if (typeof payload.note !== 'string' || !payload.note.trim()) throw new Error('Enter a reason for the timed access exception');
    expiresAt = new Date(expiration).toISOString();
  }
  const nextOverrides: BusinessAccessOverrides = {
    capabilities: sanitizedCaps,
    limits: sanitizedLimits,
    note: typeof payload.note === 'string' && payload.note.trim() ? payload.note.trim() : undefined,
    expiresAt,
    updatedAt: now,
    updatedBy: adminEmail,
  };

  await businessRef.update({
    accessOverrides: nextOverrides,
    updatedAt: FieldValue.serverTimestamp(),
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
  void sendBusinessSyncPush(businessId, 'access_overrides_updated');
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
    forceReauthSource: 'archive',
    updatedAt: FieldValue.serverTimestamp(),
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
  void sendBusinessSyncPush(businessId, 'business_archived');
  return normalizeBusiness(updatedSnap.id, updatedSnap.data());
}

const BUSINESS_TRASH_WINDOW_MS = 30 * 24 * 60 * 60 * 1000;

export function canPurgeBusiness(trash: BusinessDoc['trash'], now = Date.now()): boolean {
  return Boolean(trash && Date.parse(trash.purgeAfter) <= now);
}

export async function changeBusinessRecoveryState(
  businessId: string,
  action: 'trash' | 'restore' | 'unarchive',
  adminUid: string,
  adminEmail: string,
): Promise<BusinessDoc> {
  const ref = db.collection('businesses').doc(businessId);
  return db.runTransaction(async tx => {
    const snapshot = await tx.get(ref);
    if (!snapshot.exists) throw new Error('Business not found');
    const business = snapshot.data() as BusinessDoc;
    const now = new Date();
    const updatedAt = now.toISOString();
    const before = { status: business.status || 'ACTIVE', trash: business.trash || null };
    let after: typeof before;
    if (action === 'trash') {
      if (before.trash) return normalizeBusiness(businessId, business);
      after = { status: 'ARCHIVED', trash: {
        movedAt: updatedAt, purgeAfter: new Date(now.getTime() + BUSINESS_TRASH_WINDOW_MS).toISOString(),
        previousStatus: before.status,
      } };
    } else if (action === 'restore') {
      if (!before.trash || before.trash.purgingAt) throw new Error('This business is no longer available to restore');
      after = { status: before.trash.previousStatus, trash: null };
    } else {
      if (before.status !== 'ARCHIVED' || before.trash) throw new Error('This business cannot be unarchived');
      after = { status: 'SUSPENDED', trash: null };
    }
    const shouldClearRecoveryReauth =
      (action === 'unarchive' || action === 'restore') &&
      Boolean((business as any).forceReauthAt) &&
      (business as any).forceReauthSource !== 'manual_logout';
    tx.update(ref, {
      status: after.status, trash: after.trash || FieldValue.delete(), updatedAt: FieldValue.serverTimestamp(),
      ...(action === 'trash' && { forceReauthAt: updatedAt, forceReauthSource: 'trash' }),
      ...(shouldClearRecoveryReauth && {
        forceReauthAt: FieldValue.delete(),
        forceReauthSource: FieldValue.delete(),
      }),
    });
    const audit = buildAuditLogEntry({
      adminUid, adminEmail, action: 'biz.' + action, resourceType: 'business', resourceId: businessId, before, after,
    });
    tx.set(db.collection('adminAuditLogs').doc(audit.id), audit);
    return normalizeBusiness(businessId, { ...business, ...after, updatedAt });
  }).then((normalized) => {
    void sendBusinessSyncPush(businessId, `business_${action}`);
    return normalized;
  });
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
  const [membersSnap, devicesSnap, supportSnap] = await Promise.all([
    bizRef.collection('members').get(),
    bizRef.collection('devices').get(),
    bizRef.collection('deviceSupport').get(),
  ]);
  const deviceSupport = new Map(supportSnap.docs.map(doc => [doc.id, doc.data()]));

  const ownerUid = String(bizRaw?.ownerUserId || bizRaw?.ownerUid || '').trim();
  const contacts = await resolveOwnerContacts([
    ownerUid, ...membersSnap.docs.map(doc => doc.id), ...devicesSnap.docs.map(doc => String(doc.get('uid') || '')),
  ]);
  const members: BusinessMemberDoc[] = membersSnap.docs.map((d) => {
    const m = d.data() as any;
    const contact = contacts.get(d.id);
    return {
      uid: d.id,
      email: m.email || contact?.email || (d.id === ownerUid ? bizRaw.ownerEmail : undefined),
      phone: m.phone || contact?.phone || (d.id === ownerUid ? bizRaw.businessPhone : undefined),
      displayName: m.displayName || contact?.displayName,
      role: String(m.role || 'STAFF'),
      status: m.status === 'REVOKED' ? 'REVOKED' : 'ACTIVE',
      joinedAt: m.createdAt ? toIsoString(m.createdAt) : undefined,
    };
  });

  if (ownerUid && !members.some((m) => m.uid === ownerUid)) {
    const c = contacts.get(ownerUid);
    members.unshift({
      uid: ownerUid,
      email: c?.email || bizRaw?.ownerEmail || undefined,
      phone: c?.phone || bizRaw?.businessPhone || bizRaw?.phone || undefined,
      displayName: c?.displayName,
      role: 'OWNER',
      status: 'ACTIVE',
      joinedAt: toIsoString(bizRaw?.createdAt),
    });
  }

  const devices: BusinessDeviceDoc[] = devicesSnap.docs.map((d) => {
    const dev = d.data() as any;
    const contact = contacts.get(dev.uid);
    const support = deviceSupport.get(d.id);
    const { recipientUid: _recipientUid, ...command } = support?.command || {};
    return {
      deviceId: d.id,
      acknowledgedPolicyVersion: dev.acknowledgedPolicyVersion || undefined,
      uid: String(dev.uid || ''),
      email: dev.email || contact?.email,
      assignedName: contact?.displayName,
      assignedPhone: contact?.phone,
      model: dev.model,
      androidVersion: dev.androidVersion,
      manufacturer: dev.manufacturer,
      androidSdkInt: dev.androidSdkInt,
      appVersionCode: dev.appVersionCode,
      support: support ? {
        diagnostic: support.diagnostic,
        recentDiagnostics: support.recentDiagnostics,
        command: support.command ? command as NonNullable<BusinessDeviceDoc['support']>['command'] : undefined,
      } : undefined,
      lastSeenAt: dev.lastSeenAt ? toIsoString(dev.lastSeenAt) : undefined,
      endpointActivity: dev.endpointActivity,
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
    const syncAt = String(bizRaw.lastClientSync.at || new Date().toISOString());
    const ownerContact = ownerUid ? contacts.get(ownerUid) : undefined;
    devices.push({
      deviceId: syncDevId,
      uid: String(bizRaw.lastClientSync.uid || ownerUid || ''),
      email: bizRaw.lastClientSync.email || ownerContact?.email || undefined,
      assignedName: ownerContact?.displayName,
      assignedPhone: ownerContact?.phone,
      model: typeof bizRaw.lastClientSync.model === 'string' ? bizRaw.lastClientSync.model : undefined,
      manufacturer: typeof bizRaw.lastClientSync.manufacturer === 'string' ? bizRaw.lastClientSync.manufacturer : undefined,
      androidVersion: typeof bizRaw.lastClientSync.androidVersion === 'string' ? bizRaw.lastClientSync.androidVersion : undefined,
      androidSdkInt: typeof bizRaw.lastClientSync.androidSdkInt === 'number' ? bizRaw.lastClientSync.androidSdkInt : undefined,
      appVersion: bizRaw.lastClientSync.appVersion || undefined,
      appVersionCode: typeof bizRaw.lastClientSync.appVersionCode === 'number' ? bizRaw.lastClientSync.appVersionCode : undefined,
      lastSeenAt: syncAt,
      lastSyncAt: syncAt,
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
 * Revoke or restore membership for this business.
 */
export async function setBusinessMemberStatus(
  businessId: string,
  uid: string,
  status: 'ACTIVE' | 'REVOKED',
  adminUid: string,
  adminEmail: string,
): Promise<BusinessMemberDoc> {
  const bizRef = db.collection('businesses').doc(businessId);
  const memberRef = bizRef.collection('members').doc(uid);
  const indexRef = db.collection('users').doc(uid).collection('businessMemberships').doc(businessId);
  const before = await db.runTransaction(async tx => {
    const [biz, member, index] = await Promise.all([tx.get(bizRef), tx.get(memberRef), tx.get(indexRef)]);
    if (!biz.exists) throw new Error('Business not found');
    const business = biz.data()!;
    const isOwner = (business.ownerUserId || business.ownerUid) === uid;
    if (!member.exists && !isOwner) throw new Error('Member not found');
    if (status === 'ACTIVE' && member.exists && member.get('status') !== 'ACTIVE') {
      await checkMemberCapacity(tx, bizRef);
    }
    const previous: FirebaseFirestore.DocumentData = member.data() || { role: 'OWNER', status: 'ACTIVE' };
    const role = isOwner ? 'OWNER' : previous.role === 'OWNER' ? 'MANAGER' : previous.role;
    tx.update(bizRef, { memberAdmissionAt: FieldValue.serverTimestamp() });
    tx.set(memberRef, {
      ...(!member.exists && {
        businessId, userId: uid, role: 'OWNER', outletScope: 'ALL_OUTLETS', assignedOutletIds: [],
        invitedByUserId: uid, createdByUserId: uid, createdAt: FieldValue.serverTimestamp(),
      }),
      ...(member.exists && !member.get('createdByUserId') && {
        createdByUserId: member.get('invitedByUserId') || business.ownerUserId || business.ownerUid || uid,
      }),
      ...(previous.displayName && { name: previous.name || previous.displayName }),
      role, status, adminRevoked: status === 'REVOKED', ownerTransferRevocationAt: FieldValue.delete(),
      updatedByUserId: adminUid,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    tx.set(indexRef, {
      businessId, userId: uid, businessDisplayName: business.displayName || business.name || businessId,
      role, status, updatedAt: FieldValue.serverTimestamp(),
      ...(!index.exists && { createdAt: FieldValue.serverTimestamp() }),
    }, { merge: true });
    tx.set(db.collection('users').doc(uid).collection('posActivity').doc(), {
      action: status === 'REVOKED' ? 'Business access revoked' : 'Business access restored',
      at: new Date().toISOString(), businessId,
    });
    return { role, status: previous.status, email: previous.email, phone: previous.phone,
      displayName: previous.displayName, createdAt: previous.createdAt };
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.member_status',
    resourceType: 'business',
    resourceId: businessId,
    before: { uid, status: before.status || 'ACTIVE' },
    after: { uid, status },
  });

  void sendBusinessSyncPush(businessId, 'member_status_updated');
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

  await devRef.set(nextDoc, { merge: true });
  if (nextDoc.uid) await db.collection('users').doc(nextDoc.uid).collection('posActivity').add({
    action: 'Device revoked', at: now, businessId, deviceId: trimmedDev,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.device_revoke',
    resourceType: 'business',
    resourceId: businessId,
    after: { deviceId: trimmedDev, revokedBy: adminEmail },
  });

  void sendBusinessSyncPush(businessId, 'device_revoked');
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
    forceReauthSource: 'manual_logout',
    updatedAt: FieldValue.serverTimestamp(),
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.force_logout',
    resourceType: 'business',
    resourceId: businessId,
    after: { revokedUidsCount, forceReauthAt },
  });

  void sendBusinessSyncPush(businessId, 'force_logout');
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
  const updateUrl = appUpdateUrl(raw.updateUrl) ?? appUpdateUrl(raw.downloadUrl);
  const policy: ClientAppPolicyDoc = {
    minSupportedAppVersion: raw.minSupportedAppVersion || '1.0.0',
    minVersionCode: validVersionCode(raw.minVersionCode),
    latestAppVersion: raw.latestAppVersion || '1.0.0',
    forceUpdate: Boolean(raw.forceUpdate),
    maintenanceMode: Boolean(raw.maintenanceMode),
    maintenanceMessage: typeof raw.maintenanceMessage === 'string' ? raw.maintenanceMessage : '',
    downloadUrl: updateUrl,
    updateUrl,
    updatedAt: raw.updatedAt,
    updatedBy: raw.updatedBy,
  };
  clientPolicyCache = { value: policy, expiresAtMs: now + 15_000 };
  return policy;
}

export async function updateClientAppPolicy(
  payload: Partial<Omit<ClientAppPolicyDoc, 'minVersionCode'>> & { minVersionCode?: number | null },
  adminUid: string,
  adminEmail: string,
): Promise<ClientAppPolicyDoc> {
  const semverRe = /^\d+\.\d+\.\d+$/;
  const minVer = String(payload.minSupportedAppVersion || '1.0.0').trim();
  const latestVer = String(payload.latestAppVersion || minVer).trim();
  if (!semverRe.test(minVer) || !semverRe.test(latestVer)) {
    throw new Error('App versions must be in semantic X.Y.Z format (e.g., 1.4.0)');
  }
  const before = await getClientAppPolicy();
  const minVersionCode = payload.minVersionCode === undefined ? before.minVersionCode : validVersionCode(payload.minVersionCode);
  if (payload.minVersionCode != null && minVersionCode === undefined) {
    throw new Error('Minimum Android build must be a positive whole number');
  }
  const requestedUrl = payload.updateUrl ?? payload.downloadUrl;
  const updateUrl = requestedUrl === undefined ? before.updateUrl : appUpdateUrl(requestedUrl);
  if (requestedUrl !== undefined && requestedUrl !== '' && !updateUrl) {
    throw new Error('Enter a valid HTTPS update link or leave it blank');
  }

  const now = new Date().toISOString();
  const next: ClientAppPolicyDoc = {
    minSupportedAppVersion: minVer,
    minVersionCode,
    latestAppVersion: latestVer,
    forceUpdate: Boolean(payload.forceUpdate),
    maintenanceMode: Boolean(payload.maintenanceMode),
    maintenanceMessage: typeof payload.maintenanceMessage === 'string'
      ? payload.maintenanceMessage.trim().slice(0, 300)
      : '',
    updateUrl,
    downloadUrl: updateUrl,
    updatedAt: now,
    updatedBy: adminEmail,
  };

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
 * Permanently remove a business after its Trash recovery period. Firebase
 * Auth identities may be shared across businesses and are managed separately.
 */
export async function terminateBusiness(
  businessId: string,
  adminUid: string,
  adminEmail: string,
  options?: { force?: boolean },
): Promise<{
  businessId: string;
  deletedMembers: number;
  deletedDevices: number;
  deletedPayments: number;
  deletedErrors: number;
  deletedAccount: boolean;
}> {
  const bizRef = db.collection('businesses').doc(businessId);
  const force = Boolean(options?.force);
  const before = await db.runTransaction(async tx => {
    const snapshot = await tx.get(bizRef);
    if (!snapshot.exists) throw new Error('Business not found');
    const isArchived = snapshot.get('status') === 'ARCHIVED' || Boolean(snapshot.get('trash'));
    if (!isArchived) {
      throw new Error('Archive or move this business to Trash before deleting it permanently');
    }
    if (!force && !canPurgeBusiness(snapshot.get('trash'))) {
      throw new Error('This business is still in its Trash recovery period');
    }
    if (snapshot.get('trash') && !snapshot.get('trash.purgingAt')) {
      tx.update(bizRef, { 'trash.purgingAt': new Date().toISOString() });
    }
    return snapshot.data()!;
  });

  const [membersSnap, devicesSnap, accSnap, paymentsSnap, errorsSnap, invitesSnap] = await Promise.all([
    bizRef.collection('members').get(),
    bizRef.collection('devices').get(),
    db.collection('accounts').where('businessId', '==', businessId).get(),
    db.collection('subscriptionPayments').where('businessId', '==', businessId).get(),
    db.collection('businessErrors').where('businessId', '==', businessId).get(),
    db.collection('businessInvitations').where('businessId', '==', businessId).get(),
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
  for (const inv of invitesSnap.docs) refsToDelete.push(inv.ref);

  const deletedAccount = !accSnap.empty;
  for (const account of accSnap.docs) refsToDelete.push(account.ref);

  refsToDelete.push(db.collection('subscriptions').doc(businessId));

  // Deduplicate refs by path and commit in batches of 200
  const uniqueRefs = Array.from(new Map(refsToDelete.map((r) => [r.path, r])).values());
  for (let i = 0; i < uniqueRefs.length; i += 200) {
    const batch = db.batch();
    for (const ref of uniqueRefs.slice(i, i + 200)) {
      batch.delete(ref);
    }
    await batch.commit();
  }

  await db.recursiveDelete(bizRef);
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

/**
 * Normalize business ownership, owner/staff member hierarchy, membership index links,
 * contact directory fields, and default outlet so cloud lookups stay consistent.
 */
export async function repairBusinessHierarchyAndLinks(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<{
  businessId: string;
  ownerUid: string | null;
  syncedMembers: number;
  demotedExtraOwners: number;
  createdMainOutlet: boolean;
  linkedAccountCreated: boolean;
}> {
  const bizRef = db.collection('businesses').doc(businessId);
  const bizSnap = await bizRef.get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }
  const bizData = bizSnap.data() || {};
  let ownerUid = String(bizData.ownerUserId || bizData.ownerUid || '').trim();
  let authUser: any = null;

  if (ownerUid) {
    try {
      authUser = await auth.getUser(ownerUid);
    } catch {
      authUser = null;
    }
  }
  if (!authUser && typeof bizData.ownerEmail === 'string' && bizData.ownerEmail.trim()) {
    try {
      authUser = await auth.getUserByEmail(bizData.ownerEmail.trim());
      if (!ownerUid) ownerUid = authUser.uid;
    } catch {
      // ignore if owner email is not registered in Auth
    }
  }
  const candidatePhone = String(bizData.ownerPhoneE164 || bizData.phone || '').trim();
  if (!authUser && /^\+[1-9]\d{6,14}$/.test(candidatePhone)) {
    try {
      authUser = await auth.getUserByPhoneNumber(candidatePhone);
      if (!ownerUid) ownerUid = authUser.uid;
    } catch {
      // ignore if owner phone is not registered in Auth
    }
  }

  const businessDisplayName = String(bizData.displayName || bizData.name || businessId);
  const resolvedPhone =
    typeof bizData.ownerPhoneE164 === 'string' && /^\+[1-9]\d{6,14}$/.test(bizData.ownerPhoneE164.trim())
      ? bizData.ownerPhoneE164.trim()
      : typeof authUser?.phoneNumber === 'string' && /^\+[1-9]\d{6,14}$/.test(authUser.phoneNumber)
        ? authUser.phoneNumber
        : typeof bizData.phone === 'string' && /^\+[1-9]\d{6,14}$/.test(bizData.phone.trim())
          ? bizData.phone.trim()
          : undefined;
  const resolvedEmail =
    typeof bizData.ownerEmail === 'string' && bizData.ownerEmail.trim()
      ? bizData.ownerEmail.trim().toLowerCase()
      : typeof authUser?.email === 'string'
        ? authUser.email.trim().toLowerCase()
        : undefined;

  const [membersSnap, outletsSnap, accountsSnap] = await Promise.all([
    bizRef.collection('members').get(),
    bizRef.collection('outlets').get(),
    db.collection('accounts').where('businessId', '==', businessId).limit(1).get(),
  ]);

  const batch = db.batch();
  const timestamp = FieldValue.serverTimestamp();
  let linkedAccountCreated = false;
  let linkedAccountId = accountsSnap.empty ? '' : accountsSnap.docs[0].id;

  if (accountsSnap.empty && ownerUid && authUser) {
    const accRef = db.collection('accounts').doc();
    const nowIso = new Date().toISOString();
    linkedAccountId = accRef.id;
    linkedAccountCreated = true;
    batch.set(accRef, {
      id: accRef.id,
      businessId,
      email: resolvedEmail || authUser.email || '',
      firebaseUid: ownerUid,
      status: authUser.disabled ? 'DISABLED' : 'ACTIVE',
      createdAt: nowIso,
      updatedAt: nowIso,
      createdBy: adminUid,
    });
  }

  const bizPatch: Record<string, any> = {
    updatedAt: timestamp,
    ...(ownerUid ? { ownerUserId: ownerUid, ownerUid } : {}),
    ...(linkedAccountId && !bizData.accountId ? { accountId: linkedAccountId } : {}),
    ...(resolvedPhone ? { ownerPhoneE164: resolvedPhone, ...(!bizData.phone ? { phone: resolvedPhone } : {}) } : {}),
    ...(resolvedEmail ? { ownerEmail: resolvedEmail } : {}),
  };
  batch.set(bizRef, bizPatch, { merge: true });

  let syncedMembers = 0;
  let demotedExtraOwners = 0;
  let ownerMemberSeen = false;

  for (const mDoc of membersSnap.docs) {
    const mData = mDoc.data() || {};
    const uid = mDoc.id;
    const isPrimaryOwner = Boolean(ownerUid && uid === ownerUid);
    if (isPrimaryOwner) ownerMemberSeen = true;
    const rawRole = String(mData.role || 'STAFF').toUpperCase();
    const normalizedRole = isPrimaryOwner ? 'OWNER' : rawRole === 'OWNER' ? 'MANAGER' : rawRole;
    if (!isPrimaryOwner && rawRole === 'OWNER') {
      demotedExtraOwners += 1;
    }
    const status = String(mData.status || 'ACTIVE').toUpperCase();
    batch.set(
      mDoc.ref,
      {
        businessId,
        userId: uid,
        role: normalizedRole,
        status,
        ...(isPrimaryOwner && authUser?.email && !mData.email ? { email: authUser.email } : {}),
        ...(isPrimaryOwner && authUser?.phoneNumber && !mData.phone ? { phone: authUser.phoneNumber } : {}),
        updatedAt: timestamp,
      },
      { merge: true },
    );
    batch.set(
      db.collection('users').doc(uid).collection('businessMemberships').doc(businessId),
      {
        businessId,
        userId: uid,
        businessDisplayName,
        role: normalizedRole,
        status,
        updatedAt: timestamp,
        ...(!mData.createdAt ? { createdAt: timestamp } : {}),
      },
      { merge: true },
    );
    syncedMembers += 1;
  }

  if (ownerUid && !ownerMemberSeen) {
    batch.set(
      bizRef.collection('members').doc(ownerUid),
      {
        businessId,
        userId: ownerUid,
        role: 'OWNER',
        status: 'ACTIVE',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        invitedByUserId: ownerUid,
        ...(resolvedEmail ? { email: resolvedEmail } : {}),
        ...(resolvedPhone ? { phone: resolvedPhone } : {}),
        createdAt: timestamp,
        updatedAt: timestamp,
      },
      { merge: true },
    );
    batch.set(
      db.collection('users').doc(ownerUid).collection('businessMemberships').doc(businessId),
      {
        businessId,
        userId: ownerUid,
        businessDisplayName,
        role: 'OWNER',
        status: 'ACTIVE',
        createdAt: timestamp,
        updatedAt: timestamp,
      },
      { merge: true },
    );
    syncedMembers += 1;
  }

  const activeOutletExists = outletsSnap.docs.some((o) => (o.data()?.status || 'ACTIVE') === 'ACTIVE');
  let createdMainOutlet = false;
  if (!activeOutletExists) {
    createdMainOutlet = true;
    batch.set(
      bizRef.collection('outlets').doc('main'),
      {
        id: 'main',
        businessId,
        name: 'Main Outlet',
        displayName: 'Main Outlet',
        status: 'ACTIVE',
        createdAt: timestamp,
        updatedAt: timestamp,
      },
      { merge: true },
    );
  }

  await batch.commit();

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.repair_hierarchy',
    resourceType: 'business',
    resourceId: businessId,
    after: {
      ownerUid: ownerUid || null,
      syncedMembers,
      demotedExtraOwners,
      createdMainOutlet,
      linkedAccountCreated,
    },
  });

  void sendBusinessSyncPush(businessId, 'hierarchy_repaired');
  return {
    businessId,
    ownerUid: ownerUid || null,
    syncedMembers,
    demotedExtraOwners,
    createdMainOutlet,
    linkedAccountCreated,
  };
}

/**
 * Trigger an immediate FCM background sync push for a business's connected devices.
 */
export async function triggerBusinessSyncPush(
  businessId: string,
  adminUid: string,
  adminEmail: string,
): Promise<{ businessId: string; pushedAt: string }> {
  const bizSnap = await db.collection('businesses').doc(businessId).get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }
  const pushedAt = new Date().toISOString();
  await db.collection('businesses').doc(businessId).set(
    {
      lastAdminPushAt: pushedAt,
      updatedAt: FieldValue.serverTimestamp(),
    },
    { merge: true },
  );
  await sendBusinessSyncPush(businessId, 'admin_manual_sync');
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'biz.sync_push',
    resourceType: 'business',
    resourceId: businessId,
    after: { pushedAt },
  });
  return { businessId, pushedAt };
}
