import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  useAuditLogs,
  useBusinesses,
  useExportData,
  usePayments,
  useSubscriptions,
} from '../data/useAdminData';
import { formatBusinessLabel, formatDate, formatMinor } from '../lib/format';
import { formatAuditAction } from '../lib/audit-labels';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, MetricCard, Panel } from '../components/ui';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';
import { CreateBusinessModal } from '../components/CreateBusinessModal';
import { RecordPaymentModal } from '../components/RecordPaymentModal';
import { CapabilityGate } from '../components/CapabilityGate';
import { useToast } from '../components/Toast';
import {
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
} from 'recharts';

export function Dashboard(): React.JSX.Element {
  const navigate = useNavigate();
  const [creatingBusiness, setCreatingBusiness] = useState(false);
  const [assigningSub, setAssigningSub] = useState(false);
  const [recordingPayment, setRecordingPayment] = useState(false);
  const [exporting, setExporting] = useState(false);

  const businesses = useBusinesses({ limit: 100 });
  const subscriptions = useSubscriptions({ limit: 100 });
  const payments = usePayments({ limit: 10 });
  const auditLogs = useAuditLogs({ limit: 10 });
  const exportData = useExportData();
  const toast = useToast();

  const handleExport = async () => {
    setExporting(true);
    try {
      const data = await exportData.mutate();
      const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `admin-export-${new Date().toISOString().slice(0, 10)}.json`;
      a.click();
      URL.revokeObjectURL(url);
      toast.success('Export downloaded');
    } catch (error) {
      const err = error as Error;
      toast.error(err.message || 'Export failed');
    } finally {
      setExporting(false);
    }
  };

  const reloadAll = () => {
    businesses.reload();
    subscriptions.reload();
    payments.reload();
    auditLogs.reload();
  };

  const bizItems = businesses.data?.items ?? [];
  const subItems = subscriptions.data?.items ?? [];
  const paymentItems = payments.data?.items ?? [];
  const logItems = auditLogs.data?.logs ?? [];

  const businessNameMap = useMemo(() => {
    const map = new Map<string, string>();
    for (const b of bizItems) {
      map.set(b.id, formatBusinessLabel(b));
    }
    return map;
  }, [bizItems]);

  const paidCount = subItems.filter((s) => s.status === 'PAID').length;
  const trialCount = subItems.filter((s) => s.status === 'TRIAL').length;
  const expiringCount = subItems.filter((s) => s.status === 'EXPIRING').length;
  const frozenCount = subItems.filter((s) => s.status === 'FROZEN').length;
  const activeSubCount = paidCount + trialCount + expiringCount;

  const netRecentPaymentsMinor = paymentItems.reduce((sum, p) => sum + p.amountMinor, 0);
  const primaryCurrency = paymentItems[0]?.currency || 'INR';

  const subscriptionMixData = useMemo(
    () =>
      [
        { name: 'Paid', value: paidCount, color: '#25A879' },
        { name: 'Trial', value: trialCount, color: '#4988E8' },
        { name: 'Expiring', value: expiringCount, color: '#DC9D37' },
        { name: 'Frozen', value: frozenCount, color: '#E84D4D' },
      ].filter((item) => item.value > 0),
    [paidCount, trialCount, expiringCount, frozenCount],
  );

  const revenueByCurrency = useMemo(() => {
    const totals: Record<string, number> = {};
    for (const p of paymentItems) {
      if (!p.isReversal) {
        totals[p.currency] = (totals[p.currency] ?? 0) + p.amountMinor;
      }
    }
    return Object.entries(totals).map(([currency, value]) => ({
      name: currency,
      value,
      color: currency === 'INR' ? '#25A879' : currency === 'USD' ? '#4988E8' : '#6757E8',
    }));
  }, [paymentItems]);

  const anyError = businesses.error || subscriptions.error || payments.error || auditLogs.error;

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">OVERVIEW</div>
          <h1>Dashboard</h1>
          <p>Monitor businesses, subscriptions, recent payments, and admin activity.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability="biz.create">
            <button className="button button-secondary" onClick={() => setCreatingBusiness(true)}>
              ＋ Create business
            </button>
          </CapabilityGate>
          <CapabilityGate capability="sub.assign">
            <button className="button button-secondary" onClick={() => setAssigningSub(true)}>
              ＋ Assign subscription
            </button>
          </CapabilityGate>
          <CapabilityGate capability="payment.record">
            <button className="button button-primary" onClick={() => setRecordingPayment(true)}>
              ＋ Record payment
            </button>
          </CapabilityGate>
          <CapabilityGate capability="export.all">
            <button className="button button-secondary" onClick={() => void handleExport()} disabled={exporting}>
              {exporting ? 'Exporting…' : '↓ Export JSON'}
            </button>
          </CapabilityGate>
        </div>
      </div>

      {anyError ? <ErrorState message={anyError} onRetry={reloadAll} /> : null}

      <div className="metric-grid" data-testid="metric-grid">
        <MetricCard
          label="Total businesses"
          value={businesses.loading ? '—' : String(bizItems.length) + (businesses.data?.hasMore ? '+' : '')}
          hint={`${bizItems.filter((b) => b.status === 'ACTIVE').length} active`}
          tone="purple"
          tag="LIVE"
        />
        <MetricCard
          label="Active subscriptions"
          value={subscriptions.loading ? '—' : String(activeSubCount)}
          hint={`${paidCount} paid · ${trialCount} trial`}
          tone="green"
          tag="LIVE"
        />
        <MetricCard
          label="Expiring / Frozen"
          value={subscriptions.loading ? '—' : `${expiringCount} / ${frozenCount}`}
          hint="Needs renewal attention"
          tone="amber"
        />
        <MetricCard
          label="Recent payments (last 10)"
          value={payments.loading ? '—' : formatMinor(netRecentPaymentsMinor, primaryCurrency)}
          hint={`${paymentItems.length} recent record(s)`}
          tone="blue"
          tag="LIVE"
        />
      </div>

      <div className="dashboard-grid">
        <Panel
          title="Recent activity"
          subtitle="Last 10 administrator audit logs"
          action={
            <button className="button button-secondary" onClick={() => navigate('/audit-logs')}>
              View all
            </button>
          }
        >
          {auditLogs.loading ? (
            <LoadingRows count={5} />
          ) : auditLogs.error ? (
            <ErrorState message={auditLogs.error} onRetry={auditLogs.reload} />
          ) : logItems.length > 0 ? (
            <div className="table-wrap">
              <table className="compact-activity-table">
                <thead>
                  <tr>
                    <th>ACTION</th>
                    <th>ADMIN</th>
                    <th>RESOURCE</th>
                    <th>TIME</th>
                  </tr>
                </thead>
                <tbody>
                  {logItems.map((log) => (
                    <tr key={log.id}>
                      <td>
                        <Badge value={log.action} label={formatAuditAction(log.action)} />
                      </td>
                      <td className="activity-admin-cell">{log.adminEmail || '—'}</td>
                      <td className="activity-resource-cell">
                        <span className="activity-resource-type">{log.resourceType}</span>{' '}
                        <code className="payment-id">{log.resourceId}</code>
                      </td>
                      <td className="activity-time-cell">
                        {formatDate(new Date(log.timestamp).getTime(), reportingTimeZone)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState title="No recent activity" message="Administrator actions will appear here." />
          )}
        </Panel>

        <Panel
          title="Recent payments"
          subtitle="Last 10 payment records"
          action={
            <button className="button button-secondary" onClick={() => navigate('/payments')}>
              View all
            </button>
          }
        >
          {payments.loading ? (
            <LoadingRows count={5} />
          ) : payments.error ? (
            <ErrorState message={payments.error} onRetry={payments.reload} />
          ) : paymentItems.length > 0 ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>BUSINESS</th>
                    <th>AMOUNT</th>
                    <th>TYPE</th>
                    <th>DATE</th>
                  </tr>
                </thead>
                <tbody>
                  {paymentItems.map((p) => (
                    <tr key={p.id}>
                      <td>
                        <button
                          className="text-action"
                          onClick={() => navigate(`/businesses/${p.businessId}`)}
                        >
                          {businessNameMap.get(p.businessId) || p.businessId}
                        </button>
                      </td>
                      <td><strong>{formatMinor(p.amountMinor, p.currency)}</strong></td>
                      <td>
                        <Badge value={p.isReversal ? 'REVERSED' : 'COMPLETED'} />
                      </td>
                      <td>{formatDate(new Date(p.paidAt).getTime(), reportingTimeZone)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState title="No payments yet" message="Recorded subscription payments will appear here." />
          )}
        </Panel>

        <Panel title="Subscription mix" subtitle="Distribution by computed status" className="mix-panel">
          {subscriptions.loading ? (
            <LoadingRows count={4} />
          ) : subscriptionMixData.length > 0 ? (
            <ResponsiveContainer width="100%" height={260}>
              <PieChart>
                <Pie
                  data={subscriptionMixData}
                  cx="50%"
                  cy="50%"
                  innerRadius={55}
                  outerRadius={95}
                  paddingAngle={2}
                  dataKey="value"
                  nameKey="name"
                  label={({ name, percent }) => `${name} ${((percent ?? 0) * 100).toFixed(0)}%`}
                  labelLine={false}
                >
                  {subscriptionMixData.map((entry, index) => (
                    <Cell key={`sub-cell-${index}`} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip formatter={(value: any) => [String(value ?? 0), 'subscriptions']} />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <EmptyState title="No subscriptions" message="Assign a subscription to see status distribution." />
          )}
        </Panel>

        <Panel title="Recent collections by currency" subtitle="Confirmed payments from latest records">
          {payments.loading ? (
            <LoadingRows count={4} />
          ) : revenueByCurrency.length > 0 ? (
            <ResponsiveContainer width="100%" height={260}>
              <PieChart>
                <Pie
                  data={revenueByCurrency}
                  cx="50%"
                  cy="50%"
                  innerRadius={55}
                  outerRadius={95}
                  paddingAngle={2}
                  dataKey="value"
                  nameKey="name"
                  label={({ name, percent }) => `${name} ${((percent ?? 0) * 100).toFixed(0)}%`}
                  labelLine={false}
                >
                  {revenueByCurrency.map((entry, index) => (
                    <Cell key={`rev-cell-${index}`} fill={entry.color} />
                  ))}
                </Pie>
                <Tooltip formatter={(value: any, name: any) => [formatMinor(Number(value ?? 0), String(name || 'INR')), 'collected']} />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <EmptyState title="No payment collections" message="Recorded payments will appear here." />
          )}
        </Panel>
      </div>

      {creatingBusiness ? (
        <CreateBusinessModal
          onClose={() => setCreatingBusiness(false)}
          onCreated={() => {
            setCreatingBusiness(false);
            reloadAll();
          }}
        />
      ) : null}

      {assigningSub ? (
        <AddSubscriptionModal
          businesses={bizItems}
          onClose={() => setAssigningSub(false)}
          onSaved={() => {
            setAssigningSub(false);
            reloadAll();
          }}
        />
      ) : null}

      {recordingPayment ? (
        <RecordPaymentModal
          businesses={bizItems}
          onClose={() => setRecordingPayment(false)}
          onSaved={() => {
            setRecordingPayment(false);
            reloadAll();
          }}
        />
      ) : null}
    </section>
  );
}
