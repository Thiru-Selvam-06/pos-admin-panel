import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as businessService from '../lib/business-service';
import { generateBusinessReport, ReportFormat, ReportType } from '../lib/report-service';

const router = Router();

/**
 * GET /businesses
 * List businesses with pagination and filters
 */
router.get('/', requireCapability('biz.list'), async (req: AuthenticatedRequest, res) => {
  try {
    const { limit, cursor, status } = req.query;

    const result = await businessService.listBusinesses({
      limit: limit ? parseInt(limit as string) : undefined,
      cursor: cursor as string,
      status: status as string,
    });

    res.json({ success: true, data: result });
  } catch (error) {
    console.error('List businesses error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to list businesses' 
    });
  }
});

/**
 * GET /businesses/:id
 * Get business by ID
 */
router.get('/:id', requireCapability('biz.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const { id } = req.params;

    const business = await businessService.getBusiness(id);

    if (!business) {
      res.status(404).json({ success: false, error: 'Business not found' });
      return;
    }

    res.json({ success: true, data: business });
  } catch (error) {
    console.error('Get business error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to get business' 
    });
  }
});

/**
 * POST /businesses
 * Create new business
 */
router.post('/', requireCapability('biz.create'), async (req: AuthenticatedRequest, res) => {
  try {
    const { name, ownerEmail } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const business = await businessService.createBusiness(
      { name, ownerEmail },
      req.adminUid,
      req.admin.email
    );

    res.status(201).json({ success: true, data: business });
  } catch (error) {
    console.error('Create business error:', error);
    res.status(400).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to create business' 
    });
  }
});

/**
 * PATCH /businesses/:id
 * Update business
 */
router.patch('/:id', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    const { id } = req.params;
    const { name, ownerEmail } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const business = await businessService.updateBusiness(
      id,
      { name, ownerEmail },
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: business });
  } catch (error) {
    console.error('Update business error:', error);
    const statusCode = error instanceof Error && error.message === 'Business not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to update business' 
    });
  }
});

/**
 * POST /businesses/:id/suspend
 * Suspend business
 */
router.post('/:id/suspend', requireCapability('biz.suspend'), async (req: AuthenticatedRequest, res) => {
  try {
    const { id } = req.params;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const business = await businessService.suspendBusiness(
      id,
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: business });
  } catch (error) {
    console.error('Suspend business error:', error);
    const statusCode = error instanceof Error && error.message === 'Business not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to suspend business' 
    });
  }
});

/**
 * POST /businesses/:id/resume
 * Resume business
 */
router.post('/:id/resume', requireCapability('biz.resume'), async (req: AuthenticatedRequest, res) => {
  try {
    const { id } = req.params;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const business = await businessService.resumeBusiness(
      id,
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: business });
  } catch (error) {
    console.error('Resume business error:', error);
    const statusCode = error instanceof Error && error.message === 'Business not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to resume business' 
    });
  }
});

/**
 * POST /businesses/:id/transfer
 * Transfer business ownership
 */
router.post('/:id/transfer', requireCapability('biz.transfer'), async (req: AuthenticatedRequest, res) => {
  try {
    const { id } = req.params;
    const { newOwnerEmail } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const business = await businessService.transferBusiness(
      id,
      { newOwnerEmail },
      req.adminUid,
      req.admin.email
    );

    res.json({ success: true, data: business });
  } catch (error) {
    console.error('Transfer business error:', error);
    const statusCode = error instanceof Error && error.message === 'Business not found' ? 404 : 400;
    res.status(statusCode).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to transfer business' 
    });
  }
});

/**
 * PATCH /businesses/:id/access
 * Extend or restrict per-business capabilities & limits on top of plan allowances
 */
router.patch('/:id/access', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const updated = await businessService.updateBusinessAccessOverrides(
      req.params.id,
      req.body || {},
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: updated });
  } catch (error) {
    console.error('Update access overrides error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to update business access overrides';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * GET /businesses/:id/report?type=full|sales30d&format=csv|json
 * Generate an on-demand ephemeral report (inventory + 30d sales) without storing it in Firebase
 */
router.get('/:id/report', requireCapability('biz.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const rawType = String(req.query.type || 'full').toLowerCase();
    const rawFormat = String(req.query.format || 'csv').toLowerCase();
    const type: ReportType = rawType === 'sales30d' ? 'sales30d' : 'full';
    const format: ReportFormat = rawFormat === 'json' ? 'json' : 'csv';

    const report = await generateBusinessReport(req.params.id, type, format);
    res.setHeader('Content-Type', report.contentType);
    res.setHeader('Content-Disposition', `attachment; filename="${report.filename}"`);
    res.setHeader('Cache-Control', 'no-store');
    res.status(200).send(report.content);
  } catch (error) {
    console.error('Generate business report error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to generate business report';
    res.status(msg === 'Business not found' ? 404 : 500).json({ success: false, error: msg });
  }
});

export default router;
