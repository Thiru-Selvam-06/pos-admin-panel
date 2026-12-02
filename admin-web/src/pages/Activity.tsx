import { useState } from 'react';
import { useAuditLogs } from '../data/useAdminData';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Notice, SearchInput } from '../components/ui';

const ACTION_TYPES = [
  'ALL', 'SUBSCRIPTION_CREATED', 'SUBSCRIPTION_CLAIMED', 'SUBSCRIPTION_BUSINESS_LINKED',
  'SUBSCRIPTION_RENEWED', 'SUBSCRIPTION_EXTENDED', 'SUBSCRIPTION_PLAN_CHANGED',
  'SUBSCRIPTION_SUSPENDED', 'SUBSCRIPTION_REACTIVATED', 'SUBSCRIPTION_CANCELLED',
  'SUBSCRIPTION_UPDATED', 'PAYMENT_RECORDED', 'PAYMENT_CORRECTED',
] as const;

const PAGE_SIZE = 25;

export function Activity(): React.JSX.Element {
  const [search, setSearch] = useState('');
  const [actionFilter, setActionFilter] = useState<string>('ALL');
  const [cursor, setCursor] = useState<string | null>(null);
  const [page, setPage] = useState(0);

  const activity = useAuditLogs({
    pageSize: PAGE_SIZE,
    cursor: cursor ?? undefined,
    action: actionFilter !== 'ALL' ? actionFilter : undefined,
    actor: search || undefined,
  });

  let items = activity.data?.logs ?? [];
  if (search) {
    const searchLower = search.toLowerCase();
    items = items.filter(item =>
      String(item.action || '').toLowerCase().includes(searchLower) ||
      String(item.actor || '').toLowerCase().includes(searchLower) ||
      String(item.target || '').toLowerCase().includes(searchLower)
    );
  }

  const paginatedItems = items.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);
  const hasMore = activity.data?.nextCursor != null;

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
          <SearchInput value={search} onChange={(value) => { setSearch(value); setPage(0); setCursor(null); }} placeholder="Search action, admin or target" />
          <div className="toolbar-actions">
            <select value={actionFilter} onChange={(event) => { setActionFilter(event.target.value); setPage(0); setCursor(null); }} aria-label="Action filter" className="button button-secondary">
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
                <tr><th>ACTION</th><th>TARGET</th><th>ADMINISTRATOR</th><th>DATE & TIME</th></tr>
              </thead>
              <tbody>
                {paginatedItems.map((row) => (
                  <tr key={row.logId}>
                    <td><Badge value={String(row.action ?? '—')} /></td>
                    <td>
                      <div><strong>{String(row.target ?? '—')}</strong></div>
                      <small className="muted">{String(row.requestId ?? 'audit log')}</small>
                    </td>
                    <td>{String(row.actor ?? '—')}</td>
                    <td>{formatDate(new Date(row.createdAt).getTime(), reportingTimeZone)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No activity recorded" message="Administrative actions will appear here." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{paginatedItems.length}</b> activity records</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0 || !cursor} aria-label="Previous page">←</button>
            <button onClick={() => { setPage((current) => current + 1); setCursor(activity.data?.nextCursor ?? null); }} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      <Notice>
        Administrative actions are written by trusted backend functions. Activity history must not be editable from the browser.
      </Notice>
    </section>
  );
}
