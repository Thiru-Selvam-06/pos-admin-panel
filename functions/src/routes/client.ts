import { Router } from 'express';
import { PosUserRequest } from '../middleware/pos-user-auth';
import { db } from '../lib/firebase-admin';
import { toIsoString, getClientAppPolicy } from '../lib/business-service';
import { compareSemver } from '../middleware/sanitize';
import { getSubscription, ensureBusinessRulePolicy } from '../lib/subscription-service';
import { buildSignedTicketForBusiness } from '../lib/ticket-service';
import { getPlan } from '../lib/plan-service';
import {
  dismissBroadcastForUser,
  listActiveBroadcastsForUser,
} from '../lib/broadcast-service';
import { reportBusinessError } from '../lib/error-log-service';

const router = Router();

interface MembershipCheckResult {
  authorized: boolean;
  role: string;
  memberStatus: string;
  businessData: any;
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

  const isOwner =
    businessData?.ownerUserId === uid || businessData?.ownerUid === uid;

  const memberSnap = await db
    .collection('businesses')
    .doc(businessId)
    .collection('members')
    .doc(uid)
    .get();

  const memberData = memberSnap.exists ? (memberSnap.data() as any) : null;
  const memberStatus = memberData?.status || (isOwner ? 'ACTIVE' : 'NONE');
  const role = memberData?.role || (isOwner ? 'OWNER' : 'NONE');
  const authorized = isOwner || (memberSnap.exists && memberData?.status === 'ACTIVE');

  return {
    authorized,
    role,
    memberStatus,
    businessData,
  };
}

/**
 * GET /client/me
 * Discover businesses and current admin-monitored statuses for the signed-in POS user.
 */
