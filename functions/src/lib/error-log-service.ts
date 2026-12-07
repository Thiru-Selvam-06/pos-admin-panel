import { BusinessErrorLogDoc } from '../types';
import { db } from './firebase-admin';

const COLLECTION = 'businessErrors';

export async function reportBusinessError(params: {
  businessId: string;
  businessName?: string;
  uid?: string;
  userEmail?: string;
  deviceId?: string;
  appVersion?: string;
  severity?: 'WARN' | 'ERROR' | 'FATAL';
  code?: string;
  screen?: string;
  message: string;
  stackTrace?: string;
  metadata?: Record<string, any>;
}): Promise<BusinessErrorLogDoc> {
  const message = String(params.message || '').trim().slice(0, 1000);
  if (!message) {
    throw new Error('Error message is required');
  }

  const sevRaw = String(params.severity || 'ERROR').toUpperCase();
  const severity: BusinessErrorLogDoc['severity'] =
    sevRaw === 'FATAL' || sevRaw === 'WARN' ? sevRaw : 'ERROR';

  const ref = db.collection(COLLECTION).doc();
  const doc: BusinessErrorLogDoc = {
    id: ref.id,
    businessId: params.businessId,
    businessName: params.businessName,
    uid: params.uid,
    userEmail: params.userEmail,
    deviceId: params.deviceId ? String(params.deviceId).slice(0, 120) : undefined,
    appVersion: params.appVersion ? String(params.appVersion).slice(0, 60) : undefined,
    severity,
    code: params.code ? String(params.code).slice(0, 80) : undefined,
    screen: params.screen ? String(params.screen).slice(0, 120) : undefined,
    message,
    stackTrace: params.stackTrace ? String(params.stackTrace).slice(0, 4000) : undefined,
    metadata: params.metadata,
    resolved: false,
    createdAt: new Date().toISOString(),
  };

  await ref.set(doc);
  return doc;
}

export async function listBusinessErrors(params?: {
  businessId?: string;
  severity?: string;
  resolved?: string;
  limit?: number;
}): Promise<BusinessErrorLogDoc[]> {
  const safeLimit = Math.min(Math.max(1, params?.limit ?? 100), 200);
  const snap = await db
    .collection(COLLECTION)
    .orderBy('createdAt', 'desc')
    .limit(safeLimit)
    .get();

  let items = snap.docs.map((d) => ({ id: d.id, ...d.data() } as BusinessErrorLogDoc));

  if (params?.businessId) {
    items = items.filter((item) => item.businessId === params.businessId);
  }
  if (params?.severity && params.severity !== 'ALL') {
    items = items.filter((item) => item.severity === params.severity);
  }
  if (params?.resolved === 'true') {
    items = items.filter((item) => item.resolved === true);
  } else if (params?.resolved === 'false') {
    items = items.filter((item) => !item.resolved);
  }

  return items;
}

export async function resolveBusinessError(
  id: string,
  resolved: boolean,
  adminEmail: string,
): Promise<BusinessErrorLogDoc> {
  const ref = db.collection(COLLECTION).doc(id);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Error log not found');
  }
  const updates = {
    resolved,
    resolvedBy: resolved ? adminEmail : null,
    resolvedAt: resolved ? new Date().toISOString() : null,
  };
  await ref.update(updates);
  const data = snap.data() as BusinessErrorLogDoc;
  return {
    ...data,
    id: snap.id,
    resolved,
    resolvedBy: resolved ? adminEmail : undefined,
    resolvedAt: resolved ? updates.resolvedAt! : undefined,
  };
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
  const snap = await query.limit(100).get();
  if (snap.empty) return 0;

  const batch = db.batch();
  for (const d of snap.docs) {
    batch.delete(d.ref);
  }
  await batch.commit();
  return snap.size;
}
