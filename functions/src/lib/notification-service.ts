import { db } from './firebase-admin';

export interface AdminNotificationDoc {
  id: string;
  type: 'PLAN_CREATED' | 'PLAN_ASSIGNED' | 'PLAN_CHANGED' | 'PLAN_PUBLISHED' | 'PLAN_DELETED' | 'SYSTEM';
  title: string;
  message: string;
  link?: string;
  read: boolean;
  actorEmail: string;
  createdAt: string;
  metadata?: Record<string, unknown>;
}

export async function createAdminNotification(params: {
  type: AdminNotificationDoc['type'];
  title: string;
  message: string;
  link?: string;
  actorEmail: string;
  metadata?: Record<string, unknown>;
}): Promise<AdminNotificationDoc> {
  const ref = db.collection('adminNotifications').doc();
  const doc: AdminNotificationDoc = {
    id: ref.id,
    type: params.type,
    title: params.title,
    message: params.message,
    link: params.link,
    read: false,
    actorEmail: params.actorEmail,
    createdAt: new Date().toISOString(),
    metadata: params.metadata,
  };

  await ref.set(doc);
  return doc;
}

export async function listAdminNotifications(limit = 30): Promise<{
  notifications: AdminNotificationDoc[];
  unreadCount: number;
}> {
  const safeLimit = Math.min(Math.max(1, limit), 100);
  const snap = await db
    .collection('adminNotifications')
    .orderBy('createdAt', 'desc')
    .limit(safeLimit)
    .get();

  const notifications = snap.docs.map((d) => ({ id: d.id, ...d.data() } as AdminNotificationDoc));
  const unreadCount = notifications.filter((n) => !n.read).length;
  return { notifications, unreadCount };
}

export async function markNotificationRead(id: string): Promise<void> {
  const ref = db.collection('adminNotifications').doc(id);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Notification not found');
  }
  await ref.update({ read: true });
}

export async function markAllNotificationsRead(): Promise<number> {
  const snap = await db
    .collection('adminNotifications')
    .where('read', '==', false)
    .limit(100)
    .get();

  if (snap.empty) return 0;

  const batch = db.batch();
  for (const d of snap.docs) {
    batch.update(d.ref, { read: true });
  }
  await batch.commit();
  return snap.size;
}

export async function deleteAdminNotification(id: string): Promise<void> {
  const ref = db.collection('adminNotifications').doc(id);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Notification not found');
  }
  await ref.delete();
}

export async function clearAdminNotifications(readOnly = false): Promise<number> {
  let query: FirebaseFirestore.Query = db.collection('adminNotifications');
  if (readOnly) {
    query = query.where('read', '==', true);
  }
  const snap = await query.limit(100).get();
  if (snap.empty) return 0;

  const batch = db.batch();
  for (const d of snap.docs) {
    batch.delete(d.ref);
  }
  await batch.commit();
  return snap.size;
}
