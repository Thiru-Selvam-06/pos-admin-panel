import { useCallback, useState } from 'react';
import { useAdminCall } from '../data/useAdminData';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { ListResult } from '../lib/types';
import { Badge, EmptyState, ErrorState, LoadingRows, SearchInput } from '../components/ui';

interface BusinessFilters {
  search: string;
  plan: string;
  status: string;
}

export function Businesses(): React.JSX.Element {
  const [filters, setFilters] = useState<BusinessFilters>({ search: '', plan: 'ALL', status: 'ALL' });
  const [page, setPage] = useState(0);
  const pageSize = 20;

  // Fetch all businesses for summary calculations
  const allBusinesses = useAdminCall<ListResult>('listAdminData', {
    kind: 'businesses',
    limit: 500,
  });

  // Calculate summary metrics client-side
  const summary = {
    total: allBusinesses.data?.items.length ?? 0,
    active: allBusinesses.data?.items.filter(b => b.status === 'ACTIVE').length ?? 0,
    freePlan: allBusinesses.data?.items.filter(b => b.planTier === 'FREE').length ?? 0,
    paidPlans: allBusinesses.data?.items.filter(b => b.planTier !== 'FREE').length ?? 0,
  };

  // Apply filters client-side
  let filteredItems = allBusinesses.data?.items ?? [];
  if (filters.search) {
    const searchLower = filters.search.toLowerCase();
    filteredItems = filteredItems.filter(item =>
      String(item.displayName || '').toLowerCase().includes(searchLower) ||
      String(item.businessName || '').toLowerCase().includes(searchLower) ||
      String(item.businessId || '').toLowerCase().includes(searchLower)
    );
  }
  if (filters.plan !== 'ALL') {
    filteredItems = filteredItems.filter(item => item.planTier === filters.plan);
  }
  if (filters.status !== 'ALL') {
    filteredItems = filteredItems.filter(item => item.status === filters.status);
  }

  // Paginate
  const items = filteredItems.slice(page * pageSize, (page + 1) * pageSize);
  const hasMore = filteredItems.length > (page + 1) * pageSize;

  const update = useCallback((key: keyof BusinessFilters, value: string) => {
    setFilters((prev) => ({ ...prev, [key]: value }));
    setPage(0);
  }, []);

  const value = (number: number): string =>
    allBusinesses.loading || allBusinesses.error ? '—' : String(number);

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CUSTOMER MANAGEMENT</div>
          <h1>Businesses</h1>
          <p>View registered businesses and their account status.</p>
        </div>
      </div>

      {allBusinesses.error ? <ErrorState message={allBusinesses.error} onRetry={allBusinesses.reload} /> : null}

      <div className="summary-strip">
        <div><span>Total businesses</span><strong>{value(summary.total)}</strong></div>
        <div><span>Active</span><strong>{value(summary.active)}</strong></div>
        <div><span>Free plan</span><strong>{value(summary.freePlan)}</strong></div>
        <div><span>Paid plans</span><strong>{value(summary.paidPlans)}</strong></div>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={filters.search} onChange={(search) => update('search', search)} placeholder="Search business, owner or phone number" />
          <div className="toolbar-actions">
            <select value={filters.plan} onChange={(event) => update('plan', event.target.value)} aria-label="Plan filter" className="button button-secondary">
              <option value="ALL">All plans</option>
              <option value="FREE">FREE</option>
              <option value="PRO">PRO</option>
              <option value="ENTERPRISE">ENTERPRISE</option>
            </select>
            <select value={filters.status} onChange={(event) => update('status', event.target.value)} aria-label="Status filter" className="button button-secondary">
              <option value="ALL">All statuses</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="SUSPENDED">SUSPENDED</option>
              <option value="ARCHIVED">ARCHIVED</option>
            </select>
          </div>
        </div>

        <div className="table-wrap">
          {allBusinesses.loading ? (
            <LoadingRows count={5} />
          ) : allBusinesses.error ? (
            <ErrorState message={allBusinesses.error} onRetry={allBusinesses.reload} />
          ) : items.length ? (
            <table>
              <thead>
                <tr>
                  <th>BUSINESS</th><th>OWNER / PHONE</th><th>PLAN</th><th>REGISTERED</th>
                  <th>STATUS</th><th>SUBSCRIPTION</th>
                </tr>
              </thead>
              <tbody>
                {items.map((row) => (
                  <tr key={row.id}>
                    <td><strong>{String(row['name'] ?? row['businessName'] ?? row['id'])}</strong></td>
                    <td>
                      <div>{String(row['ownerName'] ?? row['ownerEmail'] ?? '—')}</div>
                      <small className="muted">{String(row['ownerPhoneE164'] ?? row['phoneE164'] ?? '—')}</small>
                    </td>
                    <td><Badge value={String(row['planTier'] ?? 'FREE')} /></td>
                    <td>{formatDate(row['createdAtMs'] ?? row['createdAt'], reportingTimeZone)}</td>
                    <td><Badge value={String(row['status'] ?? '—')} /></td>
                    <td>{row['subscriptionId'] ? <Badge value={String(row['subscriptionStatus'] ?? 'ACTIVE')} /> : <span className="muted">No subscription</span>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No businesses found" message="Business records from the Mark OS app will appear here." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{items.length}</b> of <b>{filteredItems.length}</b> businesses</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0} aria-label="Previous page">←</button>
            <button onClick={() => setPage((current) => current + 1)} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>
    </section>
  );
}
