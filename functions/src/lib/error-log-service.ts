import { BusinessErrorLogDoc } from '../types';
import { db, storage } from './firebase-admin';
import { createHash, randomUUID } from 'node:crypto';
import * as functions from 'firebase-functions';

const COLLECTION = 'businessErrors';
const MAX_SCREENSHOT_BYTES = 5 * 1024 * 1024;
const ALLOWED_SCREENSHOT_TYPES: Record<string, 'jpg' | 'png' | 'webp'> = {
  'image/jpeg': 'jpg',
  'image/jpg': 'jpg',
  'image/png': 'png',
  'image/webp': 'webp',
};

export class InvalidBusinessErrorReport extends Error {}

function resolveDefaultBucketName(): string {
  const envBucket = process.env.FIREBASE_STORAGE_BUCKET;
  if (envBucket) return envBucket;
  try {
    const cfg = JSON.parse(process.env.FIREBASE_CONFIG || '{}');
    if (cfg?.storageBucket) return String(cfg.storageBucket);
  } catch {
    // Ignore malformed FIREBASE_CONFIG
  }
  const projectId =
    process.env.GCLOUD_PROJECT ||
    process.env.GCP_PROJECT ||
    (() => {
      try {
        return functions.config()?.project?.id;
      } catch {
        return undefined;
      }
    })() ||
    'pos-development-7fa10';
  return `${projectId}.firebasestorage.app`;
}

function safeHttpsUrl(value: unknown, maxLen = 1000): string | undefined {
  if (typeof value !== 'string') return undefined;
  const trimmed = value.trim();
  if (!/^https:\/\/[^\s]+$/i.test(trimmed) || trimmed.length > maxLen) return undefined;
  try {
    const parsed = new URL(trimmed);
    return parsed.hostname && !parsed.username && !parsed.password ? trimmed : undefined;
  } catch {
    return undefined;
  }
}

function sanitizeDiagnostics(
  raw: unknown,
): { diagnosticsJson?: string; databaseSchemaVersion?: number; screenshotAttached?: boolean; screenshotFilename?: string; screenshotSizeBytes?: number } {
  if (raw === undefined || raw === null) return {};
  let jsonString = '';
  let parsed: Record<string, unknown> | null = null;
  if (typeof raw === 'string') {
    const trimmed = raw.trim();
    if (!trimmed) return {};
    jsonString = trimmed.slice(0, 8000);
    try {
      const obj = JSON.parse(trimmed);
      if (obj && typeof obj === 'object' && !Array.isArray(obj)) {
        parsed = obj as Record<string, unknown>;
      }
    } catch {
      // Keep bounded raw string if non-JSON
    }
  } else if (typeof raw === 'object' && !Array.isArray(raw)) {
    parsed = raw as Record<string, unknown>;
    try {
      jsonString = JSON.stringify(raw).slice(0, 8000);
    } catch {
      return {};
    }
  } else {
    return {};
  }

  const schemaRaw = parsed?.databaseSchemaVersion;
  const databaseSchemaVersion =
    typeof schemaRaw === 'number' && Number.isSafeInteger(schemaRaw) && schemaRaw > 0
      ? schemaRaw
      : undefined;
  const screenshotAttached =
    typeof parsed?.screenshotAttached === 'boolean' ? parsed.screenshotAttached : undefined;
  const screenshotFilename =
    typeof parsed?.screenshotFilename === 'string'
      ? parsed.screenshotFilename.trim().slice(0, 160) || undefined
      : undefined;
  const sizeRaw = parsed?.screenshotSizeBytes;
  const screenshotSizeBytes =
    typeof sizeRaw === 'number' && Number.isSafeInteger(sizeRaw) && sizeRaw > 0 && sizeRaw <= MAX_SCREENSHOT_BYTES
      ? sizeRaw
      : undefined;

  return {
    diagnosticsJson: jsonString || undefined,
    databaseSchemaVersion,
    screenshotAttached,
    screenshotFilename,
    screenshotSizeBytes,
  };
}

