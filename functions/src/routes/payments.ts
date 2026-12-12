import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as paymentService from '../lib/payment-service';

const router = Router();

/**
 * GET /payments
 * List payments with pagination and filters
 */
router.get('/', requireCapability('payment.list'), async (req: AuthenticatedRequest, res) => {
  try {
    const { limit, cursor, businessId, currency, isReversal } = req.query;

    const result = await paymentService.listPayments({
      limit: limit ? parseInt(limit as string) : undefined,
      cursor: cursor as string,
      businessId: businessId as string,
      currency: currency as string,
      isReversal: isReversal as string,
    });

    res.json({ success: true, data: result });
  } catch (error) {
    console.error('List payments error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to list payments' 
    });
  }
});

/**
 * POST /payments
 * Record payment and extend subscription
 */
router.post('/', requireCapability('payment.record'), async (req: AuthenticatedRequest, res) => {
  try {
    const { businessId, amountMinor, currency, paidAt, note, planId, planVersion, extensionDays } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const payment = await paymentService.recordPayment(
      { businessId, amountMinor, currency, paidAt, note, planId, planVersion, extensionDays },
      req.adminUid,
      req.admin.email
    );

    res.status(201).json({ success: true, data: payment });
  } catch (error) {
    console.error('Record payment error:', error);
    res.status(400).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to record payment' 
    });
  }
});

/**
 * POST /payments/:id/reverse
 * Reverse payment
 */
router.post('/:id/reverse', requireCapability('payment.reverse'), async (req: AuthenticatedRequest, res) => {
  try {
    const { id } = req.params;
    const { reason } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const reversalPayment = await paymentService.reversePayment(
      id,
      { reason },
      req.adminUid,
      req.admin.email
    );

    res.status(201).json({ success: true, data: reversalPayment });
  } catch (error) {
    console.error('Reverse payment error:', error);
    const statusCode = error instanceof Error && error.message === 'Payment not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to reverse payment' 
    });
  }
});

export default router;
