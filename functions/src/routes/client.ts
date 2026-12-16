import { FieldValue, Timestamp } from 'firebase-admin/firestore';
import { auth } from '../lib/firebase-admin';
import { checkMemberCapacity, getAdmissionLimit } from '../lib/member-capacity';
import { Router } from 'express';
import { PosUserRequest } from '../middleware/pos-user-auth';
import { db } from '../lib/firebase-admin';
import { toIsoString } from '../lib/business-service';
import { getResolvedClientPolicy } from '../lib/app-rollout-service';
import { appUpdateRequiredMessage, isAppBelowMinimum } from '../lib/client-app-policy';
import { getSubscription, ensureBusinessRulePolicy } from '../lib/subscription-service';
import { buildSignedTicketForBusiness } from '../lib/ticket-service';
import { getPlan } from '../lib/plan-service';
import {
  dismissBroadcastForUser,
  listActiveBroadcastsForUser,
} from '../lib/broadcast-service';
import {
  InvalidBusinessErrorReport,
  createErrorScreenshotUploadUrl,
  reportBusinessError,
  uploadErrorScreenshotDirect,
} from '../lib/error-log-service';
import { registerPushDevice } from '../lib/broadcast-push-service';
import { activeAccessOverrides } from '../lib/access-overrides';
import { clientDeviceSupport, deviceMetadata, supportId } from '../lib/device-support';

const router = Router();

interface MembershipCheckResult {
  authorized: boolean;
  role: string;
  memberStatus: string;
  ownerUserId: string | null;
  displayName?: string;
  outletScope: string;
  assignedOutletIds: string[];
  permissions: string[];
  permissionsCustomized: boolean;
  memberUpdatedAt: string | null;
  businessData: any;
}

function hasStaleForceReauth(bizData: any, userAuthTime?: number): boolean {
  if (typeof bizData?.forceReauthAt !== 'string' || typeof userAuthTime !== 'number') {
    return false;
  }
  const cutoffMs = Date.parse(bizData.forceReauthAt);
  return Number.isFinite(cutoffMs) && cutoffMs > userAuthTime * 1000;
}

async function verifyPosBusinessAccess(
  businessId: string,
  uid: string,
): Promise<MembershipCheckResult | null> {
  const bizSnap = await db.collection('businesses').doc(businessId).get();
  if (!bizSnap.exists) {
    return null;
  }
  const businessData = bizSnap.data() as any;

  const ownerUserId =
    typeof businessData?.ownerUserId === 'string' && businessData.ownerUserId.trim()
      ? businessData.ownerUserId.trim()
      : typeof businessData?.ownerUid === 'string' && businessData.ownerUid.trim()
        ? businessData.ownerUid.trim()
        : null;
  const isOwner = ownerUserId === uid;

  const memberSnap = await db
    .collection('businesses')
    .doc(businessId)
    .collection('members')
    .doc(uid)
    .get();

  const memberData = memberSnap.exists ? (memberSnap.data() as any) : null;
  const memberStatus = memberData?.status || (isOwner ? 'ACTIVE' : 'NONE');
  // Normalize member rows against authoritative business owner so stale OWNER labels never elevate staff
  const rawRole = typeof memberData?.role === 'string' ? memberData.role : 'NONE';
  const role = isOwner ? 'OWNER' : rawRole === 'OWNER' ? 'MANAGER' : rawRole || 'NONE';
  const authorized = isOwner
    ? !memberSnap.exists || memberData?.status === 'ACTIVE'
    : Boolean(memberSnap.exists && memberData?.status === 'ACTIVE');

  return {
    authorized,
    role,
    memberStatus,
    ownerUserId,
    displayName: typeof memberData?.displayName === 'string' ? memberData.displayName : undefined,
    outletScope: isOwner ? 'ALL_OUTLETS' : String(memberData?.outletScope || 'ALL_OUTLETS'),
    assignedOutletIds: Array.isArray(memberData?.assignedOutletIds) ? memberData.assignedOutletIds : [],
    permissions: Array.isArray(memberData?.permissions) ? memberData.permissions : [],
    permissionsCustomized: Boolean(memberData?.permissionsCustomized),
    memberUpdatedAt: memberData?.updatedAt ? toIsoString(memberData.updatedAt) : null,
    businessData,
  };
}

async function repairBusinessTimestampsIfString(businessId: string, uid: string, bizData: any) {
  if (!bizData || typeof bizData !== 'object') return;
  const bizFix: Record<string, unknown> = {};
  if (typeof bizData.updatedAt === 'string') {
    const ms = Date.parse(bizData.updatedAt);
    bizFix.updatedAt = Number.isFinite(ms) ? Timestamp.fromMillis(ms) : FieldValue.serverTimestamp();
  }
  if (typeof bizData.createdAt === 'string') {
    const ms = Date.parse(bizData.createdAt);
    if (Number.isFinite(ms)) bizFix.createdAt = Timestamp.fromMillis(ms);
  }
  const tasks: Promise<unknown>[] = [];
  if (Object.keys(bizFix).length > 0) {
    tasks.push(db.collection('businesses').doc(businessId).update(bizFix).catch(() => undefined));
  }
  if (uid) {
    const fixTimestampDoc = (ref: FirebaseFirestore.DocumentReference) =>
      ref.get().then((snap) => {
        if (!snap.exists) return null;
        const data = snap.data() as any;
        const fix: Record<string, unknown> = {};
        if (typeof data.updatedAt === 'string') {
          const ms = Date.parse(data.updatedAt);
          fix.updatedAt = Number.isFinite(ms) ? Timestamp.fromMillis(ms) : FieldValue.serverTimestamp();
        }
        if (typeof data.createdAt === 'string') {
          const ms = Date.parse(data.createdAt);
          if (Number.isFinite(ms)) fix.createdAt = Timestamp.fromMillis(ms);
        }
        if (Object.keys(fix).length > 0) return ref.update(fix);
        return null;
      }).catch(() => undefined);

    tasks.push(
      fixTimestampDoc(db.collection('users').doc(uid).collection('businessMemberships').doc(businessId)),
      fixTimestampDoc(db.collection('businesses').doc(businessId).collection('members').doc(uid)),
    );
  }
  if (tasks.length > 0) await Promise.all(tasks);
}

