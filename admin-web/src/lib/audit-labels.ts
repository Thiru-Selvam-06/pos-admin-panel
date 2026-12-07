export interface AuditActionOption {
  value: string;
  label: string;
}

const AUDIT_ACTION_LABELS: Record<string, string> = {
  'admin.bootstrap': 'Root Admin Bootstrapped',
  'admin.create': 'Admin Created',
  'admin.update': 'Admin Updated',
  'admin.delete': 'Admin Deleted',
  'account.create': 'Account Created',
  'account.update': 'Account Updated',
  'account.disable': 'Account Disabled',
  'account.enable': 'Account Re-enabled',
  'account.reset_password': 'Password Reset Issued',
  'biz.create': 'Business Created',
  'biz.update': 'Business Updated',
  'biz.suspend': 'Business Blocked / Suspended',
  'biz.resume': 'Business Unblocked / Resumed',
  'biz.archive': 'Business Archived',
  'biz.terminate': 'Business Terminated Permanently',
  'biz.transfer': 'Business Transferred',
  'biz.access_override': 'Access Overrides Updated',
  'biz.member_status': 'Team Member Access Changed',
  'biz.device_revoke': 'POS Device Revoked',
  'biz.force_logout': 'Forced Session Sign-out',
  'broadcast.create': 'User Broadcast Created',
  'broadcast.delete': 'User Broadcast Cancelled',
  'sub.assign': 'Subscription Assigned',
  'sub.suspend': 'Subscription Suspended',
  'sub.resume': 'Subscription Resumed',
  'sub.renew': 'Subscription Renewed',
  'sub.change_plan': 'Subscription Plan Changed',
  'payment.record': 'Payment Recorded',
  'payment.reverse': 'Payment Reversed',
  'plan.create': 'Plan Created',
  'plan.update': 'Plan Updated',
  'plan.delete': 'Plan Deleted',
  'plan.version.create': 'Plan Version Created',
  'plan.version.update': 'Plan Version Updated',
  'plan.version.publish': 'Plan Version Published',
  'plan.version.rollout': 'Plan Version Rolled Out',
  'plan.version.deprecate': 'Plan Version Deprecated',
  'config.catalog.update': 'Plan Catalog Updated',
  'config.app_policy.update': 'Client App Policy Updated',
  'ticket.issue': 'Offline Ticket Issued',
  'migration.create': 'Migration Created',
  'migration.execute': 'Migration Executed',
  'audit.delete': 'Audit Log Deleted',
};

export const AUDIT_ACTION_OPTIONS: AuditActionOption[] = Object.entries(AUDIT_ACTION_LABELS).map(
  ([value, label]) => ({ value, label }),
);

export function formatAuditAction(action: string | null | undefined): string {
  if (!action) return '—';
  const mapped = AUDIT_ACTION_LABELS[action];
  if (mapped) return mapped;
  return action
    .replace(/[._-]+/g, ' ')
    .replace(/\b\w/g, (ch) => ch.toUpperCase());
}
