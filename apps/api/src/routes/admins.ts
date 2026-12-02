/**
 * Admin Routes
 * Manage admin users
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Admin } from '@pos-admin/shared';
import {
  validateBody,
  validateQuery,
  validateParams,
  createAdminSchema,
  updateAdminSchema,
  PaginationQuerySchema,
  idParamSchema,
} from '../utils/validation';
import {
  getFirestoreDoc,
  setFirestoreDoc,
  deleteFirestoreDoc,
  queryFirestore,
  beginTransaction,
  commitTransaction,
  rollbackTransaction,
  toFirestoreFields,
} from '../services/firestore';
import {
  writeAuditLog,
  auditAdminOperation,
} from '../services/audit-logger';
import { NotFoundError, ConflictError, ForbiddenError } from '../utils/errors';
import { requireRecentAuth } from '../middleware/auth';

export const adminRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /admins
 * List all admins with pagination
 */
adminRoutes.get('/', requireCapability(CAPABILITIES.ADMIN_READ), async (c) => {
  const query = validateQuery(PaginationQuerySchema, c.req.query());
  
  // Query admins ordered by createdAt
  const admins = await queryFirestore<Admin>(
    c.env,
    'admins',
    undefined,
    { field: 'createdAt', direction: 'DESCENDING' },
    query.pageSize + 1
  );
  
  // Check if there are more results
  const hasMore = admins.length > query.pageSize;
  const items = hasMore ? admins.slice(0, query.pageSize) : admins;
  const nextCursor = hasMore ? items[items.length - 1].uid : null;
  
  return c.json({
    admins: items,
    nextCursor,
  });
});

/**
 * POST /admins
 * Create a new admin
 */
adminRoutes.post('/', requireCapability(CAPABILITIES.ADMIN_MANAGE), requireRecentAuth, async (c) => {
  const body = await validateBody(createAdminSchema, await c.req.json());
  const { admin: creator } = c.get('auth');
  
  // Check if admin already exists
  const existing = await getFirestoreDoc<Admin>(c.env, `admins/${body.uid}`);
  if (existing) {
    throw new ConflictError('Admin already exists');
  }
  
  // Verify creator has all capabilities they're trying to grant
  const missingCaps = body.capabilities.filter(cap => !creator.capabilities.includes(cap));
  if (missingCaps.length > 0) {
    throw new ForbiddenError(`Cannot grant capabilities you don't have: ${missingCaps.join(', ')}`);
  }
  
  // Create admin
  const newAdmin: Admin = {
    uid: body.uid,
    email: body.email,
    role: body.role,
    capabilities: body.capabilities,
    status: 'ACTIVE',
    parentAdminId: creator.uid,
    createdAt: new Date().toISOString(),
    version: 1,
  };
  
  await setFirestoreDoc(c.env, `admins/${body.uid}`, newAdmin);
  
  // Send password reset email via Firebase Auth Identity Toolkit API
  try {
    const apiKey = c.env.FIREBASE_API_KEY;
    if (apiKey) {
      // Generate a temporary password
      const tempPassword = Math.random().toString(36).slice(-12) + Math.random().toString(36).slice(-12);
      
      // Create the user in Firebase Auth
      const signUpResp = await fetch(
        `https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${apiKey}`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            email: body.email,
            password: tempPassword,
            returnSecureToken: true,
          }),
        }
      );
      
      if (signUpResp.ok) {
        // Send password reset email
        await fetch(
          `https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=${apiKey}`,
          {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              requestType: 'PASSWORD_RESET',
              email: body.email,
            }),
          }
        );
      }
    }
  } catch {
    // Non-fatal: invite email failure doesn't block admin creation
  }
  
  // Audit log
  const adminAuditEntry = auditAdminOperation(
    newAdmin.uid,
    'created',
    `admins/${body.uid}`,
    null,
    newAdmin,
    c.get('requestId'),
    c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown'
  );
  await setFirestoreDoc(c.env, `audit_logs/${adminAuditEntry.documentId}`, adminAuditEntry.data);
  
  return c.json(newAdmin, 201);
});

/**
 * PATCH /admins/:uid
 * Update an admin
 */