async function ensureOwnerWorkspaceLinks(businessId: string, uid: string, raw: any): Promise<any> {
  if (!raw || typeof raw !== 'object') return raw;
  const isOwner = raw.ownerUserId === uid || raw.ownerUid === uid;
  const isUnclaimed = !raw.ownerUserId && !raw.ownerUid;
  if (!isOwner && !isUnclaimed) return raw;

  const businessRef = db.collection('businesses').doc(businessId);
  const memberRef = businessRef.collection('members').doc(uid);
  const indexRef = db.collection('users').doc(uid).collection('businessMemberships').doc(businessId);

  const [memberSnap, indexSnap] = await Promise.all([memberRef.get(), indexRef.get()]);
  if (memberSnap.exists && memberSnap.get('status') === 'REVOKED') return raw;

  const displayName = raw.displayName || raw.name || raw.businessPhone || businessId;
  const tasks: Promise<unknown>[] = [];
  const bizPatch: Record<string, unknown> = {};
  if (!raw.ownerUserId) bizPatch.ownerUserId = uid;
  if (!raw.ownerUid) bizPatch.ownerUid = uid;
  if (!raw.businessId) bizPatch.businessId = businessId;
  if (Object.keys(bizPatch).length > 0) {
    tasks.push(businessRef.update({ ...bizPatch, updatedAt: FieldValue.serverTimestamp() }).catch(() => undefined));
  }
  if (!memberSnap.exists) {
    tasks.push(
      memberRef.set(
        {
          businessId,
          userId: uid,
          role: 'OWNER',
          status: 'ACTIVE',
          outletScope: 'ALL_OUTLETS',
          assignedOutletIds: [],
          invitedByUserId: uid,
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true },
      ).catch(() => undefined),
    );
  }
  if (!indexSnap.exists) {
    tasks.push(
      indexRef.set(
        {
          businessId,
          userId: uid,
          businessDisplayName: displayName,
          role: 'OWNER',
          status: 'ACTIVE',
          createdAt: FieldValue.serverTimestamp(),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true },
      ).catch(() => undefined),
    );
  }
  if (tasks.length > 0) {
    await Promise.all(tasks);
    return { ...raw, ...bizPatch };
  }
  return raw;
}

// Serialize new admissions on the business document. Known devices do not consume another slot.
async function admitDevice(
  businessId: string, uid: string, id: unknown,
  endpoint: 'entitlements' | 'ticket' | 'ack' | 'notifications' | 'push',
  metadata: Record<string, unknown> = {},
): Promise<{ code: string; message: string } | null> {
  if (typeof id !== 'string' || !id.trim() || id.includes('/') || id.length > 140) {
    return { code: 'DEVICE_REQUIRED', message: 'A valid device ID is required' };
  }
  const business = db.collection('businesses').doc(businessId);
  const device = business.collection('devices').doc(id.trim());
  return db.runTransaction(async tx => {
    const [biz, member, existing] = await Promise.all([tx.get(business), tx.get(business.collection('members').doc(uid)), tx.get(device)]);
    const owner = biz.get('ownerUserId') || biz.get('ownerUid');
    if (!biz.exists || ['SUSPENDED', 'ARCHIVED'].includes(biz.get('status'))) {
      return { code: 'BUSINESS_BLOCKED', message: 'Business access revoked' };
    }
    if (member.exists ? member.get('status') !== 'ACTIVE' : owner !== uid) {
      return { code: 'MEMBER_REVOKED', message: 'Business access revoked' };
    }
    if (existing.get('status') === 'REVOKED') {
      return { code: 'DEVICE_REVOKED', message: 'This device has been revoked' };
    }
    if (existing.get('status') !== 'ACTIVE') {
      const limit = await getAdmissionLimit(tx, biz, 'deviceLimit');
      const active = await tx.get(business.collection('devices').where('status', '==', 'ACTIVE').limit(limit));
      if (active.size >= limit) {
        return { code: 'DEVICE_LIMIT_REACHED', message: 'Plan device limit reached' };
      }
      tx.update(business, { deviceAdmissionAt: new Date().toISOString() });
      tx.set(db.collection('users').doc(uid).collection('posActivity').doc(), {
        action: 'POS device registered', at: new Date().toISOString(),
      });
    }
    const now = new Date();
    const lastEndpointAt = Date.parse(String(existing.get('endpointActivity.' + endpoint) || ''));
    const endpointChanged = !Number.isFinite(lastEndpointAt) || now.getTime() - lastEndpointAt >= 60_000;
    const metadataChanged = Object.entries(metadata).some(([field, value]) => value !== undefined && value !== existing.get(field));
    if (existing.get('status') !== 'ACTIVE' || existing.get('uid') !== uid || endpointChanged || metadataChanged) {
      tx.set(device, {
        deviceId: id.trim(), uid, userUids: FieldValue.arrayUnion(uid), status: 'ACTIVE',
        lastSeenAt: now.toISOString(), endpointActivity: { [endpoint]: now.toISOString() }, ...metadata,
      }, { merge: true });
    }
    if (metadata.lastClientSync) tx.update(business, { lastClientSync: metadata.lastClientSync });
    return null;
  });
}