function sanitizeMetadata(raw: unknown): Record<string, unknown> | undefined {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return undefined;
  const out: Record<string, unknown> = {};
  for (const [k, v] of Object.entries(raw)) {
    if (Object.keys(out).length >= 20) break;
    const key = k.trim();
    if (!key || key.length > 64 || !/^[\w.-]+$/.test(key)) continue;
    if (key === 'correlationId') {
      if (typeof v === 'string' && /^[\da-z_-]{1,100}$/i.test(v.trim())) {
        out.correlationId = v.trim();
      }
      continue;
    }
    if (typeof v === 'boolean') {
      out[key] = v;
    } else if (typeof v === 'number' && Number.isFinite(v)) {
      out[key] = v;
    } else if (typeof v === 'string') {
      const cleaned = v.trim().slice(0, 300);
      if (cleaned) out[key] = cleaned;
    }
  }
  return Object.keys(out).length > 0 ? out : undefined;
}

function safeScreenshotKey(businessId: string, rawKey: unknown): string | undefined {
  if (typeof rawKey !== 'string') return undefined;
  const trimmed = rawKey.trim();
  const safeBiz = businessId.replace(/[^a-zA-Z0-9_-]/g, '');
  if (!safeBiz || trimmed.length > 260) return undefined;
  const expectedPrefix = `errorScreenshots/${safeBiz}/`;
  if (!trimmed.startsWith(expectedPrefix)) return undefined;
  const filePart = trimmed.slice(expectedPrefix.length);
  return /^[a-zA-Z0-9_-]+\.(jpg|jpeg|png|webp)$/.test(filePart) ? trimmed : undefined;
}

async function deleteScreenshotObjectIfPresent(screenshotKey?: string): Promise<void> {
  if (!screenshotKey || !screenshotKey.startsWith('errorScreenshots/')) return;
  try {
    await storage.bucket(resolveDefaultBucketName()).file(screenshotKey).delete({ ignoreNotFound: true });
  } catch (err) {
    console.warn(`Failed to delete error screenshot "${screenshotKey}":`, err instanceof Error ? err.message : err);
  }
}

export async function createErrorScreenshotUploadUrl(params: {
  businessId: string;
  uid: string;
  contentType?: unknown;
  filename?: unknown;
  sizeBytes?: unknown;
}): Promise<{
  uploadUrl?: string;
  screenshotUrl?: string;
  screenshotKey: string;
  method: 'PUT' | 'POST';
  contentType: string;
  directUploadEndpoint: string;
  expiresAt: string;
}> {
  const mime = typeof params.contentType === 'string' ? params.contentType.trim().toLowerCase() : 'image/png';
  const ext = ALLOWED_SCREENSHOT_TYPES[mime];
  if (!ext) {
    throw new InvalidBusinessErrorReport('Screenshot must be a PNG, JPEG, or WebP image');
  }
  if (params.sizeBytes !== undefined) {
    const size = Number(params.sizeBytes);
    if (!Number.isFinite(size) || size <= 0 || size > MAX_SCREENSHOT_BYTES) {
      throw new InvalidBusinessErrorReport('Screenshot exceeds 5 MB maximum size limit');
    }
  }

  const safeBiz = params.businessId.replace(/[^a-zA-Z0-9_-]/g, '');
  if (!safeBiz) throw new InvalidBusinessErrorReport('Invalid businessId');
  const screenshotKey = `errorScreenshots/${safeBiz}/${randomUUID()}.${ext}`;
  const bucket = storage.bucket(resolveDefaultBucketName());
  const file = bucket.file(screenshotKey);
  const expiresMs = Date.now() + 15 * 60_000;
  const expiresAt = new Date(expiresMs).toISOString();

  try {
    const [uploadUrl] = await file.getSignedUrl({
      version: 'v4',
      action: 'write',
      expires: expiresMs,
      contentType: mime,
    });
    const [screenshotUrl] = await file.getSignedUrl({
      version: 'v4',
      action: 'read',
      expires: Date.now() + 7 * 24 * 60 * 60_000,
    });
    return {
      uploadUrl,
      screenshotUrl,
      screenshotKey,
      method: 'PUT',
      contentType: mime,
      directUploadEndpoint: '/client/errors/screenshot',
      expiresAt,
    };
  } catch (err) {
    console.warn('Signed URL generation unavailable, instructing direct POST upload:', err instanceof Error ? err.message : err);
    return {
      screenshotKey,
      method: 'POST',
      contentType: mime,
      directUploadEndpoint: '/client/errors/screenshot',
      expiresAt,
    };
  }
}

