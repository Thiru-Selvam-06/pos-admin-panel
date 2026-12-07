import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability, requireSuperAdmin } from '../middleware/auth';
import { deleteAuditLogs, deleteSingleAuditLog, queryAuditLogs } from '../lib/audit-service';

const router = Router();

/**
 * GET /audit
 * Query audit logs with filters
 */
router.get('/', requireCapability('audit.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const { action, actor, resourceType, resourceId, limit, cursor } = req.query;

    const result = await queryAuditLogs({
      action: action as string,
      actor: actor as string,
      resourceType: resourceType as string,
      resourceId: resourceId as string,
      limit: limit ? parseInt(limit as string) : undefined,
      cursor: cursor as string,
    });

    res.json({ success: true, data: result });
  } catch (error) {
    console.error('Query audit logs error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to query audit logs',
    });
  }
});

/**
 * DELETE /audit
 * Delete audit logs older than cutoff timestamp (Super Admin only, audited)
 */
router.delete(
  '/',
  requireCapability('audit.delete'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const before = (req.body?.before ?? req.query.before) as string;
      const rawLimit = req.body?.limit ?? req.query.limit;
      const limit = rawLimit !== undefined ? Number(rawLimit) : 100;

      const result = await deleteAuditLogs({
        before,
        limit,
        adminUid: req.adminUid,
        adminEmail: req.admin.email,
      });

      res.json({ success: true, data: result });
    } catch (error) {
      console.error('Delete audit logs error:', error);
      res.status(400).json({
        success: false,
        error: error instanceof Error ? error.message : 'Failed to delete audit logs',
      });
    }
  },
);

/**
 * DELETE /audit/:id
 * Delete a single audit log entry by ID (Super Admin only)
 */
router.delete(
  '/:id',
  requireCapability('audit.delete'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      await deleteSingleAuditLog(req.params.id);
      res.status(204).send();
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Failed to delete audit log';
      res.status(msg === 'Audit log not found' ? 404 : 400).json({
        success: false,
        error: msg,
      });
    }
  },
);

export default router;
