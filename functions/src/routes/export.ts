import { Router } from 'express';
import { AuthenticatedRequest } from '../types';
import { requireCapability } from '../middleware/auth';
import { db } from '../lib/firebase-admin';

const router = Router();

/**
 * GET /export
 * Export all admin data as JSON
 * Super Admin only
 */
router.get('/', requireCapability('export.all'), async (req: AuthenticatedRequest, res) => {
  try {
    console.log('Starting data export...');

    // Collections to export
    const collections = [
      'admins',
      'businesses',
      'accounts',
      'plans',
      'subscriptions',
      'subscriptionPayments',
      'subscriptionPaymentCorrections',
      'adminAuditLogs',
    ];

    const exportData: Record<string, any[]> = {};

    // Fetch all data from each collection
    for (const collectionName of collections) {
      const snapshot = await db.collection(collectionName).get();
      exportData[collectionName] = snapshot.docs.map(doc => ({
        id: doc.id,
        ...doc.data()
      }));
      console.log(`Exported ${snapshot.size} documents from ${collectionName}`);
    }

    const result = {
      exportedAt: new Date().toISOString(),
      exportedBy: req.admin?.email,
      collections: exportData,
      metadata: {
        totalCollections: collections.length,
        totalDocuments: Object.values(exportData).reduce((sum, arr) => sum + arr.length, 0),
      },
    };

    res.json({ success: true, data: result });
  } catch (error) {
    console.error('Export error:', error);
    res.status(500).json({ 
      success: false, 
      error: error instanceof Error ? error.message : 'Failed to export data' 
    });
  }
});

export default router;
