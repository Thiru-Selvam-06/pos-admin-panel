import { BusinessErrorLogDoc } from '../types';
import { db } from './firebase-admin';
import { createHash } from 'node:crypto';

const COLLECTION = 'businessErrors';

export async function reportBusinessError(params: {
  businessId: string;
  businessName?: string;
  uid?: string;
  userEmail?: string;
  deviceId?: string;
  appVersion?: string;
  model?: unknown;
  androidVersion?: unknown;
  appVersionCode?: unknown;
  occurredAt?: unknown;
  eventId?: unknown;
  severity?: 'WARN' | 'ERROR' | 'FATAL';
  code?: string;
  screen?: string;
  message: string;
  stackTrace?: string;
  metadata?: Record<string, unknown>;
}): Promise<BusinessErrorLogDoc> {
  const message = String(params.message || '').trim().slice(0, 1000);
  if (!message) {
    throw new Error('Error message is required');
  }

  const sevRaw = String(params.severity || 'ERROR').toUpperCase();
  const severity: BusinessErrorLogDoc['severity'] =
    sevRaw === 'FATAL' || sevRaw === 'WARN' ? sevRaw : 'ERROR';

  const now = new Date();
  const text = (value: unknown, limit: number) => typeof value === 'string' ? value.trim().slice(0, limit) || undefined : undefined;
  const occurredMs = typeof params.occurredAt === 'string' ? Date.parse(params.occurredAt) : NaN;
  const occurredAt = Number.isFinite(occurredMs) && occurredMs <= now.getTime() + 5 * 60_000
    ? new Date(occurredMs).toISOString() : undefined;
  const code = text(params.code, 80);
  const screen = text(params.screen, 120);
  const appVersion = text(params.appVersion, 60);
  const eventId = typeof params.eventId === 'string' && /^[\da-z_-]{8,100}$/i.test(params.eventId) ? params.eventId : undefined;
  if (params.eventId !== undefined && !eventId) throw new Error('Invalid error event ID');
  const fingerprint = eventId
    ? createHash('sha256').update(JSON.stringify([params.businessId, sevRaw, code || message, screen, appVersion])).digest('hex')
    : undefined;
  const ref = fingerprint ? db.collection(COLLECTION).doc(fingerprint) : db.collection(COLLECTION).doc();
  const correlationId = text(params.metadata?.correlationId, 100);
  const doc: BusinessErrorLogDoc = {
    id: ref.id,
    businessId: params.businessId,
    businessName: params.businessName,
    uid: params.uid,
    userEmail: params.userEmail,
    deviceId: text(params.deviceId, 140),
    appVersion, model: text(params.model, 80), androidVersion: text(params.androidVersion, 80), occurredAt,
    appVersionCode: typeof params.appVersionCode === 'number' && Number.isSafeInteger(params.appVersionCode)
      && params.appVersionCode > 0 ? params.appVersionCode : undefined,
    severity,
    code, screen,
    message,
    stackTrace: params.stackTrace ? String(params.stackTrace).slice(0, 4000) : undefined,
    metadata: correlationId && /^[\da-z_-]+$/i.test(correlationId) ? { correlationId } : undefined,
    resolved: false,
    createdAt: now.toISOString(),
  };

  if (eventId) {
    const receipt = createHash('sha256').update(JSON.stringify([params.uid, eventId])).digest('hex');
    return db.runTransaction(async tx => {
      const snapshot = await tx.get(ref);
      const stored = snapshot.data() as (Partial<BusinessErrorLogDoc> & { recentReceipts?: string[] }) | undefined;
      const { recentReceipts = [], ...previous } = stored ?? {};
      if (recentReceipts.includes(receipt)) return previous as BusinessErrorLogDoc;
      const grouped: BusinessErrorLogDoc = {
        ...doc, firstSeenAt: previous.firstSeenAt || previous.createdAt || doc.createdAt,
        occurrences: (previous.occurrences || 0) + 1, resolutionNote: previous.resolutionNote,
        stackTrace: doc.stackTrace || previous.stackTrace,
      };
      tx.set(ref, { ...grouped, recentReceipts: [...recentReceipts.slice(-99), receipt] });
      return grouped;
    });
  }
  await ref.set(doc);
  return doc;
}

export async function listBusinessErrors(params?: {
  businessId?: string;
  severity?: string;
  resolved?: string;
  limit?: number;
  cursor?: string;
}): Promise<{ errors: BusinessErrorLogDoc[]; cursor?: string }> {
  const limit = params?.limit ?? 100;
  const safeLimit = Number.isInteger(limit) ? Math.min(Math.max(1, limit), 200) : 100;
  const collection = db.collection(COLLECTION);
  let query = collection.orderBy('createdAt', 'desc');
  if (params?.businessId) query = query.where('businessId', '==', params.businessId);
  if (params?.severity && params.severity !== 'ALL') query = query.where('severity', '==', params.severity);
  if (params?.resolved === 'true' || params?.resolved === 'false') query = query.where('resolved', '==', params.resolved === 'true');
  if (params?.cursor && /^[\w-]{1,140}$/.test(params.cursor)) {
    const cursor = await collection.doc(params.cursor).get();
    if (cursor.exists) query = query.startAfter(cursor);
  }
  const page = await query.limit(safeLimit + 1).get();
  const errors = page.docs.slice(0, safeLimit).map(doc => {
    const { recentReceipts: _receipts, ...info } = doc.data();
    return { ...info, id: doc.id } as BusinessErrorLogDoc;
  });
  return { errors, cursor: page.size > safeLimit ? errors[errors.length - 1].id : undefined };
}

export async function resolveBusinessError(
  id: string,
  resolved: boolean,
  adminEmail: string,
  resolutionNote?: string,
): Promise<BusinessErrorLogDoc> {
  const ref = db.collection(COLLECTION).doc(id);
  return db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    if (!snap.exists) throw new Error('Error log not found');
    const { recentReceipts: _receipts, ...data } = snap.data()!;
    const updates = resolutionNote !== undefined
      ? { resolutionNote: resolutionNote.trim().slice(0, 1000) }
      : { resolved, resolvedBy: resolved ? adminEmail : null, resolvedAt: resolved ? new Date().toISOString() : null };
    tx.update(ref, updates);
    return { ...data, ...updates, id: snap.id } as BusinessErrorLogDoc;
  });
}

export async function deleteBusinessError(id: string): Promise<void> {
  const ref = db.collection(COLLECTION).doc(id);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Error log not found');
  }
  await ref.delete();
}

export async function clearBusinessErrors(businessId?: string): Promise<number> {
  let query: FirebaseFirestore.Query = db.collection(COLLECTION);
  if (businessId) {
    query = query.where('businessId', '==', businessId);
  }
  // Fix the top of the deletion window so new reports can continue to arrive.
  const cutoff = new Date().toISOString();
  let deleted = 0;
  const current = query.where('createdAt', '<=', cutoff).limit(100);
  while (true) {
    const snap = await current.get();
    if (snap.empty) return deleted;
    const batch = db.batch();
    for (const doc of snap.docs) batch.delete(doc.ref);
    await batch.commit();
    deleted += snap.size;
    if (snap.size < 100) return deleted;
  }
}
