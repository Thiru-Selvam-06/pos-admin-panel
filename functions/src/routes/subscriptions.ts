import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as subscriptionService from '../lib/subscription-service';

const router = Router();

/**
 * GET /subscriptions
 * List subscriptions with pagination and filters
 */
router.get('/', requireCapability('sub.list'), async (req: AuthenticatedRequest, res) => {
  try {
    const { limit, cursor, status } = req.query;

    const result = await subscriptionService.listSubscriptions({
      limit: limit ? parseInt(limit as string) : undefined,
      cursor: cursor as string,
      status: status as string,
    });

    res.json({ success: true, data: result });
  } catch (error) {
    console.error('List subscriptions error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to list subscriptions' 
    });
  }
});

/**
 * GET /subscriptions/:businessId
 * Get subscription by business ID
 */
router.get('/:businessId', requireCapability('sub.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;

    const subscription = await subscriptionService.getSubscription(businessId);

    // Return 200 with data: null when an archived/unassigned business has no subscription doc
    // so the browser console doesn't log noisy 404 network errors.
    res.json({ success: true, data: subscription ?? null });
  } catch (error) {
    console.error('Get subscription error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to get subscription' 
    });
  }
});

/**
 * POST /subscriptions
 * Assign subscription to a business
 */
router.post('/', requireCapability('sub.assign'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId, planId, planVersion, startsAt, expiresAt, trialEndsAt } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const subscription = await subscriptionService.assignSubscription(
      { businessId, planId, planVersion, startsAt, expiresAt, trialEndsAt },
      req.adminUid,
      req.admin.email
    );

    res.status(201).json({ success: true, data: subscription });
  } catch (error) {
    console.error('Assign subscription error:', error);
    res.status(400).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to assign subscription' 
    });
  }
});

/**
 * POST /subscriptions/:businessId/suspend
 * Suspend subscription
 */
router.post('/:businessId/suspend', requireCapability('sub.suspend'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const subscription = await subscriptionService.suspendSubscription(
      businessId,
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: subscription });
  } catch (error) {
    console.error('Suspend subscription error:', error);
    const statusCode = error instanceof Error && error.message === 'Subscription not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to suspend subscription' 
    });
  }
});

/**
 * POST /subscriptions/:businessId/resume
 * Resume subscription
 */
router.post('/:businessId/resume', requireCapability('sub.resume'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;
    const { extensionDays = 30 } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const subscription = await subscriptionService.resumeSubscription(
      businessId,
      extensionDays,
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: subscription });
  } catch (error) {
    console.error('Resume subscription error:', error);
    const statusCode = error instanceof Error && error.message === 'Subscription not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to resume subscription' 
    });
  }
});

/**
 * POST /subscriptions/:businessId/renew
 * Manual renewal - extend expiry date
 */
router.post('/:businessId/renew', requireCapability('sub.renew'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;
    const { extensionDays, note } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const subscription = await subscriptionService.renewSubscription(
      businessId,
      { extensionDays, note },
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: subscription });
  } catch (error) {
    console.error('Renew subscription error:', error);
    const statusCode = error instanceof Error && error.message === 'Subscription not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to renew subscription' 
    });
  }
});

/**
 * POST /subscriptions/:businessId/change-plan
 * Upgrade or downgrade plan with optional extension days
 */
router.post('/:businessId/change-plan', requireCapability('sub.assign'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;
    const { planId, planVersion, startsAt, expiresAt, extensionDays, note } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const subscription = await subscriptionService.changeSubscriptionPlan(
      businessId,
      { planId, planVersion, startsAt, expiresAt, extensionDays, note },
      req.adminUid,
      req.admin.email,
    );

    res.json({ success: true, data: subscription });
  } catch (error) {
    console.error('Change subscription plan error:', error);
    const statusCode = error instanceof Error && error.message === 'Subscription not found' ? 404 : 400;
    res.status(statusCode).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to change subscription plan',
    });
  }
});

export default router;
