import { AdminDoc } from '../types';
import { writeAuditLog } from './audit-service';
import { auth, db } from './firebase-admin';

export const DEFAULT_SUPER_ADMIN_EMAIL = (
  process.env.DEFAULT_SUPER_ADMIN_EMAIL || ''
).toLowerCase();

export function isDefaultSuperAdminDoc(admin: Partial<AdminDoc>): boolean {
  return (
    admin.isDefaultSuperAdmin === true ||
    (Boolean(DEFAULT_SUPER_ADMIN_EMAIL) && typeof admin.email === 'string' &&
      admin.email.trim().toLowerCase() === DEFAULT_SUPER_ADMIN_EMAIL)
  );
}

const DEFAULT_ROLE_CAPABILITIES: Record<AdminDoc['role'], string[]> = {
  SUPER_ADMIN: ['*'],
  SUB_ADMIN: [
    'biz.list',
    'biz.read',
    'biz.create',
    'biz.edit',
    'biz.suspend',
    'biz.resume',
    'account.read',
    'account.create',
    'account.edit',
    'account.disable',
    'sub.list',
    'sub.read',
    'sub.assign',
    'sub.suspend',
    'sub.resume',
    'sub.renew',
    'plan.read',
    'plan.write',
    'payment.list',
    'payment.record',
    'audit.read',
    'admin.read',
  ],
  WORKER: [
    'biz.list',
    'biz.read',
    'account.read',
    'sub.list',
    'sub.read',
    'plan.read',
    'payment.list',
    'audit.read',
  ],
};

export async function listAdmins(): Promise<AdminDoc[]> {
  const snapshot = await db.collection('admins').orderBy('createdAt', 'desc').get();
  return snapshot.docs.map((doc) => {
    const data = { id: doc.id, ...doc.data() } as AdminDoc;
    return {
      ...data,
      isDefaultSuperAdmin: isDefaultSuperAdminDoc(data),
    };
  });
}

export async function createAdmin(
  payload: {
    uid?: string;
    email: string;
    password?: string;
    role: AdminDoc['role'];
    capabilities?: string[];
  },
  actorUid: string,
  actorEmail: string,
  actorRole: AdminDoc['role'],
): Promise<AdminDoc> {
  const email = payload.email?.trim();
  if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    throw new Error('Valid email is required');
  }

  if (!['SUPER_ADMIN', 'SUB_ADMIN', 'WORKER'].includes(payload.role)) {
    throw new Error('Invalid admin role');
  }

  if (payload.role === 'SUPER_ADMIN' && actorRole !== 'SUPER_ADMIN') {
    throw new Error('Only Super Admins can create another Super Admin');
  }

  // Resolve or create Firebase Auth user
  let targetUid = payload.uid?.trim();
  if (!targetUid) {
    try {
      const existingAuth = await auth.getUserByEmail(email);
      targetUid = existingAuth.uid;
    } catch (err: any) {
      if (err?.code === 'auth/user-not-found') {
        if (payload.password && payload.password.length < 6) {
          throw new Error('Password must be at least 6 characters when provided');
        }
        const createdUser = await auth.createUser(
          payload.password
            ? { email, password: payload.password, emailVerified: false }
            : { email, emailVerified: false },
        );
        targetUid = createdUser.uid;
      } else {
        throw err;
      }
    }
  } else {
    // Verify UID exists in Auth
    await auth.getUser(targetUid);
  }

  // Set admin custom claim on Firebase Auth user
  const userRecord = await auth.getUser(targetUid);
  await auth.setCustomUserClaims(targetUid, {
    ...(userRecord.customClaims || {}),
    admin: true,
  });

  const now = new Date().toISOString();
  const capabilities =
    payload.capabilities && payload.capabilities.length > 0
      ? payload.capabilities
      : DEFAULT_ROLE_CAPABILITIES[payload.role];

  const newAdmin: AdminDoc = {
    id: targetUid,
    email,
    role: payload.role,
    capabilities,
    status: 'ACTIVE',
    createdAt: now,
    updatedAt: now,
    createdBy: actorUid,
    version: 1,
  };

  await db.runTransaction(async (tx) => {
    const adminRef = db.collection('admins').doc(targetUid!);
    const existingDoc = await tx.get(adminRef);
    if (existingDoc.exists) {
      throw new Error('Admin already exists for this UID');
    }

    const metaRef = db.collection('platformConfig').doc('adminMetadata');
    const metaSnap = await tx.get(metaRef);

    tx.set(adminRef, newAdmin);

    if (payload.role === 'SUPER_ADMIN') {
      const activeSuperSnap = await db
        .collection('admins')
        .where('role', '==', 'SUPER_ADMIN')
        .where('status', '==', 'ACTIVE')
        .get();
      const currentCount = metaSnap.exists
        ? Number(metaSnap.data()?.superAdminCount ?? activeSuperSnap.size)
        : activeSuperSnap.size;
      tx.set(
        metaRef,
        { superAdminCount: currentCount + 1, updatedAt: now },
        { merge: true },
      );
    }
  });

  await writeAuditLog({
    adminUid: actorUid,
    adminEmail: actorEmail,
    action: 'admin.create',
    resourceType: 'admin',
    resourceId: targetUid,
    after: newAdmin,
  });

  return newAdmin;
}

