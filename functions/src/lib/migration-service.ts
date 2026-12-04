import { MigrationDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { db } from './firebase-admin';

const BATCH_SIZE = 50;

export async function listMigrations(): Promise<MigrationDoc[]> {
  const snap = await db.collection('migrations').orderBy('createdAt', 'desc').limit(50).get();
  return snap.docs.map((doc) => ({ id: doc.id, ...doc.data() } as MigrationDoc));
}

export async function getMigration(id: string): Promise<MigrationDoc | null> {
  const doc = await db.collection('migrations').doc(id).get();
  if (!doc.exists) return null;
  return { id: doc.id, ...doc.data() } as MigrationDoc;
}

export async function createMigration(
  payload: {
    sourceBusinessId: string;
    targetOwnerEmail: string;
    reason?: string;
  },
  adminUid: string,
  adminEmail: string,
): Promise<MigrationDoc> {
  const { sourceBusinessId, targetOwnerEmail, reason } = payload;
  if (!sourceBusinessId || !targetOwnerEmail || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(targetOwnerEmail)) {
    throw new Error('sourceBusinessId and valid targetOwnerEmail are required');
  }

  const bizDoc = await db.collection('businesses').doc(sourceBusinessId).get();
  if (!bizDoc.exists) {
    throw new Error('Business not found');
  }

  const paymentsSnap = await db
    .collection('subscriptionPayments')
    .where('businessId', '==', sourceBusinessId)
    .get();

  const ref = db.collection('migrations').doc();
  const now = new Date().toISOString();
  const migration: MigrationDoc = {
    id: ref.id,
    type: 'OWNER_TRANSFER',
    sourceBusinessId,
    targetOwnerEmail,
    reason: reason || 'Admin-initiated ownership migration',
    status: 'PENDING',
    processedCount: 0,
    totalCount: 1 + paymentsSnap.size,
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  await ref.set(migration);

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'migration.create',
    resourceType: 'migration',
    resourceId: migration.id,
    after: migration,
  });

  return migration;
}

export async function executeMigration(
  id: string,
  adminUid: string,
  adminEmail: string,
): Promise<MigrationDoc> {
  const migRef = db.collection('migrations').doc(id);
  const migSnap = await migRef.get();
  if (!migSnap.exists) {
    throw new Error('Migration not found');
  }

  const migration = { id: migSnap.id, ...migSnap.data() } as MigrationDoc;
  if (migration.status === 'COMPLETED') {
    return migration;
  }

  const now = new Date().toISOString();
  await migRef.update({ status: 'IN_PROGRESS', updatedAt: now });

  // Checkpoint-resumable batch update on business & related account/owner docs
  const bizRef = db.collection('businesses').doc(migration.sourceBusinessId);
  const bizDoc = await bizRef.get();
  if (!bizDoc.exists) {
    await migRef.update({ status: 'FAILED', error: 'Business not found', updatedAt: new Date().toISOString() });
    throw new Error('Business not found');
  }

  const batch = db.batch();
  batch.update(bizRef, {
    ownerEmail: migration.targetOwnerEmail,
    updatedAt: now,
  });
  await batch.commit();

  // Process any subscription payments in 50-doc checkpointed batches
  const paymentsSnap = await db
    .collection('subscriptionPayments')
    .where('businessId', '==', migration.sourceBusinessId)
    .get();

  let processed = 1;
  let lastCheckpoint = migration.lastCheckpoint;

  const docs = paymentsSnap.docs;
  let startIdx = 0;
  if (lastCheckpoint) {
    const idx = docs.findIndex((d) => d.id === lastCheckpoint);
    if (idx >= 0) startIdx = idx + 1;
  }

  for (let i = startIdx; i < docs.length; i += BATCH_SIZE) {
    const chunk = docs.slice(i, i + BATCH_SIZE);
    const chunkBatch = db.batch();
    for (const d of chunk) {
      chunkBatch.update(d.ref, { migratedOwnerEmail: migration.targetOwnerEmail });
    }
    await chunkBatch.commit();
    processed += chunk.length;
    lastCheckpoint = chunk[chunk.length - 1].id;
    await migRef.update({
      processedCount: processed,
      lastCheckpoint,
      updatedAt: new Date().toISOString(),
    });
  }

  const completedAt = new Date().toISOString();
  const completed: MigrationDoc = {
    ...migration,
    status: 'COMPLETED',
    processedCount: Math.max(processed, migration.totalCount),
    lastCheckpoint,
    updatedAt: completedAt,
  };

  await migRef.update({
    status: 'COMPLETED',
    processedCount: completed.processedCount,
    lastCheckpoint: lastCheckpoint ?? null,
    updatedAt: completedAt,
  });

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'migration.execute',
    resourceType: 'migration',
    resourceId: id,
    before: migration,
    after: completed,
  });

  return completed;
}
