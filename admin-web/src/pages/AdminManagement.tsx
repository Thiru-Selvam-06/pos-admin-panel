import { useState } from 'react';
import { useAdmins } from '../data/useAdminData';
import { apiClient } from '../lib/api-client';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { Admin, AdminRole, AdminStatus } from '@pos-admin/shared';
import { CAPABILITIES, ROLE_CAPABILITIES } from '@pos-admin/shared';
import { Badge, EmptyState, ErrorState, LoadingRows, SearchInput, Modal } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { LastAdminWarning } from '../components/LastAdminWarning';
import { RecentAuthModal } from '../components/RecentAuthModal';

const ROLES: AdminRole[] = ['SUPER_ADMIN', 'SUB_ADMIN', 'WORKER'];

const ALL_CAPABILITIES = Object.values(CAPABILITIES);

export function AdminManagement(): React.JSX.Element {
  const [cursor, setCursor] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Admin | null>(null);
  const [deleting, setDeleting] = useState<Admin | null>(null);
  const [reauthing, setReauthing] = useState(false);
  const pageSize = 25;

  const admins = useAdmins({ pageSize, cursor: cursor ?? undefined });

  const items = admins.data?.admins ?? [];
  const hasMore = admins.data?.nextCursor != null;

  let filteredItems = items;
  if (search) {
    const searchLower = search.toLowerCase();
    filteredItems = items.filter(a =>
      a.email.toLowerCase().includes(searchLower) ||
      a.uid.toLowerCase().includes(searchLower) ||
      a.role.toLowerCase().includes(searchLower)
    );
  }

  const isLastSuperAdmin = (uid: string): boolean => {
    const superAdmins = items.filter(a => a.role === 'SUPER_ADMIN' && a.status === 'ACTIVE');
    return superAdmins.length === 1 && superAdmins[0]?.uid === uid;
  };

  const handleCreate = async (data: {
    uid: string;
    email: string;
    role: AdminRole;
    capabilities: string[];
  }) => {
    try {
      await apiClient.createAdmin(data);
      setCreating(false);
      admins.reload();
      setCursor(null);
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to create admin');
    }
  };

  const handleUpdate = async (uid: string, data: {
    version: number;
    role?: AdminRole;
    capabilities?: string[];
    status?: AdminStatus;
  }) => {
    try {
      await apiClient.updateAdmin(uid, data);
      setEditing(null);
      admins.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to update admin');
    }
  };

  const handleDelete = async (uid: string) => {
    setReauthing(true);
    try {
      await apiClient.deleteAdmin(uid);
      setDeleting(null);
      setReauthing(false);
      admins.reload();
    } catch (error) {
      setReauthing(false);
      const err = error as Error;
      alert(err.message || 'Failed to delete admin');
    }
  };

  const confirmDelete = (admin: Admin) => {
    if (isLastSuperAdmin(admin.uid)) {
      setDeleting(admin);
    } else {
      setReauthing(true);
    }
  };

  const count = (value: number): string =>
    admins.loading || admins.error ? '—' : String(value);

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ADMINISTRATION</div>
          <h1>Admin Management</h1>
          <p>Create, update, and disable administrator accounts.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability={CAPABILITIES.ADMIN_MANAGE}>
            <button className="button button-primary" onClick={() => setCreating(true)} disabled={reauthing}>
              ＋ Create admin
            </button>
          </CapabilityGate>
        </div>
      </div>

      {admins.error ? <ErrorState message={admins.error} onRetry={admins.reload} /> : null}

      <div className="summary-strip">
        <div><span>Total admins</span><strong>{count(items.length)}</strong></div>
        <div><span>Active</span><strong>{count(items.filter(a => a.status === 'ACTIVE').length)}</strong></div>
        <div><span>Disabled</span><strong>{count(items.filter(a => a.status === 'DISABLED').length)}</strong></div>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={search} onChange={(value) => { setSearch(value); setPage(0); setCursor(null); }} placeholder="Search admin by email or UID" />
        </div>

        <div className="table-wrap">
          {admins.loading ? (
            <LoadingRows count={5} />
          ) : admins.error ? (
            <ErrorState message={admins.error} onRetry={admins.reload} />
          ) : filteredItems.length ? (
            <table>
              <thead>
                <tr>
                  <th>EMAIL</th><th>UID</th><th>ROLE</th><th>STATUS</th><th>CREATED</th><th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {filteredItems.map((admin) => {
                  const last = isLastSuperAdmin(admin.uid);
                  return (
                    <tr key={admin.uid}>
                      <td><strong>{admin.email}</strong></td>
                      <td><code className="payment-id">{admin.uid}</code></td>
                      <td><Badge value={admin.role} /></td>
                      <td><Badge value={admin.status} /></td>
                      <td>{formatDate(new Date(admin.createdAt).getTime(), reportingTimeZone)}</td>
                      <td>
                        <CapabilityGate capability={CAPABILITIES.ADMIN_MANAGE}>
                          <button className="text-action" onClick={() => setEditing(admin)}>Edit</button>
                          <button className="text-action" onClick={() => confirmDelete(admin)}>Delete</button>
                        </CapabilityGate>
                        {last && <LastAdminWarning isLastSuperAdmin={true} adminEmail={admin.email} />}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No admins found" message="No administrator accounts exist." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{filteredItems.length}</b> of <b>{items.length}</b> admins</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0 || !cursor} aria-label="Previous page">←</button>
            <button onClick={() => { setPage((current) => current + 1); setCursor(admins.data?.nextCursor ?? null); }} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      {creating ? (
        <Modal title="Create admin" subtitle="Create a new administrator account." onClose={() => setCreating(false)}
          footer={<>
            <button className="button button-secondary" onClick={() => setCreating(false)} disabled={reauthing}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const uid = (document.getElementById('create-admin-uid') as HTMLInputElement).value;
              const email = (document.getElementById('create-admin-email') as HTMLInputElement).value;
              const role = (document.getElementById('create-admin-role') as HTMLSelectElement).value as AdminRole;
              const defaultCaps = ROLE_CAPABILITIES[role] ?? [];
              const selectedCaps = ALL_CAPABILITIES.filter(cap =>
                (document.getElementById(`cap-${cap}`) as HTMLInputElement)?.checked
              );
              if (!uid || !email || !role) { alert('Fill all required fields'); return; }
              void handleCreate({ uid, email, role, capabilities: selectedCaps.length > 0 ? selectedCaps : defaultCaps });
            }} disabled={reauthing}>Create</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>UID <b>*</b></label><input id="create-admin-uid" /></div>
            <div className="form-field"><label>Email <b>*</b></label><input type="email" id="create-admin-email" /></div>
            <div className="form-field"><label>Role <b>*</b></label><select id="create-admin-role">
              {ROLES.map((role) => <option key={role} value={role}>{role}</option>)}
            </select></div>
            <div className="form-field full"><label>Capabilities</label>
              <div className="capability-grid">
                {ALL_CAPABILITIES.map((cap) => (
                  <label key={cap} className="cap-label">
                    <input type="checkbox" id={`cap-${cap}`} defaultChecked={ROLE_CAPABILITIES['SUPER_ADMIN'].includes(cap)} />
                    {cap}
                  </label>
                ))}
              </div>
            </div>
          </div>
        </Modal>
      ) : null}

      {editing ? (
        <Modal title="Edit admin" subtitle={editing.email} onClose={() => setEditing(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setEditing(null)} disabled={reauthing}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const role = (document.getElementById(`edit-role-${editing.uid}`) as HTMLSelectElement).value as AdminRole;
              const status = (document.getElementById(`edit-status-${editing.uid}`) as HTMLSelectElement).value as AdminStatus;
              const selectedCaps = ALL_CAPABILITIES.filter(cap =>
                (document.getElementById(`edit-cap-${editing.uid}-${cap}`) as HTMLInputElement)?.checked
              );
              void handleUpdate(editing.uid, {
                version: editing.version,
                role,
                capabilities: selectedCaps.length > 0 ? selectedCaps : editing.capabilities,
                status,
              });
            }} disabled={reauthing}>Save</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>UID</label><span>{editing.uid}</span></div>
            <div className="form-field"><label>Email</label><span>{editing.email}</span></div>
            <div className="form-field"><label>Version</label><span>{String(editing.version)}</span></div>
            <div className="form-field"><label>Role</label>
              <select id={`edit-role-${editing.uid}`} defaultValue={editing.role}>
                {ROLES.map((role) => <option key={role} value={role}>{role}</option>)}
              </select>
            </div>
            <div className="form-field"><label>Status</label>
              <select id={`edit-status-${editing.uid}`} defaultValue={editing.status}>
                <option value="ACTIVE">ACTIVE</option>
                <option value="DISABLED">DISABLED</option>
              </select>
            </div>
            <div className="form-field full"><label>Capabilities</label>
              <div className="capability-grid">
                {ALL_CAPABILITIES.map((cap) => (
                  <label key={cap} className="cap-label">
                    <input type="checkbox" id={`edit-cap-${editing.uid}-${cap}`} defaultChecked={editing.capabilities.includes(cap)} />
                    {cap}
                  </label>
                ))}
              </div>
            </div>
          </div>
        </Modal>
      ) : null}

      {deleting ? (
        <Modal title="Delete admin" subtitle={deleting.email} onClose={() => setDeleting(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setDeleting(null)} disabled={reauthing}>Cancel</button>
            <button className="button button-primary button-danger" onClick={() => { void handleDelete(deleting.uid); }} disabled={reauthing}>Delete</button>
          </>}>
          <LastAdminWarning isLastSuperAdmin={isLastSuperAdmin(deleting.uid)} adminEmail={deleting.email} />
          <div className="form-field full">
            <p>Deleting this admin will permanently remove their account. This cannot be undone.</p>
          </div>
        </Modal>
      ) : null}

      {reauthing && deleting ? (
        <RecentAuthModal
          onSuccess={() => { void handleDelete(deleting.uid!); }}
          onCancel={() => { setReauthing(false); }}
          message="Deleting an admin is a sensitive action. Please re-authenticate to continue."
        />
      ) : null}
    </section>
  );
}
