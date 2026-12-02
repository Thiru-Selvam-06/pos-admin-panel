import { useState } from 'react';
import { useAdminCall } from '../data/useAdminData';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { ListResult } from '../lib/types';
import { Badge, EmptyState, ErrorState, LoadingRows, Notice, SearchInput } from '../components/ui';

/** Exactly the actions written by the admin operations. */
const ACTION_TYPES = [
  'ALL', 'SUBSCRIPTION_CREATED', 'SUBSCRIPTION_CLAIMED', 'SUBSCRIPTION_BUSINESS_LINKED',
  'SUBSCRIPTION_RENEWED', 'SUBSCRIPTION_EXTENDED', 'SUBSCRIPTION_PLAN_CHANGED',
  'SUBSCRIPTION_SUSPENDED', 'SUBSCRIPTION_REACTIVATED', 'SUBSCRIPTION_CANCELLED',
  'SUBSCRIPTION_UPDATED', 'PAYMENT_RECORDED', 'PAYMENT_CORRECTED',
] as const;

const PAGE_SIZE = 20;

export function Activity(): React.JSX.Element {
  const [search, setSearch] = useState('');
  const [actionFilter, setActionFilter] = useState<string>('ALL');
  const [page, setPage] = useState(0);

  // Use listAdminData with 'activity' kind for audit logs
  const activity = useAdminCall<ListResult>('listAdminData', {
    kind: 'activity',
    limit: Math.min(500, (page + 1) * PAGE_SIZE),
  });

  // Filter client-side for search and action type
  let items = activity.data?.items ?? [];
  if (actionFilter !== 'ALL') {
    items = items.filter(item => item.action === actionFilter);
  }
  if (search) {
    const searchLower = search.toLowerCase();
    items = items.filter(item => 
      String(item.summary || '').toLowerCase().includes(searchLower) ||
      String(item.action || '').toLowerCase().includes(searchLower)
    );
  }
  
  // Paginate
  const paginatedItems = items.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ADMINISTRATION</div>
          <h1>Activity</h1>
          <p>Review important actions performed by administrators.</p>
        </div>
      </div>

      <article className="panel list-panel activity-panel">
        <div className="list-toolbar">
          <SearchInput value={search} onChange={(value) => { setSearch(value); setPage(0); }} placeholder="Search action, admin or subscription" />
          <div className="toolbar-actions">
            <select value={actionFilter} onChange={(event) => { setActionFilter(event.target.value); setPage(0); }} aria-label="Action filter" className="button button-secondary">
              <option value="ALL">All actions</option>
              {ACTION_TYPES.filter((action) => action !== 'ALL').map((action) => (
                <option key={action} value={action}>{action.replaceAll('_', ' ')}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="table-wrap">
          {activity.loading ? (
            <LoadingRows count={5} />
          ) : activity.error ? (
            <ErrorState message={activity.error} onRetry={activity.reload} />
          ) : paginatedItems.length ? (
            <table>
              <thead>
                <tr><th>ACTION</th><th>TARGET</th><th>ADMINISTRATOR</th><th>DATE & TIME</th><th>SUMMARY</th></tr>
              </thead>
              <tbody>
                {paginatedItems.map((row) => (
                  <tr key={row.id}>
                    <td><Badge value={String(row['action'] ?? '—')} /></td>
                    <td>
                      <div><strong>{String(row['targetSubscriptionId'] ?? row['targetBusinessId'] ?? row['targetPaymentId'] ?? row['targetId'] ?? '—')}</strong></div>
                      <small className="muted">{String(row['targetType'] ?? 'audit log')}</small>
                    </td>
                    <td>{String(row['actorAdminUid'] ?? row['actorUid'] ?? row['actorAdminEmail'] ?? '—')}</td>
                    <td>{formatDate(row['timestampMs'] ?? row['createdAt'], reportingTimeZone)}</td>
                    <td><div className="detail-cell">{String(row['summary'] ?? row['note'] ?? '—')}</div></td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No activity recorded" message="Subscription and payment administration events will appear here." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{items.length}</b> activity records</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0} aria-label="Previous page">←</button>
            <button onClick={() => setPage((current) => current + 1)} disabled={!activity.data?.hasMore || (page + 1) * PAGE_SIZE >= 500} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      <Notice>
        Administrative actions are written by trusted backend functions. Activity history must not be editable from the browser.
      </Notice>
    </section>
  );
}