export async function updateAdmin(
  uid: string,
  payload: {
    version?: number;
    role?: AdminDoc['role'];
    capabilities?: string[];
    status?: AdminDoc['status'];
  },
  actorUid: string,
  actorEmail: string,
  actorRole: AdminDoc['role'],
): Promise<AdminDoc> {
  if (payload.role === 'SUPER_ADMIN' && actorRole !== 'SUPER_ADMIN') {
    throw new Error('Only Super Admins can promote an admin to SUPER_ADMIN');
  }

  let beforeDoc!: AdminDoc;
  let afterDoc!: AdminDoc;

  await db.runTransaction(async (tx) => {
    const adminRef = db.collection('admins').doc(uid);
    const snap = await tx.get(adminRef);
    if (!snap.exists) {
      throw new Error('Admin not found');
    }

    beforeDoc = { id: snap.id, ...snap.data() } as AdminDoc;

    if (payload.version !== undefined && beforeDoc.version !== payload.version) {
      throw new Error('Version conflict: admin record was modified by another request');
    }

    if (beforeDoc.role === 'SUPER_ADMIN' && actorRole !== 'SUPER_ADMIN') {
      throw new Error('Only Super Admins can modify a Super Admin');
    }

    const nextRole = payload.role ?? beforeDoc.role;
    const nextStatus = payload.status ?? beforeDoc.status;

    if (isDefaultSuperAdminDoc(beforeDoc)) {
      if (nextRole !== 'SUPER_ADMIN' || nextStatus !== 'ACTIVE') {
        throw new Error(
          `Default Super Admin (${DEFAULT_SUPER_ADMIN_EMAIL}) cannot be demoted or disabled`,
        );
      }
      if (payload.capabilities && !payload.capabilities.includes('*')) {
        throw new Error('Default Super Admin must retain full wildcard (*) capabilities');
      }
    }
    const wasActiveSuper = beforeDoc.role === 'SUPER_ADMIN' && beforeDoc.status === 'ACTIVE';
    const willBeActiveSuper = nextRole === 'SUPER_ADMIN' && nextStatus === 'ACTIVE';

    if (wasActiveSuper && !willBeActiveSuper) {
      const superSnap = await db
        .collection('admins')
        .where('role', '==', 'SUPER_ADMIN')
        .where('status', '==', 'ACTIVE')
        .get();
      if (superSnap.size <= 1) {
        throw new Error('Cannot demote or disable the last active Super Admin');
      }
      const metaRef = db.collection('platformConfig').doc('adminMetadata');
      tx.set(
        metaRef,
        { superAdminCount: Math.max(1, superSnap.size - 1), updatedAt: new Date().toISOString() },
        { merge: true },
      );
    } else if (!wasActiveSuper && willBeActiveSuper) {
      const superSnap = await db
        .collection('admins')
        .where('role', '==', 'SUPER_ADMIN')
        .where('status', '==', 'ACTIVE')
        .get();
      const metaRef = db.collection('platformConfig').doc('adminMetadata');
      tx.set(
        metaRef,
        { superAdminCount: superSnap.size + 1, updatedAt: new Date().toISOString() },
        { merge: true },
      );
    }

    const now = new Date().toISOString();
    afterDoc = {
      ...beforeDoc,
      role: nextRole,
      capabilities: payload.capabilities ?? beforeDoc.capabilities,
      status: nextStatus,
      updatedAt: now,
      version: (beforeDoc.version ?? 1) + 1,
    };

    tx.update(adminRef, {
      role: afterDoc.role,
      capabilities: afterDoc.capabilities,
      status: afterDoc.status,
      updatedAt: afterDoc.updatedAt,
      version: afterDoc.version,
    });
  });

  // Sync Firebase Auth custom claim if status changed
  if (payload.status !== undefined) {
    try {
      const userRecord = await auth.getUser(uid);
      await auth.setCustomUserClaims(uid, {
        ...(userRecord.customClaims || {}),
        admin: afterDoc.status === 'ACTIVE',
      });
    } catch (err) {
      console.warn(`Failed to sync Auth claim for ${uid}:`, err);
    }
  }

  await writeAuditLog({
    adminUid: actorUid,
    adminEmail: actorEmail,
    action: 'admin.update',
    resourceType: 'admin',
    resourceId: uid,
    before: beforeDoc,
    after: afterDoc,
  });

  return afterDoc;
}

