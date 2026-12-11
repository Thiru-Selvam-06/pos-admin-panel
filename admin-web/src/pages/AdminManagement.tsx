import { useMemo, useState } from 'react';
import { Plus } from 'lucide-react';
import {
  useAdmins,
  useCreateAdmin,
  useDeleteAdmin,
  useUpdateAdmin,
  type AdminDoc,
} from '../data/useAdminData';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import {
  Badge,
  ErrorState,
  LoadingRows,
  Modal,
  Notice,
  SortableTable,
  type Column,
} from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { LastAdminWarning } from '../components/LastAdminWarning';
import { RecentAuthModal } from '../components/RecentAuthModal';
import { useAuth } from '../auth/AuthProvider';
import { useToast } from '../components/Toast';
import { FilterPanel, useFilters, type Filter } from '../components/FilterPanel';

const DEFAULT_SUPER_ADMIN_EMAIL = 'aidhuntinformatics@gmail.com';
const ROLES = ['SUPER_ADMIN', 'SUB_ADMIN', 'WORKER'] as const;
type Role = (typeof ROLES)[number];

const BACKEND_CAPABILITIES = [
  '*',
  'biz.list',
  'biz.read',
  'biz.create',
  'biz.edit',
  'biz.suspend',
  'biz.resume',
  'biz.transfer',
  'account.read',
  'account.create',
  'account.edit',
  'account.disable',
  'sub.list',
  'sub.read',
  'sub.assign',
  'sub.suspend',
  'sub.resume',
  'sub.renew',
  'plan.read',
  'plan.write',
  'payment.list',
  'payment.record',
  'payment.reverse',
  'audit.read',
  'audit.delete',
  'admin.read',
  'admin.manage',
  'export.all',
] as const;

const CAPABILITY_LABELS: Record<string, string> = {
  '*': 'Full Access (All Permissions)',
  'biz.list': 'List Businesses',
  'biz.read': 'View Business Details',
  'biz.create': 'Create Businesses',
  'biz.edit': 'Edit Businesses',
  'biz.suspend': 'Suspend Businesses',
  'biz.resume': 'Resume Businesses',
  'biz.transfer': 'Transfer Business Ownership',
  'account.read': 'View POS Accounts',
  'account.create': 'Create POS Accounts',
  'account.edit': 'Edit POS Account Email',
  'account.disable': 'Disable POS Accounts',
  'sub.list': 'List Subscriptions',
  'sub.read': 'View Subscription Details',
  'sub.assign': 'Assign & Change Plans',
  'sub.suspend': 'Suspend Subscriptions',
  'sub.resume': 'Resume Subscriptions',
  'sub.renew': 'Extend / Renew Subscriptions',
  'plan.read': 'View Plans & Catalog',
  'plan.write': 'Make, Edit & Delete Plans',
  'payment.list': 'View Payments',
  'payment.record': 'Record Payments',
  'payment.reverse': 'Reverse / Refund Payments',
  'audit.read': 'View Audit Logs & Activity',
  'audit.delete': 'Delete Audit Records',
  'admin.read': 'View Admins',
  'admin.manage': 'Create, Edit & Delete Admins',
  'export.all': 'Export All Data',
};

const ROLE_LABELS: Record<Role, string> = {
  SUPER_ADMIN: 'Super Admin',
  SUB_ADMIN: 'Sub-Admin',
  WORKER: 'Worker',
};

const ALL_CAPABILITIES_LIST: string[] = [...BACKEND_CAPABILITIES];

const ROLE_DEFAULT_CAPS: Record<Role, string[]> = {
  SUPER_ADMIN: ALL_CAPABILITIES_LIST,
  SUB_ADMIN: [
    'biz.list', 'biz.read', 'biz.create', 'biz.edit', 'biz.suspend', 'biz.resume',
    'account.read', 'account.create', 'account.edit', 'account.disable',
    'sub.list', 'sub.read', 'sub.assign', 'sub.suspend', 'sub.resume', 'sub.renew',
    'plan.read', 'plan.write', 'payment.list', 'payment.record', 'audit.read', 'admin.read',
  ],
  WORKER: [
    'biz.list', 'biz.read', 'account.read', 'sub.list', 'sub.read',
    'plan.read', 'payment.list', 'audit.read',
  ],
};

function expandCapabilitiesForUi(caps: string[]): string[] {
  if (caps.includes('*')) return ALL_CAPABILITIES_LIST;
  return caps;
}

