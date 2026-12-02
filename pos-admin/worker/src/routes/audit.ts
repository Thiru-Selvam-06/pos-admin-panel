import { Hono } from 'hono';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { listAuditLogs } from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';

const audit = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/audit - List audit logs
audit.get('/', authMiddleware, requireCapability(CAPABILITIES.AUDIT_READ), async (c) => {
  const query = c.req.query();
  const limit = parseInt(query.limit || '50');
  const offset = parseInt(query.offset || '0');
  const adminUid = query.adminUid;
  const resourceType = query.resourceType;
  const resourceId = query.resourceId;
  const action = query.action;
  
  const { logs, total } = await listAuditLogs({ 
    limit, 
    offset, 
    adminUid, 
    resourceType, 
    resourceId, 
    action 
  });
  
  return c.json({
    data: logs,
    pagination: { limit, offset, total }
  });
});

export default audit;