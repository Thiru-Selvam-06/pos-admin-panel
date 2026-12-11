import { createHash } from 'node:crypto';
import { FieldPath } from 'firebase-admin/firestore';
import { getMessaging, type Message } from 'firebase-admin/messaging';
import { auth, db } from './firebase-admin';
import { getSubscription } from './subscription-service';
import type { BroadcastNotificationDoc } from '../types';
import { BROADCASTS, TARGETED_BROADCASTS, matchesBroadcastTarget } from './broadcast-target';

export const PUSH_JOBS = 'posBroadcastPushJobs';
const DEVICES = 'posPushDevices';
const BATCH_SIZE = 100;

export async function registerPushDevice(data: { uid: string; businessId: string; deviceId: string; token: string }) {
  const id = createHash('sha256').update(data.deviceId).digest('hex');
  await db.collection(DEVICES).doc(id).set({ ...data, registeredAt: new Date().toISOString() });
}

export async function dispatchPushJob(id: string) {
  const ref = db.collection(PUSH_JOBS).doc(id);
  const leaseUntil = new Date(Date.now() + 90_000).toISOString();
  const job = await db.runTransaction(async tx => {
    const current = await tx.get(ref);
    if (!current.exists || current.get('dueAt') > new Date().toISOString()) return null;
    tx.update(ref, { dueAt: leaseUntil });
    return current.data()!;
  });
  if (!job) return;

  const snapshot = await db.collection(job.targeted ? TARGETED_BROADCASTS : BROADCASTS).doc(id).get();
  const notice = snapshot.data() as BroadcastNotificationDoc | undefined;
  const cutoff = notice?.expiresAt ? Date.parse(notice.expiresAt) : Date.parse(notice?.scheduledFor || '') + 86400_000;
  if (!notice || notice.status === 'CANCELLED' || cutoff <= Date.now()) {
    await ref.delete();
    return;
  }
  let registrations = db.collection(DEVICES).orderBy(FieldPath.documentId());
  if (notice.targetDeviceId) registrations = registrations.where('deviceId', '==', notice.targetDeviceId);
  else if (notice.targetBusinessId) registrations = registrations.where('businessId', '==', notice.targetBusinessId);
  registrations = registrations.limit(BATCH_SIZE);
  const batch = await (job.after ? registrations.startAfter(job.after) : registrations).get();
  if (batch.empty) { await ref.delete(); return; }

  const uidList = [...new Set<string>(batch.docs.map(device => device.get('uid')))];
  const identities = await auth.getUsers(uidList.map(uid => ({ uid })));
  const activeUsers = new Set(identities.users.filter(user => !user.disabled).map(user => user.uid));
  const workspaceCache = new Map<string, Promise<boolean>>();
  function eligibleWorkspace(businessId: string) {
    const cached = workspaceCache.get(businessId);
    if (cached) return cached;
    const lookup = (async () => {
      const biz = await db.collection('businesses').doc(businessId).get();
      if (!biz.exists || ['ARCHIVED', 'SUSPENDED'].includes(biz.get('status'))) return false;
      if (notice!.targetAudience === 'ALL') return true;
      const sub = await getSubscription(businessId);
      if (notice!.targetAudience === 'TRIAL') return sub?.status === 'TRIAL';
      return sub?.status === 'PAID' || sub?.status === 'EXPIRING';
    })();
    workspaceCache.set(businessId, lookup);
    return lookup;
  }
  const eligible = (await Promise.all(batch.docs.map(async registration => {
    const { uid, businessId, deviceId, token } = registration.data();
    if (!matchesBroadcastTarget(notice, { uid, businessId, deviceId }) ||
        !activeUsers.has(uid) || !(await eligibleWorkspace(businessId))) return null;
    const business = db.collection('businesses').doc(businessId);
    const [member, biz, device, dismissed] = await Promise.all([
      business.collection('members').doc(uid).get(), business.get(),
      business.collection('devices').doc(deviceId).get(),
      db.collection('users').doc(uid).collection('dismissedNotifications').doc(id).get(),
    ]);
    const isMember = member.exists ? member.get('status') === 'ACTIVE' :
      (biz.get('ownerUserId') || biz.get('ownerUid')) === uid;
    if (!isMember || device.get('status') !== 'ACTIVE' || dismissed.exists) return null;
    const message: Message = {
      token,
      data: { kind: 'markos_broadcast', broadcastId: id, businessId, uid },
      android: {
        priority: notice.priority !== 'INFO' || notice.imageUrl ? 'high' : 'normal',
        ttl: Math.max(0, Math.min(86400_000, cutoff - Date.now())),
      },
    };
    return { registration, token, message };
  }))).filter(entry => entry !== null);

  if (eligible.length) {
    const result = await getMessaging().sendEach(eligible.map(entry => entry.message));
    let retry = false;
    await Promise.all(result.responses.map(async (response, index) => {
      if (response.success) return;
      if (response.error?.code === 'messaging/registration-token-not-registered') {
        const { registration, token } = eligible[index];
        await db.runTransaction(async tx => {
          if ((await tx.get(registration.ref)).get('token') === token) tx.delete(registration.ref);
        });
      } else {
        retry = true;
      }
    }));
    if (retry && (job.retries || 0) < 3) {
      await ref.update({ retries: (job.retries || 0) + 1 });
      return;
    }
  }
  if (batch.size < BATCH_SIZE) await ref.delete();
  else await ref.update({ after: batch.docs[batch.size - 1].id, dueAt: new Date().toISOString(), retries: 0 });
}

