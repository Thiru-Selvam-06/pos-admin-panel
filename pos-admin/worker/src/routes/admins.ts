import { Hono } from 'hono';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { 
  createAdmin, getAdmin, listAdmins, updateAdmin, countSuperAdmins 
} from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';
import { validate, createAdminSchema, updateAdminSchema } from '../utils/validation';
import { Timestamp } from 'firebase-admin/firestore';

const admins = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/admins - List all admins (Super Admin only)
admins.get('/', authMiddleware, requireCapability(CAPABILITIES.ADMIN_LIST), async (c) => {
  const adminList = await listAdmins();
  return c.json({ data: adminList });
});

// POST /api/v1/admins - Create new admin (Super Admin only)
admins.post('/', authMiddleware, requireCapability(CAPABILITIES.ADMIN_CREATE), async (c) => {
  const currentAdmin = c.get('admin');
  const body = await c.req.json();
  const data = validate(createAdminSchema, body);
  
  // Check if trying to create another Super Admin
  if (data.role === 'super') {
    const superCount = await countSuperAdmins();
    // Allow first super admin creation
    if (superCount > 0 && currentAdmin.role !== 'super') {
      return c.json({ error: 'Only Super Admins can create other Super Admins' }, 403);
    }
  }
  
  // Default capabilities based on role
  const capabilities = data.capabilities || getDefaultCapabilities(data.role);
  
  const adminData = {
    id: data.email, // Use email as UID for now; in production use Firebase Auth UID
    email: data.email,
    displayName: data.displayName,
    role: data.role,
    capabilities,
    status: 'active' as const,
    createdAt: Timestamp.now(),
    updatedAt: Timestamp.now(),
    createdBy: currentAdmin.id
  };
  
  const admin = await createAdmin(adminData);
  
  await logAudit(c, 'admin.create', 'admin', admin.id, undefined, admin);
  
  return c.json({ data: admin }, 201);
});

// PATCH /api/v1/admins/:id - Update admin (Super Admin only)
admins.patch('/:id', authMiddleware, requireCapability(CAPABILITIES.ADMIN_EDIT), async (c) => {
  const currentAdmin = c.get('admin');
  const targetId = c.req.param('id');
  if (!targetId) {
    return c.json({ error: 'Admin ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(updateAdminSchema, body);
  
  const targetAdmin = await getAdmin(targetId);
  if (!targetAdmin) {
    return c.json({ error: 'Admin not found' }, 404);
  }
  
  // Protect last Super Admin
  if (targetAdmin.role === 'super' && targetAdmin.status === 'active') {
    const superCount = await countSuperAdmins();
    if (superCount <= 1 && (data.status === 'disabled' || data.role !== 'super')) {
      return c.json({ error: 'Cannot disable or demote the last Super Admin' }, 403);
    }
  }
  
  // Prevent self-demotion if last super
  if (targetId === currentAdmin.id && currentAdmin.role === 'super') {
    const superCount = await countSuperAdmins();
    if (superCount <= 1 && (data.status === 'disabled' || data.role !== 'super')) {
      return c.json({ error: 'Cannot disable or demote yourself as the last Super Admin' }, 403);
    }
  }
  
  const beforeState = { ...targetAdmin };
  
  const updatedAdmin = await updateAdmin(targetId, data);
  
  await logAudit(c, 'admin.edit', 'admin', targetId, beforeState, updatedAdmin);
  
  return c.json({ data: updatedAdmin });
});

// DELETE /api/v1/admins/:id - Disable admin (Super Admin only)
admins.delete('/:id', authMiddleware, requireCapability(CAPABILITIES.ADMIN_DELETE), async (c) => {
  const currentAdmin = c.get('admin');
  const targetId = c.req.param('id');
  if (!targetId) {
    return c.json({ error: 'Admin ID required' }, 400);
  }
  
  const targetAdmin = await getAdmin(targetId);
  if (!targetAdmin) {
    return c.json({ error: 'Admin not found' }, 404);
  }
  
  // Protect last Super Admin
  if (targetAdmin.role === 'super' && targetAdmin.status === 'active') {
    const superCount = await countSuperAdmins();
    if (superCount <= 1) {
      return c.json({ error: 'Cannot disable the last Super Admin' }, 403);
    }
  }
  
  // Prevent self-disable if last super
  if (targetId === currentAdmin.id && currentAdmin.role === 'super') {
    const superCount = await countSuperAdmins();
    if (superCount <= 1) {
      return c.json({ error: 'Cannot disable yourself as the last Super Admin' }, 403);
    }
  }
  
  const beforeState = { ...targetAdmin };
  
  const updatedAdmin = await updateAdmin(targetId, { status: 'disabled' });
  
  await logAudit(c, 'admin.delete', 'admin', targetId, beforeState, updatedAdmin);
  
  return c.json({ data: updatedAdmin });
});

function getDefaultCapabilities(role: 'super' | 'sub' | 'worker'): string[] {
  const caps: Record<string, string[]> = {
    super: Object.values(CAPABILITIES),
    sub: [
      CAPABILITIES.BIZ_LIST, CAPABILITIES.BIZ_CREATE, CAPABILITIES.BIZ_READ,
      CAPABILITIES.BIZ_EDIT, CAPABILITIES.BIZ_SUSPEND, CAPABILITIES.BIZ_RESUME,
      CAPABILITIES.ACCOUNT_READ, CAPABILITIES.ACCOUNT_CREATE, CAPABILITIES.ACCOUNT_EDIT,
      CAPABILITIES.PLAN_LIST, CAPABILITIES.PLAN_READ,
      CAPABILITIES.SUB_LIST, CAPABILITIES.SUB_READ, CAPABILITIES.SUB_ASSIGN,
      CAPABILITIES.SUB_SUSPEND, CAPABILITIES.SUB_RESUME, CAPABILITIES.SUB_RENEW,
      CAPABILITIES.PAYMENT_LIST, CAPABILITIES.PAYMENT_RECORD,
      CAPABILITIES.AUDIT_READ
    ],
    worker: [
      CAPABILITIES.BIZ_READ, CAPABILITIES.ACCOUNT_READ,
      CAPABILITIES.PLAN_LIST, CAPABILITIES.PLAN_READ,
      CAPABILITIES.SUB_LIST, CAPABILITIES.SUB_READ,
      CAPABILITIES.PAYMENT_LIST
    ]
  };
  return caps[role] || [];
}

export default admins;