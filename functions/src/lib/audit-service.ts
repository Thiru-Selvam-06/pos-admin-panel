import { AuditLogDoc } from '../types';
import { db } from './firebase-admin';

export function buildAuditLogEntry(params: {
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: AuditLogDoc['resourceType'];
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}): AuditLogDoc {
  const { adminUid, adminEmail, action, resourceType, resourceId, before, after, metadata } = params;
  const logId = `${Date.now()}_${adminUid}_${action}`;

  const auditLog: AuditLogDoc = {
    id: logId,
    timestamp: new Date().toISOString(),
    adminUid,
    adminEmail,
    action,
    resourceType,
    resourceId,
  };

  if (before !== undefined) auditLog.before = before;
  if (after !== undefined) auditLog.after = after;
  if (metadata !== undefined) auditLog.metadata = metadata;

  return auditLog;
}

/**
 * Write audit log entry to Firestore
 */
export async function writeAuditLog(params: {
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: AuditLogDoc['resourceType'];
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}): Promise<void> {
  const auditLog = buildAuditLogEntry(params);

  await db
    .collection('adminAuditLogs')
    .doc(auditLog.id)
    .set(auditLog);

  console.log(`[Audit] ${params.adminEmail} ${params.action} ${params.resourceType}:${params.resourceId}`);
}

/**
 * Query audit logs with filters
 */
export async function queryAuditLogs(params: {
  action?: string;
  actor?: string;
  resourceType?: string;
  resourceId?: string;
  limit?: number;
  cursor?: string;
}): Promise<{ logs: AuditLogDoc[]; hasMore: boolean; cursor?: string }> {
  const { action, actor, resourceType, resourceId, limit = 50, cursor } = params;

  let query = db
    .collection('adminAuditLogs')
    .orderBy('timestamp', 'desc');

  // Apply filters
  if (action) {
    query = query.where('action', '==', action) as any;
  }
  if (actor) {
    query = query.where('adminUid', '==', actor) as any;
  }
  if (resourceType) {
    query = query.where('resourceType', '==', resourceType) as any;
  }
  if (resourceId) {
    query = query.where('resourceId', '==', resourceId) as any;
  }

  // Apply pagination
  if (cursor) {
    const cursorDoc = await db
      .collection('adminAuditLogs')
      .doc(cursor)
      .get();
    if (cursorDoc.exists) {
      query = query.startAfter(cursorDoc) as any;
    }
  }

  query = query.limit(limit + 1) as any;

  const snapshot = await query.get();
  const logs = snapshot.docs.slice(0, limit).map(doc => doc.data() as AuditLogDoc);
  const hasMore = snapshot.docs.length > limit;
  const nextCursor = hasMore ? snapshot.docs[limit - 1].id : undefined;

  return { logs, hasMore, cursor: nextCursor };
}

/**
 * Delete audit logs older than a cutoff ISO timestamp (Super Admin only, audited).
 * Processes in chunks of up to 50 documents per Firestore batch.
 */
export async function deleteAuditLogs(params: {
  before: string;
  limit?: number;
  adminUid: string;
  adminEmail: string;
}): Promise<{ deleted: number; hasMore: boolean }> {
  const { before, limit = 100, adminUid, adminEmail } = params;
  const parsedBefore = new Date(before);
  if (!before || Number.isNaN(parsedBefore.getTime())) {
    throw new Error('Valid "before" ISO timestamp is required');
  }

  const maxToDelete = Math.min(Math.max(1, Math.floor(limit)), 500);
  const cutoffIso = parsedBefore.toISOString();

  const snapshot = await db
    .collection('adminAuditLogs')
    .where('timestamp', '<', cutoffIso)
    .orderBy('timestamp', 'asc')
    .limit(maxToDelete + 1)
    .get();

  const docsToDelete = snapshot.docs.slice(0, maxToDelete);
  const hasMore = snapshot.docs.length > maxToDelete;

  const CHUNK_SIZE = 50;
  for (let i = 0; i < docsToDelete.length; i += CHUNK_SIZE) {
    const chunk = docsToDelete.slice(i, i + CHUNK_SIZE);
    const batch = db.batch();
    for (const d of chunk) {
      batch.delete(d.ref);
    }
    await batch.commit();
  }

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'audit.delete',
    resourceType: 'admin',
    resourceId: adminUid,
    metadata: {
      before: cutoffIso,
      deletedCount: docsToDelete.length,
      hasMore,
    },
  });

  return { deleted: docsToDelete.length, hasMore };
}

/**
 * Delete a single audit log entry by ID (Super Admin only).
 */
export async function deleteSingleAuditLog(id: string): Promise<void> {
  const ref = db.collection('adminAuditLogs').doc(id);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Audit log not found');
  }
  await ref.delete();
}
