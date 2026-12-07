import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import {
  clearAdminNotifications,
  deleteAdminNotification,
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

router.delete('/:id', async (req: AuthenticatedRequest, res) => {
  try {
    await deleteAdminNotification(req.params.id);
    res.status(204).send();
  } catch (error) {
    console.error('Delete notification error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to delete notification';
    res.status(msg === 'Notification not found' ? 404 : 500).json({
      success: false,
      error: msg,
    });
  }
});

router.delete('/', async (req: AuthenticatedRequest, res) => {
  try {
    const readOnly = req.query.readOnly === 'true';
    const deleted = await clearAdminNotifications(readOnly);
    res.json({ success: true, data: { deleted } });
  } catch (error) {
    console.error('Clear notifications error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to clear notifications',
    });
  }
});

export default router;
