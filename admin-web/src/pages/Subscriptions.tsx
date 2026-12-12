import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { CheckCircle2, Clock, Hourglass, Plus, Search, Snowflake } from 'lucide-react';
import {
  useBusinesses,
  useCreatePlan,
  usePayments,
  usePlans,
  useRenewSubscription,
  useResumeSubscription,
  useSubscriptions,
  useSuspendSubscription,
} from '../data/useAdminData';
import type { Subscription, SubscriptionStatus } from '../types/api';
import { formatBusinessLabel, formatDate, formatMinor, toPlanCode } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import {
  Badge,
  EnhancedPagination,
  ErrorState,
  LoadingRows,
  Modal,
  Notice,
  SortableTable,
  type Column,
} from '../components/ui';
import { useToast } from '../components/Toast';
import { useConfirm } from '../components/ConfirmDialog';
import { FilterPanel, useFilters, type Filter } from '../components/FilterPanel';
import { BulkActionsBar, useBulkSelection, type BulkAction } from '../components/BulkActions';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';
import { ChangePlanModal } from '../components/ChangePlanModal';
import {
  defaultScheduleWindow,
  ScheduleTimePicker,
  validateScheduleWindow,
} from '../components/ScheduleTimePicker';
import { CapabilityGate } from '../components/CapabilityGate';
import { notifyNotificationsUpdated } from '../components/NotificationBell';

const STATUS_TABS = ['ALL', 'PAID', 'TRIAL', 'EXPIRING', 'FROZEN'] as const;
type StatusTab = (typeof STATUS_TABS)[number];
const PAGE_SIZE = 50;

