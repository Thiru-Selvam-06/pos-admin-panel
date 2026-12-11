import crypto from 'crypto';
import { BroadcastNotificationDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { db, storage } from './firebase-admin';
import { PUSH_JOBS } from './broadcast-push-service';
import { BROADCASTS, TARGETED_BROADCASTS, matchesBroadcastTarget } from './broadcast-target';
import { supportId } from './device-support';

function resolveDefaultBucketName(): string {
  const envBucket = process.env.FIREBASE_STORAGE_BUCKET;
  if (envBucket) return envBucket;
  const cfg = process.env.FIREBASE_CONFIG ? JSON.parse(process.env.FIREBASE_CONFIG) : null;
  if (cfg?.storageBucket) return String(cfg.storageBucket);
  const projectId = process.env.GCLOUD_PROJECT || process.env.GCP_PROJECT || 'pos-development-7fa10';
  return `${projectId}.firebasestorage.app`;
}

async function tryUploadImageToStorage(
  broadcastId: string,
  dataUri: string,
): Promise<{ imageUrl: string; imageStoragePath: string } | null> {
  const match = /^data:(image\/(png|jpe?g|webp|gif));base64,([A-Za-z0-9+/=]+)$/i.exec(dataUri);
  if (!match) return null;

  const contentType = match[1].toLowerCase();
  const extRaw = match[2].toLowerCase();
  const ext = extRaw === 'jpeg' ? 'jpg' : extRaw;
  const buffer = Buffer.from(match[3], 'base64');
  const objectPath = `broadcasts/${broadcastId}.${ext}`;
  const downloadToken = crypto.randomUUID();

  try {
    const bucket = storage.bucket(resolveDefaultBucketName());
    const file = bucket.file(objectPath);
    await file.save(buffer, {
      metadata: {
        contentType,
        cacheControl: 'public, max-age=31536000',
        metadata: {
          firebaseStorageDownloadTokens: downloadToken,
          broadcastId,
        },
      },
    });
    const imageUrl = `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(objectPath)}?alt=media&token=${downloadToken}`;
    return { imageUrl, imageStoragePath: objectPath };
  } catch (err) {
    console.warn('Firebase Storage upload skipped (falling back to inline Firestore image):', err instanceof Error ? err.message : err);
    return null;
  }
}

async function deleteStorageObjectIfPresent(doc: Partial<BroadcastNotificationDoc>): Promise<void> {
  const bucketName = resolveDefaultBucketName();
  const paths = new Set<string>();
  if (doc.imageStoragePath && typeof doc.imageStoragePath === 'string') {
    paths.add(doc.imageStoragePath);
  }
  if (typeof doc.imageUrl === 'string' && doc.imageUrl.includes('firebasestorage.googleapis.com')) {
    const m = /\/o\/([^?]+)/.exec(doc.imageUrl);
    if (m?.[1]) {
      try {
        paths.add(decodeURIComponent(m[1]));
      } catch {
        // Ignore malformed encoded path
      }
    }
  }
  for (const objectPath of paths) {
    try {
      await storage.bucket(bucketName).file(objectPath).delete({ ignoreNotFound: true });
    } catch (err) {
      console.warn(`Failed to delete Firebase Storage object "${objectPath}":`, err instanceof Error ? err.message : err);
    }
  }
}

let broadcastCache: { items: BroadcastNotificationDoc[]; expiresAtMs: number } | null = null;

async function getCachedRecentBroadcasts(): Promise<BroadcastNotificationDoc[]> {
  const now = Date.now();
  if (broadcastCache && now < broadcastCache.expiresAtMs) {
    return broadcastCache.items;
  }
  const snap = await db
    .collection(BROADCASTS)
    .orderBy('createdAt', 'desc')
    .limit(50)
    .get();
  const items = snap.docs.map((doc) => doc.data() as BroadcastNotificationDoc);
  broadcastCache = { items, expiresAtMs: now + 15_000 };
  return items;
}

export async function listBroadcasts(limit = 50): Promise<BroadcastNotificationDoc[]> {
  const safeLimit = Math.min(Math.max(1, limit), 100);
  const snapshots = await Promise.all([BROADCASTS, TARGETED_BROADCASTS].map(collection =>
    db.collection(collection).orderBy('createdAt', 'desc').limit(safeLimit).get(),
  ));

  const nowMs = Date.now();
  return snapshots.flatMap(snapshot => snapshot.docs).map((doc) => {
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
  }).sort((left, right) => right.createdAt.localeCompare(left.createdAt)).slice(0, safeLimit);
}

export async function createBroadcast(
  payload: {
    title: string;
    message: string;
    imageUrl?: string;
    priority?: 'INFO' | 'WARNING' | 'URGENT';
    kind?: 'REMINDER' | 'ALERT';
    targetAudience?: 'ALL' | 'TRIAL' | 'PAID';
    targetBusinessId?: string;
    targetDeviceId?: string;
    sendMode?: 'IMMEDIATE' | 'SCHEDULED';
    scheduledFor?: string;
    expiresAt?: string;
    displaySeconds?: number;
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
  const { targetBusinessId, targetDeviceId } = payload;
  let targetBusinessName: string | undefined;
  let targetDeviceName: string | undefined;
  let targetUid: string | undefined;
  if ((targetBusinessId !== undefined && !supportId(targetBusinessId)) ||
      (targetDeviceId !== undefined && (!targetBusinessId || !supportId(targetDeviceId)))) {
    throw new Error('Choose a valid business and device for the notification');
  }
  if (targetBusinessId) {
    const business = db.collection('businesses').doc(targetBusinessId);
    const [biz, device] = await Promise.all([
      business.get(), targetDeviceId ? business.collection('devices').doc(targetDeviceId).get() : null,
    ]);
    if (!biz.exists || ['ARCHIVED', 'SUSPENDED'].includes(biz.get('status'))) throw new Error('The target business is not active');
    targetBusinessName = biz.get('displayName') || biz.get('name') || 'Selected business';
    if (targetDeviceId) {
      targetUid = device?.get('uid');
      if (device?.get('status') !== 'ACTIVE' || !targetUid) throw new Error('The target device is not active');
      targetDeviceName = device.get('model') || 'Android device';
    }
  }

  const displaySeconds = payload.displaySeconds ?? 10;
  if (!Number.isInteger(displaySeconds) || displaySeconds < 1 || displaySeconds > 300) {
    throw new Error('Display duration must be a whole number from 1 to 300 seconds');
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
    if (expMs <= Math.max(nowMs, Date.parse(scheduledFor))) {
      throw new Error('Delivery cutoff must be after the notification becomes active');
    }
    expiresAt = new Date(expMs).toISOString();
  }

  let imageUrl: string | null = null;
  let imageStoragePath: string | null = null;
  const ref = db.collection(targetBusinessId ? TARGETED_BROADCASTS : BROADCASTS).doc();

  if (typeof payload.imageUrl === 'string' && payload.imageUrl.trim()) {
    const trimmedImg = payload.imageUrl.trim();
    const isHttps = /^https:\/\//i.test(trimmedImg);
    const isDataImage = /^data:image\/(png|jpe?g|webp|gif);base64,/i.test(trimmedImg);
    if (!isHttps && !isDataImage) {
      throw new Error('Image must be an HTTPS URL or a valid PNG/JPEG/WEBP/GIF image upload');
    }
    if (isDataImage) {
      if (trimmedImg.length > 600_000) {
        throw new Error('Uploaded notification image is too large (max ~450 KB). Please use a smaller image or an image URL.');
      }
      const uploaded = await tryUploadImageToStorage(ref.id, trimmedImg);
      if (uploaded) {
        imageUrl = uploaded.imageUrl;
        imageStoragePath = uploaded.imageStoragePath;
      } else {
        imageUrl = trimmedImg;
      }
    } else {
      imageUrl = trimmedImg;
    }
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

  const doc: BroadcastNotificationDoc = {
    id: ref.id,
    title,
    message,
    imageUrl,
    ...(imageStoragePath ? { imageStoragePath } : {}),
    priority,
    kind: payload.kind === 'REMINDER' ? 'REMINDER' : 'ALERT',
    targetAudience,
    targetBusinessId, targetBusinessName, targetDeviceId, targetDeviceName, targetUid,
    sendMode,
    scheduledFor,
    expiresAt,
    displaySeconds,
    showAsPopup: Boolean(imageUrl) || priority === 'URGENT' || (payload.showAsPopup ?? false),
    status,
    createdAt: nowIso,
    createdByUid: adminUid,
    createdByEmail: adminEmail,
  };

  const batch = db.batch();
  batch.set(ref, doc);
  batch.set(db.collection(PUSH_JOBS).doc(ref.id), { dueAt: scheduledFor, targeted: Boolean(targetBusinessId) });
  await batch.commit();
  broadcastCache = null;

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'broadcast.create',
    resourceType: 'config',
    resourceId: doc.id,
    after: {
      id: doc.id,
      title: doc.title,
      targetAudience: doc.targetAudience,
      targetBusinessId: doc.targetBusinessId || null,
      targetDeviceId: doc.targetDeviceId || null,
      sendMode: doc.sendMode,
      imageStoragePath: imageStoragePath ?? null,
    },
  });

  return doc;
}

export async function cancelBroadcast(
  id: string,
  adminUid: string,
  adminEmail: string,
): Promise<void> {
  const broadcast = await db.collection(BROADCASTS).doc(id).get();
  const snap = broadcast.exists ? broadcast : await db.collection(TARGETED_BROADCASTS).doc(id).get();
  if (!snap.exists) {
    throw new Error('Notification not found');
  }
  const before = snap.data() as BroadcastNotificationDoc;

  // Delete image object from Firebase Storage (if uploaded/stored) AND remove broadcast doc
  await Promise.all([
    deleteStorageObjectIfPresent(before),
    snap.ref.delete(),
    db.collection(PUSH_JOBS).doc(id).delete(),
  ]);
  broadcastCache = null;

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'broadcast.delete',
    resourceType: 'config',
    resourceId: id,
    before: {
      id: before.id,
      deletedFromStorage: Boolean(before.imageStoragePath),
    },
  });
}

