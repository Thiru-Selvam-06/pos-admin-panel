import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as errorLogService from '../lib/error-log-service';

const router = Router();

router.get('/', requireCapability('biz.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const data = await errorLogService.listBusinessErrors({
      businessId: req.query.businessId ? String(req.query.businessId) : undefined,
      severity: req.query.severity ? String(req.query.severity) : undefined,
      resolved: req.query.resolved ? String(req.query.resolved) : undefined,
      limit: req.query.limit ? parseInt(String(req.query.limit), 10) : 100,
      cursor: typeof req.query.cursor === 'string' ? req.query.cursor : undefined,
    });
    res.json({ success: true, data });
  } catch (error) {
    console.error('List business errors failed:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load business error logs',
    });
  }
});

router.patch('/:id', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const resolved = req.body?.resolved !== false;
    const note = typeof req.body?.resolutionNote === 'string' ? req.body.resolutionNote : undefined;
    const updated = await errorLogService.resolveBusinessError(req.params.id, resolved, req.admin.email, note);
    res.json({ success: true, data: updated });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to update error status';
    res.status(msg === 'Error log not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

router.delete('/:id', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    await errorLogService.deleteBusinessError(req.params.id);
    res.status(204).send();
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to delete error log';
    res.status(msg === 'Error log not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

router.delete('/', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    const businessId = req.query.businessId ? String(req.query.businessId) : undefined;
    const deleted = await errorLogService.clearBusinessErrors(businessId);
    res.json({ success: true, data: { deleted } });
  } catch (error) {
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to clear error logs',
    });
  }
});

export default router;
