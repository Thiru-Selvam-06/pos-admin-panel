/**
 * Audit Routes
 * Audit log management
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES } from '@pos-admin/shared';
import type { AuditLog } from '@pos-admin/shared';
import {
  validateQuery,
  AuditLogQuerySchema,
  AuditDeleteQuerySchema,
} from '../utils/validation';
import { queryFirestore, deleteFirestoreDoc } from '../services/firestore';
import { requireRecentAuth } from '../middleware/auth';

export const auditRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /audit
 * List audit logs with optional filters
 */
auditRoutes.get('/', requireCapability(CAPABILITIES.AUDIT_READ), async (c) => {
  const query = validateQuery(AuditLogQuerySchema, c.req.query());
  
  // Build filters
  const filters: Array<{
    field: string;
    op: 'EQUAL' | 'LESS_THAN' | 'GREATER_THAN' | 'IN' | 'ARRAY_CONTAINS';
    value: any;
  }> = [];
  
  if (query.action) {
    filters.push({ field: 'action', op: 'EQUAL', value: query.action });
  }
  
  if (query.actor) {
    filters.push({ field: 'actor', op: 'EQUAL', value: query.actor });
  }
  
  // Query audit logs
  const logs = await queryFirestore<AuditLog>(
    c.env,
    'audit_logs',
    filters.length > 0 ? filters : undefined,
    { field: 'createdAt', direction: 'DESCENDING' },
    query.pageSize + 1
  );
  
  // Check if there are more results
  const hasMore = logs.length > query.pageSize;
  const items = hasMore ? logs.slice(0, query.pageSize) : logs;
  const nextCursor = hasMore ? items[items.length - 1].logId : null;
  
  return c.json({
    logs: items,
    nextCursor,
  });
});

/**
 * DELETE /audit
 * Batch delete old audit logs
 */
auditRoutes.delete('/', requireCapability(CAPABILITIES.AUDIT_DELETE), requireRecentAuth, async (c) => {
  const query = validateQuery(AuditDeleteQuerySchema, c.req.query());
  
  // Query logs before the specified date
  const logs = await queryFirestore<AuditLog>(
    c.env,
    'audit_logs',
    [{ field: 'createdAt', op: 'LESS_THAN', value: query.before }],
    { field: 'createdAt', direction: 'ASCENDING' },
    query.limit
  );
  
  // Delete logs
  let deleted = 0;
  for (const log of logs) {
    await deleteFirestoreDoc(c.env, `audit_logs/${log.logId}`);
    deleted++;
  }
  
  // Check if there are more logs to delete
  const hasMore = logs.length === query.limit;
  
  return c.json({
    deleted,
    hasMore,
  });
});
