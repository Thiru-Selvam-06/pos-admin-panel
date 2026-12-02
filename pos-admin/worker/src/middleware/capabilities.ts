import { Context, Next } from 'hono';
import { AuthVariables } from './auth';

/**
 * Capability definitions matching the blueprint
 */
export const CAPABILITIES = {
  // Admin management
  ADMIN_LIST: 'admin.list',
  ADMIN_CREATE: 'admin.create',
  ADMIN_EDIT: 'admin.edit',
  ADMIN_DELETE: 'admin.delete',
  
  // Business management
  BIZ_LIST: 'biz.list',
  BIZ_CREATE: 'biz.create',
  BIZ_READ: 'biz.read',
  BIZ_EDIT: 'biz.edit',
  BIZ_TRANSFER: 'biz.transfer',
  BIZ_SUSPEND: 'biz.suspend',
  BIZ_RESUME: 'biz.resume',
  
  // Account management
  ACCOUNT_READ: 'account.read',
  ACCOUNT_CREATE: 'account.create',
  ACCOUNT_EDIT: 'account.edit',
  ACCOUNT_DISABLE: 'account.disable',
  
  // Plan management
  PLAN_LIST: 'plan.list',
  PLAN_CREATE: 'plan.create',
  PLAN_READ: 'plan.read',
  PLAN_VERSION: 'plan.version',
  
  // Subscription management
  SUB_LIST: 'sub.list',
  SUB_READ: 'sub.read',
  SUB_ASSIGN: 'sub.assign',
  SUB_SUSPEND: 'sub.suspend',
  SUB_RESUME: 'sub.resume',
  SUB_RENEW: 'sub.renew',
  
  // Payment management
  PAYMENT_LIST: 'payment.list',
  PAYMENT_RECORD: 'payment.record',
  PAYMENT_REVERSE: 'payment.reverse',
  
  // Audit
  AUDIT_READ: 'audit.read',
  
  // Export
  EXPORT_ALL: 'export.all'
} as const;

export type Capability = typeof CAPABILITIES[keyof typeof CAPABILITIES];

/**
 * Default capabilities by role
 */
export const ROLE_CAPABILITIES: Record<string, Capability[]> = {
  super: Object.values(CAPABILITIES),
  sub: [
    CAPABILITIES.BIZ_LIST,
    CAPABILITIES.BIZ_CREATE,
    CAPABILITIES.BIZ_READ,
    CAPABILITIES.BIZ_EDIT,
    CAPABILITIES.BIZ_SUSPEND,
    CAPABILITIES.BIZ_RESUME,
    CAPABILITIES.ACCOUNT_READ,
    CAPABILITIES.ACCOUNT_CREATE,
    CAPABILITIES.ACCOUNT_EDIT,
    CAPABILITIES.PLAN_LIST,
    CAPABILITIES.PLAN_READ,
    CAPABILITIES.SUB_LIST,
    CAPABILITIES.SUB_READ,
    CAPABILITIES.SUB_ASSIGN,
    CAPABILITIES.SUB_SUSPEND,
    CAPABILITIES.SUB_RESUME,
    CAPABILITIES.SUB_RENEW,
    CAPABILITIES.PAYMENT_LIST,
    CAPABILITIES.PAYMENT_RECORD,
    CAPABILITIES.AUDIT_READ
  ],
  worker: [
    CAPABILITIES.BIZ_READ,
    CAPABILITIES.ACCOUNT_READ,
    CAPABILITIES.PLAN_LIST,
    CAPABILITIES.PLAN_READ,
    CAPABILITIES.SUB_LIST,
    CAPABILITIES.SUB_READ,
    CAPABILITIES.PAYMENT_LIST
  ]
};

/**
 * Middleware to check if admin has required capability
 */
export function requireCapability(capability: Capability) {
  return async function capabilityMiddleware(c: Context<{ Variables: AuthVariables }>, next: Next) {
    const capabilities = c.get('capabilities') as Capability[];
    
    if (!capabilities.includes(capability)) {
      return c.json({ 
        error: `Forbidden: Missing required capability`,
        required: capability,
        available: capabilities
      }, 403);
    }
    
    await next();
  };
}

/**
 * Check if admin has any of the given capabilities
 */
export function requireAnyCapability(...capabilities: Capability[]) {
  return async function capabilityMiddleware(c: Context<{ Variables: AuthVariables }>, next: Next) {
    const adminCapabilities = c.get('capabilities') as Capability[];
    
    const hasCapability = capabilities.some(cap => adminCapabilities.includes(cap));
    
    if (!hasCapability) {
      return c.json({ 
        error: `Forbidden: Missing any of required capabilities`,
        required: capabilities,
        available: adminCapabilities
      }, 403);
    }
    
    await next();
  };
}

/**
 * Get capabilities for a role
 */
export function getCapabilitiesForRole(role: 'super' | 'sub' | 'worker'): Capability[] {
  return ROLE_CAPABILITIES[role] || [];
}

/**
 * Validate capability string
 */
export function isValidCapability(capability: string): capability is Capability {
  return Object.values(CAPABILITIES).includes(capability as Capability);
}