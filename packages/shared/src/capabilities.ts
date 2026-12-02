/**
 * Capability definitions from /contract/capabilities.json
 */

export const CAPABILITIES = {
  // Business management
  BUSINESS_READ: 'business.read',
  BUSINESS_WRITE: 'business.write',
  BUSINESS_TRANSFER: 'business.transfer',
  
  // Subscription management
  SUBSCRIPTION_READ: 'subscription.read',
  SUBSCRIPTION_ASSIGN: 'subscription.assign',
  
  // Plan management
  PLAN_READ: 'plan.read',
  PLAN_WRITE: 'plan.write',
  
  // Payment management
  PAYMENT_READ: 'payment.read',
  PAYMENT_RECORD: 'payment.record',
  
  // Admin management
  ADMIN_READ: 'admin.read',
  ADMIN_MANAGE: 'admin.manage',
  
  // Audit log
  AUDIT_READ: 'audit.read',
  AUDIT_DELETE: 'audit.delete',
  
  // Export
  EXPORT_RUN: 'export.run',
} as const;

export type Capability = typeof CAPABILITIES[keyof typeof CAPABILITIES];

export const ROLE_CAPABILITIES: Record<string, Capability[]> = {
  SUPER_ADMIN: [
    CAPABILITIES.BUSINESS_READ,
    CAPABILITIES.BUSINESS_WRITE,
    CAPABILITIES.BUSINESS_TRANSFER,
    CAPABILITIES.SUBSCRIPTION_READ,
    CAPABILITIES.SUBSCRIPTION_ASSIGN,
    CAPABILITIES.PLAN_READ,
    CAPABILITIES.PLAN_WRITE,
    CAPABILITIES.PAYMENT_READ,
    CAPABILITIES.PAYMENT_RECORD,
    CAPABILITIES.ADMIN_READ,
    CAPABILITIES.ADMIN_MANAGE,
    CAPABILITIES.AUDIT_READ,
    CAPABILITIES.AUDIT_DELETE,
    CAPABILITIES.EXPORT_RUN,
  ],
  SUB_ADMIN: [
    CAPABILITIES.BUSINESS_READ,
    CAPABILITIES.BUSINESS_WRITE,
    CAPABILITIES.SUBSCRIPTION_READ,
    CAPABILITIES.SUBSCRIPTION_ASSIGN,
    CAPABILITIES.PAYMENT_READ,
    CAPABILITIES.PAYMENT_RECORD,
    CAPABILITIES.AUDIT_READ,
  ],
  WORKER: [
    CAPABILITIES.BUSINESS_READ,
    CAPABILITIES.SUBSCRIPTION_READ,
    CAPABILITIES.PAYMENT_READ,
    CAPABILITIES.AUDIT_READ,
  ],
};

/**
 * Check if a user has a specific capability
 */
export function hasCapability(
  userCapabilities: string[],
  required: Capability
): boolean {
  return userCapabilities.includes(required);
}

/**
 * Check if a user has all required capabilities
 */
export function hasAllCapabilities(
  userCapabilities: string[],
  required: Capability[]
): boolean {
  return required.every(cap => userCapabilities.includes(cap));
}

/**
 * Check if a user has any of the required capabilities
 */
export function hasAnyCapability(
  userCapabilities: string[],
  required: Capability[]
): boolean {
  return required.some(cap => userCapabilities.includes(cap));
}
