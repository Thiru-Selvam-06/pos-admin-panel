import { useCallback, useState } from 'react';
import { useAdminCall } from '../data/useAdminData';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { AdminRow, DashboardData, ListResult } from '../lib/types';
import { Badge, EmptyState, ErrorState, LoadingRows, SearchInput } from '../components/ui';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';
import { ManageSubscriptionModal } from '../components/ManageSubscriptionModal';
import { RecordPaymentModal } from '../components/RecordPaymentModal';

const STATUS_TABS = ['ALL', 'ACTIVE', 'TRIAL', 'PENDING_CLAIM', 'PENDING_BUSINESS', 'EXPIRED', 'SUSPENDED', 'CANCELLED'] as const;
type StatusTab = typeof STATUS_TABS[number];

export function Subscriptions(): React.JSX.Element {
  const [activeTab, setActiveTab] = useState<StatusTab>('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [adding, setAdding] = useState(false);
  const [managing, setManaging] = useState<AdminRow | null>(null);
  const [recordingFor, setRecordingFor] = useState<string | null>(null);
  const pageSize = 20;

  // There is no getAdminSubscriptionSummary callable; derive counts from the trusted dashboard call.
  const summary = useAdminCall<DashboardData>('getAdminDashboard', { timeZone: reportingTimeZone });
  const list = useAdminCall<ListResult>('listAdminData', {
    kind: 'subscriptions',
    limit: pageSize,
    offset: page * pageSize,
    search: search || undefined,
    status: activeTab !== 'ALL' ? activeTab : undefined,
  });

  const refresh = useCallback(() => {
    summary.reload();
    list.reload();
  }, [summary.reload, list.reload]);

  const items = list.data?.items ?? [];
  const metric = (value: number | undefined): string =>
    summary.loading || summary.error || !summary.data ? '—' : String(value ?? 0);

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ACCESS & PLANS</div>
          <h1>Subscriptions</h1>
          <p>Assign and manage access for verified mobile numbers.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-primary" onClick={() => setAdding(true)}>＋ Add subscription</button>
        </div>
      </div>

      {summary.error ? <ErrorState message={summary.error} onRetry={summary.reload} /> : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card"><div className="metric-top"><span>Active</span><span className="metric-icon green">✓</span></div><div className="metric-value">{metric(summary.data?.activeSubscriptions)}</div><div className="metric-foot"><span className="muted">Currently valid</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Trial</span><span className="metric-icon blue">◷</span></div><div className="metric-value">{metric(summary.data?.trialSubscriptions)}</div><div className="metric-foot"><span className="muted">Trial access</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Expiring in 7 days</span><span className="metric-icon amber">⌛</span></div><div className="metric-value">{metric(summary.data?.expiringSoon)}</div><div className="metric-foot"><span className="muted">Renewal attention</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Pending claim</span><span className="metric-icon purple">◎</span></div><div className="metric-value">{metric(summary.data?.pendingClaim)}</div><div className="metric-foot"><span className="muted">Not linked to an account</span></div></article>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <div className="tab-filters" role="tablist">
            {STATUS_TABS.map((tab) => (
              <button key={tab} role="tab" aria-selected={activeTab === tab}
                className={`filter-tab ${activeTab === tab ? 'active' : ''}`}
                onClick={() => { setActiveTab(tab); setPage(0); }}>
                {tab.replaceAll('_', ' ')}
              </button>
            ))}
          </div>
          <div className="toolbar-actions">
            <SearchInput value={search} onChange={(value) => { setSearch(value); setPage(0); }} placeholder="Search phone or business" />
          </div>
        </div>

        <div className="table-wrap">
          {list.loading ? (
            <LoadingRows count={5} />
          ) : list.error ? (
            <ErrorState message={list.error} onRetry={list.reload} />
          ) : items.length ? (
            <table>
              <thead>
                <tr><th>MOBILE NUMBER</th><th>BUSINESS</th><th>PLAN</th><th>STATUS</th><th>START DATE</th><th>EXPIRY DATE</th><th>ACTIONS</th></tr>
              </thead>
              <tbody>
                {items.map((row) => (
                  <tr key={row.id}>
                    <td><strong>{String(row['phoneE164'] ?? row['id'])}</strong></td>
                    <td>{String(row['businessId'] ?? '—')}</td>
                    <td><Badge value={String(row['planTier'] ?? '—')} /></td>
                    <td><Badge value={String(row['status'] ?? '—')} /></td>
                    <td>{formatDate(row['startsAtMs'] ?? row['startsAt'], reportingTimeZone)}</td>
                    <td>{formatDate(row['expiresAtMs'] ?? row['expiresAt'], reportingTimeZone)}</td>
                    <td>
                      <button className="text-action" onClick={() => setManaging(row)}>Manage</button>
                      <button className="text-action" onClick={() => setRecordingFor(row.id)}>Record payment</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No subscriptions found"
              message="Add a mobile number to assign a plan."
              action={<button className="button button-primary" onClick={() => setAdding(true)}>＋ Add subscription</button>} />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{items.length}</b> subscriptions</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0} aria-label="Previous page">←</button>
            <button onClick={() => setPage((current) => current + 1)} disabled={!list.data?.hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      {adding ? <AddSubscriptionModal onClose={() => setAdding(false)} onSaved={() => { setAdding(false); refresh(); }} /> : null}
      {managing ? <ManageSubscriptionModal subscription={managing} onClose={() => setManaging(null)} onSaved={() => { setManaging(null); refresh(); }} /> : null}
      {recordingFor ? <RecordPaymentModal subscriptionId={recordingFor} onClose={() => setRecordingFor(null)} onSaved={() => { setRecordingFor(null); refresh(); }} /> : null}
    </section>
  );
}