function normalizeCapabilitiesForSave(caps: string[], role: Role): string[] {
  if (caps.includes('*') || role === 'SUPER_ADMIN' && caps.length === BACKEND_CAPABILITIES.length - 1) {
    return ['*'];
  }
  return caps.length > 0 ? caps : (role === 'SUPER_ADMIN' ? ['*'] : ROLE_DEFAULT_CAPS[role]);
}

export function AdminManagement(): React.JSX.Element {
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<AdminDoc | null>(null);
  const [deleting, setDeleting] = useState<AdminDoc | null>(null);
  const [reauthingForDelete, setReauthingForDelete] = useState<AdminDoc | null>(null);

  // Create form state
  const [newEmail, setNewEmail] = useState('');
  const [newUid, setNewUid] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newRole, setNewRole] = useState<Role>('SUB_ADMIN');
  const [newCaps, setNewCaps] = useState<string[]>(ROLE_DEFAULT_CAPS.SUB_ADMIN);

  // Edit form state
  const [editRole, setEditRole] = useState<Role>('SUB_ADMIN');
  const [editStatus, setEditStatus] = useState<'ACTIVE' | 'DISABLED'>('ACTIVE');
  const [editCaps, setEditCaps] = useState<string[]>([]);

  const admins = useAdmins();
  const createAdmin = useCreateAdmin();
  const updateAdmin = useUpdateAdmin();
  const deleteAdmin = useDeleteAdmin();
  const auth = useAuth();
  const toast = useToast();

  const filterConfig: Filter[] = [
    { key: 'search', label: 'Search', type: 'text', placeholder: 'Admin email, UID, or role' },
    {
      key: 'role',
      label: 'Role',
      type: 'select',
      options: [
        { value: 'ALL', label: 'All roles' },
        { value: 'SUPER_ADMIN', label: 'SUPER_ADMIN' },
        { value: 'SUB_ADMIN', label: 'SUB_ADMIN' },
        { value: 'WORKER', label: 'WORKER' },
      ],
    },
    {
      key: 'status',
      label: 'Status',
      type: 'select',
      options: [
        { value: 'ALL', label: 'All statuses' },
        { value: 'ACTIVE', label: 'ACTIVE' },
        { value: 'DISABLED', label: 'DISABLED' },
      ],
    },
  ];

  const { values: filterValues, setFilter, clearFilters } = useFilters({
    search: '',
    role: 'ALL',
    status: 'ALL',
  });

  const items = admins.data?.admins ?? [];

  const isLastSuperAdmin = (uid: string): boolean => {
    const activeSupers = items.filter((a) => a.role === 'SUPER_ADMIN' && a.status === 'ACTIVE');
    return activeSupers.length === 1 && activeSupers[0]?.id === uid;
  };

  const isProtectedDefaultAdmin = (admin: AdminDoc): boolean =>
    Boolean(admin.isDefaultSuperAdmin) ||
    admin.email.trim().toLowerCase() === DEFAULT_SUPER_ADMIN_EMAIL;

  const filteredItems = useMemo(() => {
    let result = items;

    if (filterValues.search) {
      const searchLower = String(filterValues.search).toLowerCase();
      result = result.filter(
        (a) =>
          a.email.toLowerCase().includes(searchLower) ||
          a.id.toLowerCase().includes(searchLower) ||
          a.role.toLowerCase().includes(searchLower),
      );
    }

    if (filterValues.role && filterValues.role !== 'ALL') {
      result = result.filter((a) => a.role === filterValues.role);
    }

    if (filterValues.status && filterValues.status !== 'ALL') {
      result = result.filter((a) => a.status === filterValues.status);
    }

    return result;
  }, [items, filterValues]);

  const openCreateModal = () => {
    setNewEmail('');
    setNewUid('');
    setNewPassword('');
    setNewRole('SUB_ADMIN');
    setNewCaps(ROLE_DEFAULT_CAPS.SUB_ADMIN);
    setCreating(true);
  };

  const openEditModal = (admin: AdminDoc) => {
    setEditRole(admin.role);
    setEditStatus(admin.status);
    setEditCaps(expandCapabilitiesForUi(admin.capabilities));
    setEditing(admin);
  };

  const handleCreate = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!newEmail.trim()) {
      toast.warning('Admin email is required');
      return;
    }
    if (!newUid.trim() && newPassword.length > 0 && newPassword.length < 6) {
      toast.warning('Password must be at least 6 characters');
      return;
    }
    try {
      await createAdmin.mutate({
        uid: newUid.trim() || undefined,
        email: newEmail.trim(),
        password: newPassword || undefined,
        role: newRole,
        capabilities: normalizeCapabilitiesForSave(newCaps, newRole),
      });
      toast.success('Admin created and custom claim provisioned');
      setCreating(false);
      admins.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to create admin');
    }
  };

  const handleUpdate = async () => {
    if (!editing) return;
    try {
      await updateAdmin.mutate(editing.id, {
        version: editing.version,
        role: editRole,
        status: editStatus,
        capabilities: normalizeCapabilitiesForSave(editCaps, editRole),
      });
      toast.success('Admin updated successfully');
      setEditing(null);
      admins.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to update admin');
    }
  };

  const handleDeleteConfirmed = async (uid: string) => {
    try {
      await deleteAdmin.mutate(uid);
      toast.success('Admin deleted and claim revoked');
      setDeleting(null);
      setReauthingForDelete(null);
      admins.reload();
    } catch (error) {
      setReauthingForDelete(null);
      toast.error(error instanceof Error ? error.message : 'Failed to delete admin');
    }
  };

  const toggleCapability = (list: string[], setList: (next: string[]) => void, cap: string) => {
    if (cap === '*') {
      setList(list.includes('*') ? [] : ALL_CAPABILITIES_LIST);
      return;
    }
    if (list.includes('*')) {
      setList(ALL_CAPABILITIES_LIST.filter((c) => c !== '*' && c !== cap));
      return;
    }
    if (list.includes(cap)) {
      setList(list.filter((c) => c !== cap));
    } else {
      setList([...list, cap]);
    }
  };

  const columns: Column<AdminDoc>[] = [
    {
      key: 'email',
      label: 'EMAIL',
      sortable: true,
      render: (admin) => (
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', flexWrap: 'wrap' }}>
          <strong>{admin.email}</strong>
          {isProtectedDefaultAdmin(admin) ? (
            <Badge value="ACTIVE" label="DEFAULT ROOT" />
          ) : null}
        </div>
      ),
    },
    {
      key: 'id',
      label: 'UID',
      sortable: true,
      render: (admin) => <code className="payment-id">{admin.id}</code>,
    },
    {
      key: 'role',
      label: 'ROLE',
      sortable: true,
      render: (admin) => <Badge value={admin.role} />,
    },
    {
      key: 'status',
      label: 'STATUS',
      sortable: true,
      render: (admin) => <Badge value={admin.status} />,
    },
    {
      key: 'createdAt',
      label: 'CREATED',
      sortable: true,
      render: (admin) => formatDate(new Date(admin.createdAt).getTime(), reportingTimeZone),
    },
    {
      key: 'actions',
      label: 'ACTIONS',
      sortable: false,
      render: (admin) => {
        const last = isLastSuperAdmin(admin.id);
        const protectedRoot = isProtectedDefaultAdmin(admin);
        const isSelf = Boolean(
          auth.email && admin.email.trim().toLowerCase() === auth.email.trim().toLowerCase(),
        );
        const canDelete = !protectedRoot && !isSelf && !last;
        return (
          <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
            <CapabilityGate capability="admin.manage">
              <button className="text-action" onClick={() => openEditModal(admin)}>
                Edit
              </button>
              {canDelete ? (
                <button
                  className="text-action text-danger"
                  onClick={() => setDeleting(admin)}
                  title="Delete admin"
                >
                  Delete
                </button>
              ) : protectedRoot ? (
                <span className="muted" style={{ fontSize: '0.78rem' }}>
                  Protected root
                </span>
              ) : isSelf ? (
                <span className="muted" style={{ fontSize: '0.78rem' }}>
                  Current session
                </span>
              ) : null}
            </CapabilityGate>
            {last && !protectedRoot ? (
              <LastAdminWarning isLastSuperAdmin={true} adminEmail={admin.email} />
            ) : null}
          </div>
        );
      },
    },
  ];

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ADMINISTRATION</div>
          <h1>Admin Management</h1>
          <p>Provision, update, and revoke administrator accounts with server-enforced invariants.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability="admin.manage">
            <button className="button button-primary" onClick={openCreateModal}>
              <Plus size={14} strokeWidth={2.2} /> Create admin
            </button>
          </CapabilityGate>
        </div>
      </div>

      {admins.error ? <ErrorState message={admins.error} onRetry={admins.reload} /> : null}

      <div className="summary-strip">
        <div><span>Total admins</span><strong>{admins.loading ? '—' : filteredItems.length}</strong></div>
        <div><span>Active</span><strong>{admins.loading ? '—' : filteredItems.filter((a) => a.status === 'ACTIVE').length}</strong></div>
        <div><span>Disabled</span><strong>{admins.loading ? '—' : filteredItems.filter((a) => a.status === 'DISABLED').length}</strong></div>
      </div>

      <article className="panel list-panel">
        <FilterPanel
          filters={filterConfig}
          values={filterValues}
          onChange={setFilter}
          onClear={clearFilters}
        />

        <div className="table-wrap">
          {admins.loading ? (
            <LoadingRows count={5} />
          ) : admins.error ? (
            <ErrorState message={admins.error} onRetry={admins.reload} />
          ) : (
            <SortableTable
              columns={columns}
              data={filteredItems}
              keyExtractor={(admin) => admin.id}
              emptyMessage="No administrator accounts found."
            />
          )}
        </div>
      </article>

      <Notice>
        Admin creation and updates run via Cloud Functions, automatically synchronizing Firebase Auth custom claims and protecting the last active Super Admin.
      </Notice>

      {creating ? (
        <Modal
          title="Create admin"
          subtitle="Provision a new administrator account."
          onClose={() => setCreating(false)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setCreating(false)}>
                Cancel
              </button>
              <button
                className="button button-primary"
                onClick={() => void handleCreate()}
                disabled={createAdmin.loading}
              >
                {createAdmin.loading ? 'Creating…' : 'Create admin'}
              </button>
            </>
          }
        >
          <form onSubmit={(e) => void handleCreate(e)} className="form-grid">
            <div className="form-field full">
              <label htmlFor="admin-create-email">Email <b>*</b></label>
              <input
                id="admin-create-email"
                type="email"
                value={newEmail}
                onChange={(e) => setNewEmail(e.target.value)}
                placeholder="admin@example.com"
                required
              />
            </div>
            <div className="form-field">
              <label htmlFor="admin-create-uid">Existing Firebase UID (optional)</label>
              <input
                id="admin-create-uid"
                value={newUid}
                onChange={(e) => setNewUid(e.target.value)}
                placeholder="Auto-resolved by email if blank"
              />
            </div>
            <div className="form-field">
              <label htmlFor="admin-create-password">Password (optional)</label>
              <input
                id="admin-create-password"
                type="password"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="Leave blank for Google Sign-In"
              />
            </div>
            <div className="form-field full">
              <label htmlFor="admin-create-role">Role <b>*</b></label>
              <select
                id="admin-create-role"
                value={newRole}
                onChange={(e) => {
                  const role = e.target.value as Role;
                  setNewRole(role);
                  setNewCaps(ROLE_DEFAULT_CAPS[role]);
                }}
              >
                {ROLES.map((r) => (
                  <option key={r} value={r}>{r}</option>
                ))}
              </select>
            </div>
            <div className="form-field full">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.4rem' }}>
                <label style={{ margin: 0 }}>Allowed Actions</label>
                <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="button button-secondary"
                    style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }}
                    onClick={() => setNewCaps(ROLE_DEFAULT_CAPS[newRole])}
                  >
                    Apply {ROLE_LABELS[newRole]} defaults
                  </button>
                  <button
                    type="button"
                    className="button button-secondary"
                    style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }}
                    onClick={() => setNewCaps(ALL_CAPABILITIES_LIST)}
                  >
                    Select all
                  </button>
                  <button
                    type="button"
                    className="button button-secondary"
                    style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }}
                    onClick={() => setNewCaps([])}
                  >
                    Clear
                  </button>
                </div>
              </div>
              <div className="capability-grid">
                {BACKEND_CAPABILITIES.map((cap) => (
                  <label key={cap} className="cap-label" title={cap}>
                    <input
                      type="checkbox"
                      checked={newCaps.includes('*') || newCaps.includes(cap)}
                      onChange={() => toggleCapability(newCaps, setNewCaps, cap)}
                    />
                    {CAPABILITY_LABELS[cap] ?? cap}
                  </label>
                ))}
              </div>
            </div>
          </form>
        </Modal>
      ) : null}

      {editing ? (
        <Modal
          title="Edit admin"
          subtitle={editing.email}
          onClose={() => setEditing(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setEditing(null)}>
                Cancel
              </button>
              <button
                className="button button-primary"
                onClick={() => void handleUpdate()}
                disabled={updateAdmin.loading}
              >
                {updateAdmin.loading ? 'Saving…' : 'Save changes'}
              </button>
            </>
          }
        >
          <div className="form-grid">
            {isProtectedDefaultAdmin(editing) ? (
              <div className="form-field full">
                <Notice>
                  <strong>Protected Default Super Admin:</strong> Role, ACTIVE status, and{' '}
                  <code>*</code> access are locked for <code>{editing.email}</code> so no other
                  Super Admin can accidentally lock out the admin portal.
                </Notice>
              </div>
            ) : null}
            <div className="form-field"><label>UID</label><code>{editing.id}</code></div>
            <div className="form-field"><label>Version</label><span>v{editing.version}</span></div>
            <div className="form-field">
              <label htmlFor="admin-edit-role">Role</label>
              <select
                id="admin-edit-role"
                value={editRole}
                disabled={isProtectedDefaultAdmin(editing)}
                onChange={(e) => {
                  const role = e.target.value as Role;
                  setEditRole(role);
                  setEditCaps(ROLE_DEFAULT_CAPS[role]);
                }}
              >
                {ROLES.map((r) => (
                  <option key={r} value={r}>{r}</option>
                ))}
              </select>
            </div>
            <div className="form-field">
              <label htmlFor="admin-edit-status">Status</label>
              <select
                id="admin-edit-status"
                value={editStatus}
                disabled={isProtectedDefaultAdmin(editing)}
                onChange={(e) => setEditStatus(e.target.value as 'ACTIVE' | 'DISABLED')}
              >
                <option value="ACTIVE">ACTIVE</option>
                <option value="DISABLED">DISABLED</option>
              </select>
            </div>
            <div className="form-field full">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.4rem' }}>
                <label style={{ margin: 0 }}>Allowed Actions</label>
                {!isProtectedDefaultAdmin(editing) ? (
                  <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                    <button
                      type="button"
                      className="button button-secondary"
                      style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }}
                      onClick={() => setEditCaps(ROLE_DEFAULT_CAPS[editRole])}
                    >
                      Apply {ROLE_LABELS[editRole]} defaults
                    </button>
                    <button
                      type="button"
                      className="button button-secondary"
                      style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }}
                      onClick={() => setEditCaps(ALL_CAPABILITIES_LIST)}
                    >
                      Select all
                    </button>
                    <button
                      type="button"
                      className="button button-secondary"
                      style={{ padding: '0.25rem 0.6rem', fontSize: '0.78rem' }}
                      onClick={() => setEditCaps([])}
                    >
                      Clear
                    </button>
                  </div>
                ) : null}
              </div>
              <div className="capability-grid">
                {BACKEND_CAPABILITIES.map((cap) => (
                  <label key={cap} className="cap-label" title={cap}>
                    <input
                      type="checkbox"
                      disabled={isProtectedDefaultAdmin(editing)}
                      checked={editCaps.includes('*') || editCaps.includes(cap)}
                      onChange={() => toggleCapability(editCaps, setEditCaps, cap)}
                    />
                    {CAPABILITY_LABELS[cap] ?? cap}
                  </label>
                ))}
              </div>
            </div>
          </div>
        </Modal>
      ) : null}

      {deleting ? (
        <Modal
          title="Delete admin"
          subtitle={deleting.email}
          onClose={() => setDeleting(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setDeleting(null)}>
                Cancel
              </button>
              <button
                className="button button-danger"
                onClick={() => {
                  const target = deleting;
                  setDeleting(null);
                  setReauthingForDelete(target);
                }}
              >
                Continue to re-authenticate
              </button>
            </>
          }
        >
          <LastAdminWarning isLastSuperAdmin={isLastSuperAdmin(deleting.id)} adminEmail={deleting.email} />
          <p>
            Deleting <strong>{deleting.email}</strong> will revoke their <code>admin</code> custom claim and remove their administrator access.
          </p>
        </Modal>
      ) : null}

      {reauthingForDelete ? (
        <RecentAuthModal
          onSuccess={() => void handleDeleteConfirmed(reauthingForDelete.id)}
          onCancel={() => setReauthingForDelete(null)}
          message={`Deleting administrator "${reauthingForDelete.email}" requires recent authentication.`}
        />
      ) : null}
    </section>
  );
}
