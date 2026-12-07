import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability, requireSuperAdmin } from '../middleware/auth';
import { getEntitlementCatalog, updateEntitlementCatalog } from '../lib/plan-service';
import { getClientAppPolicy, updateClientAppPolicy } from '../lib/business-service';

const router = Router();

router.get('/catalog', requireCapability('plan.read'), async (_req: AuthenticatedRequest, res) => {
  try {
    const catalog = await getEntitlementCatalog();
    res.json({ success: true, data: catalog });
  } catch (error) {
    console.error('Get catalog error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to fetch entitlement catalog',
    });
  }
});

router.put(
  '/catalog',
  requireCapability('plan.write'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const catalog = await updateEntitlementCatalog(req.body, req.adminUid, req.admin.email);
      res.json({ success: true, data: catalog });
    } catch (error) {
      console.error('Update catalog error:', error);
      res.status(400).json({
        success: false,
        error: error instanceof Error ? error.message : 'Failed to update entitlement catalog',
      });
    }
  },
);

router.get('/app-policy', requireCapability('plan.read'), async (_req: AuthenticatedRequest, res) => {
  try {
    const policy = await getClientAppPolicy();
    res.json({ success: true, data: policy });
  } catch (error) {
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load client app policy',
    });
  }
});

router.put(
  '/app-policy',
  requireCapability('plan.write'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }
      const policy = await updateClientAppPolicy(req.body || {}, req.adminUid, req.admin.email);
      res.json({ success: true, data: policy });
    } catch (error) {
      res.status(400).json({
        success: false,
        error: error instanceof Error ? error.message : 'Failed to update client app policy',
      });
    }
  },
);

export default router;
