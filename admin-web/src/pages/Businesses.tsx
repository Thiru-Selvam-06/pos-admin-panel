import { useCallback, useState } from 'react';
import { useBusinesses } from '../data/useAdminData';
import { apiClient } from '../lib/api-client';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { Business } from '@pos-admin/shared';
import { Badge, EmptyState, ErrorState, LoadingRows, SearchInput, Modal } from '../components/ui';

interface BusinessFilters {
  search: string;
  status: string;
}

export function Businesses(): React.JSX.Element {
  const [filters, setFilters] = useState<BusinessFilters>({ search: '', status: 'ALL' });
  const [cursor, setCursor] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [viewing, setViewing] = useState<Business | null>(null);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Business | null>(null);
  const [transferring, setTransferring] = useState<Business | null>(null);
  const pageSize = 25;

  const businesses = useBusinesses({
    pageSize,
    cursor: cursor ?? undefined,
    status: filters.status !== 'ALL' ? (filters.status as 'ACTIVE' | 'SUSPENDED') : undefined,
  });

  const items = businesses.data?.businesses ?? [];
  const hasMore = businesses.data?.nextCursor != null;

  // Apply search filter client-side on the current page
  let filteredItems = items;
  if (filters.search) {
    const searchLower = filters.search.toLowerCase();
    filteredItems = filteredItems.filter(biz =>
      biz.name.toLowerCase().includes(searchLower) ||
      biz.ownerEmail.toLowerCase().includes(searchLower) ||
      biz.businessId.toLowerCase().includes(searchLower)
    );
  }

  const update = useCallback((key: keyof BusinessFilters, value: string) => {
    setFilters((prev) => ({ ...prev, [key]: value }));
    setPage(0);
    setCursor(null);
  }, []);

  const value = (number: number): string =>
    businesses.loading || businesses.error ? '—' : String(number);

  const handleCreate = async (data: {
    businessId: string;
    accountId: string;
    name: string;
    ownerUid: string;
    ownerEmail: string;
  }) => {
    try {
      await apiClient.createBusiness(data);
      setCreating(false);
      businesses.reload();
      setCursor(null);
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to create business');
    }
  };

  const handleUpdate = async (id: string, data: {
    version: number;
    name?: string;
    memberUids?: string[];
    status?: 'ACTIVE' | 'SUSPENDED';
  }) => {
    try {
      await apiClient.updateBusiness(id, data);
      setEditing(null);
      businesses.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to update business');
    }
  };

  const handleTransfer = async (id: string, data: {
    newAccountId: string;
    newOwnerUid: string;
    reason: string;
  }) => {
    try {
      await apiClient.transferBusiness(id, data);
      setTransferring(null);
      businesses.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to transfer business');
    }
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CUSTOMER MANAGEMENT</div>
          <h1>Businesses</h1>
          <p>View and manage registered businesses and their account status.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-primary" onClick={() => setCreating(true)}>
            ＋ Create business
          </button>
        </div>
      </div>

      {businesses.error ? <ErrorState message={businesses.error} onRetry={businesses.reload} /> : null}

      <div className="summary-strip">
        <div><span>Total businesses</span><strong>{value(items.length)}</strong></div>
        <div><span>Active</span><strong>{value(items.filter(b => b.status === 'ACTIVE').length)}</strong></div>
        <div><span>Suspended</span><strong>{value(items.filter(b => b.status === 'SUSPENDED').length)}</strong></div>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={filters.search} onChange={(search) => update('search', search)} placeholder="Search business, owner or business ID" />
          <div className="toolbar-actions">
            <select value={filters.status} onChange={(event) => update('status', event.target.value)} aria-label="Status filter" className="button button-secondary">
              <option value="ALL">All statuses</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="SUSPENDED">SUSPENDED</option>
            </select>
          </div>
        </div>

        <div className="table-wrap">
          {businesses.loading ? (
            <LoadingRows count={5} />
          ) : businesses.error ? (
            <ErrorState message={businesses.error} onRetry={businesses.reload} />
          ) : filteredItems.length ? (
            <table>
              <thead>
                <tr>
                  <th>BUSINESS</th><th>OWNER</th><th>STATUS</th><th>REGISTERED</th><th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {filteredItems.map((biz) => (
                  <tr key={biz.businessId}>
                    <td><strong>{biz.name}</strong><br /><small className="muted">{biz.businessId}</small></td>
                    <td>{biz.ownerEmail}</td>
                    <td><Badge value={biz.status} /></td>
                    <td>{formatDate(new Date(biz.createdAt).getTime(), reportingTimeZone)}</td>
                    <td>
                      <button className="text-action" onClick={() => { setViewing(biz); }}>View</button>
                      {biz.status === 'ACTIVE' ? (
                        <button className="text-action" onClick={() => { setEditing(biz); }}>Edit</button>
                      ) : (
                        <button className="text-action" onClick={() => { setEditing(biz); }}>Reactivate</button>
                      )}
                      <button className="text-action" onClick={() => { setTransferring(biz); }}>Transfer</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No businesses found" message="Create a business to get started." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{filteredItems.length}</b> of <b>{items.length}</b> businesses</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0 || !cursor} aria-label="Previous page">←</button>
            <button onClick={() => { setPage((current) => current + 1); setCursor(businesses.data?.nextCursor ?? null); }} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      {viewing ? (
        <Modal title="Business details" subtitle={viewing.name} onClose={() => setViewing(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setViewing(null)}>Close</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Business ID</label><span>{viewing.businessId}</span></div>
            <div className="form-field"><label>Account ID</label><span>{viewing.accountId}</span></div>
            <div className="form-field"><label>Name</label><span>{viewing.name}</span></div>
            <div className="form-field"><label>Owner</label><span>{viewing.ownerEmail}</span></div>
            <div className="form-field"><label>Owner UID</label><span>{viewing.ownerUid}</span></div>
            <div className="form-field"><label>Status</label><span><Badge value={viewing.status} /></span></div>
            <div className="form-field"><label>Trial used</label><span>{String(viewing.trialUsed)}</span></div>
            <div className="form-field"><label>Created</label><span>{formatDate(new Date(viewing.createdAt).getTime(), reportingTimeZone)}</span></div>
            {viewing.version !== undefined && <div className="form-field"><label>Version</label><span>{String(viewing.version)}</span></div>}
          </div>
        </Modal>
      ) : null}

      {creating ? (
        <Modal title="Create business" subtitle="Register a new business account." onClose={() => setCreating(false)}
          footer={<>
            <button className="button button-secondary" onClick={() => setCreating(false)}>Cancel</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Business ID <b>*</b></label><input id="create-business-id" /></div>
            <div className="form-field"><label>Account ID <b>*</b></label><input id="create-account-id" /></div>
            <div className="form-field"><label>Name <b>*</b></label><input id="create-business-name" /></div>
            <div className="form-field"><label>Owner UID <b>*</b></label><input id="create-owner-uid" /></div>
            <div className="form-field"><label>Owner Email <b>*</b></label><input type="email" id="create-owner-email" /></div>
          </div>
          <div className="modal-actions">
            <button className="button button-secondary" onClick={() => setCreating(false)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const businessId = (document.getElementById('create-business-id') as HTMLInputElement).value;
              const accountId = (document.getElementById('create-account-id') as HTMLInputElement).value;
              const name = (document.getElementById('create-business-name') as HTMLInputElement).value;
              const ownerUid = (document.getElementById('create-owner-uid') as HTMLInputElement).value;
              const ownerEmail = (document.getElementById('create-owner-email') as HTMLInputElement).value;
              void handleCreate({ businessId, accountId, name, ownerUid, ownerEmail });
            }}>Create</button>
          </div>
        </Modal>
      ) : null}

      {editing ? (
        <Modal title="Edit business" subtitle={editing.name} onClose={() => setEditing(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setEditing(null)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              void handleUpdate(editing.businessId, {
                version: editing.version,
                status: editing.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE',
              });
            }}>Save</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Current status</label><span><Badge value={editing.status} /></span></div>
            <div className="form-field"><label>New status</label><select value={editing.status === 'ACTIVE' ? 'ACTIVE' : 'SUSPENDED'} onChange={(e) => { editing.status = e.target.value as 'ACTIVE' | 'SUSPENDED'; }}>
              <option value="ACTIVE">ACTIVE</option>
              <option value="SUSPENDED">SUSPENDED</option>
            </select></div>
          </div>
        </Modal>
      ) : null}

      {transferring ? (
        <Modal title="Transfer business" subtitle={transferring.name} onClose={() => setTransferring(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setTransferring(null)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const newAccountId = (document.getElementById('transfer-account-id') as HTMLInputElement).value;
              const newOwnerUid = (document.getElementById('transfer-owner-uid') as HTMLInputElement).value;
              const reason = (document.getElementById('transfer-reason') as HTMLInputElement).value;
              void handleTransfer(transferring.businessId, { newAccountId, newOwnerUid, reason });
            }}>Transfer</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>New Account ID <b>*</b></label><input id="transfer-account-id" /></div>
            <div className="form-field"><label>New Owner UID <b>*</b></label><input id="transfer-owner-uid" /></div>
            <div className="form-field"><label>Reason <b>*</b></label><input id="transfer-reason" /></div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