router.post('/invitations/:id/accept', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const user = await auth.getUser(uid);
    if (!user.phoneNumber) throw new Error('Verify the invited phone number first');
    const invite = db.collection('businessInvitations').doc(req.params.id);
    await db.runTransaction(async tx => {
      const snapshot = await tx.get(invite);
      const data = snapshot.data();
      if (!data || data.invitedPhoneE164 !== user.phoneNumber) throw new Error('Invitation unavailable for this login');
      if (data.status === 'ACCEPTED' && data.acceptedByUid === uid) return;
      if (data.status !== 'PENDING' || !['MANAGER', 'CASHIER', 'ACCOUNTANT'].includes(data.role)) {
        throw new Error('Invitation is no longer pending');
      }
      const biz = db.collection('businesses').doc(data.businessId);
      const member = biz.collection('members').doc(uid);
      const [business, existing] = await Promise.all([tx.get(biz), tx.get(member)]);
      if (business.get('status') !== 'ACTIVE' || (business.get('ownerUserId') || business.get('ownerUid')) !== data.ownerUserId) {
        throw new Error('Business or invitation is no longer active');
      }
      if (existing.get('adminRevoked') === true || existing.get('role') === 'OWNER') throw new Error('Business access unavailable');
      if (existing.get('status') === 'ACTIVE') throw new Error('You already have business access');
      await checkMemberCapacity(tx, biz);
      const timestamp = FieldValue.serverTimestamp();
      const record = {
        userId: uid, businessId: biz.id, status: 'ACTIVE', role: data.role,
        createdAt: existing.get('createdAt') || timestamp, updatedAt: timestamp,
      };
      tx.update(invite, { status: 'ACCEPTED', acceptedByUid: uid, updatedAt: timestamp });
      tx.update(biz, { memberAdmissionAt: timestamp });
      tx.set(member, {
        ...record,
        name: user.displayName || data.invitedName || user.email || user.phoneNumber || uid,
        displayName: user.displayName || data.invitedName || user.email || user.phoneNumber || uid,
        ...(user.email && { email: user.email }),
        ...(user.phoneNumber && { phone: user.phoneNumber }),
        outletScope: data.outletScope, assignedOutletIds: data.assignedOutletIds || [],
        invitedByUserId: data.invitedByUserId,
        createdByUserId: existing.get('createdByUserId') || data.invitedByUserId || data.ownerUserId,
        updatedByUserId: uid,
        invitationId: invite.id, permissions: data.permissions || [],
        permissionsCustomized: data.permissionsCustomized === true
      }, { merge: true });
      tx.set(db.collection('users').doc(uid).collection('businessMemberships').doc(biz.id), {
        ...record, businessDisplayName: data.businessDisplayName || biz.id,
      }, { merge: true });
      tx.set(db.collection('users').doc(uid).collection('posActivity').doc('invite-' + invite.id), {
        action: 'Business invitation accepted', at: new Date().toISOString(),
      });
    });
    res.json({ success: true, data: { accepted: true } });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Could not accept invitation' });
  }
});

router.post('/businesses/:businessId/members/:uid/restore', async (req: PosUserRequest, res) => {
  try {
    const actorUid = req.userUid!;
    const { businessId, uid } = req.params;
    const { role, assignedOutletIds, permissions, permissionsCustomized } = req.body;
    const isId = (value: unknown) => typeof value === 'string' && /^[\w-]{1,128}$/.test(value);
    if (!isId(businessId) || !isId(uid) || actorUid === uid ||
        !['MANAGER', 'CASHIER', 'ACCOUNTANT'].includes(role) ||
        !Array.isArray(assignedOutletIds) || assignedOutletIds.length > 25 || !assignedOutletIds.every(isId) ||
        (permissions !== undefined && (!Array.isArray(permissions) || permissions.length > 120 ||
          !permissions.every((p: unknown) => typeof p === 'string' && /^[A-Z][A-Z0-9_]{1,99}$/.test(p))))) {
      throw new Error('Invalid staff access settings');
    }
    const business = db.collection('businesses').doc(businessId);
    const member = business.collection('members').doc(uid);
    const index = db.collection('users').doc(uid).collection('businessMemberships').doc(businessId);
    await db.runTransaction(async tx => {
      const [biz, actor, existing, membership] = await Promise.all([
        tx.get(business), tx.get(business.collection('members').doc(actorUid)), tx.get(member), tx.get(index),
      ]);
      if (biz.get('status') !== 'ACTIVE' ||
          (biz.get('ownerUserId') || biz.get('ownerUid')) !== actorUid ||
          actor.get('role') !== 'OWNER' || actor.get('status') !== 'ACTIVE') throw new Error('Active owner access required');
      if (!existing.exists || existing.get('role') === 'OWNER' || existing.get('adminRevoked') === true) {
        throw new Error('This membership cannot be restored by the business owner');
      }
      const outlets = await Promise.all(assignedOutletIds.map(id => tx.get(business.collection('outlets').doc(id))));
      if (outlets.some(outlet => outlet.get('status') !== 'ACTIVE')) throw new Error('Select active outlets');
      if (existing.get('status') !== 'ACTIVE') await checkMemberCapacity(tx, business);
      const updatedAt = FieldValue.serverTimestamp();
      tx.update(business, { memberAdmissionAt: updatedAt });
      const existingCreator = existing.get('createdByUserId') || existing.get('invitedByUserId') || actorUid;
      const memberName = existing.get('displayName') || existing.get('name');
      tx.update(member, {
        role, status: 'ACTIVE', updatedAt, updatedByUserId: actorUid, createdByUserId: existingCreator,
        ...(memberName && { name: memberName, displayName: memberName }),
        assignedOutletIds: [...new Set(assignedOutletIds)],
        outletScope: assignedOutletIds.length ? 'ASSIGNED_OUTLETS' : 'ALL_OUTLETS',
        ...(permissions !== undefined && { permissions, permissionsCustomized: permissionsCustomized !== false }),
      });
      tx.set(index, {
        businessId, userId: uid, role, status: 'ACTIVE', updatedAt,
        businessDisplayName: biz.get('displayName') || biz.get('name') || businessId,
        ...(!membership.exists && { createdAt: updatedAt }),
      }, { merge: true });
      tx.set(db.collection('users').doc(uid).collection('posActivity').doc(), {
        action: 'Business owner restored staff access', at: new Date().toISOString(),
      });
    });
    res.json({ success: true, data: { restored: true } });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Could not restore staff access' });
  }
});

