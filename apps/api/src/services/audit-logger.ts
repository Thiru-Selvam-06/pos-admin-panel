/**
 * Audit Logger Service
 * Creates audit log entries for admin operations
 */

export interface AuditLogEntry {
  collection: string;
  documentId: string;
  data: {
    logId: string;
    actor: string;
    action: string;
    target: string;
    before: Record<string, any> | null;
    after: Record<string, any> | null;
    ip?: string;
    requestId: string;
    createdAt: string;
  };
}

export interface WriteAuditLogInput {
  actor: string;
  action: string;
  target: string;
  before?: Record<string, any> | null;
  after?: Record<string, any> | null;
  ip?: string;
  requestId: string;
}

/**
 * Generate a UUID v4
 */
function generateUUID(): string {
  return crypto.randomUUID();
}

/**
 * Create an audit log entry
 */
export function writeAuditLog(input: WriteAuditLogInput): AuditLogEntry {
  const documentId = generateUUID();
  const now = new Date().toISOString();

  return {
    collection: 'auditLogs',
    documentId,
    data: {
      logId: documentId,
      actor: input.actor,
      action: input.action,
      target: input.target,
      before: input.before ?? null,
      after: input.after ?? null,
      ip: input.ip,
      requestId: input.requestId,
      createdAt: now,
    },
  };
}

/**
 * Audit admin operation
 */
export function auditAdminOperation(
  actor: string,
  operation: string,
  target: string,
  before: Record<string, any> | null,
  after: Record<string, any> | null,
  requestId: string,
  ip?: string
): AuditLogEntry {
  return writeAuditLog({
    actor,
    action: `admin.${operation}`,
    target,
    before,
    after,
    ip,
    requestId,
  });
}

/**
 * Audit business operation
 */
export function auditBusinessOperation(
  actor: string,
  operation: string,
  target: string,
  before: Record<string, any> | null,
  after: Record<string, any> | null,
  requestId: string,
  ip?: string
): AuditLogEntry {
  return writeAuditLog({
    actor,
    action: `business.${operation}`,
    target,
    before,
    after,
    ip,
    requestId,
  });
}

/**
 * Audit subscription operation
 */
export function auditSubscriptionOperation(
  actor: string,
  operation: string,
  target: string,
  before: Record<string, any> | null,
  after: Record<string, any> | null,
  requestId: string,
  ip?: string
): AuditLogEntry {
  return writeAuditLog({
    actor,
    action: `subscription.${operation}`,
    target,
    before,
    after,
    ip,
    requestId,
  });
}

/**
 * Audit payment operation
 */
export function auditPaymentOperation(
  actor: string,
  operation: string,
  target: string,
  before: Record<string, any> | null,
  after: Record<string, any> | null,
  requestId: string,
  ip?: string
): AuditLogEntry {
  return writeAuditLog({
    actor,
    action: `payment.${operation}`,
    target,
    before,
    after,
    ip,
    requestId,
  });
}

/**
 * Audit plan operation
 */
export function auditPlanOperation(
  actor: string,
  operation: string,
  target: string,
  before: Record<string, any> | null,
  after: Record<string, any> | null,
  requestId: string,
  ip?: string
): AuditLogEntry {
  return writeAuditLog({
    actor,
    action: `plan.${operation}`,
    target,
    before,
    after,
    ip,
    requestId,
  });
}

/**
 * Audit audit operation (meta)
 */
export function auditAuditOperation(
  actor: string,
  operation: string,
  target: string,
  requestId: string,
  ip?: string
): AuditLogEntry {
  return writeAuditLog({
    actor,
    action: `audit.${operation}`,
    target,
    before: null,
    after: null,
    ip,
    requestId,
  });
}