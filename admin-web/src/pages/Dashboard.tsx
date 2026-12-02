import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { formatDate, formatMinor } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { useStats, useBusinesses } from '../data/useAdminData';
import { EmptyState, ErrorState, LoadingRows, MetricCard, Panel, Badge } from '../components/ui';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';

export function Dashboard(): React.JSX.Element {
  const navigate = useNavigate();
  const [adding, setAdding] = useState(false);

  const stats = useStats();
  const recent = useBusinesses({ pageSize: 5 });

  const data = stats.data;
  const ready = !stats.loading && !stats.error && data !== null;
  const counts = data?.subscriptionCounts;
  const total = counts?.total ?? 0;
  const trial = counts?.TRIAL ?? 0;
  const paid = counts?.PAID ?? 0;
  const expiring = counts?.EXPIRING ?? 0;
  const frozen = counts?.FROZEN ?? 0;

  const revenue = data?.revenue;
  const currency = ready && revenue ? (Object.keys(revenue)[0] || 'INR') : 'INR';
  const revenueTotal = ready && revenue ? Object.values(revenue).reduce((a, b) => a + b, 0) : 0;

  const count = (value: number): string => (ready ? String(value) : '—');

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">OVERVIEW</div>
          <h1>Dashboard</h1>
          <p>Monitor your Mark OS platform at a glance.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-secondary" onClick={() => navigate('/subscriptions')}>
            Manage plans
          </button>
          <button className="button button-primary" onClick={() => setAdding(true)}>
            ＋ Add subscription
          </button>
        </div>
      </div>

      {stats.error ? <ErrorState message={stats.error} onRetry={stats.reload} /> : null}

      <div className="metric-grid">
        <MetricCard label="Total subscriptions" value={count(total)} hint="All subscription states" tone="purple" tag="LIVE DATA" />
        <MetricCard label="Active" value={count(paid)} hint="Paid subscriptions" tone="green" tag="LIVE DATA" />
        <MetricCard label="Trial" value={count(trial)} hint="Trial subscriptions" tone="blue" />
        <MetricCard label="Expiring soon" value={count(expiring)} hint="Within 7 days" tone="amber" />
        <MetricCard label="Frozen" value={count(frozen)} hint="Suspended or expired" tone="amber" />
        <MetricCard label="Revenue" value={ready ? formatMinor(revenueTotal, currency) : '—'} hint="All currencies" tone="amber" tag="LIVE DATA" />
      </div>

      <div className="dashboard-grid">
        <Panel title="Subscription mix" subtitle="Distribution by state" className="mix-panel">
          {stats.loading ? <LoadingRows count={4} /> : data ? (
            <div className="mix-legend">
              <div><span>Paid</span><b>{paid}</b></div>
              <div><span>Trial</span><b>{trial}</b></div>
              <div><span>Expiring</span><b>{expiring}</b></div>
              <div><span>Frozen</span><b>{frozen}</b></div>
            </div>
          ) : <EmptyState title="No subscription records" message="Subscription data will appear here when available." />}
        </Panel>
        <Panel title="Recent businesses" subtitle="Latest registered business accounts" className="table-panel"
          action={<button className="text-action" onClick={() => navigate('/businesses')}>View all →</button>}>
          {recent.loading ? <LoadingRows count={5} /> : recent.error ? <ErrorState message={recent.error} onRetry={recent.reload} /> :
            recent.data?.businesses.length ? (
              <div className="table-wrap"><table><thead><tr><th>BUSINESS</th><th>OWNER</th><th>STATUS</th><th>REGISTERED</th></tr></thead><tbody>
                {recent.data.businesses.map((biz) => (
                  <tr key={biz.businessId}>
                    <td><strong>{biz.name}</strong></td>
                    <td>{biz.ownerEmail}</td>
                    <td><Badge value={biz.status} /></td>
                    <td>{formatDate(new Date(biz.createdAt).getTime(), reportingTimeZone)}</td>
                  </tr>
                ))}
              </tbody></table></div>
            ) : <EmptyState title="No businesses found" message="New registrations will appear here when available." />}
        </Panel>
      </div>

      {adding ? <AddSubscriptionModal onClose={() => setAdding(false)} onSaved={() => {
        setAdding(false);
        stats.reload();
        recent.reload();
      }} /> : null}
    </section>
  );
}