/**
 * GET /client/me
 * Discover businesses and current admin-monitored statuses for the signed-in POS user.
 */
router.get('/me', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const authTime = req.userAuthTime;
    if (authTime) {
      const login = db.collection('users').doc(uid).collection('posActivity').doc(`login-${authTime}`);
      if (!(await login.get()).exists) {
        await login.set({ action: 'MarkOS signed in', at: new Date(authTime * 1000).toISOString() });
      }
    }
    const authUser = await auth.getUser(uid).catch(() => null);
    const verifiedEmails =
      authUser?.email && authUser.emailVerified
        ? Array.from(new Set([authUser.email.trim(), authUser.email.trim().toLowerCase()].filter(Boolean)))
        : [];

    const [ownedSnap1, ownedSnap2, membershipSnap, ...emailSnaps] = await Promise.all([
      db.collection('businesses').where('ownerUserId', '==', uid).get(),
      db.collection('businesses').where('ownerUid', '==', uid).get(),
      db.collection('users').doc(uid).collection('businessMemberships').get(),
      ...verifiedEmails.flatMap((em) => [
        db.collection('businesses').where('ownerEmail', '==', em).get(),
        db.collection('businesses').where('businessEmail', '==', em).get(),
      ]),
    ]);

    const businessIds = new Set<string>();
    const rawMap = new Map<string, any>();

    for (const doc of [...ownedSnap1.docs, ...ownedSnap2.docs]) {
      businessIds.add(doc.id);
      rawMap.set(doc.id, doc.data());
    }
    for (const snap of emailSnaps) {
      for (const doc of snap.docs) {
        const d = doc.data() as any;
        if (!d?.ownerUserId && !d?.ownerUid && !d?.trash && d?.status !== 'ARCHIVED') {
          businessIds.add(doc.id);
          rawMap.set(doc.id, d);
        }
      }
    }
    for (const mDoc of membershipSnap.docs) {
      const mData = mDoc.data() as any;
      if (mData?.status === 'ACTIVE') {
        businessIds.add(mDoc.id);
      }
    }

    const entries = await Promise.all(
      Array.from(businessIds).map(async (bizId) => {
        let raw = rawMap.get(bizId) ?? (await db.collection('businesses').doc(bizId).get()).data();
        if (!raw || raw.trash) return null;
        raw = await ensureOwnerWorkspaceLinks(bizId, uid, raw);
        const access = await verifyPosBusinessAccess(bizId, uid);
        if (!access?.authorized) return null;
        await repairBusinessTimestampsIfString(bizId, uid, raw);
        const sub = await getSubscription(bizId);
        return {
          businessId: bizId,
          name: raw.displayName || raw.name || raw.businessPhone || bizId,
          status: raw.status || 'ACTIVE',
          planTier: raw.planTier || 'FREE',
          ownerUserId: access.ownerUserId,
          role: access.role,
          memberStatus: access.memberStatus,
          outletScope: access.outletScope,
          assignedOutletIds: access.assignedOutletIds,
          permissions: access.permissions,
          permissionsCustomized: access.permissionsCustomized,
          memberUpdatedAt: access.memberUpdatedAt,
          subscription: sub
            ? {
                planId: sub.planId,
                planName: sub.planName || sub.planId,
                planVersion: sub.planVersion,
                status: sub.status,
                isUnassignedTrial: Boolean(sub.isUnassignedTrial),
                expiresAt: sub.expiresAt,
              }
            : null,
        };
      }),
    );

    res.json({
      success: true,
      data: {
        uid,
        email: req.userEmail || '',
        businesses: entries.filter(Boolean),
        serverTime: new Date().toISOString(),
      },
    });
  } catch (error) {
    console.error('Client /me error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load user businesses',
    });
  }
});

/**
 * GET /client/entitlements?businessId=...
 * Authoritative entitlement, admin-control enforcement, and signed offline ticket for a business.
 */