export async function uploadErrorScreenshotDirect(params: {
  businessId: string;
  uid: string;
  contentType?: unknown;
  filename?: unknown;
  dataBase64: unknown;
}): Promise<{
  screenshotKey: string;
  screenshotUrl: string;
  screenshotFilename?: string;
  screenshotSizeBytes: number;
  contentType: string;
}> {
  const mime = typeof params.contentType === 'string' ? params.contentType.trim().toLowerCase() : 'image/png';
  const ext = ALLOWED_SCREENSHOT_TYPES[mime];
  if (!ext) {
    throw new InvalidBusinessErrorReport('Screenshot must be image/png, image/jpeg, or image/webp');
  }
  if (typeof params.dataBase64 !== 'string' || !params.dataBase64.trim()) {
    throw new InvalidBusinessErrorReport('Screenshot image data is required');
  }

  let base64Body = params.dataBase64.trim();
  const dataUriMatch = /^data:(image\/(?:jpeg|jpg|png|webp));base64,([A-Za-z0-9+/=\s]+)$/i.exec(base64Body);
  if (dataUriMatch) {
    base64Body = dataUriMatch[2].replace(/\s+/g, '');
  } else {
    base64Body = base64Body.replace(/\s+/g, '');
  }

  const buffer = Buffer.from(base64Body, 'base64');
  if (!buffer.length || buffer.length > MAX_SCREENSHOT_BYTES) {
    throw new InvalidBusinessErrorReport('Decoded screenshot must be between 1 byte and 5 MB');
  }

  const safeBiz = params.businessId.replace(/[^a-zA-Z0-9_-]/g, '');
  if (!safeBiz) throw new InvalidBusinessErrorReport('Invalid businessId');
  const screenshotKey = `errorScreenshots/${safeBiz}/${randomUUID()}.${ext}`;
  const downloadToken = randomUUID();
  const bucket = storage.bucket(resolveDefaultBucketName());
  const file = bucket.file(screenshotKey);
  await file.save(buffer, {
    resumable: false,
    contentType: mime,
    metadata: {
      cacheControl: 'private, max-age=86400',
      metadata: {
        firebaseStorageDownloadTokens: downloadToken,
        uploadedByUid: params.uid,
        businessId: params.businessId,
      },
    },
  });

  const screenshotUrl = `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(screenshotKey)}?alt=media&token=${downloadToken}`;
  const screenshotFilename =
    typeof params.filename === 'string' && params.filename.trim()
      ? params.filename.trim().slice(0, 160)
      : `support-screenshot.${ext}`;

  return {
    screenshotKey,
    screenshotUrl,
    screenshotFilename,
    screenshotSizeBytes: buffer.length,
    contentType: mime,
  };
}

