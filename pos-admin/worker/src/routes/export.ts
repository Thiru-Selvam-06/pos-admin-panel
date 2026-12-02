import { Hono } from 'hono';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { exportAllData } from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';

const exportRoute = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/export - Export all data as JSON
exportRoute.get('/', authMiddleware, requireCapability(CAPABILITIES.EXPORT_ALL), async (c) => {
  const currentAdmin = c.get('admin');
  
  const data = await exportAllData();
  
  await logAudit(c, 'export.all', 'export', 'all', undefined, { 
    collections: Object.keys(data),
    counts: Object.fromEntries(Object.entries(data).map(([k, v]) => [k, v.length]))
  });
  
  // Return as JSON with proper headers for download
  return c.json(data, 200, {
    'Content-Disposition': `attachment; filename="pos-admin-export-${new Date().toISOString().split('T')[0]}.json"`,
    'Content-Type': 'application/json'
  });
});

export default exportRoute;