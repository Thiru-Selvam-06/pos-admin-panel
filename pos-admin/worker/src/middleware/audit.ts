import { Context, Next } from 'hono';
import { createAuditLog } from '../services/firestore';
import { Timestamp } from 'firebase-admin/firestore';
import { AuthVariables } from './auth';

export interface AuditVariables {
  audit: {
    action: string;
    resourceType: string;
    resourceId: string;
    before?: any;
    after?: any;
    metadata?: Record<string, any>;
  };
}

export function auditMiddleware(action: string, resourceType: string, getResourceId: (c: Context) => string) {
  return async function auditHandler(c: Context<{ Variables: AuthVariables & AuditVariables }>, next: Next) {
    const startTime = Date.now();
    let beforeState: any = undefined;
    
    try {
      // Capture before state for mutating operations
      if (['POST', 'PATCH', 'DELETE'].includes(c.req.method)) {
        const resourceId = getResourceId(c);
        if (resourceType !== 'audit') { // Avoid infinite recursion
          // Could fetch before state here if needed
        }
      }
      
      await next();
      
      // Log after successful operation
      const admin = c.get('admin');
      const adminUid = c.get('adminUid');
      
      if (c.res.status >= 200 && c.res.status < 300) {
        const resourceId = getResourceId(c);
        
        // Try to get after state from response
        let afterState: any = undefined;
        try {
          const clonedRes = c.res.clone();
          const body = await clonedRes.json() as Record<string, any>;
          afterState = body.data || body;
        } catch {
          // Response might not be JSON
        }
        
        await createAuditLog({
          adminUid,
          adminEmail: admin.email,
          action,
          resourceType,
          resourceId,
          before: beforeState,
          after: afterState,
          metadata: {
            method: c.req.method,
            path: c.req.path,
            durationMs: Date.now() - startTime,
            statusCode: c.res.status
          }
        });
      }
    } catch (error) {
      // Log failed operations too
      const admin = c.get('admin');
      const adminUid = c.get('adminUid');
      const resourceId = getResourceId(c);
      
      await createAuditLog({
        adminUid,
        adminEmail: admin.email,
        action,
        resourceType,
        resourceId,
        before: beforeState,
        after: { error: error instanceof Error ? error.message : 'Unknown error' },
        metadata: {
          method: c.req.method,
          path: c.req.path,
          durationMs: Date.now() - startTime,
          error: true
        }
      });
      
      throw error;
    }
  };
}

// Simplified audit logger for manual use
export async function logAudit(
  c: Context<{ Variables: AuthVariables }>,
  action: string,
  resourceType: string,
  resourceId: string,
  before?: any,
  after?: any,
  metadata?: Record<string, any>
): Promise<void> {
  const admin = c.get('admin');
  const adminUid = c.get('adminUid');
  
  await createAuditLog({
    adminUid,
    adminEmail: admin.email,
    action,
    resourceType,
    resourceId,
    before,
    after,
    metadata
  });
}