export async function reportBusinessError(params: {
  businessId: string;
  businessName?: string;
  uid?: string;
  userEmail?: string;
  deviceId?: string;
  appVersion?: string;
  model?: unknown;
  androidVersion?: unknown;
  manufacturer?: unknown;
  androidSdkInt?: unknown;
  appVersionCode?: unknown;
  occurredAt?: unknown;
  occurredAtMs?: unknown;
  eventId?: unknown;
  clientEventId?: unknown;
  severity?: 'WARN' | 'ERROR' | 'FATAL';
  code?: string;
  screen?: string;
  module?: unknown;
  diagnosticsJson?: unknown;
  databaseSchemaVersion?: unknown;
  screenshotAttached?: unknown;
  screenshotKey?: unknown;
  screenshotUrl?: unknown;
  screenshotFilename?: unknown;
  screenshotSizeBytes?: unknown;
  message: string;
  stackTrace?: string;
  metadata?: Record<string, unknown>;
}): Promise<{ entry: BusinessErrorLogDoc } | { duplicate: true; id: string }> {
  const message = String(params.message || '').trim().slice(0, 1000);
  if (!message) {
    throw new InvalidBusinessErrorReport('Error message is required');
  }

  const sevRaw = String(params.severity || 'ERROR').toUpperCase();
  const severity: BusinessErrorLogDoc['severity'] =
    sevRaw === 'FATAL' || sevRaw === 'WARN' ? sevRaw : 'ERROR';

  const now = new Date();
  const text = (value: unknown, limit: number) => typeof value === 'string' ? value.trim().slice(0, limit) || undefined : undefined;
  const positiveInteger = (value: unknown) =>
    typeof value === 'number' && Number.isSafeInteger(value) && value > 0 ? value : undefined;
  const deviceId = text(params.deviceId, 140);
  const legacyOccurredMs = typeof params.occurredAt === 'string' ? Date.parse(params.occurredAt) : NaN;
  const occurredMs = positiveInteger(params.occurredAtMs) ?? legacyOccurredMs;
  const occurredAtMs = Number.isSafeInteger(occurredMs) && occurredMs > 0 && occurredMs <= now.getTime() + 5 * 60_000
    ? occurredMs : undefined;
  const occurredAt = occurredAtMs ? new Date(occurredAtMs).toISOString() : undefined;
  const code = text(params.code, 80);
  const moduleName = text(params.module, 120);
  const screen = text(params.screen, 120) || moduleName;
  const appVersion = text(params.appVersion, 60);
  const eventId = typeof params.eventId === 'string' && /^[\da-z_-]{8,100}$/i.test(params.eventId) ? params.eventId : undefined;
  const clientEventId = typeof params.clientEventId === 'string' && /^[\w.:-]{1,128}$/.test(params.clientEventId)
    ? params.clientEventId : undefined;
  if (params.clientEventId !== undefined && !clientEventId) throw new InvalidBusinessErrorReport('Invalid client event ID');
  if (!clientEventId && params.eventId !== undefined && !eventId) throw new InvalidBusinessErrorReport('Invalid error event ID');
  if (clientEventId && (!params.deviceId || !deviceId || params.deviceId.trim().length > 140 || deviceId.includes('/'))) {
    throw new InvalidBusinessErrorReport('A valid device ID is required with clientEventId');
  }

  const parsedDiag = sanitizeDiagnostics(params.diagnosticsJson);
  const databaseSchemaVersion = positiveInteger(params.databaseSchemaVersion) ?? parsedDiag.databaseSchemaVersion;
  const screenshotKey = safeScreenshotKey(params.businessId, params.screenshotKey);
  const screenshotUrl = safeHttpsUrl(params.screenshotUrl);
  const screenshotFilename = text(params.screenshotFilename, 160) ?? parsedDiag.screenshotFilename;
  const screenshotSizeBytes =
    (typeof params.screenshotSizeBytes === 'number' &&
      Number.isSafeInteger(params.screenshotSizeBytes) &&
      params.screenshotSizeBytes > 0 &&
      params.screenshotSizeBytes <= MAX_SCREENSHOT_BYTES
      ? params.screenshotSizeBytes
      : undefined) ?? parsedDiag.screenshotSizeBytes;
  const screenshotAttached =
    typeof params.screenshotAttached === 'boolean'
      ? params.screenshotAttached
      : parsedDiag.screenshotAttached ?? (Boolean(screenshotKey || screenshotUrl || screenshotFilename || message.includes('[Screenshot attached')) || undefined);
  const metadata = sanitizeMetadata(params.metadata);

  const fingerprint = eventId || clientEventId
    ? createHash('sha256').update(JSON.stringify([params.businessId, sevRaw, code || message, screen, appVersion])).digest('hex')
    : undefined;
  const ref = fingerprint ? db.collection(COLLECTION).doc(fingerprint) : db.collection(COLLECTION).doc();
  const doc: BusinessErrorLogDoc = {
    id: ref.id,
    businessId: params.businessId,
    businessName: params.businessName,
    uid: params.uid,
    userEmail: params.userEmail,
    deviceId,
    appVersion, model: text(params.model, 80), androidVersion: text(params.androidVersion, 80), occurredAt, occurredAtMs,
    manufacturer: text(params.manufacturer, 80), androidSdkInt: positiveInteger(params.androidSdkInt),
    appVersionCode: positiveInteger(params.appVersionCode),
    severity,
    code, screen,
    ...(moduleName !== undefined && { module: moduleName }),
    ...(clientEventId !== undefined && { clientEventId }),
    ...(parsedDiag.diagnosticsJson !== undefined && { diagnosticsJson: parsedDiag.diagnosticsJson }),
    ...(databaseSchemaVersion !== undefined && { databaseSchemaVersion }),
    ...(screenshotAttached !== undefined && { screenshotAttached }),
    ...(screenshotKey !== undefined && { screenshotKey }),
    ...(screenshotUrl !== undefined && { screenshotUrl }),
    ...(screenshotFilename !== undefined && { screenshotFilename }),
    ...(screenshotSizeBytes !== undefined && { screenshotSizeBytes }),
    message,
    stackTrace: params.stackTrace ? String(params.stackTrace).slice(0, 4000) : undefined,
    metadata,
    resolved: false,
    createdAt: now.toISOString(),
  };

  if (clientEventId || eventId) {
    const receipt = clientEventId
      ? db.collection('businesses').doc(params.businessId).collection('errorEventReceipts')
        .doc(createHash('sha256').update(JSON.stringify([deviceId, clientEventId])).digest('hex'))
      : undefined;
    const legacyReceipt = !clientEventId && eventId
      ? createHash('sha256').update(JSON.stringify([params.uid, eventId])).digest('hex') : undefined;
    return db.runTransaction(async tx => {
      if (receipt) {
        const previousReceipt = await tx.get(receipt);
        if (previousReceipt.exists) return { duplicate: true as const, id: previousReceipt.get('errorId') as string };
      }
      const snapshot = await tx.get(ref);
      const stored = snapshot.data() as (Partial<BusinessErrorLogDoc> & { recentReceipts?: string[] }) | undefined;
      const { recentReceipts = [], ...previous } = stored ?? {};
      if (legacyReceipt && recentReceipts.includes(legacyReceipt)) {
        return { duplicate: true as const, id: ref.id };
      }
      const grouped: BusinessErrorLogDoc = {
        ...doc, firstSeenAt: previous.firstSeenAt || previous.createdAt || doc.createdAt,
        occurrences: (previous.occurrences || 0) + 1, resolutionNote: previous.resolutionNote,
        stackTrace: doc.stackTrace || previous.stackTrace,
        ...(doc.diagnosticsJson || previous.diagnosticsJson
          ? { diagnosticsJson: doc.diagnosticsJson || previous.diagnosticsJson } : {}),
        ...(doc.screenshotKey || previous.screenshotKey
          ? { screenshotKey: doc.screenshotKey || previous.screenshotKey } : {}),
        ...(doc.screenshotUrl || previous.screenshotUrl
          ? { screenshotUrl: doc.screenshotUrl || previous.screenshotUrl } : {}),
        ...(doc.screenshotAttached || previous.screenshotAttached ? { screenshotAttached: true } : {}),
      };
      tx.set(ref, { ...grouped, recentReceipts: legacyReceipt ? [...recentReceipts.slice(-99), legacyReceipt] : recentReceipts });
      if (receipt) tx.create(receipt, { errorId: ref.id });
      return { entry: { ...doc, firstSeenAt: grouped.firstSeenAt, occurrences: grouped.occurrences } };
    });
  }
  await ref.set(doc);
  return { entry: doc };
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
  const screenshotKey = snap.get('screenshotKey');
  await ref.delete();
  await deleteScreenshotObjectIfPresent(typeof screenshotKey === 'string' ? screenshotKey : undefined);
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
    const keys: string[] = [];
    const batch = db.batch();
    for (const doc of snap.docs) {
      const screenshotKey = doc.get('screenshotKey');
      if (typeof screenshotKey === 'string' && screenshotKey) keys.push(screenshotKey);
      batch.delete(doc.ref);
    }
    await batch.commit();
    await Promise.all(keys.map((key) => deleteScreenshotObjectIfPresent(key)));
    deleted += snap.size;
    if (snap.size < 100) return deleted;
  }
}