adminRoutes.patch('/:uid', requireCapability(CAPABILITIES.ADMIN_MANAGE), requireRecentAuth, async (c) => {
  const { uid } = validateParams(idParamSchema.extend({ uid: idParamSchema.shape.id }), c.req.param());
  const body = await validateBody(updateAdminSchema, await c.req.json());
  const { admin: updater } = c.get('auth');
  
  // Get existing admin
  const admin = await getFirestoreDoc<Admin>(c.env, `admins/${uid}`);
  if (!admin) {
    throw new NotFoundError('Admin', uid);
  }
  
  // Version check
  if (admin.version !== body.version) {
    throw new ConflictError('Version conflict - admin was modified by another user');
  }
  
  // Verify updater has all capabilities they're trying to grant
  if (body.capabilities) {
    const missingCaps = body.capabilities.filter(cap => !updater.capabilities.includes(cap));
    if (missingCaps.length > 0) {
      throw new ForbiddenError(`Cannot grant capabilities you don't have: ${missingCaps.join(', ')}`);
    }
  }

  // Last-admin protection: prevent disabling the last active admin with ADMIN_MANAGE
  if (body.status === 'DISABLED' && admin.status === 'ACTIVE' && admin.capabilities.includes(CAPABILITIES.ADMIN_MANAGE)) {
    const allAdmins = await queryFirestore<Admin>(c.env, 'admins');
    const remainingActiveManageAdmins = allAdmins.filter(
      (a) => a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && a.status === 'ACTIVE' && a.uid !== uid
    );
    if (remainingActiveManageAdmins.length === 0) {
      throw new ConflictError('Cannot disable the last active admin with ADMIN_MANAGE capability');
    }
  }

  // Update admin
  const before = { ...admin };
  const updated: Admin = {
    ...admin,
    ...(body.role && { role: body.role }),
    ...(body.capabilities && { capabilities: body.capabilities }),
    ...(body.status && { status: body.status }),
    version: admin.version + 1,
  };
  
  await setFirestoreDoc(c.env, `admins/${uid}`, updated);
  
  // Audit log
  const adminAuditEntry = auditAdminOperation(
    updated.uid,
    'updated',
    `admins/${uid}`,
    before,
    updated,
    c.get('requestId'),
    c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown'
  );
  await setFirestoreDoc(c.env, `audit_logs/${adminAuditEntry.documentId}`, adminAuditEntry.data);
  
  return c.json(updated);
});

/**
 * DELETE /admins/:uid
 * Delete an admin
 */
adminRoutes.delete('/:uid', requireCapability(CAPABILITIES.ADMIN_MANAGE), requireRecentAuth, async (c) => {
  const { uid } = validateParams(idParamSchema.extend({ uid: idParamSchema.shape.id }), c.req.param());

  // Get admin to delete
  const admin = await getFirestoreDoc<Admin>(c.env, `admins/${uid}`);
  if (!admin) {
    throw new NotFoundError('Admin', uid);
  }

  // Last-admin protection via transaction: query + conditional delete atomically
  const txId = await beginTransaction(c.env);
  try {
    // Re-read all admins within transaction scope to get consistent snapshot
    const allAdmins = await queryFirestore<Admin>(c.env, 'admins');
    const remainingActiveManageAdmins = allAdmins.filter(
      (a) => a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && a.status === 'ACTIVE' && a.uid !== uid
    );

    if (remainingActiveManageAdmins.length === 0) {
      await rollbackTransaction(c.env, txId);
      throw new ConflictError('Cannot delete the last active admin with ADMIN_MANAGE capability');
    }

    // Delete admin within the transaction
    await commitTransaction(c.env, txId, [
      {
        delete: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/admins/${uid}`,
        },
      },
    ]);
  } catch (error) {
    // If it's already a ConflictError from our check, don't rollback again
    if (error instanceof ConflictError) {
      throw error;
    }
    await rollbackTransaction(c.env, txId);
    throw error;
  }

  // Audit log
  const adminAuditEntry = auditAdminOperation(
    admin.uid,
    'deleted',
    `admins/${uid}`,
    admin,
    null,
    c.get('requestId'),
    c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown'
  );
  await setFirestoreDoc(c.env, `audit_logs/${adminAuditEntry.documentId}`, adminAuditEntry.data);
  
  return c.body(null, 204);
});

/**
 * Helper: Log audit event - DEPRECATED: Use shared audit-logger service instead
 * Kept for backward compatibility only.
 */
async function logAudit(
  c: any,
  action: string,
  target: string,
  before: any,
  after: any
): Promise<void> {
  const { admin } = c.get('auth');
  const requestId = c.get('requestId');
  const ip = c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown';

  const logId = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
  const auditLog = {
    logId,
    actor: admin.uid,
    action,
    target,
    before,
    after,
    ip,
    requestId,
    createdAt: new Date().toISOString(),
  };

  await setFirestoreDoc(c.env, `audit_logs/${logId}`, auditLog);
}