export function Subscriptions(): React.JSX.Element {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const initialStatus = searchParams.get('status')?.toUpperCase() as StatusTab | undefined;
  const validInitial = initialStatus && STATUS_TABS.includes(initialStatus) ? initialStatus : 'ALL';
  const [activeTab, setActiveTab] = useState<StatusTab>(validInitial);

  useEffect(() => {
    const paramStatus = searchParams.get('status')?.toUpperCase() as StatusTab | undefined;
    const nextTab = paramStatus && STATUS_TABS.includes(paramStatus) ? paramStatus : 'ALL';
    setActiveTab((prev) => {
      if (prev !== nextTab) {
        setPageIndex(0);
        setCursorStack([undefined]);
      }
      return nextTab;
    });
  }, [searchParams]);

  const selectTab = (tab: StatusTab) => {
    setActiveTab(tab);
    setPageIndex(0);
    setCursorStack([undefined]);
    if (tab === 'ALL') {
      setSearchParams({}, { replace: true });
    } else {
      setSearchParams({ status: tab }, { replace: true });
    }
  };
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [adding, setAdding] = useState(false);
  const [assignBusinessId, setAssignBusinessId] = useState('');
  const [creatingPreset, setCreatingPreset] = useState(false);
  const [presetId, setPresetId] = useState('');
  const [presetCodeEdited, setPresetCodeEdited] = useState(false);
  const [presetName, setPresetName] = useState('');
  const [presetDesc, setPresetDesc] = useState('');
  const [presetDays, setPresetDays] = useState('30');
  const [presetPriceInr, setPresetPriceInr] = useState('499');
  const [presetDeviceLimit, setPresetDeviceLimit] = useState('2');
  const [presetUserLimit, setPresetUserLimit] = useState('5');
  const [presetVisibility, setPresetVisibility] = useState<'PUBLIC' | 'EXCLUSIVE'>('PUBLIC');
  const [presetUseSchedule, setPresetUseSchedule] = useState(false);
  const [presetStartLocal, setPresetStartLocal] = useState('');
  const [presetEndLocal, setPresetEndLocal] = useState('');
  const [seedingPresets, setSeedingPresets] = useState(false);
  const [viewing, setViewing] = useState<Subscription | null>(null);
  const [changingPlan, setChangingPlan] = useState<Subscription | null>(null);
  const [renewing, setRenewing] = useState<Subscription | null>(null);
  const [extensionDays, setExtensionDays] = useState('30');
  const [renewNote, setRenewNote] = useState('');

  const toast = useToast();
  const confirmAction = useConfirm();
  const currentCursor = cursorStack[pageIndex];

  const subscriptions = useSubscriptions({
    limit: PAGE_SIZE,
    cursor: currentCursor,
    status: activeTab !== 'ALL' ? (activeTab as SubscriptionStatus) : undefined,
  });
  const businesses = useBusinesses({ limit: 100 });
  const payments = usePayments({ limit: 100 });
  const plans = usePlans();
  const createPlan = useCreatePlan();

  const suspendSub = useSuspendSubscription();
  const resumeSub = useResumeSubscription();
  const renewSub = useRenewSubscription();

  const paidNetByBiz = useMemo(() => {
    const map = new Map<string, { minor: number; currency: string }>();
    for (const p of payments.data?.items ?? []) {
      const prev = map.get(p.businessId) ?? { minor: 0, currency: p.currency || 'INR' };
      map.set(p.businessId, {
        minor: prev.minor + p.amountMinor,
        currency: p.currency || prev.currency,
      });
    }
    return map;
  }, [payments.data?.items]);

  const businessMap = useMemo(() => {
    const map = new Map<string, string>();
    for (const b of businesses.data?.items ?? []) {
      map.set(b.id, formatBusinessLabel(b));
    }
    return map;
  }, [businesses.data?.items]);

  const filterConfig: Filter[] = [
    { key: 'search', label: 'Search', type: 'text', placeholder: 'Business name, ID, or plan' },
    { key: 'planId', label: 'Plan', type: 'text', placeholder: 'Filter by plan ID' },
  ];

  const { values: filterValues, setFilter, clearFilters } = useFilters({
    search: '',
    planId: '',
  });

  const items = subscriptions.data?.items ?? [];
  const hasMore = Boolean(subscriptions.data?.hasMore && subscriptions.data?.cursor);

  const filteredSubscriptions = useMemo(() => {
    let result = items;

    const search = String(filterValues.search || '').trim().toLowerCase();
    if (search) {
      result = result.filter((s) => {
        const bizName = (businessMap.get(s.businessId) || '').toLowerCase();
        const planLabel = (s.planName || s.planId || '').toLowerCase();
        return (
          s.businessId.toLowerCase().includes(search) ||
          s.planId.toLowerCase().includes(search) ||
          planLabel.includes(search) ||
          bizName.includes(search)
        );
      });
    }

    const planFilter = String(filterValues.planId || '').trim().toLowerCase();
    if (planFilter) {
      result = result.filter(
        (s) =>
          s.planId.toLowerCase().includes(planFilter) ||
          (s.planName || '').toLowerCase().includes(planFilter),
      );
    }

    return result;
  }, [items, filterValues, businessMap]);

  const {
    selectedIds,
    toggleAll,
    toggleItem,
    isSelected,
    isAllSelected,
    clearSelection,
  } = useBulkSelection<Subscription>((s) => s.businessId);

  const handleToggleAll = () => toggleAll(filteredSubscriptions);

  const handleSuspend = async (businessId: string) => {
    const ok = await confirmAction({
      title: 'Suspend subscription',
      message: 'Suspend this subscription? Business will lose new billing writes immediately (existing data stays intact).',
      confirmLabel: 'Suspend subscription',
      danger: true,
    });
    if (!ok) return;
    try {
      await suspendSub.mutate(businessId);
      toast.success('Subscription suspended');
      subscriptions.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to suspend subscription');
    }
  };

  const handleResume = async (businessId: string) => {
    const ok = await confirmAction({
      title: 'Resume subscription',
      message: 'Resume this subscription for 30 days?',
      confirmLabel: 'Resume 30 days',
    });
    if (!ok) return;
    try {
      await resumeSub.mutate(businessId, 30);
      toast.success('Subscription resumed');
      subscriptions.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to resume subscription');
    }
  };

  const handleRenewSubmit = async () => {
    if (!renewing) return;
    const days = Number(extensionDays);
    if (!Number.isFinite(days) || days <= 0) {
      toast.warning('Extension days must be greater than 0');
      return;
    }
    try {
      await renewSub.mutate(renewing.businessId, {
        extensionDays: days,
        note: renewNote.trim() || undefined,
      });
      toast.success(`Subscription extended by ${days} days`);
      setRenewing(null);
      setRenewNote('');
      subscriptions.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to renew subscription');
    }
  };

  const handleCreatePreset = async (e?: React.FormEvent) => {
    e?.preventDefault();
    const id = presetId
      .trim()
      .toUpperCase()
      .replace(/[^A-Z0-9_-]+/g, '_')
      .replace(/^_+|_+$/g, '');
    if (id.length < 2 || !presetName.trim()) {
      toast.warning('Plan ID (at least 2 letters/numbers) and Plan Name are required');
      return;
    }
    const billingCycleDays = Math.max(1, Number(presetDays) || 30);
    const priceInr = Math.max(0, Number(presetPriceInr) || 0);
    const priceMinor = Math.round(priceInr * 100);
    const scheduleCheck = validateScheduleWindow(presetUseSchedule, presetStartLocal, presetEndLocal);
    if (!scheduleCheck.valid) {
      toast.warning(scheduleCheck.error || 'Invalid Start or End schedule time');
      return;
    }

    try {
      await createPlan.mutate({
        planId: id,
        name: presetName.trim(),
        description: presetDesc.trim() || `${presetName.trim()} (${billingCycleDays} days)`,
        currency: 'INR',
        billingCycleDays,
        priceMinor,
        visibility: presetVisibility,
        exclusiveBusinessIds: [],
        ...(scheduleCheck.startIso && scheduleCheck.endIso
          ? {
              scheduledStartAt: scheduleCheck.startIso,
              scheduledEndAt: scheduleCheck.endIso,
              durationMinutes: scheduleCheck.durationMinutes,
            }
          : {}),
        version: {
          version: 1,
          capabilities: { 'pos.billing': true, 'pos.offline': true },
          limits: {
            businessLimit: 1,
            deviceLimit: Math.max(1, Number(presetDeviceLimit) || 2),
            userLimit: Math.max(1, Number(presetUserLimit) || 5),
          },
          priceMinor,
          priceDisplay: `₹${priceInr.toLocaleString('en-IN')}`,
          billingCycleDays,
          createdAt: new Date().toISOString(),
        },
      });
      toast.success(`Plan preset "${presetName.trim()}" created`);
      setCreatingPreset(false);
      setPresetId('');
      setPresetCodeEdited(false);
      setPresetName('');
      setPresetDesc('');
      notifyNotificationsUpdated();
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to create plan preset');
    }
  };

  const handleSeedDefaultPresets = async () => {
    const existingIds = new Set((plans.data?.plans ?? []).map((p) => p.planId));
    const defaults = [
      { planId: 'MONTHLY', name: 'Monthly Plan', days: 30, priceMinor: 99900, priceDisplay: '₹999', deviceLimit: 2, userLimit: 5 },
      { planId: 'QUARTERLY', name: 'Quarterly Plan', days: 90, priceMinor: 269900, priceDisplay: '₹2,699', deviceLimit: 4, userLimit: 10 },
      { planId: 'YEARLY', name: 'Yearly Plan', days: 365, priceMinor: 999900, priceDisplay: '₹9,999', deviceLimit: 10, userLimit: 25 },
    ].filter((d) => !existingIds.has(d.planId));

    if (defaults.length === 0) {
      toast.info('Default plan presets already exist.');
      return;
    }
    setSeedingPresets(true);
    try {
      for (const preset of defaults) {
        await createPlan.mutate({
          planId: preset.planId,
          name: preset.name,
          description: `${preset.days}-day POS subscription`,
          currency: 'INR',
          billingCycleDays: preset.days,
          priceMinor: preset.priceMinor,
          visibility: 'PUBLIC',
          exclusiveBusinessIds: [],
          version: {
            version: 1,
            capabilities: { 'pos.billing': true, 'pos.offline': true, 'pos.reports': preset.planId !== 'MONTHLY' },
            limits: { businessLimit: 1, deviceLimit: preset.deviceLimit, userLimit: preset.userLimit },
            priceMinor: preset.priceMinor,
            priceDisplay: preset.priceDisplay,
            billingCycleDays: preset.days,
            createdAt: new Date().toISOString(),
          },
        });
      }
      toast.success(`Created ${defaults.length} default plan preset(s)`);
      notifyNotificationsUpdated();
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to seed plan presets');
    } finally {
      setSeedingPresets(false);
    }
  };

  const convertToCSV = (data: Subscription[]): string => {
    const headers = ['Business ID', 'Business Name', 'Plan ID', 'Plan Version', 'Status', 'Start Date', 'End Date'];
    const rows = data.map((s) => [
      s.businessId,
      businessMap.get(s.businessId) || '',
      s.planId,
      String(s.planVersion),
      s.status,
      s.startsAt,
      s.expiresAt,
    ]);
    return [headers, ...rows]
      .map((row) => row.map((cell) => `"${String(cell).replace(/"/g, '""')}"`).join(','))
      .join('\n');
  };

  const bulkActions: BulkAction[] = [
    {
      label: 'Suspend',
      variant: 'secondary',
      confirmMessage: 'Suspend selected active subscriptions?',
      onClick: async (ids) => {
        for (const id of ids) {
          const sub = filteredSubscriptions.find((s) => s.businessId === id);
          if (sub && sub.status !== 'FROZEN') {
            await suspendSub.mutate(id);
          }
        }
        toast.success('Selected subscriptions suspended');
        clearSelection();
        subscriptions.reload();
      },
    },
    {
      label: 'Resume',
      variant: 'primary',
      confirmMessage: 'Resume selected frozen subscriptions for 30 days?',
      onClick: async (ids) => {
        for (const id of ids) {
          const sub = filteredSubscriptions.find((s) => s.businessId === id);
          if (sub && sub.status === 'FROZEN') {
            await resumeSub.mutate(id, 30);
          }
        }
        toast.success('Selected subscriptions resumed');
        clearSelection();
        subscriptions.reload();
      },
    },
    {
      label: 'Export CSV',
      variant: 'secondary',
      onClick: async (ids) => {
        const selected = filteredSubscriptions.filter((s) => ids.includes(s.businessId));
        const csv = convertToCSV(selected);
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'subscriptions-export.csv';
        link.click();
        URL.revokeObjectURL(url);
        toast.success('CSV exported');
      },
    },
  ];

  const columns: Column<Subscription>[] = [
    {
      key: 'businessId',
      label: 'BUSINESS',
      sortable: true,
      render: (s) => (
        <div>
          <button
            className="text-action"
            style={{ fontWeight: 700, padding: 0, textAlign: 'left' }}
            onClick={() => navigate(`/businesses/${s.businessId}`)}
          >
            {businessMap.get(s.businessId) || s.businessId}
          </button>
          <div>
            <small className="muted">{s.businessId}</small>
          </div>
        </div>
      ),
    },
    {
      key: 'planId',
      label: 'PLAN',
      sortable: true,
      render: (s) =>
        s.isUnassignedTrial ? (
          <div>
            <strong>Free Trial</strong>
            <div>
              <small className="muted">No plan assigned ({s.planId})</small>
            </div>
          </div>
        ) : (
          <div>
            <strong>{s.planName || s.planId}</strong>
            <div>
              <small className="muted">{s.planId} · v{s.planVersion}</small>
            </div>
          </div>
        ),
    },
    {
      key: 'status',
      label: 'STATUS & PAYMENT',
      sortable: true,
      render: (s) => {
        const paid = paidNetByBiz.get(s.businessId);
        const hasPaid = (paid?.minor ?? 0) > 0;
        if (s.isUnassignedTrial) {
          return <Badge value="TRIAL" />;
        }
        if (s.status === 'PAID') {
          return hasPaid ? (
            <Badge value="PAID" label={`PAID · ${formatMinor(paid!.minor, paid!.currency)}`} />
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem', alignItems: 'flex-start' }}>
              <Badge value="UNPAID" label="ACTIVE · UNPAID" />
              <small className="muted">Plan assigned · no payment logged</small>
            </div>
          );
        }
        return (
          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.2rem', alignItems: 'flex-start' }}>
            <Badge value={s.status} />
            <small className="muted">
              {hasPaid ? `Paid · ${formatMinor(paid!.minor, paid!.currency)}` : 'Unpaid · plan assigned'}
            </small>
          </div>
        );
      },
    },
    {
      key: 'startsAt',
      label: 'START DATE',
      sortable: true,
      render: (s) => formatDate(new Date(s.startsAt).getTime(), reportingTimeZone),
    },
    {
      key: 'expiresAt',
      label: 'END DATE',
      sortable: true,
      render: (s) => formatDate(new Date(s.expiresAt).getTime(), reportingTimeZone),
    },
    {
      key: 'actions',
      label: 'ACTIONS',
      sortable: false,
      render: (sub) =>
        sub.isUnassignedTrial ? (
          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
            <CapabilityGate capability="sub.assign">
              <button
                className="text-action"
                style={{ fontWeight: 700 }}
                onClick={() => {
                  setAssignBusinessId(sub.businessId);
                  setAdding(true);
                }}
              >
                Assign plan
              </button>
            </CapabilityGate>
            <button className="text-action" onClick={() => navigate(`/businesses/${sub.businessId}`)}>
              Details
            </button>
          </div>
        ) : (
          <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
            <button className="text-action" onClick={() => setViewing(sub)}>
              View
            </button>
            {sub.status !== 'FROZEN' ? (
              <CapabilityGate capability="sub.suspend">
                <button
                  className="text-action text-danger"
                  onClick={() => void handleSuspend(sub.businessId)}
                >
                  Suspend
                </button>
              </CapabilityGate>
            ) : (
              <CapabilityGate capability="sub.resume">
                <button
                  className="text-action text-success"
                  onClick={() => void handleResume(sub.businessId)}
                >
                  Resume
                </button>
              </CapabilityGate>
            )}
            <CapabilityGate capability="sub.assign">
              <button className="text-action" onClick={() => setChangingPlan(sub)}>
                Change plan
              </button>
            </CapabilityGate>
            <CapabilityGate capability="sub.renew">
              <button
                className="text-action"
                onClick={() => {
                  setExtensionDays('30');
                  setRenewNote('');
                  setRenewing(sub);
                }}
              >
                Extend / Renew
              </button>
            </CapabilityGate>
          </div>
        ),
    },
  ];

  const paidCount = items.filter((s) => s.status === 'PAID').length;
  const trialCount = items.filter((s) => s.status === 'TRIAL').length;
  const expiringCount = items.filter((s) => s.status === 'EXPIRING').length;
  const frozenCount = items.filter((s) => s.status === 'FROZEN').length;
  const currentPage = pageIndex + 1;
  const totalPages = hasMore ? currentPage + 1 : currentPage;

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ACCESS & PLANS</div>
          <h1>Subscriptions</h1>
          <p>Assign, suspend, resume, and renew business subscriptions.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-secondary" onClick={() => navigate('/phone-search')}>
            <Search size={14} strokeWidth={2} /> Phone search
          </button>
          <CapabilityGate capability="plan.write">
            <button
              className="button button-secondary"
              onClick={() => {
                setPresetId('');
                setPresetCodeEdited(false);
                setPresetName('');
                setCreatingPreset(true);
              }}
            >
              <Plus size={14} strokeWidth={2.2} /> Create plan preset
            </button>
            <button className="button button-secondary" onClick={() => navigate('/plan-editor')}>
              Plan editor
            </button>
          </CapabilityGate>
          <CapabilityGate capability="sub.assign">
            <button
              className="button button-primary"
              onClick={() => {
                setAssignBusinessId('');
                setAdding(true);
              }}
            >
              <Plus size={14} strokeWidth={2.2} /> Assign subscription
            </button>
          </CapabilityGate>
        </div>
      </div>

      <article className="panel" style={{ marginBottom: 'var(--space-4)', padding: 'var(--space-4)' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '0.5rem' }}>
          <div>
            <strong>Available Plan Presets</strong>{' '}
            <small className="muted">
              Create presets before assigning plans to trial or paid businesses.
            </small>
          </div>
          <CapabilityGate capability="plan.write">
            <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
              {(plans.data?.plans ?? []).length === 0 ? (
                <button
                  className="button button-secondary"
                  onClick={() => void handleSeedDefaultPresets()}
                  disabled={seedingPresets}
                >
                  {seedingPresets ? 'Creating defaults…' : 'Seed default presets'}
                </button>
              ) : null}
              <button
                className="button button-secondary"
                onClick={() => {
                  setPresetId('');
                  setPresetCodeEdited(false);
                  setPresetName('');
                  setCreatingPreset(true);
                }}
              >
                <Plus size={14} strokeWidth={2.2} /> New preset
              </button>
            </div>
          </CapabilityGate>
        </div>
        {(plans.data?.plans ?? []).length > 0 ? (
          <div>
            <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
              {(plans.data?.plans ?? []).map((p) => {
                const matchingSubs = items.filter((s) => !s.isUnassignedTrial && s.planId === p.planId);
                const isSelectedPreset = String(filterValues.planId || '').toUpperCase() === p.planId.toUpperCase();
                return (
                  <button
                    key={p.planId}
                    type="button"
                    data-testid={`plan-preset-chip-${p.planId}`}
                    onClick={() => {
                      if (isSelectedPreset) {
                        setFilter('planId', '');
                      } else {
                        selectTab('ALL');
                        setFilter('planId', p.planId);
                      }
                    }}
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '0.4rem',
                      padding: '0.4rem 0.75rem',
                      borderRadius: '999px',
                      border: isSelectedPreset
                        ? '1px solid var(--color-primary-purple)'
                        : '1px solid var(--color-border)',
                      fontSize: '0.82rem',
                      cursor: 'pointer',
                      background: isSelectedPreset ? 'var(--color-primary-purple-light)' : 'var(--color-canvas)',
                      color: 'var(--color-main-text)',
                    }}
                  >
                    <strong>{p.name}</strong>
                    <span className="muted">
                      ({p.planId} · {p.durationMinutes ? `${p.durationMinutes}m` : `${p.billingCycleDays}d`} · v{p.currentVersion})
                    </span>
                    <Badge value="ACTIVE" label={`${matchingSubs.length} biz`} />
                    {p.visibility === 'EXCLUSIVE' ? <Badge value="EXCLUSIVE" /> : null}
                  </button>
                );
              })}
            </div>
            {String(filterValues.planId || '').trim() ? (
              <div
                style={{
                  marginTop: '0.75rem',
                  padding: '0.65rem 0.85rem',
                  borderRadius: 'var(--radius-md)',
                  border: '1px solid var(--color-border)',
                  backgroundColor: 'var(--color-canvas)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  gap: '0.75rem',
                  flexWrap: 'wrap',
                }}
              >
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <strong>Businesses on {String(filterValues.planId)}:</strong>
                  {filteredSubscriptions.length > 0 ? (
                    filteredSubscriptions.map((sub) => (
                      <button
                        key={sub.businessId}
                        type="button"
                        className="text-action"
                        onClick={() => navigate(`/businesses/${sub.businessId}`)}
                      >
                        {businessMap.get(sub.businessId) || sub.businessId} ({sub.status})
                      </button>
                    ))
                  ) : (
                    <span className="muted">No businesses assigned to this plan preset yet.</span>
                  )}
                </div>
                <button
                  type="button"
                  className="button button-secondary"
                  onClick={() => setFilter('planId', '')}
                >
                  Show all plans
                </button>
              </div>
            ) : null}
          </div>
        ) : (
          <p className="muted" style={{ margin: 0, fontSize: '0.85rem' }}>
            No custom plan presets yet. Click <strong>Seed default presets</strong> or <strong>＋ Create plan preset</strong> above.
          </p>
        )}
      </article>

      {subscriptions.error ? (
        <ErrorState message={subscriptions.error} onRetry={subscriptions.reload} />
      ) : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card" style={{ cursor: 'pointer' }} onClick={() => selectTab('PAID')}>
          <div className="metric-top">
            <span>Paid (Active)</span>
            <span className="metric-icon green"><CheckCircle2 size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : paidCount}</div>
          <div className="metric-foot"><span className="muted">Active paid plans</span></div>
        </article>
        <article className="metric-card" style={{ cursor: 'pointer' }} onClick={() => selectTab('TRIAL')}>
          <div className="metric-top">
            <span>Trial</span>
            <span className="metric-icon blue"><Clock size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : trialCount}</div>
          <div className="metric-foot"><span className="muted">Trial active</span></div>
        </article>
        <article className="metric-card" style={{ cursor: 'pointer' }} onClick={() => selectTab('EXPIRING')}>
          <div className="metric-top">
            <span>Expiring soon</span>
            <span className="metric-icon amber"><Hourglass size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : expiringCount}</div>
          <div className="metric-foot"><span className="muted">Within 3 days</span></div>
        </article>
        <article className="metric-card" style={{ cursor: 'pointer' }} onClick={() => selectTab('FROZEN')}>
          <div className="metric-top">
            <span>Frozen</span>
            <span className="metric-icon purple"><Snowflake size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : frozenCount}</div>
          <div className="metric-foot"><span className="muted">Expired or suspended</span></div>
        </article>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <div className="tab-filters" role="tablist">
            {STATUS_TABS.map((tab) => (
              <button
                key={tab}
                role="tab"
                aria-selected={activeTab === tab}
                className={`filter-tab ${activeTab === tab ? 'active' : ''}`}
                onClick={() => selectTab(tab)}
              >
                {tab}
              </button>
            ))}
          </div>
          <div className="toolbar-actions">
            <FilterPanel
              filters={filterConfig}
              values={filterValues}
              onChange={setFilter}
              onClear={clearFilters}
            />
          </div>
        </div>

        {selectedIds.length > 0 ? (
          <BulkActionsBar
            selectedIds={selectedIds}
            actions={bulkActions}
            onCancel={clearSelection}
          />
        ) : null}

        <div className="table-wrap">
          {subscriptions.loading ? (
            <LoadingRows count={5} />
          ) : subscriptions.error ? (
            <ErrorState message={subscriptions.error} onRetry={subscriptions.reload} />
          ) : (
            <SortableTable
              columns={columns}
              data={filteredSubscriptions}
              keyExtractor={(s) => s.businessId}
              emptyMessage="No subscriptions found."
              selection={{
                selectedIds,
                onToggleAll: handleToggleAll,
                onToggleItem: toggleItem,
                isAllSelected: isAllSelected(filteredSubscriptions),
                isSelected,
              }}
            />
          )}
        </div>

        <EnhancedPagination
          currentPage={currentPage}
          totalPages={totalPages}
          totalItems={pageIndex * PAGE_SIZE + filteredSubscriptions.length}
          itemsPerPage={PAGE_SIZE}
          showPageInput={false}
          onPageChange={(nextPage) => {
            const nextIdx = nextPage - 1;
            if (nextIdx < pageIndex && nextIdx >= 0) {
              setPageIndex(nextIdx);
            } else if (nextIdx > pageIndex && hasMore && subscriptions.data?.cursor) {
              const nextStack = cursorStack.slice(0, pageIndex + 1);
              nextStack.push(subscriptions.data.cursor);
              setCursorStack(nextStack);
              setPageIndex(nextIdx);
            }
          }}
        />
      </article>

      {adding ? (
        <AddSubscriptionModal
          initialBusinessId={assignBusinessId}
          businesses={businesses.data?.items}
          onClose={() => {
            setAdding(false);
            setAssignBusinessId('');
          }}
          onSaved={() => {
            setAdding(false);
            setAssignBusinessId('');
            subscriptions.reload();
          }}
        />
      ) : null}

      {creatingPreset ? (
        <Modal
          title="Create plan preset"
          subtitle="Create a reusable subscription plan preset (also editable in Plan Editor)."
          onClose={() => setCreatingPreset(false)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setCreatingPreset(false)}>
                Cancel
              </button>
              <button
                className="button button-primary"
                onClick={() => void handleCreatePreset()}
                disabled={createPlan.loading}
              >
                {createPlan.loading ? 'Creating…' : 'Create preset'}
              </button>
            </>
          }
        >
          <form onSubmit={(e) => void handleCreatePreset(e)} className="form-grid">
            <div className="form-field">
              <label htmlFor="sub-preset-name">Plan Name <b>*</b></label>
              <input
                id="sub-preset-name"
                value={presetName}
                onChange={(e) => {
                  const next = e.target.value;
                  setPresetName(next);
                  if (!presetCodeEdited) {
                    setPresetId(toPlanCode(next));
                  }
                }}
                placeholder="Pro Monthly"
                required
              />
            </div>
            <div className="form-field">
              <label htmlFor="sub-preset-id">Plan Code <b>*</b></label>
              <input
                id="sub-preset-id"
                value={presetId}
                onChange={(e) => {
                  setPresetCodeEdited(true);
                  setPresetId(e.target.value);
                }}
                placeholder="PRO_MONTHLY"
                required
              />
              <small className="muted">Auto-generated from Plan Name (letters, numbers, _)</small>
            </div>
            <div className="form-field">
              <label htmlFor="sub-preset-days">Billing Cycle (days) <b>*</b></label>
              <input
                id="sub-preset-days"
                type="number"
                min="1"
                value={presetDays}
                onChange={(e) => setPresetDays(e.target.value)}
                required
              />
            </div>
            <div className="form-field">
              <label htmlFor="sub-preset-price">Price (INR) <b>*</b></label>
              <input
                id="sub-preset-price"
                type="number"
                min="0"
                value={presetPriceInr}
                onChange={(e) => setPresetPriceInr(e.target.value)}
                required
              />
            </div>
            <div className="form-field">
              <label htmlFor="sub-preset-devices">Device Limit</label>
              <input
                id="sub-preset-devices"
                type="number"
                min="1"
                value={presetDeviceLimit}
                onChange={(e) => setPresetDeviceLimit(e.target.value)}
              />
            </div>
            <div className="form-field">
              <label htmlFor="sub-preset-users">User Limit</label>
              <input
                id="sub-preset-users"
                type="number"
                min="1"
                value={presetUserLimit}
                onChange={(e) => setPresetUserLimit(e.target.value)}
              />
            </div>
            <div className="form-field">
              <label htmlFor="sub-preset-visibility">Visibility</label>
              <select
                id="sub-preset-visibility"
                value={presetVisibility}
                onChange={(e) => setPresetVisibility(e.target.value as 'PUBLIC' | 'EXCLUSIVE')}
              >
                <option value="PUBLIC">PUBLIC (All businesses)</option>
                <option value="EXCLUSIVE">EXCLUSIVE (Set in Plan Editor)</option>
              </select>
            </div>
            <div className="form-field full">
              <label htmlFor="sub-preset-desc">Description</label>
              <input
                id="sub-preset-desc"
                value={presetDesc}
                onChange={(e) => setPresetDesc(e.target.value)}
                placeholder="Short description shown on plan"
              />
            </div>
            <ScheduleTimePicker
              enabled={presetUseSchedule}
              startLocal={presetStartLocal}
              endLocal={presetEndLocal}
              onToggle={(next) => {
                if (next && (!presetStartLocal || !presetEndLocal)) {
                  const win = defaultScheduleWindow(2);
                  setPresetStartLocal(win.startLocal);
                  setPresetEndLocal(win.endLocal);
                }
                setPresetUseSchedule(next);
              }}
              onChangeStart={setPresetStartLocal}
              onChangeEnd={setPresetEndLocal}
            />
            <div className="form-field full">
              <Notice>
                Need advanced capabilities or exclusive business restrictions? Open <strong>Plan editor</strong> after creating the preset.
              </Notice>
            </div>
          </form>
        </Modal>
      ) : null}

      {viewing ? (
        <Modal
          title="Subscription details"
          subtitle={businessMap.get(viewing.businessId) || viewing.businessId}
          onClose={() => setViewing(null)}
          footer={
            <>
              <button
                className="button button-secondary"
                onClick={() => {
                  const id = viewing.businessId;
                  setViewing(null);
                  navigate(`/businesses/${id}`);
                }}
              >
                Open business
              </button>
              <button className="button button-primary" onClick={() => setViewing(null)}>
                Close
              </button>
            </>
          }
        >
          <div className="form-grid">
            <div className="form-field">
              <label>Business ID</label>
              <code>{viewing.businessId}</code>
            </div>
            <div className="form-field">
              <label>Status</label>
              <span><Badge value={viewing.status} /></span>
            </div>
            <div className="form-field">
              <label>Plan ID</label>
              <strong>{viewing.planId}</strong>
            </div>
            <div className="form-field">
              <label>Plan Version</label>
              <span>v{viewing.planVersion}</span>
            </div>
            <div className="form-field">
              <label>Start Date</label>
              <span>{formatDate(new Date(viewing.startsAt).getTime(), reportingTimeZone)}</span>
            </div>
            <div className="form-field">
              <label>End Date</label>
              <span>{formatDate(new Date(viewing.expiresAt).getTime(), reportingTimeZone)}</span>
            </div>
            {viewing.trialEndsAt ? (
              <div className="form-field">
                <label>Trial Ends At</label>
                <span>{formatDate(new Date(viewing.trialEndsAt).getTime(), reportingTimeZone)}</span>
              </div>
            ) : null}
            <div className="form-field">
              <label>Created At</label>
              <span>{formatDate(new Date(viewing.createdAt).getTime(), reportingTimeZone)}</span>
            </div>
          </div>
        </Modal>
      ) : null}

      {changingPlan ? (
        <ChangePlanModal
          subscription={changingPlan}
          businessName={businessMap.get(changingPlan.businessId)}
          onClose={() => setChangingPlan(null)}
          onSaved={() => {
            setChangingPlan(null);
            subscriptions.reload();
          }}
        />
      ) : null}

      {renewing ? (
        <Modal
          title="Manual renewal"
          subtitle={`Extend subscription for ${businessMap.get(renewing.businessId) || renewing.businessId}`}
          onClose={() => setRenewing(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setRenewing(null)}>
                Cancel
              </button>
              <button
                className="button button-primary"
                onClick={() => void handleRenewSubmit()}
                disabled={renewSub.loading}
              >
                {renewSub.loading ? 'Renewing…' : 'Renew subscription'}
              </button>
            </>
          }
        >
          <div className="form-grid">
            <div className="form-field">
              <label>Current Plan</label>
              <span>{renewing.planId} v{renewing.planVersion}</span>
            </div>
            <div className="form-field">
              <label>Current Status</label>
              <span><Badge value={renewing.status} /></span>
            </div>
            <div className="form-field full">
              <label>Current Expiry</label>
              <span>{formatDate(new Date(renewing.expiresAt).getTime(), reportingTimeZone)}</span>
            </div>
            <div className="form-field full">
              <label htmlFor="renew-extension-days">
                Extension Days <b>*</b>
              </label>
              <input
                id="renew-extension-days"
                type="number"
                min="1"
                value={extensionDays}
                onChange={(e) => setExtensionDays(e.target.value)}
              />
            </div>
            <div className="form-field full">
              <label htmlFor="renew-note">Note (optional)</label>
              <input
                id="renew-note"
                value={renewNote}
                onChange={(e) => setRenewNote(e.target.value)}
                placeholder="Reason for manual renewal"
              />
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
