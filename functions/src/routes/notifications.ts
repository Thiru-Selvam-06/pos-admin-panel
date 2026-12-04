import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import {
  listAdminNotifications,
  markAllNotificationsRead,
  markNotificationRead,
} from '../lib/notification-service';

const router = Router();

router.get('/', async (req: AuthenticatedRequest, res) => {
  try {
    const limit = req.query.limit ? Number(req.query.limit) : 30;
    const result = await listAdminNotifications(limit);
    res.json({ success: true, data: result });
  } catch (error) {
    console.error('List notifications error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to list notifications',
    });
  }
});

router.post('/read-all', async (_req: AuthenticatedRequest, res) => {
  try {
    const updated = await markAllNotificationsRead();
    res.json({ success: true, data: { updated } });
  } catch (error) {
    console.error('Mark all notifications read error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to mark notifications read',
    });
  }
});

router.post('/:id/read', async (req: AuthenticatedRequest, res) => {
  try {
    await markNotificationRead(req.params.id);
    res.json({ success: true, data: { id: req.params.id, read: true } });
  } catch (error) {
    console.error('Mark notification read error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to mark notification read';
    res.status(msg === 'Notification not found' ? 404 : 500).json({
      success: false,
      error: msg,
    });
  }
});

export default router;
