import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as broadcastService from '../lib/broadcast-service';

const router = Router();

router.get('/', requireCapability('biz.list'), async (req: AuthenticatedRequest, res) => {
  try {
    const limit = req.query.limit ? parseInt(String(req.query.limit), 10) : 50;
    const broadcasts = await broadcastService.listBroadcasts(limit);
    res.json({ success: true, data: { broadcasts } });
  } catch (error) {
    console.error('List broadcasts error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to list broadcast notifications',
    });
  }
});

router.post('/', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const created = await broadcastService.createBroadcast(req.body, req.adminUid, req.admin.email);
    res.status(201).json({ success: true, data: created });
  } catch (error) {
    console.error('Create broadcast error:', error);
    res.status(400).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to create broadcast notification',
    });
  }
});

router.delete('/:id', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    await broadcastService.cancelBroadcast(req.params.id, req.adminUid, req.admin.email);
    res.status(204).send();
  } catch (error) {
    console.error('Delete broadcast error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to cancel broadcast notification';
    res.status(msg.includes('not found') ? 404 : 400).json({ success: false, error: msg });
  }
});

export default router;
