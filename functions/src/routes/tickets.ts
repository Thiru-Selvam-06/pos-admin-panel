import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import { issueOfflineTicket } from '../lib/ticket-service';

const router = Router();

/**
 * POST /pos/ticket
 * Issue a signed offline entitlement JWT ticket (max 72h validity)
 */
router.post('/ticket', requireCapability('sub.read'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const { businessId } = req.body;
    const result = await issueOfflineTicket(businessId, req.adminUid, req.admin.email);
    res.status(201).json({ success: true, data: result });
  } catch (error) {
    console.error('Issue ticket error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to generate offline ticket';
    const statusCode = msg.includes('not found') ? 404 : 400;
    res.status(statusCode).json({ success: false, error: msg });
  }
});

export default router;
