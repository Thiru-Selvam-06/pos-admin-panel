import { Router } from 'express';
import { FieldValue } from 'firebase-admin/firestore';
import { AuthenticatedRequest } from '../types';
import { requireCapability, requireSuperAdmin } from '../middleware/auth';
import { auth, db } from '../lib/firebase-admin';
import { writeAuditLog } from '../lib/audit-service';
import { checkMemberCapacity } from '../lib/member-capacity';
import { toIsoString } from '../lib/business-service';
import { updatePosLogin } from '../lib/pos-login-service';

const router = Router();
const roles = ['MANAGER', 'CASHIER', 'ACCOUNTANT'];

router.get('/', requireCapability('biz.list'), async (req, res, next) => {
  try {
    const query = String(req.query.q || '').trim();
    if (!/^\+\d{7,15}$/.test(query) && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(query)) {
      res.status(400).json({ success: false, error: 'Enter an email or international phone number' });
      return;
    }
    const user = query.startsWith('+') ? await auth.getUserByPhoneNumber(query) : await auth.getUserByEmail(query);
    const [index, owned, legacy] = await Promise.all([
      db.collection('users').doc(user.uid).collection('businessMemberships').get(),
      db.collection('businesses').where('ownerUserId', '==', user.uid).get(),
      db.collection('businesses').where('ownerUid', '==', user.uid).get(),
    ]);
    const ids = [...new Set([...index.docs, ...owned.docs, ...legacy.docs].map(d => d.id))];
    const businesses = await Promise.all(ids.map(async businessId => {
      const ref = db.collection('businesses').doc(businessId);
      const [business, member, devices, sharedDevices, outlets] = await Promise.all([
        ref.get(), ref.collection('members').doc(user.uid).get(),
        ref.collection('devices').where('uid', '==', user.uid).get(),
        ref.collection('devices').where('userUids', 'array-contains', user.uid).get(),
        ref.collection('outlets').get(),
      ]);
      if (!business.exists) return null;
      const role = member.get('role') || ((business.get('ownerUserId') || business.get('ownerUid')) === user.uid ? 'OWNER' : null);
      if (!role) return null;
      return {
        businessId, role, name: business.get('displayName') || business.get('name') || businessId,
        status: member.get('status') || 'ACTIVE', permissions: member.get('permissions') || [],
        permissionsCustomized: member.get('permissionsCustomized') === true,
        assignedOutletIds: member.get('assignedOutletIds') || [],
        outlets: outlets.docs.map(d => ({ id: d.id, name: d.get('name') || d.id })),
        devices: [...new Map([...devices.docs, ...sharedDevices.docs].map(d => [d.id, d])).values()]
          .map(d => ({ id: d.id, status: d.get('status'), model: d.get('model'),
            lastSeenAt: d.get('lastSeenAt') || d.get('lastSyncAt') })),
      };
    }));
    const [history, posActivity] = await Promise.all([
      db.collection('adminAuditLogs').where('resourceId', '==', user.uid).limit(100).get(),
      db.collection('users').doc(user.uid).collection('posActivity').orderBy('at', 'desc').limit(50).get(),
    ]);
    res.json({ success: true, data: {
      uid: user.uid, name: user.displayName, email: user.email, phone: user.phoneNumber, disabled: user.disabled,
      lastLogin: user.metadata.lastSignInTime, businesses: businesses.filter(Boolean),
      activity: [...history.docs, ...posActivity.docs]
        .map(d => ({ action: d.get('action'), at: toIsoString(d.get('timestamp') || d.get('at')) }))
        .sort((a, b) => b.at.localeCompare(a.at)).slice(0, 50),
    } });
  } catch (error) {
    if ((error as { code?: string }).code === 'auth/user-not-found') {
      res.json({ success: true, data: null });
      return;
    }
    next(error);
  }
});

router.patch('/:uid', requireSuperAdmin, async (req: AuthenticatedRequest, res, next) => {
  try {
    const uid = req.params.uid;
    const [user, admin] = await Promise.all([auth.getUser(uid), db.collection('admins').doc(uid).get()]);
    if (admin.exists || user.customClaims?.admin === true) {
      res.status(400).json({ success: false, error: 'Use Admins to manage administrator logins' });
      return;
    }
    const action = req.body.action;
    if (!['block', 'unblock', 'logout'].includes(action)) {
      res.status(400).json({ success: false, error: 'Unknown user action' });
      return;
    }
    await updatePosLogin(uid, action);
    await writeAuditLog({
      adminUid: req.adminUid!, adminEmail: req.admin!.email, action: 'pos.user.' + action,
      resourceType: 'account', resourceId: uid,
    });
    res.json({ success: true, data: { updated: true } });
  } catch (error) {
    next(error);
  }
});

router.get('/staff/outlets/:businessId', requireCapability('biz.edit'), async (req, res, next) => {
  try {
    const business = db.collection('businesses').doc(req.params.businessId);
    const [biz, outlets] = await Promise.all([
      business.get(), business.collection('outlets').where('status', '==', 'ACTIVE').get(),
    ]);
    if (!biz.exists) {
      res.status(404).json({ success: false, error: 'Business not found' });
      return;
    }
    res.json({ success: true, data: {
      name: biz.get('displayName') || biz.get('name') || business.id,
      outlets: outlets.docs.map(doc => ({ id: doc.id, name: doc.get('displayName') || doc.get('name') || doc.id })),
    } });
  } catch (error) {
    next(error);
  }
});