router.get('/entitlements', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const businessId = String(req.query.businessId || '').trim();
    if (!businessId) {
      res.status(400).json({ success: false, code: 'BUSINESS_ID_REQUIRED', error: 'businessId query parameter is required' });
      return;
    }

    const access = await verifyPosBusinessAccess(businessId, uid);
    if (!access) {
      res.status(404).json({ success: false, code: 'BUSINESS_NOT_FOUND', error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({
        success: false,
        code: 'MEMBER_REVOKED',
        error: 'Access revoked or not a member of this business',
        data: { memberStatus: access.memberStatus },
      });
      return;
    }

    const biz = access.businessData;
    await repairBusinessTimestampsIfString(businessId, uid, biz);
    const businessStatus = (biz.status || 'ACTIVE') as 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';
    const deviceId = typeof req.query.deviceId === 'string' ? req.query.deviceId.trim() : '';
    const appVersion = typeof req.query.appVersion === 'string' ? req.query.appVersion.trim() : '';
    if (!deviceId || deviceId.includes('/') || deviceId.length > 140) {
      res.status(400).json({ success: false, code: 'DEVICE_REQUIRED', error: 'A valid device ID is required' });
      return;
    }
    await ensureBusinessRulePolicy(businessId);

    const [subscription, signedTicket, deviceSnap] = await Promise.all([
      getSubscription(businessId),
      buildSignedTicketForBusiness(businessId, { writeAudit: false, uid, deviceId }),
      db.collection('businesses').doc(businessId).collection('devices').doc(deviceId).get(),
    ]);
    const appPolicy = await getResolvedClientPolicy({
      businessId,
      deviceId,
      subscriptionStatus: signedTicket.state,
    });

    // Legacy APKs without reportPolicySchema remain unlocked unless explicit forceUpdate is active
    const deviceData = deviceSnap.data();
    const deviceRevoked = deviceData?.status === 'REVOKED';
    const queryMeta = deviceMetadata(req.query);
    const nonEmptyMeta = Object.fromEntries(
      Object.entries(queryMeta).filter(([, v]) => v !== undefined),
    );
    if (deviceSnap.exists && !deviceRevoked && Object.keys(nonEmptyMeta).length > 0) {
      const hasMetaDiff = Object.entries(nonEmptyMeta).some(([k, v]) => deviceData?.[k] !== v);
      if (hasMetaDiff) {
        await deviceSnap.ref.set(
          {
            ...nonEmptyMeta,
            lastSeenAt: new Date().toISOString(),
          },
          { merge: true },
        ).catch(() => undefined);
      }
    }
    const versionBelowMin = isAppBelowMinimum(appPolicy, appVersion, queryMeta.appVersionCode);
    const updateRequired = versionBelowMin;

    const planDoc = subscription?.planId && !subscription.isUnassignedTrial
      ? await getPlan(subscription.planId)
      : null;

    const subStatus = signedTicket.state;
    const startsAtMs = subscription?.startsAt ? new Date(subscription.startsAt).getTime() : NaN;
    const isScheduledFuture = Number.isFinite(startsAtMs) && startsAtMs > Date.now();
    const expiresAtMs = subscription?.expiresAt ? new Date(subscription.expiresAt).getTime() : NaN;
    const daysUntilExpiry = Number.isFinite(expiresAtMs)
      ? Math.max(0, Math.ceil((expiresAtMs - Date.now()) / (24 * 60 * 60 * 1000)))
      : null;

    let accessMode: 'FULL' | 'EXPIRING_WARNING' | 'READ_ONLY' | 'BLOCKED' = 'FULL';
    let canRead = true;
    let canWrite = true;
    let blockReason: string | null = null;

    const staleReauth = hasStaleForceReauth(biz, req.userAuthTime);
    const parsedReauthMs = typeof biz.forceReauthAt === 'string' ? Date.parse(biz.forceReauthAt) : NaN;
    const forceReauthAtMs = Number.isFinite(parsedReauthMs) ? parsedReauthMs : null;

    if (deviceRevoked) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = 'This device has been revoked by administrator. Please sign in again on an authorized device.';
    } else if (staleReauth) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = 'Fresh sign-in required by administrator.';
    } else if (appPolicy.maintenanceMode) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = appPolicy.maintenanceMessage || 'Service is currently under scheduled maintenance.';
    } else if (appPolicy.forceUpdate && versionBelowMin) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = appUpdateRequiredMessage(appPolicy);
    } else if (businessStatus === 'SUSPENDED' || businessStatus === 'ARCHIVED') {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = `Business is ${businessStatus.toLowerCase()} by administrator.`;
    } else if (subStatus === 'FROZEN') {
      accessMode = 'READ_ONLY';
      canRead = true;
      canWrite = false;
      blockReason = isScheduledFuture
        ? `Subscription is scheduled to activate at ${subscription!.startsAt}.`
        : 'Subscription expired or suspended. Read-only mode: new billing is blocked until renewal.';
    } else if (subStatus === 'EXPIRING') {
      accessMode = 'EXPIRING_WARNING';
    }

    if (accessMode !== 'BLOCKED') {
      const denied = await admitDevice(businessId, uid, deviceId, 'entitlements', deviceMetadata(req.query));
      if (denied) { res.status(403).json({ success: false, code: denied.code, error: denied.message }); return; }
    }
    res.json({
      success: true,
      data: {
        business: {
          id: businessId,
          name: biz.displayName || biz.name || biz.businessPhone || businessId,
          displayName: biz.displayName || biz.name || undefined,
          phone: biz.businessPhone || biz.phone || undefined,
          ownerUserId: access.ownerUserId,
          status: businessStatus,
          planTier: biz.planTier || 'FREE',
          forceReauthAt: biz.forceReauthAt || null,
          forceReauthAtMs,
          updatedAt: toIsoString(biz.updatedAt ?? biz.createdAt, biz.updatedAtMs ?? biz.createdAtMs),
        },
        membership: {
          uid,
          role: access.role,
          status: access.memberStatus,
          displayName: access.displayName,
          outletScope: access.outletScope,
          assignedOutletIds: access.assignedOutletIds,
          permissions: access.permissions,
          permissionsCustomized: access.permissionsCustomized,
          updatedAt: access.memberUpdatedAt,
        },
        subscription: subscription
          ? {
              businessId: subscription.businessId,
              planId: subscription.planId,
              planName: subscription.planName || subscription.planId,
              planVersion: subscription.planVersion,
              status: subStatus,
              isUnassignedTrial: Boolean(subscription.isUnassignedTrial),
              startsAt: subscription.startsAt,
              expiresAt: subscription.expiresAt,
              trialEndsAt: subscription.trialEndsAt || null,
              updatedAt: subscription.updatedAt,
            }
          : null,
        plan: {
          planId: subscription?.planId || 'FREE',
          name: subscription?.planName || 'Free Trial',
          currentVersion: subscription?.planVersion || 1,
          visibility: planDoc?.visibility || 'PUBLIC',
          capabilities: signedTicket.capabilities,
          deniedCapabilities: Object.entries(signedTicket.capabilities)
            .filter(([, allowed]) => allowed === false)
            .map(([capability]) => capability),
          limits: signedTicket.limits,
          hasCustomOverrides: Boolean(activeAccessOverrides(biz.accessOverrides)),
          requiresReportPolicy: Boolean(signedTicket.requiresReportPolicy),
          reportPolicyCompatible: !signedTicket.requiresReportPolicy || req.query.reportPolicySchema === '1',
        },
        enforcement: {
          accessMode,
          canRead,
          canWrite,
          blockReason,
          daysUntilExpiry,
          updateRequired,
          deviceRevoked,
          forceReauthAt: biz.forceReauthAt || null,
          forceReauthAtMs,
        },
        appPolicy: {
          ...appPolicy,
          updateRequired,
        },
        policyVersion: signedTicket.policyVersion,
        ticket: accessMode === 'BLOCKED' ? null : signedTicket,
        serverTime: new Date().toISOString(),
      },
    });
  } catch (error) {
    console.error('Client /entitlements error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load entitlements',
    });
  }
});

