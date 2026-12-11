import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability, requireSuperAdmin } from '../middleware/auth';
import { getEntitlementCatalog, updateEntitlementCatalog } from '../lib/plan-service';
import { getClientAppPolicy, updateClientAppPolicy } from '../lib/business-service';
import {
  createAppRelease,
  deactivateAppRollout,
  deleteAppRelease,
  listAppReleases,
  listAppRollouts,
  triggerAppRollout,
} from '../lib/app-rollout-service';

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

router.get('/releases', requireCapability('plan.read'), async (_req: AuthenticatedRequest, res) => {
  try {
    const releases = await listAppReleases();
    res.json({ success: true, data: { releases } });
  } catch (error) {
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load app releases',
    });
  }
});

router.post(
  '/releases',
  requireCapability('plan.write'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }
      const created = await createAppRelease(req.body || {}, req.adminUid, req.admin.email);
      res.status(201).json({ success: true, data: created });
    } catch (error) {
      res.status(400).json({
        success: false,
        error: error instanceof Error ? error.message : 'Failed to create app release',
      });
    }
  },
);

router.delete(
  '/releases/:id',
  requireCapability('plan.write'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }
      await deleteAppRelease(req.params.id, req.adminUid, req.admin.email);
      res.status(204).send();
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Failed to delete app release';
      res.status(msg === 'App release not found' ? 404 : 400).json({ success: false, error: msg });
    }
  },
);

router.get('/rollouts', requireCapability('plan.read'), async (_req: AuthenticatedRequest, res) => {
  try {
    const rollouts = await listAppRollouts();
    res.json({ success: true, data: { rollouts } });
  } catch (error) {
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to load app rollouts',
    });
  }
});

router.post(
  '/rollouts/trigger',
  requireCapability('plan.write'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }
      const rule = await triggerAppRollout(req.body || {}, req.adminUid, req.admin.email);
      res.status(201).json({ success: true, data: rule });
    } catch (error) {
      res.status(400).json({
        success: false,
        error: error instanceof Error ? error.message : 'Failed to trigger app rollout',
      });
    }
  },
);

router.post(
  '/rollouts/:id/deactivate',
  requireCapability('plan.write'),
  requireSuperAdmin,
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }
      const rule = await deactivateAppRollout(req.params.id, req.adminUid, req.admin.email);
      res.json({ success: true, data: rule });
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Failed to deactivate rollout';
      res.status(msg === 'Rollout rule not found' ? 404 : 400).json({ success: false, error: msg });
    }
  },
);

export default router;
