import { buildSignedTicketForBusiness } from '../lib/ticket-service';
import { db } from '../lib/firebase-admin';
import { writeAuditLog } from '../lib/audit-service';
import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability, requireSuperAdmin } from '../middleware/auth';
import * as businessService from '../lib/business-service';
import { getBusinessDiagnostics } from '../lib/business-diagnostics';
import { generateBusinessReport, ReportFormat, ReportType } from '../lib/report-service';
import { getAdmissionLimit } from '../lib/member-capacity';
import { requestDeviceSupport } from '../lib/device-support';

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
    const { name, ownerEmail, phone, ownerPhoneE164 } = req.body;

    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const business = await businessService.updateBusiness(
      id,
      { name, ownerEmail, phone, ownerPhoneE164 },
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

/**
 * POST /businesses/:id/archive
 * Archive a business permanently
 */
router.post('/:id/archive', requireCapability('biz.suspend'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const updated = await businessService.archiveBusiness(req.params.id, req.adminUid, req.admin.email);
    res.json({ success: true, data: updated });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to archive business';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * GET /businesses/:id/diagnostics
 * Live connection & operational health checks across Admin Backend, Cloud Auth/Firestore, and POS Operations
 */
router.get('/:id/diagnostics', requireCapability('biz.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const diagnostics = await getBusinessDiagnostics(req.params.id);
    res.json({ success: true, data: diagnostics });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to compute business diagnostics';
    res.status(msg === 'Business not found' ? 404 : 500).json({ success: false, error: msg });
  }
});

/**
 * POST /businesses/:id/repair-links
 * Normalize business ownership, member hierarchy, membership indexes, and default outlet
 */
router.post('/:id/repair-links', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const result = await businessService.repairBusinessHierarchyAndLinks(
      req.params.id,
      req.adminUid,
      req.admin.email,
    );
    const diagnostics = await getBusinessDiagnostics(req.params.id).catch(() => null);
    res.json({ success: true, data: { ...result, diagnostics } });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to repair hierarchy and links';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * POST /businesses/:id/sync-push
 * Send an immediate silent background sync push to all devices for this business
 */
router.post('/:id/sync-push', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const result = await businessService.triggerBusinessSyncPush(
      req.params.id,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: result });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to send sync push';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * GET /businesses/:id/controls
 * Fetch members & synced devices for admin management
 */
router.get('/:id/controls', requireCapability('biz.read'), async (req: AuthenticatedRequest, res) => {
  try {
    const [data, ticket] = await Promise.all([
      businessService.listBusinessControls(req.params.id),
      buildSignedTicketForBusiness(req.params.id).catch(() => null),
    ]);
    res.json({ success: true, data: { ...data, reportPolicyVersion: ticket?.policyVersion } });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to load business controls';
    res.status(msg === 'Business not found' ? 404 : 500).json({ success: false, error: msg });
  }
});

/**
 * PATCH /businesses/:id/members/:uid
 * Revoke or reactivate a business staff member
 */
router.patch('/:id/members/:uid', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const status = req.body?.status === 'REVOKED' ? 'REVOKED' : 'ACTIVE';
    const updated = await businessService.setBusinessMemberStatus(
      req.params.id,
      req.params.uid,
      status,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: updated });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to update member access';
    res.status(msg.includes('not found') ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * PATCH /businesses/:id/devices/:deviceId
 * Restore a revoked POS device when there is a free slot.
 */
router.patch('/:id/devices/:deviceId', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  const businessId = req.params.id;
  try {
    const business = db.collection('businesses').doc(businessId);
    const devices = business.collection('devices');
    const device = devices.doc(req.params.deviceId);
    await db.runTransaction(async tx => {
      const [biz, existing] = await Promise.all([tx.get(business), tx.get(device)]);
      if (!biz.exists || !existing.exists) throw new Error('Device not found');
      if (existing.get('status') === 'ACTIVE') return;
      const limit = await getAdmissionLimit(tx, biz, 'deviceLimit');
      const active = await tx.get(devices.where('status', '==', 'ACTIVE').limit(limit));
      if (active.size >= limit) throw new Error('Plan device limit reached');
      tx.update(business, { deviceAdmissionAt: new Date().toISOString() });
      tx.update(device, { status: 'ACTIVE', revokedAt: null, revokedBy: null });
      const uid = existing.get('uid');
      if (uid) tx.set(db.collection('users').doc(uid).collection('posActivity').doc(), {
        action: 'Device restored', at: new Date().toISOString(), businessId, deviceId: device.id,
      });
    });
    await writeAuditLog({
      adminUid: req.adminUid!, adminEmail: req.admin!.email, action: 'pos.device.restore',
      resourceType: 'business', resourceId: businessId, metadata: { deviceId: device.id },
    });
    res.json({ success: true, data: { restored: true } });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Device restore failed' });
  }
});

router.delete('/:id/devices/:deviceId', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const revoked = await businessService.revokeBusinessDevice(
      req.params.id,
      req.params.deviceId,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: revoked });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to revoke device';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

/**
 * POST /businesses/:id/force-logout
 * Immediately revoke Firebase refresh tokens for all users of this business
 */
router.post('/:id/force-logout', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const result = await businessService.forceLogoutBusiness(
      req.params.id,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: result });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to force logout sessions';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

router.post('/:id/restore-previous-owner', requireCapability('biz.transfer'), async (req: AuthenticatedRequest, res) => {
  try {
    const data = await businessService.restorePreviousOwner(req.params.id, req.adminUid!, req.admin!.email);
    res.json({ success: true, data });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Owner recovery failed' });
  }
});

router.post('/:id/devices/:deviceId/support', requireCapability('biz.edit'), async (req: AuthenticatedRequest, res) => {
  try {
    const data = await requestDeviceSupport(req.params.id, req.params.deviceId, req.body?.action, req.adminUid!, req.admin!.email);
    res.status(201).json({ success: true, data });
  } catch (error) {
    res.status(400).json({ success: false, error: error instanceof Error ? error.message : 'Device support request failed' });
  }
});

function recoveryAction(action: 'trash' | 'restore' | 'unarchive') {
  return async (req: AuthenticatedRequest, res: import('express').Response) => {
    try {
      const data = await businessService.changeBusinessRecoveryState(req.params.id, action, req.adminUid!, req.admin!.email);
      res.json({ success: true, data });
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Business recovery action failed';
      res.status(message === 'Business not found' ? 404 : 400).json({ success: false, error: message });
    }
  };
}

router.post('/:id/trash', requireCapability('biz.suspend'), requireSuperAdmin, recoveryAction('trash'));
router.post('/:id/restore', requireCapability('biz.resume'), requireSuperAdmin, recoveryAction('restore'));
router.post('/:id/unarchive', requireCapability('biz.resume'), recoveryAction('unarchive'));

router.delete('/:id/terminate', requireCapability('biz.suspend'), requireSuperAdmin, (_req, res) => {
  res.status(409).json({ success: false, error: 'Reload the panel to move this business to Trash.' });
});

router.delete('/:id/purge', requireCapability('biz.suspend'), requireSuperAdmin, async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }
    const force = req.query.force === 'true' || req.body?.force === true;
    const result = await businessService.terminateBusiness(
      req.params.id,
      req.adminUid,
      req.admin.email,
      { force },
    );
    res.json({ success: true, data: result });
  } catch (error) {
    const msg = error instanceof Error ? error.message : 'Failed to terminate business';
    res.status(msg === 'Business not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

export default router;