/**
 * POST /client/ticket
 * Refresh signed ES256 offline entitlement ticket for an active business member.
 */
router.post('/ticket', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const businessId = String(req.body?.businessId || '').trim();
    if (!businessId) {
      res.status(400).json({ success: false, error: 'businessId is required' });
      return;
    }

    const access = await verifyPosBusinessAccess(businessId, uid);
    if (!access) {
      res.status(404).json({ success: false, code: 'BUSINESS_NOT_FOUND', error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({ success: false, code: 'MEMBER_REVOKED', error: 'Access revoked or not authorized for this business' });
      return;
    }
    if (hasStaleForceReauth(access.businessData, req.userAuthTime)) {
      res.status(401).json({
        success: false,
        code: 'FORCE_REAUTH_REQUIRED',
        error: 'Fresh sign-in required by administrator',
        data: { forceReauthAt: access.businessData.forceReauthAt },
      });
      return;
    }

    const deviceId = typeof req.body?.deviceId === 'string' ? req.body.deviceId.trim() : '';
    if (!deviceId || deviceId.includes('/') || deviceId.length > 140) {
      res.status(400).json({ success: false, code: 'DEVICE_REQUIRED', error: 'A valid device ID is required' });
      return;
    }
    const ticket = await buildSignedTicketForBusiness(businessId, { writeAudit: false, uid, deviceId });
    const policy = await getResolvedClientPolicy({
      businessId,
      deviceId,
      subscriptionStatus: ticket.state,
    });
    // Keep legacy MarkOS APKs unlocked on assigned/paid plans until an explicit App Policy / Rollout forces update
    if (policy.maintenanceMode) {
      res.status(403).json({ success: false, code: 'MAINTENANCE_MODE', error: policy.maintenanceMessage || 'Service under maintenance' }); return;
    }
    const installed = deviceMetadata(req.body || {});
    if (policy.forceUpdate && isAppBelowMinimum(policy, installed.appVersion || '', installed.appVersionCode)) {
      res.status(426).json({
        success: false, code: 'UPDATE_REQUIRED', error: appUpdateRequiredMessage(policy), data: { appPolicy: policy },
      });
      return;
    }
    if (['SUSPENDED', 'ARCHIVED'].includes(access.businessData.status)) {
      res.status(403).json({ success: false, code: 'BUSINESS_BLOCKED', error: 'Business or application access blocked' }); return;
    }
    const denial = await admitDevice(businessId, uid, deviceId, 'ticket', installed);
    if (denial) { res.status(403).json({ success: false, code: denial.code, error: denial.message }); return; }
    res.status(201).json({ success: true, data: ticket });
  } catch (error) {
    console.error('Client /ticket error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to issue client ticket',
    });
  }
});

/**
 * POST /client/ack
 * Acknowledge receipt & local application of admin changes (plan/status updates).
 */
router.post('/ack', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const {
      businessId,
      deviceId,
      appVersion,
      acknowledgedPlanId,
      acknowledgedPlanVersion,
      acknowledgedState,
      acknowledgedBusinessStatus,
    } = req.body || {};

    const trimmedBiz = String(businessId || '').trim();
    if (!trimmedBiz) {
      res.status(400).json({ success: false, error: 'businessId is required' });
      return;
    }

    const access = await verifyPosBusinessAccess(trimmedBiz, uid);
    if (!access) {
      res.status(404).json({ success: false, code: 'BUSINESS_NOT_FOUND', error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({ success: false, code: 'MEMBER_REVOKED', error: 'Access revoked or not authorized for this business' });
      return;
    }
    if (hasStaleForceReauth(access.businessData, req.userAuthTime)) {
      res.status(401).json({
        success: false,
        code: 'FORCE_REAUTH_REQUIRED',
        error: 'Fresh sign-in required by administrator',
        data: { forceReauthAt: access.businessData.forceReauthAt },
      });
      return;
    }

    const trimmedDeviceId =
      typeof deviceId === 'string' && deviceId.trim() ? deviceId.trim().slice(0, 140) : 'android-unknown';
    const trimmedVersion =
      typeof appVersion === 'string' && appVersion.trim() ? appVersion.trim().slice(0, 64) : 'unknown';

    const ackAt = new Date().toISOString();
    const deviceInfo = deviceMetadata(req.body);
    const lastClientSync = {
      at: ackAt,
      uid,
      email: req.userEmail || '',
      deviceId: trimmedDeviceId,
      appVersion: trimmedVersion,
      appVersionCode: deviceInfo.appVersionCode,
      acknowledgedPlanId: acknowledgedPlanId ? String(acknowledgedPlanId) : null,
      acknowledgedPlanVersion: Number.isFinite(Number(acknowledgedPlanVersion))
        ? Number(acknowledgedPlanVersion)
        : null,
      acknowledgedPolicyVersion: typeof req.body.acknowledgedPolicyVersion === 'string' ? req.body.acknowledgedPolicyVersion.slice(0, 16) : null,
      acknowledgedState: acknowledgedState ? String(acknowledgedState) : null,
      acknowledgedBusinessStatus: acknowledgedBusinessStatus ? String(acknowledgedBusinessStatus) : null,
    };

    const denied = await admitDevice(trimmedBiz, uid, deviceId, 'ack', {
      ...deviceInfo,
      appVersion: trimmedVersion, email: req.userEmail || '', lastSyncAt: ackAt, lastClientSync,
      acknowledgedPolicyVersion: lastClientSync.acknowledgedPolicyVersion,
    });
    if (denied) { res.status(403).json({ success: false, code: denied.code, error: denied.message }); return; }

    let policyVersionMatched: boolean | undefined;
    let expectedPolicyVersion: string | undefined;
    if (lastClientSync.acknowledgedPolicyVersion) {
      const currentTicket = await buildSignedTicketForBusiness(trimmedBiz, { writeAudit: false, uid, deviceId: trimmedDeviceId });
      expectedPolicyVersion = currentTicket.policyVersion;
      policyVersionMatched = currentTicket.policyVersion === lastClientSync.acknowledgedPolicyVersion;
    }

    res.json({
      success: true,
      data: {
        acknowledged: true,
        businessId: trimmedBiz,
        lastClientSync,
        ...(policyVersionMatched !== undefined && { policyVersionMatched, expectedPolicyVersion }),
        serverTime: ackAt,
      },
    });
  } catch (error) {
    console.error('Client /ack error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to acknowledge admin state',
    });
  }
});

