import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import * as migrationService from '../lib/migration-service';

const router = Router();

router.get('/', requireCapability('biz.transfer'), async (_req: AuthenticatedRequest, res) => {
  try {
    const migrations = await migrationService.listMigrations();
    res.json({ success: true, data: { migrations } });
  } catch (error) {
    console.error('List migrations error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to list migrations',
    });
  }
});

router.post('/', requireCapability('biz.transfer'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const migration = await migrationService.createMigration(req.body, req.adminUid, req.admin.email);
    res.status(201).json({ success: true, data: migration });
  } catch (error) {
    console.error('Create migration error:', error);
    res.status(400).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to create migration',
    });
  }
});

router.get('/:id/status', requireCapability('biz.transfer'), async (req: AuthenticatedRequest, res) => {
  try {
    const migration = await migrationService.getMigration(req.params.id);
    if (!migration) {
      res.status(404).json({ success: false, error: 'Migration not found' });
      return;
    }
    res.json({ success: true, data: migration });
  } catch (error) {
    console.error('Get migration status error:', error);
    res.status(500).json({
      success: false,
      error: error instanceof Error ? error.message : 'Failed to get migration status',
    });
  }
});

router.post('/:id/execute', requireCapability('biz.transfer'), async (req: AuthenticatedRequest, res) => {
  try {
    if (!req.admin || !req.adminUid) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    const migration = await migrationService.executeMigration(
      req.params.id,
      req.adminUid,
      req.admin.email,
    );
    res.json({ success: true, data: migration });
  } catch (error) {
    console.error('Execute migration error:', error);
    const msg = error instanceof Error ? error.message : 'Failed to execute migration';
    res.status(msg === 'Migration not found' ? 404 : 400).json({ success: false, error: msg });
  }
});

export default router;