export async function dispatchDuePushJobs() {
  const due = await db.collection(PUSH_JOBS).where('dueAt', '<=', new Date().toISOString()).limit(10).get();
  const results = await Promise.allSettled(due.docs.map(job => dispatchPushJob(job.id)));
  for (const result of results) {
    if (result.status === 'rejected') console.error('Broadcast push dispatch failed', result.reason?.code || 'unknown');
  }
}

/**
 * Send a high-priority silent FCM data wakeup to all active registered POS devices for a business
 * so admin edits (name, plan, access overrides, blocks, device/member revocations) reflect within seconds.
 */
export async function sendBusinessSyncPush(businessId: string, reason: string): Promise<number> {
  if (!businessId || process.env.NODE_ENV === 'test') return 0;
  try {
    const snap = await db.collection(DEVICES).where('businessId', '==', businessId).get();
    if (snap.empty) return 0;

    const triggeredAt = new Date().toISOString();
    const targets: { ref: FirebaseFirestore.DocumentReference; message: Message }[] = [];
    for (const doc of snap.docs) {
      const token = String(doc.get('token') || '').trim();
      const deviceId = String(doc.get('deviceId') || '').trim();
      const uid = String(doc.get('uid') || '').trim();
      if (!token) continue;
      targets.push({
        ref: doc.ref,
        message: {
          token,
          data: {
            kind: 'markos_sync',
            businessId,
            deviceId,
            ...(uid ? { uid } : {}),
            reason,
            triggeredAt,
          },
          android: {
            priority: 'high',
            ttl: 300_000,
          },
        },
      });
    }
    if (targets.length === 0) return 0;
    let totalSent = 0;
    for (let i = 0; i < targets.length; i += 500) {
      const chunk = targets.slice(i, i + 500);
      const res = await getMessaging().sendEach(chunk.map((t) => t.message));
      totalSent += res.successCount;
      await Promise.all(
        res.responses.map((r, idx) =>
          !r.success && r.error?.code === 'messaging/registration-token-not-registered'
            ? chunk[idx].ref.delete().catch(() => undefined)
            : Promise.resolve(),
        ),
      );
    }
    return totalSent;
  } catch (err) {
    console.warn('Silent business sync push skipped/failed:', err);
    return 0;
  }
}