/**
 * GET /client/notifications?businessId=...
 * Fetch active admin broadcast popup notifications (immediate or scheduled & due)
 */
router.post('/notifications/register', async (req: PosUserRequest, res) => {
  const { businessId, deviceId, token, fcmToken } = req.body || {};
  const rawPushToken =
    typeof token === 'string' && token.trim()
      ? token.trim()
      : typeof fcmToken === 'string' && fcmToken.trim()
        ? fcmToken.trim()
        : '';
  if (typeof businessId !== 'string' || !/^[\w-]{1,128}$/.test(businessId) ||
      typeof deviceId !== 'string' || !/^[\w-]{1,140}$/.test(deviceId) ||
      (rawPushToken && !/^[\w:-]{40,2500}$/.test(rawPushToken))) {
    res.status(400).json({ success: false, error: 'Valid business, device and push registration are required' });
    return;
  }
  try {
    const uid = req.userUid!;
    const access = await verifyPosBusinessAccess(businessId, uid);
    if (!access) { res.status(404).json({ success: false, code: 'BUSINESS_NOT_FOUND', error: 'Business not found' }); return; }
    if (!access.authorized) { res.status(403).json({ success: false, code: 'MEMBER_REVOKED', error: 'Business access unavailable' }); return; }
    if (hasStaleForceReauth(access.businessData, req.userAuthTime)) {
      res.status(401).json({ success: false, code: 'FORCE_REAUTH_REQUIRED', error: 'Fresh sign-in required by administrator' }); return;
    }
    const denial = await admitDevice(businessId, uid, deviceId, 'push', deviceMetadata(req.body || {}));
    if (denial) { res.status(403).json({ success: false, code: denial.code, error: denial.message }); return; }
    if (rawPushToken) {
      await registerPushDevice({ uid, businessId, deviceId, token: rawPushToken });
    }
    res.json({ success: true, data: { registered: Boolean(rawPushToken), metadataUpdated: true } });
  } catch {
    res.status(500).json({ success: false, error: 'Push registration temporarily unavailable' });
  }
});

router.get('/notifications', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const businessId = String(req.query.businessId || '').trim();
    let subStatus: 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN' | undefined;
    if (businessId) {
      const access = await verifyPosBusinessAccess(businessId, uid);
      if (!access?.authorized || ['SUSPENDED', 'ARCHIVED'].includes(access.businessData.status)) {
        res.status(403).json({ success: false, code: 'BUSINESS_BLOCKED', error: 'Business access unavailable' });
        return;
      }
      if (hasStaleForceReauth(access.businessData, req.userAuthTime)) {
        res.status(401).json({ success: false, code: 'FORCE_REAUTH_REQUIRED', error: 'Fresh sign-in required by administrator' });
        return;
      }
      if (req.query.deviceId) {
        const denied = await admitDevice(businessId, uid, req.query.deviceId, 'notifications', deviceMetadata(req.query));
        if (denied) { res.status(403).json({ success: false, code: denied.code, error: denied.message }); return; }
      }
      const sub = await getSubscription(businessId);
      subStatus = sub?.status;
    }
    const notifications = await listActiveBroadcastsForUser({
      uid,
      businessId: businessId || undefined,
      deviceId: typeof req.query.deviceId === 'string' ? req.query.deviceId : undefined,
      subscriptionStatus: subStatus,
    });
    res.json({
      success: true,
      data: {
        notifications,
        serverTime: new Date().toISOString(),
      },
    });
  } catch (error) {
    console.error('Client /notifications error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load user notifications',
    });
  }
});

/**
 * POST /client/notifications/:id/dismiss
 * Dismiss a popup broadcast notification for the current user
 */
router.post('/notifications/:id/dismiss', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const id = String(req.params.id || '').trim();
    if (!id) {
      res.status(400).json({ success: false, error: 'Notification ID is required' });
      return;
    }
    await dismissBroadcastForUser(uid, id);
    res.json({ success: true, data: { dismissed: true, id } });
  } catch (error) {
    console.error('Client /notifications/dismiss error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to dismiss notification',
    });
  }
});

/**
 * POST /client/errors
 * Report a POS application / sync / crash telemetry error for an active business
 */
async function deviceSupportRequest(req: PosUserRequest, res: import('express').Response) {
  const input = req.method === 'GET' ? req.query : req.body;
  if (!supportId(input?.businessId) || !supportId(input?.deviceId)) {
    res.status(400).json({ success: false, error: 'A valid business ID and device ID are required' });
    return;
  }
  try {
    const access = await verifyPosBusinessAccess(input.businessId, req.userUid!);
    if (access && hasStaleForceReauth(access.businessData, req.userAuthTime)) {
      res.status(401).json({ success: false, code: 'FORCE_REAUTH_REQUIRED', error: 'Fresh sign-in required by administrator' });
      return;
    }
    const data = await clientDeviceSupport(input.businessId, input.deviceId, req.userUid!, req.method === 'POST' ? {
      commandId: req.params.commandId || input.commandId,
      status: input.status,
      detail: input.detail ?? input.message,
      diagnostic: input.diagnostic ?? input.diagnostics,
    } : undefined);
    if (!data) {
      res.status(403).json({ success: false, code: 'DEVICE_SUPPORT_DENIED', error: 'Device support requires the active workspace and registered user' });
      return;
    }
    res.json({ success: true, data });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Device support request failed' });
  }
}

