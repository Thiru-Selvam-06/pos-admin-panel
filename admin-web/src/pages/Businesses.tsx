import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { AlertTriangle, Plus, Search } from 'lucide-react';
import {
  useBusinesses,
  usePayments,
  useRecoverBusiness,
  useResumeBusiness,
  useSubscriptions,
  useSuspendBusiness,
  useTerminateBusiness,
} from '../data/useAdminData';
import { useAuth } from '../auth/AuthProvider';
import type { Business, BusinessStatus, Subscription } from '../types/api';
import { formatBusinessName, formatDate, formatMinor } from '../lib/format';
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
import { useConfirm } from '../components/ConfirmDialog';
import { useFilters } from '../components/FilterPanel';
import { BulkActionsBar, useBulkSelection, type BulkAction } from '../components/BulkActions';
import { CreateBusinessModal } from '../components/CreateBusinessModal';
import { EditBusinessModal, TransferBusinessModal } from '../components/BusinessActionModals';
import { CapabilityGate } from '../components/CapabilityGate';

const PAGE_SIZE = 50;

const BUSINESS_STATUS_TABS = [
  { value: 'ALL', label: 'All' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'SUSPENDED', label: 'Suspended' },
  { value: 'ARCHIVED', label: 'Archived' },
  { value: 'TRASH', label: 'Trash' },
] as const;

function computeBusinessRowConnection(
  biz: Business,
  sub: Subscription | undefined,
): { badge: 'CONNECTED' | 'DEGRADED' | 'DISCONNECTED' | 'BLOCKED'; detail: string } {
  if (biz.status !== 'ACTIVE') {
    return { badge: 'DISCONNECTED', detail: `Workspace ${biz.status}` };
  }
  if (sub?.status === 'FROZEN') {
    return { badge: 'BLOCKED', detail: 'Subscription FROZEN (Read-only)' };
  }
  if (!biz.ownerUid && !biz.accountId) {
    return { badge: 'DISCONNECTED', detail: 'Missing Cloud UID / account' };
  }

  const lacks: string[] = [];
  if (!biz.lastClientSync?.at) {
    lacks.push('No app sync yet');
  } else {
    const ageHours = Math.round(
      (Date.now() - new Date(biz.lastClientSync.at).getTime()) / 3_600_000,
    );
    if (Number.isFinite(ageHours) && ageHours > 72) {
      lacks.push(`Sync stale (${Math.floor(ageHours / 24)}d)`);
    }
  }
  if (sub?.status === 'EXPIRING') {
    lacks.push('Plan expiring');
  } else if (!sub || sub.isUnassignedTrial) {
    lacks.push('No plan assigned');
  }
  if (!biz.phone) {
    lacks.push('Missing phone');
  }

  if (lacks.length > 0) {
    return { badge: 'DEGRADED', detail: lacks.slice(0, 2).join(' · ') };
  }

  return { badge: 'CONNECTED', detail: 'All systems connected' };
}

