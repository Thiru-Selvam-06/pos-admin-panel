import { AlertTriangle } from 'lucide-react';

interface LastAdminWarningProps {
  isLastSuperAdmin: boolean;
  adminEmail: string;
}

/**
 * Warning banner shown before deleting an admin.
 * Displays a critical warning if deleting the last Super Admin.
 */
export function LastAdminWarning({ isLastSuperAdmin, adminEmail }: LastAdminWarningProps): React.JSX.Element | null {
  if (!isLastSuperAdmin) {
    return null;
  }

  return (
    <div className="warning-banner critical">
      <div className="warning-icon"><AlertTriangle size={18} strokeWidth={2} /></div>
      <div className="warning-content">
        <strong>Critical: Last Super Admin</strong>
        <p>
          {adminEmail} is the last Super Admin. Deleting this account will leave the platform with no Super Admin access.
          This action cannot be undone and may require manual database intervention to recover.
        </p>
        <p className="muted">
          Consider creating another Super Admin account before proceeding with this deletion.
        </p>
      </div>
    </div>
  );
}
