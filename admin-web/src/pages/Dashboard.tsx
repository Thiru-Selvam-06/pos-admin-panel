import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAdminCall } from '../data/useAdminData';
import { formatDate, formatMinor, formatPercent } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { AdminRow, DashboardData, ListResult } from '../lib/types';
import { EmptyState, ErrorState, LoadingRows, MetricCard, Panel } from '../components/ui';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';

function expiringSoon(rows: readonly AdminRow[]): AdminRow[] {
  const now = Date.now();
  const limit = now + 7 * 86_400_000;
  return rows.filter((row) => {
    const expiry = Number(row['expiresAtMs'] ?? 0);
    const status = String(row['status'] ?? '');
    return expiry > now && expiry <= limit && (status === 'ACTIVE' || status === 'TRIAL');
  }).slice(0, 5);
}

export function Dashboard(): React.JSX.Element {
  const navigate = useNavigate();
  const [adding, setAdding] = useState(false);
  const metrics = useAdminCall<DashboardData>('getAdminDashboard', { timeZone: reportingTimeZone });
  const recent = useAdminCall<ListResult>('listAdminData', { kind: 'businesses', limit: 5 });
  const subscriptions = useAdminCall<ListResult>('listAdminData', { kind: 'subscriptions', limit: 50 });

  const data = metrics.data;
  const ready = !metrics.loading && !metrics.error && data !== null;
  const count = (value: number | undefined): string => ready ? String(value ?? 0) : '—';
  const currency = data?.currencyCode ?? 'INR';
  const maxBars = Math.max(1, data?.newBusinessesToday ?? 0, data?.newBusinessesYesterday ?? 0);
  const upcoming = expiringSoon(subscriptions.data?.items ?? []);

  return (
    <section className="page active">
      <div className="page-heading">
        <div><div className="eyebrow">OVERVIEW</div><h1>Dashboard</h1><p>Monitor your Mark OS platform at a glance.</p></div>
        <div className="heading-actions">
          <button className="button button-secondary" onClick={() => navigate('/subscriptions')}>Manage plans</button>
          <button className="button button-primary" onClick={() => setAdding(true)}>＋ Add subscription</button>
        </div>
      </div>

      {metrics.error ? <ErrorState message={metrics.error} onRetry={metrics.reload} /> : null}

      <div className="metric-grid">
        <MetricCard label="Registered businesses" value={count(data?.registeredBusinesses)} hint="Total business accounts" tone="purple" tag="LIVE DATA" />
        <MetricCard label="New businesses today" value={count(data?.newBusinessesToday)} hint="Compared with yesterday" tone="blue" trend={ready ? formatPercent(data?.businessGrowthPercent ?? null) : '—'} />
        <MetricCard label="Active subscriptions" value={count(data?.activeSubscriptions)} hint="Paid plans currently active" tone="green" tag="LIVE DATA" />
        <MetricCard label="Subscription revenue" value={ready ? formatMinor(data?.revenueMinor, currency) : '—'} hint="Confirmed collections only" tone="amber" tag="PAYMENT LEDGER" />
      </div>

      <div className="dashboard-grid">
        <Panel title="Business growth" subtitle="New business registrations over time" className="growth-panel">
          {metrics.loading ? <LoadingRows count={3} /> : data && (data.newBusinessesToday + data.newBusinessesYesterday) > 0 ? (
            <div className="mini-chart">
              <div className="mini-bar-row"><span>Today</span><div className="bar-track"><div className="bar-fill" style={{ width: `${(data.newBusinessesToday / maxBars) * 100}%` }} /></div><b>{data.newBusinessesToday}</b></div>
              <div className="mini-bar-row"><span>Yesterday</span><div className="bar-track"><div className="bar-fill soft" style={{ width: `${(data.newBusinessesYesterday / maxBars) * 100}%` }} /></div><b>{data.newBusinessesYesterday}</b></div>
              <small>{data.timeZone} · {formatDate(Date.parse(data.generatedAt), data.timeZone)}</small>
            </div>
          ) : <div className="chart-empty"><div className="empty-chart-mark"><strong>{metrics.error ? 'Unable to load live data' : 'Waiting for live data'}</strong><small>Registration activity will appear here when the callable returns records.</small></div></div>}
        </Panel>
        <Panel title="Subscription mix" subtitle="Distribution by plan" className="mix-panel">
          {metrics.loading ? <LoadingRows count={3} /> : data?.distribution.length ? (
            <div className="mix-legend">
              {data.distribution.map((item) => (
                <div key={item.label}><span>{item.label}</span><b>{item.count}</b></div>
              ))}
            </div>
          ) : <EmptyState title="No distribution records" message="Plan distribution will appear when live subscriptions exist." />}
        </Panel>
      </div>

      <div className="lower-grid">
        <Panel title="Recent businesses" subtitle="Latest registered business accounts" className="table-panel"
          action={<button className="text-action" onClick={() => navigate('/businesses')}>View all →</button>}>
          {recent.loading ? <LoadingRows /> : recent.error ? <ErrorState message={recent.error} onRetry={recent.reload} /> :
            recent.data?.items.length ? (
              <div className="table-wrap"><table><thead><tr><th>BUSINESS</th><th>PLAN</th><th>REGISTERED</th></tr></thead><tbody>
                {recent.data.items.map((row) => (
                  <tr key={row.id}>
                    <td>{String(row['name'] ?? row['businessName'] ?? row['id'])}</td>
                    <td>{String(row['planTier'] ?? 'FREE')}</td>
                    <td>{formatDate(row['createdAtMs'] ?? row['createdAt'], data?.timeZone ?? reportingTimeZone)}</td>
                  </tr>
                ))}
              </tbody></table></div>
            ) : <EmptyState title="No business records to display" message="New registrations will appear here when available." />}
        </Panel>
        <Panel title="Upcoming expirations" subtitle="Subscriptions nearing their end date" className="expiry-panel"
          action={<button className="text-action" onClick={() => navigate('/subscriptions')}>View all</button>}>
          {subscriptions.loading ? <LoadingRows count={3} /> : subscriptions.error ? <ErrorState message={subscriptions.error} onRetry={subscriptions.reload} /> :
            upcoming.length ? (
              <div className="compact-list">{upcoming.map((row) => (
                <div key={row.id}><span>{String(row['phoneE164'] ?? row['id'])}</span><b>{formatDate(row['expiresAtMs'], data?.timeZone ?? reportingTimeZone)}</b></div>
              ))}</div>
            ) : <div className="empty-compact"><div className="calendar-symbol">▣</div><strong>Nothing expiring soon</strong><span>Upcoming renewals will be listed here.</span></div>}
        </Panel>
      </div>

      {adding ? <AddSubscriptionModal onClose={() => setAdding(false)} onSaved={() => {
        setAdding(false);
        metrics.reload();
        recent.reload();
        subscriptions.reload();
      }} /> : null}
    </section>
  );
}