router.get('/me', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const [ownedSnap1, ownedSnap2, membershipSnap] = await Promise.all([
      db.collection('businesses').where('ownerUserId', '==', uid).get(),
      db.collection('businesses').where('ownerUid', '==', uid).get(),
      db.collection('users').doc(uid).collection('businessMemberships').get(),
    ]);

    const businessIds = new Set<string>();
    const rawMap = new Map<string, any>();

    for (const doc of [...ownedSnap1.docs, ...ownedSnap2.docs]) {
      businessIds.add(doc.id);
      rawMap.set(doc.id, doc.data());
    }
    for (const mDoc of membershipSnap.docs) {
      const mData = mDoc.data() as any;
      if (mData?.status === 'ACTIVE') {
        businessIds.add(mDoc.id);
      }
    }

    const entries = await Promise.all(
      Array.from(businessIds).map(async (bizId) => {
        const raw = rawMap.get(bizId) ?? (await db.collection('businesses').doc(bizId).get()).data();
        if (!raw) return null;
        const sub = await getSubscription(bizId);
        return {
          businessId: bizId,
          name: raw.displayName || raw.name || raw.businessPhone || bizId,
          status: raw.status || 'ACTIVE',
          planTier: raw.planTier || 'FREE',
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
      res.status(400).json({ success: false, error: 'businessId query parameter is required' });
      return;
    }

    const access = await verifyPosBusinessAccess(businessId, uid);
    if (!access) {
      res.status(404).json({ success: false, error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({
        success: false,
        error: 'Access revoked or not a member of this business',
        data: { memberStatus: access.memberStatus },
      });
      return;
    }

    const biz = access.businessData;
    await ensureBusinessRulePolicy(businessId);
    const businessStatus = (biz.status || 'ACTIVE') as 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';
    const deviceId = typeof req.query.deviceId === 'string' ? req.query.deviceId.trim() : '';
    const appVersion = typeof req.query.appVersion === 'string' ? req.query.appVersion.trim() : '';

    const [subscription, signedTicket, appPolicy, deviceSnap] = await Promise.all([
      getSubscription(businessId),
      buildSignedTicketForBusiness(businessId, { writeAudit: false, uid, deviceId }),
      getClientAppPolicy(),
      deviceId ? db.collection('businesses').doc(businessId).collection('devices').doc(deviceId).get() : Promise.resolve(null),
    ]);

    const deviceData = deviceSnap?.exists ? (deviceSnap.data() as any) : null;
    const deviceRevoked = deviceData?.status === 'REVOKED';
    const versionBelowMin =
      Boolean(appVersion) && compareSemver(appVersion, appPolicy.minSupportedAppVersion) < 0;
    const updateRequired = versionBelowMin;

    const planDoc = subscription?.planId && !subscription.isUnassignedTrial
      ? await getPlan(subscription.planId)
      : null;

    const subStatus = subscription?.status || 'TRIAL';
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

    if (deviceRevoked) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = 'This device has been revoked by administrator. Please sign in again on an authorized device.';
    } else if (appPolicy.maintenanceMode) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = appPolicy.maintenanceMessage || 'Service is currently under scheduled maintenance.';
    } else if (appPolicy.forceUpdate && versionBelowMin) {
      accessMode = 'BLOCKED';
      canRead = false;
      canWrite = false;
      blockReason = `App update required (minimum v${appPolicy.minSupportedAppVersion}). Please update to continue.`;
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

    res.json({
      success: true,
      data: {
        business: {
          id: businessId,
          name: biz.displayName || biz.name || biz.businessPhone || businessId,
          displayName: biz.displayName || biz.name || undefined,
          phone: biz.businessPhone || biz.phone || undefined,
          status: businessStatus,
          planTier: biz.planTier || 'FREE',
          updatedAt: toIsoString(biz.updatedAt ?? biz.createdAt, biz.updatedAtMs ?? biz.createdAtMs),
        },
        membership: {
          uid,
          role: access.role,
          status: access.memberStatus,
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
          limits: signedTicket.limits,
          hasCustomOverrides: Boolean(biz.accessOverrides),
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
        },
        appPolicy,
        ticket: signedTicket,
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
      res.status(404).json({ success: false, error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({ success: false, error: 'Access revoked or not authorized for this business' });
      return;
    }

    const deviceId = typeof req.body?.deviceId === 'string' ? req.body.deviceId.trim() : '';
    if (!deviceId || deviceId.length > 140) {
      res.status(400).json({success:false,code:'DEVICE_REQUIRED',error:'A valid device ID is required'});
      return;
    }
    const ticket = await buildSignedTicketForBusiness(businessId, { writeAudit: false, uid, deviceId });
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
      res.status(404).json({ success: false, error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({ success: false, error: 'Access revoked or not authorized for this business' });
      return;
    }

    const trimmedDeviceId =
      typeof deviceId === 'string' && deviceId.trim() ? deviceId.trim().slice(0, 140) : 'android-unknown';
    const trimmedVersion =
      typeof appVersion === 'string' && appVersion.trim() ? appVersion.trim().slice(0, 64) : 'unknown';

    const deviceRef = db
      .collection('businesses')
      .doc(trimmedBiz)
      .collection('devices')
      .doc(trimmedDeviceId);
    const existingDevice = await deviceRef.get();
    if (existingDevice.exists && existingDevice.data()?.status === 'REVOKED') {
      res.status(403).json({
        success: false,
        error: 'This device has been revoked by administrator',
      });
      return;
    }

    const ackAt = new Date().toISOString();
    const lastClientSync = {
      at: ackAt,
      uid,
      email: req.userEmail || '',
      deviceId: trimmedDeviceId,
      appVersion: trimmedVersion,
      acknowledgedPlanId: acknowledgedPlanId ? String(acknowledgedPlanId) : null,
      acknowledgedPlanVersion: Number.isFinite(Number(acknowledgedPlanVersion))
        ? Number(acknowledgedPlanVersion)
        : null,
      acknowledgedState: acknowledgedState ? String(acknowledgedState) : null,
      acknowledgedBusinessStatus: acknowledgedBusinessStatus ? String(acknowledgedBusinessStatus) : null,
    };

    await Promise.all([
      db.collection('businesses').doc(trimmedBiz).set({ lastClientSync }, { merge: true }),
      deviceRef.set(
        {
          deviceId: trimmedDeviceId,
          uid,
          email: req.userEmail || '',
          appVersion: trimmedVersion,
          lastSyncAt: ackAt,
          status: 'ACTIVE',
          updatedAt: ackAt,
        },
        { merge: true },
      ),
    ]);

    res.json({
      success: true,
      data: {
        acknowledged: true,
        businessId: trimmedBiz,
        lastClientSync,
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
router.get('/notifications', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const businessId = String(req.query.businessId || '').trim();
    let subStatus: 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN' | undefined;
    if (businessId) {
      const sub = await getSubscription(businessId);
      subStatus = sub?.status;
    }
    const notifications = await listActiveBroadcastsForUser({
      uid,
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
router.post('/errors', async (req: PosUserRequest, res) => {
  try {
    const uid = req.userUid!;
    const businessId = String(req.body?.businessId || '').trim();
    if (!businessId) {
      res.status(400).json({ success: false, error: 'businessId is required' });
      return;
    }

    const access = await verifyPosBusinessAccess(businessId, uid);
    if (!access) {
      res.status(404).json({ success: false, error: 'Business not found' });
      return;
    }
    if (!access.authorized) {
      res.status(403).json({ success: false, error: 'Access revoked or not authorized for this business' });
      return;
    }

    const bizName = String(
      access.businessData?.displayName || access.businessData?.name || access.businessData?.businessPhone || businessId,
    );

    const created = await reportBusinessError({
      businessId,
      businessName: bizName,
      uid,
      userEmail: req.userEmail,
      deviceId: req.body?.deviceId,
      appVersion: req.body?.appVersion,
      severity: req.body?.severity,
      code: req.body?.code,
      screen: req.body?.screen,
      message: String(req.body?.message || ''),
      stackTrace: req.body?.stackTrace,
      metadata: typeof req.body?.metadata === 'object' ? req.body.metadata : undefined,
    });

    res.status(201).json({ success: true, data: created });
  } catch (error) {
    console.error('Client /errors telemetry error:', error);
    res.status(400).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to record business error',
    });
  }
});

export default router;
