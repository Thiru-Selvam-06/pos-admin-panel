import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as planService from '../lib/plan-service';

const router = Router();

/**
 * GET /plans
 * List all dynamic subscription plans
 */
router.get('/', requireCapability('plan.read'), async (_req: AuthenticatedRequest, res) => {
  try {
    const plans = await planService.listPlans();
    res.json({ success: true, data: { plans } });
  } catch (error) {
    console.error('List plans error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to list plans',
    });
  }
});

/**
 * GET /plans/:planId
 * Get single plan details
 */
router.get('/:planId', requireCapability('plan.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const plan = await planService.getPlan(req.params.planId);
    if (!plan) {
      res.status(404).json({ success: false, error: 'Plan not found' });
      return;
    }
    res.json({ success: true, data: plan });
  } catch (error) {
    console.error('Get plan error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to get plan',
    });
  }
});

/**
 * POST /plans
 * Create a new plan with initial version
 */
router.post('/', requireCapability('plan.write'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const plan = await planService.createPlan(req.body, req.adminUid, req.admin.email);
    res.status(201).json({ success: true, data: plan });
  } catch (error) {
    console.error('Create plan error:', error);
    res.status(400).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to create plan',
    });
  }
});

/**
 * PATCH /plans/:planId
 * Update plan metadata, exclusivity, or status
 */
router.patch('/:planId', requireCapability('plan.write'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const plan = await planService.updatePlan(
      req.params.planId,
      req.body,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: plan });
  } catch (error) {
    console.error('Update plan error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to update plan';
    res.status(msg === 'Plan not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * POST /plans/:planId/versions
 * Add a new version to an existing plan
 */
router.post('/:planId/versions', requireCapability('plan.write'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const plan = await planService.createPlanVersion(
      req.params.planId,
      req.body,
      req.adminUid,
      req.admin.email,
    );
    res.status(201).json({ success: true, data: plan });
  } catch (error) {
    console.error('Create plan version error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to create plan version';
    res.status(msg === 'Plan not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * PUT /plans/:planId/versions/:version
 * Edit an existing plan version's capabilities, limits, and pricing
 */
router.put(
  '/:planId/versions/:version',
  requireCapability('plan.write'),
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const plan = await planService.updatePlanVersion(
        req.params.planId,
        Number(req.params.version),
        req.body,
        req.adminUid,
        req.admin.email,
      );
      res.json({ success: true, data: plan });
    } catch (error) {
      console.error('Update plan version error:', error);
      const msg = error instanceof Error ? error.message : 'Failed to update plan version';
      res.status(msg.includes('not found') ? 404 : 400).json({ success: false, error: msg });
    }
  },
);

/**
 * POST /plans/:planId/versions/:version/publish
 * Publish a plan version
 */
router.post(
  '/:planId/versions/:version/publish',
  requireCapability('plan.write'),
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const plan = await planService.publishPlanVersion(
        req.params.planId,
        Number(req.params.version),
        req.adminUid,
        req.admin.email,
      );
      res.json({ success: true, data: plan });
    } catch (error) {
      console.error('Publish plan version error:', error);
      const msg = error instanceof Error ? error.message : 'Failed to publish plan version';
      res.status(msg.includes('not found') ? 404 : 400).json({ success: false, error: msg });
    }
  },
);

/**
 * POST /plans/:planId/versions/:version/rollout
 * Bulk-rollout a published plan version to subscriptions on this plan
 */
router.post(
  '/:planId/versions/:version/rollout',
  requireCapability('plan.write'),
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const result = await planService.rolloutPlanVersion(
        req.params.planId,
        Number(req.params.version),
        req.adminUid,
        req.admin.email,
      );
      res.json({ success: true, data: result });
    } catch (error) {
      console.error('Rollout plan version error:', error);
      const msg = error instanceof Error ? error.message : 'Failed to roll out plan version';
      res.status(msg.includes('not found') ? 404 : 400).json({ success: false, error: msg });
    }
  },
);

/**
 * PATCH /plans/:planId/versions/:version
 * Deprecate a plan version
 */
router.patch(
  '/:planId/versions/:version',
  requireCapability('plan.write'),
  async (req: AuthenticatedRequest, res) => {
    try {
      if (!req.admin || !req.adminUid) {
        res.status(401).json({ success: false, error: 'Not authenticated' });
        return;
      }

      const plan = await planService.deprecatePlanVersion(
        req.params.planId,
        Number(req.params.version),
        req.adminUid,
        req.admin.email,
      );
      res.json({ success: true, data: plan });
    } catch (error) {
      console.error('Deprecate plan version error:', error);
      const msg = error instanceof Error ? error.message : 'Failed to deprecate plan version';
      res.status(msg.includes('not found') ? 404 : 400).json({ success: false, error: msg });
    }
  },
);

/**
 * DELETE /plans/:planId
 * Delete a plan (only if no active subscriptions exist)
 */
router.delete('/:planId', requireCapability('plan.write'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const reassignToPlanId =
      typeof req.query.reassignToPlanId === 'string' && req.query.reassignToPlanId.trim()
        ? req.query.reassignToPlanId.trim()
        : typeof req.body?.reassignToPlanId === 'string' && req.body.reassignToPlanId.trim()
        ? req.body.reassignToPlanId.trim()
        : undefined;

    await planService.deletePlan(req.params.planId, req.adminUid, req.admin.email, {
      reassignToPlanId,
    });
    res.status(204).send();
  } catch (error) {
    console.error('Delete plan error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to delete plan';
    if (msg.includes('not found')) {
      res.status(404).json({ success: false, error: msg });
    } else if (msg.includes('active subscription')) {
      res.status(409).json({ success: false, error: msg });
    } else {
      res.status(400).json({ success: false, error: msg });
    }
  }
});

export default router;
