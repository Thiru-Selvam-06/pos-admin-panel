import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  useBusinesses,
  useRenewSubscription,
  useResumeSubscription,
  useSubscriptions,
  useSuspendSubscription,
} from '../data/useAdminData';
import type { Subscription, SubscriptionStatus } from '../types/api';
import { formatBusinessLabel, formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import {
  Badge,
  EnhancedPagination,
  ErrorState,
  LoadingRows,
  Modal,
  SortableTable,
  type Column,
} from '../components/ui';
import { useToast } from '../components/Toast';
import { FilterPanel, useFilters, type Filter } from '../components/FilterPanel';
import { BulkActionsBar, useBulkSelection, type BulkAction } from '../components/BulkActions';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';
import { ChangePlanModal } from '../components/ChangePlanModal';
import { CapabilityGate } from '../components/CapabilityGate';

const STATUS_TABS = ['ALL', 'PAID', 'TRIAL', 'EXPIRING', 'FROZEN'] as const;
type StatusTab = (typeof STATUS_TABS)[number];
const PAGE_SIZE = 50;

export function Subscriptions(): React.JSX.Element {
  const navigate = useNavigate();
  const [activeTab, setActiveTab] = useState<StatusTab>('ALL');
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [adding, setAdding] = useState(false);
  const [viewing, setViewing] = useState<Subscription | null>(null);
  const [changingPlan, setChangingPlan] = useState<Subscription | null>(null);
  const [renewing, setRenewing] = useState<Subscription | null>(null);
  const [extensionDays, setExtensionDays] = useState('30');
  const [renewNote, setRenewNote] = useState('');

  const toast = useToast();
  const currentCursor = cursorStack[pageIndex];

  const subscriptions = useSubscriptions({
    limit: PAGE_SIZE,
    cursor: currentCursor,
    status: activeTab !== 'ALL' ? (activeTab as SubscriptionStatus) : undefined,
  });
  const businesses = useBusinesses({ limit: 100 });

  const suspendSub = useSuspendSubscription();
  const resumeSub = useResumeSubscription();
  const renewSub = useRenewSubscription();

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
        return (
          s.businessId.toLowerCase().includes(search) ||
          s.planId.toLowerCase().includes(search) ||
          bizName.includes(search)
        );
      });
    }

    const planFilter = String(filterValues.planId || '').trim().toLowerCase();
    if (planFilter) {
      result = result.filter((s) => s.planId.toLowerCase().includes(planFilter));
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
    if (!confirm('Suspend subscription? Business will lose POS access immediately.')) return;
    try {
      await suspendSub.mutate(businessId);
      toast.success('Subscription suspended');
      subscriptions.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to suspend subscription');
    }
  };

  const handleResume = async (businessId: string) => {
    if (!confirm('Resume subscription for 30 days?')) return;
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
      render: (s) => (
        <span>
          <strong>{s.planId}</strong> <small className="muted">v{s.planVersion}</small>
        </span>
      ),
    },
    {
      key: 'status',
      label: 'STATUS',
      sortable: true,
      render: (s) => <Badge value={s.status} />,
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
      render: (sub) => (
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
            ⌕ Phone search
          </button>
          <CapabilityGate capability="sub.assign">
            <button className="button button-primary" onClick={() => setAdding(true)}>
              ＋ Assign subscription
            </button>
          </CapabilityGate>
        </div>
      </div>

      {subscriptions.error ? (
        <ErrorState message={subscriptions.error} onRetry={subscriptions.reload} />
      ) : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card">
          <div className="metric-top">
            <span>Paid (Active)</span>
            <span className="metric-icon green">✓</span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : paidCount}</div>
          <div className="metric-foot"><span className="muted">Active paid plans</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top">
            <span>Trial</span>
            <span className="metric-icon blue">◷</span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : trialCount}</div>
          <div className="metric-foot"><span className="muted">Trial active</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top">
            <span>Expiring soon</span>
            <span className="metric-icon amber">⌛</span>
          </div>
          <div className="metric-value">{subscriptions.loading ? '—' : expiringCount}</div>
          <div className="metric-foot"><span className="muted">Within 7 days</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top">
            <span>Frozen</span>
            <span className="metric-icon purple">◎</span>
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
                onClick={() => {
                  setActiveTab(tab);
                  setPageIndex(0);
                  setCursorStack([undefined]);
                }}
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
          businesses={businesses.data?.items}
          onClose={() => setAdding(false)}
          onSaved={() => {
            setAdding(false);
            subscriptions.reload();
          }}
        />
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