router.get('/support', deviceSupportRequest);
router.post('/support', deviceSupportRequest);
router.post('/support/:commandId/ack', deviceSupportRequest);

async function validateErrorClientContext(
  req: PosUserRequest,
  res: import('express').Response,
): Promise<{ uid: string; businessId: string; bizName: string } | null> {
  const uid = req.userUid!;
  const businessId = String(req.body?.businessId || '').trim();
  if (!businessId) {
    res.status(400).json({ success: false, code: 'BUSINESS_ID_REQUIRED', error: 'businessId is required' });
    return null;
  }

  const access = await verifyPosBusinessAccess(businessId, uid);
  if (!access) {
    res.status(404).json({ success: false, code: 'BUSINESS_NOT_FOUND', error: 'Business not found' });
    return null;
  }
  if (!access.authorized) {
    res.status(403).json({ success: false, code: 'MEMBER_REVOKED', error: 'Access revoked or not authorized for this business' });
    return null;
  }
  if (hasStaleForceReauth(access.businessData, req.userAuthTime)) {
    res.status(401).json({ success: false, code: 'FORCE_REAUTH_REQUIRED', error: 'Fresh sign-in required by administrator' });
    return null;
  }

  const rawDevId = typeof req.body?.deviceId === 'string' ? req.body.deviceId.trim() : '';
  if (rawDevId && !rawDevId.includes('/') && rawDevId.length <= 140) {
    const devSnap = await db.collection('businesses').doc(businessId).collection('devices').doc(rawDevId).get();
    if (devSnap.exists && devSnap.get('status') === 'REVOKED') {
      res.status(403).json({ success: false, code: 'DEVICE_REVOKED', error: 'This device has been revoked' });
      return null;
    }
  }

  const bizName = String(
    access.businessData?.displayName || access.businessData?.name || access.businessData?.businessPhone || businessId,
  );
  return { uid, businessId, bizName };
}

router.post('/errors/screenshot-upload-url', async (req: PosUserRequest, res) => {
  try {
    const ctx = await validateErrorClientContext(req, res);
    if (!ctx) return;
    const data = await createErrorScreenshotUploadUrl({
      businessId: ctx.businessId,
      uid: ctx.uid,
      contentType: req.body?.contentType,
      filename: req.body?.filename,
      sizeBytes: req.body?.sizeBytes ?? req.body?.byteSize,
    });
    res.json({ success: true, data });
  } catch (error) {
    if (error instanceof InvalidBusinessErrorReport) {
      res.status(400).json({ success: false, error: error.message });
      return;
    }
    console.error('Client /errors/screenshot-upload-url error:', error);
    res.status(503).json({ success: false, error: 'Screenshot upload initialization temporarily unavailable' });
  }
});

router.post('/errors/screenshot', async (req: PosUserRequest, res) => {
  try {
    const ctx = await validateErrorClientContext(req, res);
    if (!ctx) return;
    const data = await uploadErrorScreenshotDirect({
      businessId: ctx.businessId,
      uid: ctx.uid,
      contentType: req.body?.contentType,
      filename: req.body?.filename,
      dataBase64: req.body?.dataBase64 ?? req.body?.base64 ?? req.body?.imageBase64,
    });
    res.status(201).json({ success: true, data });
  } catch (error) {
    if (error instanceof InvalidBusinessErrorReport) {
      res.status(400).json({ success: false, error: error.message });
      return;
    }
    console.error('Client /errors/screenshot upload error:', error);
    res.status(503).json({ success: false, error: 'Could not upload screenshot image' });
  }
});

router.post('/errors', async (req: PosUserRequest, res) => {
  try {
    const ctx = await validateErrorClientContext(req, res);
    if (!ctx) return;

    const created = await reportBusinessError({
      businessId: ctx.businessId,
      businessName: ctx.bizName,
      uid: ctx.uid,
      userEmail: req.userEmail,
      deviceId: req.body?.deviceId,
      appVersion: req.body?.appVersion,
      model: req.body?.model,
      androidVersion: req.body?.androidVersion,
      manufacturer: req.body?.manufacturer,
      androidSdkInt: req.body?.androidSdkInt,
      appVersionCode: req.body?.appVersionCode,
      occurredAt: req.body?.occurredAt,
      occurredAtMs: req.body?.occurredAtMs,
      eventId: req.body?.eventId,
      clientEventId: req.body?.clientEventId,
      severity: req.body?.severity,
      code: req.body?.code,
      screen: req.body?.screen ?? req.body?.module,
      module: req.body?.module,
      diagnosticsJson: req.body?.diagnosticsJson,
      databaseSchemaVersion: req.body?.databaseSchemaVersion,
      screenshotAttached: req.body?.screenshotAttached,
      screenshotKey: req.body?.screenshotKey,
      screenshotUrl: req.body?.screenshotUrl,
      screenshotFilename: req.body?.screenshotFilename,
      screenshotSizeBytes: req.body?.screenshotSizeBytes,
      message: String(req.body?.message || ''),
      stackTrace: req.body?.stackTrace,
      metadata: typeof req.body?.metadata === 'object' ? req.body.metadata : undefined,
    });

    if ('duplicate' in created) {
      res.status(200).json({ success: true, data: { ...created, errorId: created.id } });
      return;
    }
    res.status(201).json({ success: true, data: { ...created.entry, errorId: created.entry.id } });
  } catch (error) {
    if (error instanceof InvalidBusinessErrorReport) {
      res.status(400).json({ success: false, error: error.message });
      return;
    }
    console.error('Client /errors telemetry error:', error);
    res.status(503).json({
      success: false,
      error: 'Could not record this error report. Retry using the same event ID.',
    });
  }
});

export default router;