export async function listActiveBroadcastsForUser(params: {
  uid: string;
  businessId?: string;
  deviceId?: string;
  subscriptionStatus?: 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN';
}): Promise<BroadcastNotificationDoc[]> {
  const nowMs = Date.now();
  const [recentBroadcasts, dismissedSnap, businessBroadcasts] = await Promise.all([
    getCachedRecentBroadcasts(),
    db.collection('users').doc(params.uid).collection('dismissedNotifications').get(),
    params.businessId ? db.collection(TARGETED_BROADCASTS).where('targetBusinessId', '==', params.businessId)
      .orderBy('createdAt', 'desc').limit(50).get() : null,
  ]);

  const dismissedIds = new Set(dismissedSnap.docs.map((d) => d.id));
  const isTrialUser = params.subscriptionStatus === 'TRIAL' || !params.subscriptionStatus;

  const notices = new Map(recentBroadcasts.map(broadcast => [broadcast.id, broadcast]));
  for (const doc of businessBroadcasts?.docs ?? []) notices.set(doc.id, doc.data() as BroadcastNotificationDoc);
  return [...notices.values()]
    .filter((b) => {
      if (!matchesBroadcastTarget(b, params)) return false;
      if (b.status === 'CANCELLED') return false;
      if (dismissedIds.has(b.id)) return false;
      const schedMs = new Date(b.scheduledFor).getTime();
      if (!Number.isFinite(schedMs) || schedMs > nowMs) return false;
      if (b.expiresAt) {
        const expMs = new Date(b.expiresAt).getTime();
        if (Number.isFinite(expMs) && expMs < nowMs) return false;
      }
      if (b.targetAudience === 'TRIAL' && !isTrialUser) return false;
      if (b.targetAudience === 'PAID' && !['PAID', 'EXPIRING'].includes(params.subscriptionStatus || '')) return false;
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