export function Businesses(): React.JSX.Element {
  const navigate = useNavigate();
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Business | null>(null);
  const [transferring, setTransferring] = useState<Business | null>(null);
  const [terminating, setTerminating] = useState<Business | null>(null);
  const [terminateConfirmText, setTerminateConfirmText] = useState('');

  const { admin } = useAuth();
  const toast = useToast();
  const confirmAction = useConfirm();
  const suspendBiz = useSuspendBusiness();
  const resumeBiz = useResumeBusiness();
  const recoverBiz = useRecoverBusiness();
  const terminateBiz = useTerminateBusiness();

  const { values: filterValues, setFilter, clearFilters } = useFilters({
    search: '',
    status: 'ALL',
  });

  const activeStatus =
    filterValues.status && filterValues.status !== 'ALL'
      ? (filterValues.status as BusinessStatus)
      : undefined;

  const currentCursor = cursorStack[pageIndex];
  const businesses = useBusinesses({
    limit: PAGE_SIZE,
    cursor: currentCursor,
    status: activeStatus,
  });
  const subscriptions = useSubscriptions({ limit: 100 });
  const payments = usePayments({ limit: 100 });

  const subscriptionMap = useMemo(() => {
    const map = new Map<string, Subscription>();
    for (const sub of subscriptions.data?.items ?? []) {
      map.set(sub.businessId, sub);
    }
    return map;
  }, [subscriptions.data?.items]);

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

  const items = businesses.data?.items ?? [];
  const hasMore = Boolean(businesses.data?.hasMore && businesses.data?.cursor);

  const filteredItems = useMemo(() => {
    const query = String(filterValues.search || '').trim().toLowerCase();
    if (!query) return items;
    return items.filter(
      (biz) =>
        formatBusinessName(biz).toLowerCase().includes(query) ||
        (biz.name || '').toLowerCase().includes(query) ||
        (biz.displayName || '').toLowerCase().includes(query) ||
        (biz.phone || '').toLowerCase().includes(query) ||
        (biz.ownerEmail || '').toLowerCase().includes(query) ||
        biz.id.toLowerCase().includes(query),
    );
  }, [items, filterValues.search]);

  const {
    selectedIds,
    toggleAll,
    toggleItem,
    isSelected,
    isAllSelected,
    clearSelection,
  } = useBulkSelection<Business>((b) => b.id);

  const handleToggleAll = () => toggleAll(filteredItems);

  const handleFilterChange = (key: string, value: unknown) => {
    if (key === 'status') {
      setPageIndex(0);
      setCursorStack([undefined]);
    }
    setFilter(key, value);
  };

  const handleClearFilters = () => {
    setPageIndex(0);
    setCursorStack([undefined]);
    clearFilters();
  };

  const handleSuspend = async (biz: Business) => {
    const ok = await confirmAction({
      title: 'Block / Suspend business',
      message: `Block POS access for "${formatBusinessName(biz)}"?\n\nAll business, subscription, payment, and device records stay safely preserved. You can unblock anytime.`,
      confirmLabel: 'Block access',
      danger: true,
    });
    if (!ok) return;
    try {
      await suspendBiz.mutate(biz.id);
      toast.success('Business blocked / suspended (records preserved)');
      businesses.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to block business');
    }
  };

  const handleResume = async (biz: Business) => {
    const ok = await confirmAction({
      title: 'Unblock / Resume business',
      message: `Restore POS access for "${formatBusinessName(biz)}"?`,
      confirmLabel: 'Unblock access',
    });
    if (!ok) return;
    try {
      await resumeBiz.mutate(biz.id);
      toast.success('Business unblocked / resumed');
      businesses.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to unblock business');
    }
  };

  const handleUnarchive = async (biz: Business) => {
    const ok = await confirmAction({
      title: 'Unarchive business',
      message: `Unarchive "${formatBusinessName(biz)}"? It will move to Suspended so you can review or click Unblock to restore POS access.`,
      confirmLabel: 'Unarchive business',
    });
    if (!ok) return;
    try {
      await recoverBiz.mutate(biz.id, 'unarchive');
      toast.success('Business unarchived (moved to Suspended — click Unblock to reactivate)');
      businesses.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to unarchive business');
    }
  };

  const handleRestoreFromTrash = async (biz: Business) => {
    const ok = await confirmAction({
      title: 'Restore business from Trash',
      message: `Restore "${formatBusinessName(biz)}" back to its previous status before it was moved to Trash?`,
      confirmLabel: 'Restore business',
    });
    if (!ok) return;
    try {
      await recoverBiz.mutate(biz.id, 'restore');
      toast.success('Business restored from Trash');
      businesses.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to restore business');
    }
  };

  const handleConfirmTerminate = async () => {
    if (!terminating || terminateConfirmText.trim().toUpperCase() !== 'DELETE') return;
    try {
      await terminateBiz.mutate(terminating.id, { force: true });
      toast.success(`"${formatBusinessName(terminating)}" permanently deleted.`);
      setTerminating(null);
      setTerminateConfirmText('');
      businesses.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to permanently delete business');
    }
  };

  const convertToCSV = (data: Business[]): string => {
    const headers = ['ID', 'Name', 'Phone', 'Owner Email', 'Status', 'Account ID', 'Created At'];
    const rows = data.map((biz) => [
      biz.id,
      formatBusinessName(biz),
      biz.phone ?? '',
      biz.ownerEmail ?? '',
      biz.status,
      biz.accountId ?? '',
      biz.createdAt,
    ]);
    return [headers, ...rows]
      .map((row) => row.map((cell) => `"${String(cell).replace(/"/g, '""')}"`).join(','))
      .join('\n');
  };

  const bulkActions: BulkAction[] = [
    {
      label: 'Suspend',
      variant: 'secondary',
      confirmMessage: 'Suspend selected active businesses?',
      onClick: async (ids) => {
        for (const id of ids) {
          const biz = filteredItems.find((b) => b.id === id);
          if (biz && biz.status === 'ACTIVE') {
            await suspendBiz.mutate(id);
          }
        }
        toast.success('Selected businesses suspended');
        clearSelection();
        businesses.reload();
      },
    },
    {
      label: 'Export CSV',
      variant: 'secondary',
      onClick: async (ids) => {
        const selected = filteredItems.filter((b) => ids.includes(b.id));
        const csv = convertToCSV(selected);
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'businesses-export.csv';
        link.click();
        URL.revokeObjectURL(url);
        toast.success('CSV exported');
      },
    },
  ];

  const columns: Column<Business>[] = [
    {
      key: 'name',
      label: 'NAME',
      sortable: true,
      render: (biz) => (
        <div>
          <button
            className="text-action"
            style={{ fontWeight: 700, padding: 0, textAlign: 'left' }}
            onClick={() => navigate(`/businesses/${biz.id}`)}
            data-testid="business-name"
          >
            {formatBusinessName(biz)}
          </button>
          <div>
            <small className="muted">{biz.id}</small>
          </div>
        </div>
      ),
    },
    {
      key: 'ownerEmail',
      label: 'CONTACT',
      sortable: true,
      render: (biz) => (
        <div data-testid="business-owner" className="pos-contact-stack">
          {biz.phone ? (
            <div className="pos-phone-line">{biz.phone}</div>
          ) : null}
          {biz.ownerEmail ? (
            <div className="pos-email-line">{biz.ownerEmail}</div>
          ) : null}
          {!biz.phone && !biz.ownerEmail ? <div>—</div> : null}
        </div>
      ),
    },
    {
      key: 'status',
      label: 'STATUS',
      sortable: true,
      render: (biz) => <Badge value={biz.trash ? 'In Trash' : biz.status} />,
    },
    {
      key: 'connection',
      label: 'CONNECTION & OPS',
      sortable: false,
      render: (biz) => {
        const sub = subscriptionMap.get(biz.id);
        const conn = computeBusinessRowConnection(biz, sub);
        return (
          <button
            type="button"
            className="text-action"
            style={{ padding: 0, textAlign: 'left', display: 'flex', flexDirection: 'column', gap: '0.2rem', alignItems: 'flex-start' }}
            onClick={() => navigate(`/businesses/${biz.id}#diagnostics`)}
            title="Inspect Backend, Cloud & Operations diagnostics"
          >
            <Badge
              value={conn.badge}
              label={
                conn.badge === 'DEGRADED'
                  ? 'Needs Attention'
                  : conn.badge === 'CONNECTED'
                    ? 'Connected'
                    : conn.badge === 'BLOCKED'
                      ? 'Blocked'
                      : 'Disconnected'
              }
            />
            <small className="muted">{conn.detail}</small>
          </button>
        );
      },
    },
    {
      key: 'planTier',
      label: 'PLAN / TRIAL',
      sortable: false,
      render: (biz) => {
        const sub = subscriptionMap.get(biz.id);
        const paid = paidNetByBiz.get(biz.id);
        const hasPaid = (paid?.minor ?? 0) > 0;
        if (sub && !sub.isUnassignedTrial) {
          return (
            <div>
              <strong>{sub.planName || sub.planId}</strong>
              <div style={{ marginTop: '0.2rem' }}>
                {sub.status === 'PAID' ? (
                  hasPaid ? (
                    <Badge value="PAID" label={`PAID · ${formatMinor(paid!.minor, paid!.currency)}`} />
                  ) : (
                    <Badge value="UNPAID" label="ACTIVE · UNPAID" />
                  )
                ) : (
                  <Badge value={sub.status} />
                )}
              </div>
            </div>
          );
        }
        return (
          <div>
            <Badge value="TRIAL" label="TRIAL" />
            <div>
              <small className="muted">No plan ({biz.planTier || 'FREE'})</small>
            </div>
          </div>
        );
      },
    },
    {
      key: 'createdAt',
      label: 'CREATED AT',
      sortable: true,
      render: (biz) => formatDate(new Date(biz.createdAt).getTime(), reportingTimeZone),
    },
    {
      key: 'actions',
      label: 'ACTIONS',
      sortable: false,
      render: (biz) => (
        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          <button className="text-action" onClick={() => navigate(`/businesses/${biz.id}`)}>
            Details
          </button>
          <CapabilityGate capability="biz.edit">
            <button className="text-action" onClick={() => setEditing(biz)}>
              Edit
            </button>
          </CapabilityGate>
          {biz.trash ? (
            admin?.role === 'SUPER_ADMIN' && !biz.trash.purgingAt ? (
              <CapabilityGate capability="biz.resume">
                <button
                  type="button"
                  className="text-action text-success"
                  onClick={() => void handleRestoreFromTrash(biz)}
                >
                  Restore
                </button>
              </CapabilityGate>
            ) : null
          ) : biz.status === 'ARCHIVED' ? (
            <CapabilityGate capability="biz.resume">
              <button
                type="button"
                className="text-action text-success"
                onClick={() => void handleUnarchive(biz)}
              >
                Unarchive
              </button>
            </CapabilityGate>
          ) : biz.status === 'ACTIVE' ? (
            <CapabilityGate capability="biz.suspend">
              <button type="button" className="text-action text-danger" onClick={() => void handleSuspend(biz)}>
                Block
              </button>
            </CapabilityGate>
          ) : biz.status === 'SUSPENDED' ? (
            <CapabilityGate capability="biz.resume">
              <button type="button" className="text-action text-success" onClick={() => void handleResume(biz)}>
                Unblock
              </button>
            </CapabilityGate>
          ) : null}
          <CapabilityGate capability="biz.transfer">
            <button className="text-action" onClick={() => setTransferring(biz)}>
              Transfer
            </button>
          </CapabilityGate>
          {(biz.status === 'ARCHIVED' || Boolean(biz.trash)) && admin?.role === 'SUPER_ADMIN' ? (
            <CapabilityGate capability="biz.suspend">
              <button
                type="button"
                className="text-action text-danger"
                onClick={() => {
                  setTerminateConfirmText('');
                  setTerminating(biz);
                }}
              >
                Delete permanently
              </button>
            </CapabilityGate>
          ) : null}
        </div>
      ),
    },
  ];

  const currentPage = pageIndex + 1;
  const totalPages = hasMore ? currentPage + 1 : currentPage;

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CUSTOMER MANAGEMENT</div>
          <h1>Businesses</h1>
          <p>Manage merchant businesses, ownership, and linked POS accounts.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability="biz.create">
            <button
              className="button button-primary"
              onClick={() => setCreating(true)}
              data-testid="create-business-button"
            >
              <Plus size={14} strokeWidth={2.2} /> Create business
            </button>
          </CapabilityGate>
        </div>
      </div>

      {businesses.error ? <ErrorState message={businesses.error} onRetry={businesses.reload} /> : null}

      <div className="summary-strip">
        <div>
          <span>Showing</span>
          <strong>{businesses.loading ? '—' : filteredItems.length}</strong>
        </div>
        <div>
          <span>Active</span>
          <strong>
            {businesses.loading ? '—' : filteredItems.filter((b) => b.status === 'ACTIVE').length}
          </strong>
        </div>
        <div>
          <span>Suspended</span>
          <strong>
            {businesses.loading
              ? '—'
              : filteredItems.filter((b) => b.status === 'SUSPENDED').length}
          </strong>
        </div>
        <div>
          <span>{filterValues.status === 'TRASH' ? 'In Trash' : 'Archived'}</span>
          <strong>
            {businesses.loading
              ? '—'
              : filterValues.status === 'TRASH'
                ? filteredItems.length
                : filteredItems.filter((b) => b.status === 'ARCHIVED' && !b.trash).length}
          </strong>
        </div>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar" style={{ flexWrap: 'wrap', gap: '0.75rem' }}>
          <div className="tab-filters" role="tablist" aria-label="Business status views">
            {BUSINESS_STATUS_TABS.map((tab) => {
              const currentStatus = String(filterValues.status || 'ALL');
              const isActive = currentStatus === tab.value;
              return (
                <button
                  key={tab.value}
                  type="button"
                  role="tab"
                  aria-selected={isActive}
                  className={`filter-tab ${isActive ? 'active' : ''}`}
                  onClick={() => handleFilterChange('status', tab.value)}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>
          <div className="toolbar-actions" style={{ justifyContent: 'space-between', flexWrap: 'wrap' }}>
            <div className="search-box" style={{ minWidth: '240px', maxWidth: '420px' }}>
              <span><Search size={14} strokeWidth={2} /></span>
              <input
                type="text"
                value={String(filterValues.search || '')}
                onChange={(e) => handleFilterChange('search', e.target.value)}
                placeholder="Search by business name, phone, email, or ID"
                aria-label="Search businesses"
              />
            </div>
            {String(filterValues.search || '').trim() || String(filterValues.status || 'ALL') !== 'ALL' ? (
              <button
                type="button"
                className="button button-secondary"
                onClick={handleClearFilters}
              >
                Reset view
              </button>
            ) : null}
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
          {businesses.loading ? (
            <LoadingRows count={5} />
          ) : businesses.error ? (
            <ErrorState message={businesses.error} onRetry={businesses.reload} />
          ) : (
            <SortableTable
              columns={columns}
              data={filteredItems}
              keyExtractor={(biz) => biz.id}
              emptyMessage="No businesses match the current filter."
              selection={{
                selectedIds,
                onToggleAll: handleToggleAll,
                onToggleItem: toggleItem,
                isAllSelected: isAllSelected(filteredItems),
                isSelected,
              }}
            />
          )}
        </div>

        <EnhancedPagination
          currentPage={currentPage}
          totalPages={totalPages}
          totalItems={pageIndex * PAGE_SIZE + filteredItems.length}
          itemsPerPage={PAGE_SIZE}
          showPageInput={false}
          onPageChange={(nextPage) => {
            const nextIdx = nextPage - 1;
            if (nextIdx < pageIndex && nextIdx >= 0) {
              setPageIndex(nextIdx);
            } else if (nextIdx > pageIndex && hasMore && businesses.data?.cursor) {
              const nextStack = cursorStack.slice(0, pageIndex + 1);
              nextStack.push(businesses.data.cursor);
              setCursorStack(nextStack);
              setPageIndex(nextIdx);
            }
          }}
        />
      </article>

      {creating ? (
        <CreateBusinessModal
          onClose={() => setCreating(false)}
          onCreated={() => {
            setCreating(false);
            setPageIndex(0);
            setCursorStack([undefined]);
            businesses.reload();
          }}
        />
      ) : null}

      {editing ? (
        <EditBusinessModal
          business={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            businesses.reload();
          }}
        />
      ) : null}

      {transferring ? (
        <TransferBusinessModal
          business={transferring}
          onClose={() => setTransferring(null)}
          onTransferred={() => {
            setTransferring(null);
            businesses.reload();
          }}
        />
      ) : null}

      {terminating ? (
        <Modal
          title="Permanently delete business"
          subtitle={`Complete removal for ${formatBusinessName(terminating)} (${terminating.id})`}
          onClose={() => setTerminating(null)}
          footer={
            <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => setTerminating(null)}
                disabled={terminateBiz.loading}
              >
                Cancel
              </button>
              <button
                type="button"
                className="button button-danger"
                onClick={() => void handleConfirmTerminate()}
                disabled={terminateBiz.loading || terminateConfirmText.trim().toUpperCase() !== 'DELETE'}
              >
                {terminateBiz.loading ? 'Deleting…' : 'Delete permanently'}
              </button>
            </div>
          }
        >
          <div style={{ display: 'grid', gap: '1rem' }}>
            <div className="notice">
              <span><AlertTriangle size={14} strokeWidth={2} /></span>
              <div>
                This permanently deletes this business, its members, devices, subscriptions, payments, and error logs from Firestore. Shared Firebase Auth logins are kept separate.
              </div>
            </div>
            <div className="form-field">
              <label htmlFor="businesses-confirm-terminate-input">
                Type <code>DELETE</code> to confirm <b>*</b>
              </label>
              <input
                id="businesses-confirm-terminate-input"
                value={terminateConfirmText}
                onChange={(e) => setTerminateConfirmText(e.target.value)}
                placeholder="DELETE"
              />
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
