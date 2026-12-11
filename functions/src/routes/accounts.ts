import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as accountService from '../lib/account-service';

const router = Router();

/**
 * GET /businesses/:businessId/account
 * Get account for a business
 */
router.get('/:businessId/account', requireCapability('account.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;

    const account = await accountService.getAccount(businessId);

    // Return 200 with data: null when a business has no separate POS account doc
    // so the browser console doesn't log noisy 404s for self-serve businesses.
    res.json({ success: true, data: account ?? null });
  } catch (error) {
    console.error('Get account error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to get account' 
    });
  }
});

/**
 * POST /businesses/:businessId/account
 * Create POS account for a business
 */
router.post('/:businessId/account', requireCapability('account.create'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;
    const { email, password } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const account = await accountService.createAccount(
      businessId,
      { email, password },
      req.adminUid,
      req.admin.email
    );

    res.status(201).json({ success: true, data: account });
  } catch (error) {
    console.error('Create account error:', error);
    res.status(400).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to create account' 
    });
  }
});

/**
 * PATCH /businesses/:businessId/account
 * Update account
 */
router.patch('/:businessId/account', requireCapability('account.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;
    const { email } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    // Get account first
    const existingAccount = await accountService.getAccount(businessId);
    if (!existingAccount) {
      res.status(404).json({ success: false, error: 'Account not found' });
      return;
    }

    const account = await accountService.updateAccount(
      existingAccount.id,
      { email },
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: account });
  } catch (error) {
    console.error('Update account error:', error);
    const statusCode = error instanceof Error && error.message === 'Account not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to update account' 
    });
  }
});

/**
 * POST /businesses/:businessId/account/disable
 * Disable account
 */
router.post('/:businessId/account/disable', requireCapability('account.disable'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId } = req.params;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    // Get account first
    const existingAccount = await accountService.getAccount(businessId);
    if (!existingAccount) {
      res.status(404).json({ success: false, error: 'Account not found' });
      return;
    }

    const account = await accountService.disableAccount(
      existingAccount.id,
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: account });
  } catch (error) {
    console.error('Disable account error:', error);
    const statusCode = error instanceof Error && error.message === 'Account not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to disable account' 
    });
  }
});

/**
 * POST /businesses/:businessId/account/enable
 * Re-enable a disabled POS account
 */
router.post('/:businessId/account/enable', requireCapability('account.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const existingAccount = await accountService.getAccount(req.params.businessId);
    if (!existingAccount) {
      res.status(404).json({ success: false, error: 'Account not found' });
      return;
    }

    const account = await accountService.enableAccount(
      existingAccount.id,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: account });
  } catch (error) {
    const statusCode = error instanceof Error && error.message === 'Account not found' ? 404 : 400;
    res.status(statusCode).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to enable account',
    });
  }
});

/**
 * POST /businesses/:businessId/account/reset-password
 * Generate password reset link for POS account owner
 */
router.post('/:businessId/account/reset-password', requireCapability('account.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const existingAccount = await accountService.getAccount(req.params.businessId);
    if (!existingAccount) {
      res.status(404).json({ success: false, error: 'Account not found' });
      return;
    }

    const result = await accountService.generateAccountPasswordReset(
      existingAccount.id,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: result });
  } catch (error) {
    const statusCode = error instanceof Error && error.message === 'Account not found' ? 404 : 400;
    res.status(statusCode).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to generate password reset link',
    });
  }
});

export default router;