export async function deleteAdmin(
  uid: string,
  actorUid: string,
  actorEmail: string,
  actorRole: AdminDoc['role'],
): Promise<void> {
  if (actorRole !== 'SUPER_ADMIN') {
    throw new Error('Only Super Admins can delete administrator accounts');
  }
  if (uid === actorUid) {
    throw new Error('Cannot delete your own administrator account');
  }

  let beforeDoc!: AdminDoc;

  await db.runTransaction(async (tx) => {
    const adminRef = db.collection('admins').doc(uid);
    const snap = await tx.get(adminRef);
    if (!snap.exists) {
      throw new Error('Admin not found');
    }

    beforeDoc = { id: snap.id, ...snap.data() } as AdminDoc;

    if (isDefaultSuperAdminDoc(beforeDoc)) {
      throw new Error(
        `Default Super Admin (${DEFAULT_SUPER_ADMIN_EMAIL}) cannot be deleted`,
      );
    }

    if (beforeDoc.role === 'SUPER_ADMIN' && beforeDoc.status === 'ACTIVE') {
      const superSnap = await db
        .collection('admins')
        .where('role', '==', 'SUPER_ADMIN')
        .where('status', '==', 'ACTIVE')
        .get();
      if (superSnap.size <= 1) {
        throw new Error('Cannot delete the last active Super Admin');
      }
      const metaRef = db.collection('platformConfig').doc('adminMetadata');
      tx.set(
        metaRef,
        { superAdminCount: Math.max(1, superSnap.size - 1), updatedAt: new Date().toISOString() },
        { merge: true },
      );
    }

    tx.delete(adminRef);
  });

  // Revoke admin custom claim in Firebase Auth
  try {
    const userRecord = await auth.getUser(uid);
    await auth.setCustomUserClaims(uid, {
      ...(userRecord.customClaims || {}),
      admin: false,
    });
  } catch (err) {
    console.warn(`Failed to revoke Auth claim for ${uid}:`, err);
  }

  await writeAuditLog({
    adminUid: actorUid,
    adminEmail: actorEmail,
    action: 'admin.delete',
    resourceType: 'admin',
    resourceId: uid,
    before: beforeDoc,
  });
}
