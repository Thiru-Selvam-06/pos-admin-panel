import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Activity,
  BarChart3,
  Calendar,
  Clock,
  CreditCard,
  Download,
  Layers,
  Mail,
  Phone,
  PieChart as PieChartIcon,
  Plus,
  Receipt,
  Rocket,
  Settings,
  ShieldCheck,
  Store,
  TrendingUp,
  Wallet,
} from 'lucide-react';
import {
  useAuditLogs,
  useBusinesses,
  useClientAppPolicy,
  useExportData,
  usePayments,
  useSubscriptions,
  useUpdateClientAppPolicy,
} from '../data/useAdminData';
import { formatBusinessLabel, formatBusinessName, formatDate, formatMinor } from '../lib/format';
import { formatAuditAction } from '../lib/audit-labels';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, MetricCard, Modal, Panel } from '../components/ui';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';
import { CreateBusinessModal } from '../components/CreateBusinessModal';
import { RecordPaymentModal } from '../components/RecordPaymentModal';
import { CapabilityGate } from '../components/CapabilityGate';
import { useAuth } from '../auth/AuthProvider';
import { useToast } from '../components/Toast';
import {
  Area,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  ComposedChart,
  Legend,
  Line,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';

export function Dashboard(): React.JSX.Element {
  const navigate = useNavigate();
  const [creatingBusiness, setCreatingBusiness] = useState(false);
  const [assigningSub, setAssigningSub] = useState(false);
  const [recordingPayment, setRecordingPayment] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [editingAppPolicy, setEditingAppPolicy] = useState(false);
  const [minVersion, setMinVersion] = useState('1.0.0');
  const [latestVersion, setLatestVersion] = useState('1.0.0');
  const [forceUpdate, setForceUpdate] = useState(false);
  const [maintenanceMode, setMaintenanceMode] = useState(false);
  const [maintenanceMessage, setMaintenanceMessage] = useState('');
  const [activityTab, setActivityTab] = useState<'new_businesses' | 'admin_actions'>('new_businesses');
  const [growthRange, setGrowthRange] = useState<'1w' | '1m' | '1y' | 'custom'>('1w');
  const [customStartDate, setCustomStartDate] = useState(() => {
    const d = new Date(Date.now() - 13 * 86_400_000);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  });
  const [customEndDate, setCustomEndDate] = useState(() => {
    const d = new Date();
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  });

  const { admin } = useAuth();
  const canReadPolicy = Boolean(
    admin && (admin.capabilities.includes('*') || admin.capabilities.includes('plan.read')),
  );
  const businesses = useBusinesses({ limit: 100 });
  const subscriptions = useSubscriptions({ limit: 100 });
  const payments = usePayments({ limit: 100 });
  const auditLogs = useAuditLogs({ limit: 10 });
  const appPolicy = useClientAppPolicy(canReadPolicy);
  const updatePolicy = useUpdateClientAppPolicy();
  const exportData = useExportData();
  const toast = useToast();

  const openAppPolicyModal = () => {
    const p = appPolicy.data;
    setMinVersion(p?.minSupportedAppVersion || '1.0.0');
    setLatestVersion(p?.latestAppVersion || p?.minSupportedAppVersion || '1.0.0');
    setForceUpdate(Boolean(p?.forceUpdate));
    setMaintenanceMode(Boolean(p?.maintenanceMode));
    setMaintenanceMessage(
      p?.maintenanceMessage || 'System is under scheduled maintenance. Please check back shortly.',
    );
    setEditingAppPolicy(true);
  };

  const handleSaveAppPolicy = async () => {
    if (!minVersion.trim() || !latestVersion.trim()) {
      toast.warning('Minimum supported version and latest version are required');
      return;
    }
    try {
      await updatePolicy.mutate({
        minSupportedAppVersion: minVersion.trim(),
        latestAppVersion: latestVersion.trim(),
        forceUpdate,
        maintenanceMode,
        maintenanceMessage: maintenanceMessage.trim(),
      });
      toast.success('Client App Policy saved');
      setEditingAppPolicy(false);
      appPolicy.reload();
    } catch (error) {
      const err = error as Error;
      toast.error(err.message || 'Failed to save Client App Policy');
    }
  };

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
  const allPaymentItems = payments.data?.items ?? [];
  const paymentItems = allPaymentItems.slice(0, 10);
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

  const sevenDaysAgoMs = Date.now() - 7 * 86_400_000;
  const recentNewBusinesses = useMemo(
    () =>
      [...bizItems]
        .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
        .slice(0, 10),
    [bizItems],
  );
  const recentNewBizCount = useMemo(
    () => bizItems.filter((b) => new Date(b.createdAt).getTime() >= sevenDaysAgoMs).length,
    [bizItems, sevenDaysAgoMs],
  );
  const subByBiz = useMemo(() => {
    const map = new Map<string, (typeof subItems)[number]>();
    for (const s of subItems) {
      map.set(s.businessId, s);
    }
    return map;
  }, [subItems]);

  const paidNetByBiz = useMemo(() => {
    const map = new Map<string, { minor: number; currency: string }>();
    for (const p of allPaymentItems) {
      const prev = map.get(p.businessId) ?? { minor: 0, currency: p.currency || 'INR' };
      map.set(p.businessId, {
        minor: prev.minor + p.amountMinor,
        currency: p.currency || prev.currency,
      });
    }
    return map;
  }, [allPaymentItems]);

  const verifiedPaidCount = subItems.filter(
    (s) => s.status === 'PAID' && (paidNetByBiz.get(s.businessId)?.minor ?? 0) > 0,
  ).length;
  const unpaidAssignedCount = paidCount - verifiedPaidCount;

  const netRecentPaymentsMinor = paymentItems.reduce((sum, p) => sum + p.amountMinor, 0);
  const totalNetRevenueMinor = allPaymentItems.reduce((sum, p) => sum + p.amountMinor, 0);
  const primaryCurrency = paymentItems[0]?.currency || allPaymentItems[0]?.currency || 'INR';

  const growthAndRevenueData = useMemo(() => {
    const now = new Date();
    const toDayKey = (d: Date) =>
      `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    const toMonthKey = (d: Date) =>
      `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;

    let rangeStart = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 6);
    let rangeEnd = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    let useMonthly = false;

    if (growthRange === '1m') {
      rangeStart = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 29);
    } else if (growthRange === '1y') {
      useMonthly = true;
      rangeStart = new Date(now.getFullYear(), now.getMonth() - 11, 1);
    } else if (growthRange === 'custom') {
      const parsedStart = customStartDate ? new Date(`${customStartDate}T00:00:00`) : rangeStart;
      const parsedEnd = customEndDate ? new Date(`${customEndDate}T00:00:00`) : rangeEnd;
      if (Number.isFinite(parsedStart.getTime()) && Number.isFinite(parsedEnd.getTime())) {
        rangeStart = parsedStart <= parsedEnd ? parsedStart : parsedEnd;
        rangeEnd = parsedStart <= parsedEnd ? parsedEnd : parsedStart;
      }
      const spanDays = Math.max(1, Math.round((rangeEnd.getTime() - rangeStart.getTime()) / 86_400_000) + 1);
      useMonthly = spanDays > 45;
    }

    if (!useMonthly) {
      const days: { key: string; label: string; endMs: number }[] = [];
      const cursor = new Date(rangeStart.getFullYear(), rangeStart.getMonth(), rangeStart.getDate());
      const stopMs = new Date(rangeEnd.getFullYear(), rangeEnd.getMonth(), rangeEnd.getDate()).getTime();
      while (cursor.getTime() <= stopMs && days.length < 46) {
        const key = toDayKey(cursor);
        const label = cursor.toLocaleDateString('en-IN', { day: '2-digit', month: 'short' });
        const endMs = new Date(cursor.getFullYear(), cursor.getMonth(), cursor.getDate(), 23, 59, 59, 999).getTime();
        days.push({ key, label, endMs });
        cursor.setDate(cursor.getDate() + 1);
      }
      const newByDay = new Map<string, number>();
      for (const b of bizItems) {
        const dt = new Date(b.createdAt);
        if (!Number.isFinite(dt.getTime())) continue;
        const k = toDayKey(dt);
        newByDay.set(k, (newByDay.get(k) ?? 0) + 1);
      }
      const revByDay = new Map<string, number>();
      for (const p of allPaymentItems) {
        const dt = new Date(p.paidAt);
        if (!Number.isFinite(dt.getTime()) || p.isReversal) continue;
        const k = toDayKey(dt);
        revByDay.set(k, (revByDay.get(k) ?? 0) + p.amountMinor);
      }
      return days.map(({ key, label, endMs }) => ({
        label,
        newBusinesses: newByDay.get(key) ?? 0,
        totalBusinesses: bizItems.filter((b) => new Date(b.createdAt).getTime() <= endMs).length,
        revenue: Math.round((revByDay.get(key) ?? 0) / 100),
      }));
    }

    const months: { key: string; label: string; endMs: number }[] = [];
    const cursor = new Date(rangeStart.getFullYear(), rangeStart.getMonth(), 1);
    const endMonthMs = new Date(rangeEnd.getFullYear(), rangeEnd.getMonth(), 1).getTime();
    while (cursor.getTime() <= endMonthMs && months.length < 24) {
      const key = toMonthKey(cursor);
      const label = cursor.toLocaleDateString('en-IN', { month: 'short', year: '2-digit' });
      const endMs = new Date(cursor.getFullYear(), cursor.getMonth() + 1, 0, 23, 59, 59, 999).getTime();
      months.push({ key, label, endMs });
      cursor.setMonth(cursor.getMonth() + 1);
    }
    const newByMonth = new Map<string, number>();
    for (const b of bizItems) {
      const dt = new Date(b.createdAt);
      if (!Number.isFinite(dt.getTime())) continue;
      const k = toMonthKey(dt);
      newByMonth.set(k, (newByMonth.get(k) ?? 0) + 1);
    }
    const revByMonth = new Map<string, number>();
    for (const p of allPaymentItems) {
      const dt = new Date(p.paidAt);
      if (!Number.isFinite(dt.getTime()) || p.isReversal) continue;
      const k = toMonthKey(dt);
      revByMonth.set(k, (revByMonth.get(k) ?? 0) + p.amountMinor);
    }
    return months.map(({ key, label, endMs }) => ({
      label,
      newBusinesses: newByMonth.get(key) ?? 0,
      totalBusinesses: bizItems.filter((b) => new Date(b.createdAt).getTime() <= endMs).length,
      revenue: Math.round((revByMonth.get(key) ?? 0) / 100),
    }));
  }, [allPaymentItems, bizItems, customEndDate, customStartDate, growthRange]);

  const planUsageData = useMemo(() => {
    const counts = new Map<string, { plan: string; paid: number; trial: number; total: number }>();
    for (const s of subItems) {
      const planLabel = s.isUnassignedTrial ? 'Free Trial' : s.planName || s.planId || 'Custom';
      const entry = counts.get(planLabel) ?? { plan: planLabel, paid: 0, trial: 0, total: 0 };
      entry.total += 1;
      if (s.status === 'PAID') entry.paid += 1;
      else if (s.status === 'TRIAL') entry.trial += 1;
      counts.set(planLabel, entry);
    }
    return Array.from(counts.values()).sort((a, b) => b.total - a.total);
  }, [subItems]);

  const paidConversionPct = bizItems.length
    ? Math.round((verifiedPaidCount / bizItems.length) * 100)
    : 0;
  const activeWorkspacePct = bizItems.length
    ? Math.round((bizItems.filter((b) => b.status === 'ACTIVE').length / bizItems.length) * 100)
    : 0;

  const subscriptionMixData = useMemo(
    () =>
      [
        { name: 'Paid', value: verifiedPaidCount, color: '#25A879' },
        { name: 'Active · Unpaid', value: unpaidAssignedCount, color: '#6757E8' },
        { name: 'Trial', value: trialCount, color: '#4988E8' },
        { name: 'Expiring', value: expiringCount, color: '#DC9D37' },
        { name: 'Frozen', value: frozenCount, color: '#E84D4D' },
      ].filter((item) => item.value > 0),
    [verifiedPaidCount, unpaidAssignedCount, trialCount, expiringCount, frozenCount],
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
              <Plus size={14} strokeWidth={2.2} /> Create business
            </button>
          </CapabilityGate>
          <CapabilityGate capability="sub.assign">
            <button className="button button-secondary" onClick={() => setAssigningSub(true)}>
              <Plus size={14} strokeWidth={2.2} /> Assign subscription
            </button>
          </CapabilityGate>
          <CapabilityGate capability="payment.record">
            <button className="button button-primary" onClick={() => setRecordingPayment(true)}>
              <Plus size={14} strokeWidth={2.2} /> Record payment
            </button>
          </CapabilityGate>
          <CapabilityGate capability="export.all">
            <button className="button button-secondary" onClick={() => void handleExport()} disabled={exporting}>
              {exporting ? 'Exporting…' : <><Download size={14} strokeWidth={2} /> Export JSON</>}
            </button>
          </CapabilityGate>
          <CapabilityGate capability="plan.write">
            <button className="button button-secondary" onClick={openAppPolicyModal}>
              <Settings size={14} strokeWidth={2} /> Client App Policy
            </button>
            <button className="button button-secondary" onClick={() => navigate('/operations?tab=rollouts')}>
              <Rocket size={14} strokeWidth={2} /> App Rollouts
            </button>
          </CapabilityGate>
        </div>
      </div>

      {anyError ? <ErrorState message={anyError} onRetry={reloadAll} /> : null}

      <div className="metric-grid" data-testid="metric-grid">
        <MetricCard
          label="Total businesses"
          value={businesses.loading ? '—' : String(bizItems.length) + (businesses.data?.hasMore ? '+' : '')}
          hint={`${recentNewBizCount} new (7d) · ${bizItems.filter((b) => b.status === 'ACTIVE').length} active`}
          tone="purple"
          tag="LIVE"
          icon={<Store size={17} strokeWidth={1.9} />}
          onClick={() => navigate('/businesses')}
        />
        <MetricCard
          label="Active subscriptions"
          value={subscriptions.loading ? '—' : String(activeSubCount)}
          hint={
            <>
              <button
                type="button"
                className="text-action"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate('/subscriptions?status=PAID');
                }}
              >
                {verifiedPaidCount} paid
              </button>
              {unpaidAssignedCount > 0 ? (
                <>
                  {' · '}
                  <button
                    type="button"
                    className="text-action"
                    onClick={(e) => {
                      e.stopPropagation();
                      navigate('/subscriptions?status=PAID');
                    }}
                  >
                    {unpaidAssignedCount} unpaid
                  </button>
                </>
              ) : null}
              {' · '}
              <button
                type="button"
                className="text-action"
                data-testid="dashboard-trial-link"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate('/subscriptions?status=TRIAL');
                }}
              >
                {trialCount} trial
              </button>
            </>
          }
          tone="green"
          tag="LIVE"
          icon={<CreditCard size={17} strokeWidth={1.9} />}
          onClick={() => navigate('/subscriptions')}
        />
        <MetricCard
          label="Expiring / Frozen"
          value={subscriptions.loading ? '—' : `${expiringCount} / ${frozenCount}`}
          hint={
            <>
              <button
                type="button"
                className="text-action"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate('/subscriptions?status=EXPIRING');
                }}
              >
                {expiringCount} expiring
              </button>
              {' · '}
              <button
                type="button"
                className="text-action"
                onClick={(e) => {
                  e.stopPropagation();
                  navigate('/subscriptions?status=FROZEN');
                }}
              >
                {frozenCount} frozen
              </button>
            </>
          }
          tone="amber"
          icon={<Clock size={17} strokeWidth={1.9} />}
          onClick={() => navigate('/subscriptions?status=EXPIRING')}
        />
        <MetricCard
          label="Recent payments (last 10)"
          value={payments.loading ? '—' : formatMinor(netRecentPaymentsMinor, primaryCurrency)}
          hint={`${paymentItems.length} recent record(s)`}
          tone="blue"
          tag="LIVE"
          icon={<Wallet size={17} strokeWidth={1.9} />}
          onClick={() => navigate('/payments')}
        />
      </div>

      <div className="dashboard-grid" style={{ marginBottom: 'var(--space-5)' }}>
        <Panel
          icon={<TrendingUp size={16} strokeWidth={2} className="muted" />}
          title="Growth & Revenue Analytics"
          subtitle={
            growthRange === '1w'
              ? 'Last 7 days · Signups, growth & revenue'
              : growthRange === '1m'
                ? 'Last 30 days · Signups, growth & revenue'
                : growthRange === '1y'
                  ? 'Last 12 months · Monthly growth & revenue'
                  : `Custom (${customStartDate} to ${customEndDate})`
          }
          action={
            <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: '0.4rem' }}>
              <div className="pos-mode-tabs" role="tablist" aria-label="Growth timeframe">
                <button
                  type="button"
                  role="tab"
                  aria-selected={growthRange === '1w'}
                  className={`pos-mode-tab ${growthRange === '1w' ? 'active' : ''}`}
                  onClick={() => setGrowthRange('1w')}
                >
                  1 Week
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={growthRange === '1m'}
                  className={`pos-mode-tab ${growthRange === '1m' ? 'active' : ''}`}
                  onClick={() => setGrowthRange('1m')}
                >
                  1 Month
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={growthRange === '1y'}
                  className={`pos-mode-tab ${growthRange === '1y' ? 'active' : ''}`}
                  onClick={() => setGrowthRange('1y')}
                >
                  Yearly
                </button>
                <button
                  type="button"
                  role="tab"
                  aria-selected={growthRange === 'custom'}
                  className={`pos-mode-tab ${growthRange === 'custom' ? 'active' : ''}`}
                  onClick={() => setGrowthRange('custom')}
                >
                  Custom
                </button>
              </div>
              {growthRange === 'custom' ? (
                <div className="pos-custom-range">
                  <Calendar size={13} strokeWidth={2} className="muted" />
                  <input
                    type="date"
                    aria-label="Analytics start date"
                    value={customStartDate}
                    onChange={(e) => setCustomStartDate(e.target.value)}
                  />
                  <span className="muted" style={{ fontSize: '0.75rem' }}>to</span>
                  <input
                    type="date"
                    aria-label="Analytics end date"
                    value={customEndDate}
                    onChange={(e) => setCustomEndDate(e.target.value)}
                  />
                </div>
              ) : null}
            </div>
          }
        >
          {businesses.loading && !businesses.data ? (
            <LoadingRows count={4} />
          ) : (
            <div style={{ padding: 'var(--space-4) var(--space-4) var(--space-3)' }}>
              <ResponsiveContainer width="100%" height={265}>
                <ComposedChart data={growthAndRevenueData} margin={{ top: 8, right: 12, left: 0, bottom: 0 }}>
                  <defs>
                    <linearGradient id="totalBizGrad" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="#4353FF" stopOpacity={0.28} />
                      <stop offset="95%" stopColor="#4353FF" stopOpacity={0.02} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="var(--color-border)" vertical={false} />
                  <XAxis dataKey="label" tick={{ fontSize: 11, fill: 'var(--color-secondary-text)' }} axisLine={false} tickLine={false} />
                  <YAxis yAxisId="left" allowDecimals={false} tick={{ fontSize: 11, fill: 'var(--color-secondary-text)' }} axisLine={false} tickLine={false} width={34} />
                  <YAxis yAxisId="right" orientation="right" tick={{ fontSize: 11, fill: 'var(--color-secondary-text)' }} axisLine={false} tickLine={false} width={52} />
                  <Tooltip
                    formatter={(val: any, name: any) =>
                      name === `Revenue (${primaryCurrency})`
                        ? [formatMinor(Number(val ?? 0) * 100, primaryCurrency), name]
                        : [String(val ?? 0), name]
                    }
                  />
                  <Legend wrapperStyle={{ fontSize: 12 }} />
                  <Area
                    yAxisId="left"
                    type="monotone"
                    dataKey="totalBusinesses"
                    name="Total Businesses"
                    stroke="#4353FF"
                    strokeWidth={2.2}
                    fill="url(#totalBizGrad)"
                  />
                  <Bar
                    yAxisId="left"
                    dataKey="newBusinesses"
                    name="New Signups"
                    fill="#38BDF8"
                    radius={[4, 4, 0, 0]}
                    barSize={14}
                  />
                  <Line
                    yAxisId="right"
                    type="monotone"
                    dataKey="revenue"
                    name={`Revenue (${primaryCurrency})`}
                    stroke="#18A96A"
                    strokeWidth={2.4}
                    dot={{ r: 3 }}
                  />
                </ComposedChart>
              </ResponsiveContainer>
            </div>
          )}
        </Panel>

        <Panel
          icon={<BarChart3 size={16} strokeWidth={2} className="muted" />}
          title="Plan Usage & Conversion Analytics"
          subtitle="Active plans, conversion & net collections"
        >
          {subscriptions.loading && !subscriptions.data ? (
            <LoadingRows count={4} />
          ) : (
            <div style={{ padding: 'var(--space-4)', display: 'grid', gap: '0.85rem' }}>
              <div className="pos-analytics-mini-row">
                <div className="pos-analytics-mini-card">
                  <span>Paid Conversion</span>
                  <strong>{paidConversionPct}%</strong>
                  <small>{verifiedPaidCount} of {bizItems.length} paid</small>
                </div>
                <div className="pos-analytics-mini-card">
                  <span>Active Workspaces</span>
                  <strong>{activeWorkspacePct}%</strong>
                  <small>{bizItems.filter((b) => b.status === 'ACTIVE').length} active</small>
                </div>
                <div className="pos-analytics-mini-card">
                  <span>Net Revenue</span>
                  <strong>{formatMinor(totalNetRevenueMinor, primaryCurrency)}</strong>
                  <small>{allPaymentItems.length} ledger record(s)</small>
                </div>
              </div>
              {planUsageData.length > 0 ? (
                <ResponsiveContainer width="100%" height={185}>
                  <BarChart data={planUsageData} margin={{ top: 6, right: 10, left: 0, bottom: 0 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="var(--color-border)" vertical={false} />
                    <XAxis dataKey="plan" tick={{ fontSize: 11, fill: 'var(--color-secondary-text)' }} axisLine={false} tickLine={false} />
                    <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: 'var(--color-secondary-text)' }} axisLine={false} tickLine={false} width={30} />
                    <Tooltip />
                    <Bar dataKey="total" name="Workspaces" fill="#6757E8" radius={[6, 6, 0, 0]} barSize={28} />
                  </BarChart>
                </ResponsiveContainer>
              ) : (
                <EmptyState title="No plan usage yet" message="Plan distribution will appear once businesses subscribe." />
              )}
            </div>
          )}
        </Panel>
      </div>

      <div className="dashboard-grid">
        <Panel
          icon={<Activity size={16} strokeWidth={2} className="muted" />}
          title="Recent activity"
          subtitle={
            activityTab === 'new_businesses'
              ? `${recentNewBizCount} new in last 7d`
              : 'Latest 10 admin audit actions'
          }
          action={
            <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
              <button
                type="button"
                className={`button ${activityTab === 'new_businesses' ? 'button-primary' : 'button-secondary'}`}
                onClick={() => setActivityTab('new_businesses')}
              >
                New Businesses ({bizItems.length})
              </button>
              <button
                type="button"
                className={`button ${activityTab === 'admin_actions' ? 'button-primary' : 'button-secondary'}`}
                onClick={() => setActivityTab('admin_actions')}
              >
                Admin Actions
              </button>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => navigate(activityTab === 'new_businesses' ? '/businesses' : '/audit-logs')}
              >
                View all
              </button>
            </div>
          }
        >
          {activityTab === 'new_businesses' ? (
            businesses.loading ? (
              <LoadingRows count={5} />
            ) : businesses.error ? (
              <ErrorState message={businesses.error} onRetry={businesses.reload} />
            ) : recentNewBusinesses.length > 0 ? (
              <div className="table-wrap">
                <table className="compact-activity-table">
                  <thead>
                    <tr>
                      <th>BUSINESS</th>
                      <th>CONTACT</th>
                      <th>PLAN / STATUS</th>
                      <th>CREATED</th>
                    </tr>
                  </thead>
                  <tbody>
                    {recentNewBusinesses.map((biz) => {
                      const sub = subByBiz.get(biz.id);
                      const subStatus = sub?.status || 'TRIAL';
                      const paid = paidNetByBiz.get(biz.id);
                      const hasPaid = (paid?.minor ?? 0) > 0;
                      const planLabel = sub && !sub.isUnassignedTrial ? sub.planName || sub.planId : 'Free Trial';

                      return (
                        <tr
                          key={biz.id}
                          style={{ cursor: 'pointer' }}
                          onClick={() => navigate(`/businesses/${biz.id}`)}
                        >
                          <td>
                            <div className="pos-cell-icon" style={{ alignItems: 'flex-start' }}>
                              <span className="pos-cell-avatar" aria-hidden="true">
                                <Store size={13} strokeWidth={2} />
                              </span>
                              <div className="pos-biz-cell">
                                <strong>{formatBusinessName(biz)}</strong>
                                {biz.phone ? (
                                  <div className="pos-phone-line">{biz.phone}</div>
                                ) : null}
                                {biz.ownerEmail ? (
                                  <div className="pos-email-line">{biz.ownerEmail}</div>
                                ) : null}
                                <div><small className="muted pos-id-line">{biz.id}</small></div>
                              </div>
                            </div>
                          </td>
                          <td>
                            {biz.phone || biz.ownerEmail ? (
                              <div className="pos-contact-stack">
                                {biz.phone ? (
                                  <div className="pos-cell-icon pos-phone-line">
                                    <Phone size={12} strokeWidth={2} className="muted" />
                                    <span>{biz.phone}</span>
                                  </div>
                                ) : null}
                                {biz.ownerEmail ? (
                                  <div className="pos-cell-icon pos-email-line">
                                    <Mail size={12} strokeWidth={2} className="muted" />
                                    <span>{biz.ownerEmail}</span>
                                  </div>
                                ) : null}
                              </div>
                            ) : (
                              <span>—</span>
                            )}
                          </td>
                          <td>
                            {subStatus === 'PAID' ? (
                              hasPaid ? (
                                <Badge value="PAID" label={`PAID · ${formatMinor(paid!.minor, paid!.currency)}`} />
                              ) : (
                                <Badge value="UNPAID" label="ACTIVE · UNPAID" />
                              )
                            ) : (
                              <Badge value={subStatus} />
                            )}
                            <div className="pos-cell-icon" style={{ marginTop: '0.15rem' }}>
                              <Layers size={11} strokeWidth={2} className="muted" />
                              <small className="muted">{planLabel}</small>
                            </div>
                          </td>
                          <td className="activity-time-cell">
                            <span className="pos-cell-icon">
                              <Clock size={11} strokeWidth={2} className="muted" />
                              <span>{formatDate(new Date(biz.createdAt).getTime(), reportingTimeZone)}</span>
                            </span>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            ) : (
              <EmptyState title="No businesses yet" message="Newly registered POS businesses will appear here." />
            )
          ) : auditLogs.loading ? (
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
                      <td className="activity-admin-cell">
                        <span className="pos-cell-icon">
                          <ShieldCheck size={12} strokeWidth={2} className="muted" />
                          <span>{log.adminEmail || '—'}</span>
                        </span>
                      </td>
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
          icon={<Receipt size={16} strokeWidth={2} className="muted" />}
          title="Recent payments"
          subtitle="Latest 10 payment records"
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
                          className="text-action pos-cell-icon"
                          onClick={() => navigate(`/businesses/${p.businessId}`)}
                        >
                          <Store size={13} strokeWidth={2} />
                          <span>{businessNameMap.get(p.businessId) || p.businessId}</span>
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

        <Panel icon={<PieChartIcon size={16} strokeWidth={2} className="muted" />} title="Subscription mix" subtitle="Distribution by status" className="mix-panel">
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

        <Panel icon={<Wallet size={16} strokeWidth={2} className="muted" />} title="Recent collections by currency" subtitle="Confirmed payments from latest records">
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

      {editingAppPolicy ? (
        <Modal
          title="Client App Policy & Maintenance Gate"
          subtitle="Enforced remotely via GET /client/entitlements on Android POS startup"
          onClose={() => setEditingAppPolicy(false)}
          footer={
            <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => setEditingAppPolicy(false)}
              >
                Cancel
              </button>
              <button
                type="button"
                className="button button-primary"
                disabled={updatePolicy.loading}
                onClick={() => void handleSaveAppPolicy()}
              >
                {updatePolicy.loading ? 'Saving…' : 'Save policy'}
              </button>
            </div>
          }
        >
          <div className="form-grid">
            <div className="form-field">
              <label htmlFor="policy-min-version">Minimum Supported Version</label>
              <input
                id="policy-min-version"
                value={minVersion}
                onChange={(e) => setMinVersion(e.target.value)}
                placeholder="1.0.0"
              />
            </div>
            <div className="form-field">
              <label htmlFor="policy-latest-version">Latest Available Version</label>
              <input
                id="policy-latest-version"
                value={latestVersion}
                onChange={(e) => setLatestVersion(e.target.value)}
                placeholder="1.0.0"
              />
            </div>
            <div className="form-field full">
              <label className="checkbox-row">
                <input
                  type="checkbox"
                  checked={forceUpdate}
                  onChange={(e) => setForceUpdate(e.target.checked)}
                />
                <span>Force Update (block POS access below minimum version)</span>
              </label>
            </div>
            <div className="form-field full">
              <label className="checkbox-row">
                <input
                  type="checkbox"
                  checked={maintenanceMode}
                  onChange={(e) => setMaintenanceMode(e.target.checked)}
                />
                <span>Enable Maintenance Mode (temporarily block POS access globally)</span>
              </label>
            </div>
            <div className="form-field full">
              <label htmlFor="policy-maintenance-msg">Maintenance Message</label>
              <textarea
                id="policy-maintenance-msg"
                rows={3}
                value={maintenanceMessage}
                onChange={(e) => setMaintenanceMessage(e.target.value)}
                maxLength={280}
              />
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
