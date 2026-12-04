import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability, requireSuperAdmin } from '../middleware/auth';
import * as adminService from '../lib/admin-service';

const router = Router();

/**
 * GET /admins
 * List all administrator accounts
 */
router.get('/', requireCapability('admin.read'), async (_req: AuthenticatedRequest, res) => {
  try {
    const admins = await adminService.listAdmins();
    res.json({ success: true, data: { admins } });
  } catch (error) {
    console.error('List admins error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to list admins',
    });
  }
});

/**
 * POST /admins
 * Create/invite an administrator and provision Firebase Auth custom claim
 */
router.post('/', requireCapability('admin.manage'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const { uid, email, password, role, capabilities } = req.body;
    const admin = await adminService.createAdmin(
      { uid, email, password, role, capabilities },
      req.adminUid,
      req.admin.email,
      req.admin.role,
    );

    res.status(201).json({ success: true, data: admin });
  } catch (error) {
    console.error('Create admin error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to create admin';
    const status = msg.includes('Only Super Admins') ? 403 : 400;
    res.status(status).json({ success: false, error: msg });
  }
});

/**
 * PATCH /admins/:uid
 * Update admin role, capabilities, or status with optimistic version check
 */
router.patch('/:uid', requireCapability('admin.manage'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const { uid } = req.params;
    const { version, role, capabilities, status } = req.body;
    const updated = await adminService.updateAdmin(
      uid,
      { version, role, capabilities, status },
      req.adminUid,
      req.admin.email,
      req.admin.role,
    );

    res.json({ success: true, data: updated });
  } catch (error) {
    console.error('Update admin error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to update admin';
    const statusCode =
      msg === 'Admin not found'
        ? 404
        : msg.includes('Version conflict')
          ? 409
          : msg.includes('Only Super Admins')
            ? 403
            : 400;
    res.status(statusCode).json({ success: false, error: msg });
  }
});

/**
 * DELETE /admins/:uid
 * Delete admin record and revoke admin custom claim (Super Admin only, invariant enforced)
 */
router.delete(
  '/:uid',
  requireCapability('admin.manage'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const { uid } = req.params;
      await adminService.deleteAdmin(uid, req.adminUid, req.admin.email, req.admin.role);

      res.status(204).send();
    } catch (error) {
      console.error('Delete admin error:', error);
      const msg = error instanceof Error ? error.message : 'Failed to delete admin';
      const statusCode = msg === 'Admin not found' ? 404 : 400;
      res.status(statusCode).json({ success: false, error: msg });
    }
  },
);

export default router;