router.post('/staff', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId, role, phone, uid, existingLookup, permissionKeys } = req.body;
    const { assignedOutletIds = [] } = req.body;
    const isId = (id: unknown): id is string => typeof id === 'string' && /^[\w-]{1,128}$/.test(id);
    if (!isId(businessId) || !roles.includes(role) || !Array.isArray(assignedOutletIds) ||
        assignedOutletIds.length > 25 || !assignedOutletIds.every(isId) ||
        (permissionKeys !== undefined && (!Array.isArray(permissionKeys) || permissionKeys.length > 120 ||
          !permissionKeys.every((p: unknown) => typeof p === 'string' && /^[A-Z][A-Z0-9_]{1,99}$/.test(p))))) {
      throw new Error('Choose a valid business, staff role, outlets and permissions');
    }
    const business = db.collection('businesses').doc(businessId);
    const access = {
      role, outletScope: assignedOutletIds.length ? 'ASSIGNED_OUTLETS' : 'ALL_OUTLETS',
      assignedOutletIds: [...new Set<string>(assignedOutletIds)],
      permissions: [...new Set<string>(permissionKeys || [])], permissionsCustomized: permissionKeys !== undefined,
    };
    if (uid !== undefined && !isId(uid)) throw new Error('Invalid user ID');
    let user: Awaited<ReturnType<typeof auth.getUser>> | null = uid ? await auth.getUser(uid) : null;
    if (!user && typeof existingLookup === 'string' && existingLookup.trim()) {
      const lookup = existingLookup.trim();
      try {
        if (lookup.includes('@')) {
          user = await auth.getUserByEmail(lookup);
        } else if (/^\+[1-9]\d{6,14}$/.test(lookup)) {
          user = await auth.getUserByPhoneNumber(lookup);
        } else if (isId(lookup)) {
          user = await auth.getUser(lookup);
        }
      } catch {
        user = null;
      }
      if (!user) {
        throw new Error(`No registered POS user found for "${lookup}". Switch to Invite new staff by phone to invite someone new.`);
      }
    }
    if (!user && (typeof phone !== 'string' || !/^\+[1-9]\d{6,14}$/.test(phone))) throw new Error('Enter a valid staff phone number');
    const ref = user ? business.collection('members').doc(user.uid) : db.collection('businessInvitations').doc();
    await db.runTransaction(async tx => {
      const biz = await tx.get(business);
      const owner = biz.get('ownerUserId') || biz.get('ownerUid');
      if (biz.get('status') !== 'ACTIVE' || !owner) throw new Error('An active business with a linked owner is required');
      const outlets = await Promise.all(access.assignedOutletIds.map(id => tx.get(business.collection('outlets').doc(id))));
      if (outlets.some(outlet => outlet.get('status') !== 'ACTIVE')) throw new Error('Select active outlets from this business');
      const existing = await tx.get(ref);
      if (user?.uid === owner || existing.get('role') === 'OWNER') throw new Error('Use Transfer ownership to change the owner');
      if (existing.get('adminRevoked') === true) throw new Error('Restore this member before changing their access');
      if (existing.get('status') !== 'ACTIVE') await checkMemberCapacity(tx, business);
      const name = biz.get('displayName') || biz.get('name') || businessId;
      const timestamp = FieldValue.serverTimestamp();
      if (!user) {
        tx.set(ref, {
          ...access, businessId, invitationId: ref.id, ownerUserId: owner, invitedByUserId: owner,
          createdByUserId: owner, updatedByUserId: req.adminUid,
          businessDisplayName: name, invitedPhoneE164: phone, invitedName: phone, status: 'PENDING', createdAt: timestamp, updatedAt: timestamp,
        });
      } else {
        const staffName = user.displayName || user.email || user.phoneNumber || user.uid;
        const member = {
          businessId, userId: user.uid, role, status: 'ACTIVE',
          name: staffName, displayName: staffName,
          ...(user.email && { email: user.email }),
          ...(user.phoneNumber && { phone: user.phoneNumber }),
          updatedByUserId: req.adminUid,
          updatedAt: timestamp,
        };
        tx.update(business, { memberAdmissionAt: timestamp });
        tx.set(ref, {
          ...member, ...access,
          createdByUserId: existing.get('createdByUserId') || existing.get('invitedByUserId') || owner,
          ...(!existing.exists && { createdAt: timestamp, invitedByUserId: owner }),
        }, { merge: true });
        const index = db.collection('users').doc(user.uid).collection('businessMemberships').doc(businessId);
        tx.set(index, { ...member, businessDisplayName: name, ...(!existing.exists && { createdAt: timestamp }) }, { merge: true });
      }
    });
    await writeAuditLog({
      adminUid: req.adminUid!, adminEmail: req.admin!.email, action: user ? 'pos.staff.access' : 'pos.staff.invite',
      resourceType: 'account', resourceId: user?.uid || ref.id, metadata: { businessId, role },
    });
    res.status(201).json({ success: true, data: { saved: true } });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Could not save staff access' });
  }
});

export default router;
