import { BroadcastNotificationDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { db } from './firebase-admin';

const COLLECTION = 'userBroadcastNotifications';

export async function listBroadcasts(limit = 50): Promise<BroadcastNotificationDoc[]> {
  const safeLimit = Math.min(Math.max(1, limit), 100);
  const snap = await db
    .collection(COLLECTION)
    .orderBy('createdAt', 'desc')
    .limit(safeLimit)
    .get();

  const nowMs = Date.now();
  return snap.docs.map((doc) => {
    const data = doc.data() as BroadcastNotificationDoc;
    const schedMs = new Date(data.scheduledFor).getTime();
    const effectiveStatus =
      data.status === 'SCHEDULED' && Number.isFinite(schedMs) && schedMs <= nowMs
        ? 'SENT'
        : data.status;
    return {
      ...data,
      id: doc.id,
      status: effectiveStatus,
    };
  });
}

export async function createBroadcast(
  payload: {
    title: string;
    message: string;
    imageUrl?: string;
    priority?: 'INFO' | 'WARNING' | 'URGENT';
    targetAudience?: 'ALL' | 'TRIAL' | 'PAID';
    sendMode?: 'IMMEDIATE' | 'SCHEDULED';
    scheduledFor?: string;
    expiresAt?: string;
    showAsPopup?: boolean;
  },
  adminUid: string,
  adminEmail: string,
): Promise<BroadcastNotificationDoc> {
  const title = String(payload.title || '').trim();
  const message = String(payload.message || '').trim();
  if (!title || !message) {
    throw new Error('Title and message are required');
  }

  let imageUrl: string | null = null;
  if (typeof payload.imageUrl === 'string' && payload.imageUrl.trim()) {
    const trimmedImg = payload.imageUrl.trim();
    const isHttp = /^https?:\/\//i.test(trimmedImg);
    const isDataImage = /^data:image\/(png|jpe?g|webp|gif);base64,/i.test(trimmedImg);
    if (!isHttp && !isDataImage) {
      throw new Error('Image must be an HTTP/HTTPS URL or a valid PNG/JPEG/WEBP/GIF image upload');
    }
    if (trimmedImg.length > 600_000) {
      throw new Error('Uploaded notification image is too large (max ~450 KB). Please use a smaller image or an image URL.');
    }
    imageUrl = trimmedImg;
  }

  const nowMs = Date.now();
  const nowIso = new Date(nowMs).toISOString();
  const sendMode = payload.sendMode === 'SCHEDULED' ? 'SCHEDULED' : 'IMMEDIATE';

  let scheduledFor = nowIso;
  if (sendMode === 'SCHEDULED') {
    if (!payload.scheduledFor) {
      throw new Error('scheduledFor timestamp is required for scheduled notifications');
    }
    const ms = new Date(payload.scheduledFor).getTime();
    if (!Number.isFinite(ms)) {
      throw new Error('Invalid scheduledFor date/time');
    }
    scheduledFor = new Date(ms).toISOString();
  }

  let expiresAt: string | null = null;
  if (payload.expiresAt) {
    const expMs = new Date(payload.expiresAt).getTime();
    if (!Number.isFinite(expMs)) {
      throw new Error('Invalid expiresAt date/time');
    }
    expiresAt = new Date(expMs).toISOString();
  }

  const priority =
    payload.priority === 'URGENT' || payload.priority === 'WARNING' ? payload.priority : 'INFO';
  const targetAudience =
    payload.targetAudience === 'TRIAL' || payload.targetAudience === 'PAID'
      ? payload.targetAudience
      : 'ALL';

  const schedMs = new Date(scheduledFor).getTime();
  const status: BroadcastNotificationDoc['status'] =
    sendMode === 'IMMEDIATE' || schedMs <= nowMs ? 'SENT' : 'SCHEDULED';

  const ref = db.collection(COLLECTION).doc();
  const doc: BroadcastNotificationDoc = {
    id: ref.id,
    title,
    message,
    imageUrl,
    priority,
    targetAudience,
    sendMode,
    scheduledFor,
    expiresAt,
    showAsPopup: payload.showAsPopup !== false,
    status,
    createdAt: nowIso,
    createdByUid: adminUid,
    createdByEmail: adminEmail,
  };

  await ref.set(doc);

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'broadcast.create',
    resourceType: 'config',
    resourceId: doc.id,
    after: {
      ...doc,
      imageUrl: doc.imageUrl
        ? doc.imageUrl.startsWith('data:')
          ? '[uploaded-image-omitted-from-audit]'
          : doc.imageUrl
        : null,
    },
  });

  return doc;
}

export async function cancelBroadcast(
  id: string,
  adminUid: string,
  adminEmail: string,
): Promise<void> {
  const ref = db.collection(COLLECTION).doc(id);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Notification not found');
  }
  const before = snap.data() as BroadcastNotificationDoc;
  await ref.delete();

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'broadcast.delete',
    resourceType: 'config',
    resourceId: id,
    before: {
      ...before,
      imageUrl: before.imageUrl
        ? before.imageUrl.startsWith('data:')
          ? '[uploaded-image-omitted-from-audit]'
          : before.imageUrl
        : null,
    },
  });
}

export async function listActiveBroadcastsForUser(params: {
  uid: string;
  subscriptionStatus?: 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN';
}): Promise<BroadcastNotificationDoc[]> {
  const nowMs = Date.now();
  const [broadcastsSnap, dismissedSnap] = await Promise.all([
    db.collection(COLLECTION).orderBy('createdAt', 'desc').limit(50).get(),
    db.collection('users').doc(params.uid).collection('dismissedNotifications').get(),
  ]);

  const dismissedIds = new Set(dismissedSnap.docs.map((d) => d.id));
  const isTrialUser = params.subscriptionStatus === 'TRIAL' || !params.subscriptionStatus;

  return broadcastsSnap.docs
    .map((doc) => doc.data() as BroadcastNotificationDoc)
    .filter((b) => {
      if (b.status === 'CANCELLED') return false;
      if (dismissedIds.has(b.id)) return false;
      const schedMs = new Date(b.scheduledFor).getTime();
      if (!Number.isFinite(schedMs) || schedMs > nowMs) return false;
      if (b.expiresAt) {
        const expMs = new Date(b.expiresAt).getTime();
        if (Number.isFinite(expMs) && expMs < nowMs) return false;
      }
      if (b.targetAudience === 'TRIAL' && !isTrialUser) return false;
      if (b.targetAudience === 'PAID' && isTrialUser) return false;
      return true;
    });
}

export async function dismissBroadcastForUser(uid: string, notificationId: string): Promise<void> {
  await db
    .collection('users')
    .doc(uid)
    .collection('dismissedNotifications')
    .doc(notificationId)
    .set({
      notificationId,
      dismissedAt: new Date().toISOString(),
    });
}
