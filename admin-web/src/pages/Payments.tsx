import { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, IndianRupee, Plus, RotateCcw } from 'lucide-react';
import { useBusinesses, usePayments, useReversePayment } from '../data/useAdminData';
import type { Payment } from '../types/api';
import { formatBusinessLabel, formatDate, formatMinor } from '../lib/format';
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
import { CapabilityGate } from '../components/CapabilityGate';
import { useToast } from '../components/Toast';
import { FilterPanel, useFilters, type Filter } from '../components/FilterPanel';
import { BulkActionsBar, useBulkSelection, type BulkAction } from '../components/BulkActions';
import { RecordPaymentModal } from '../components/RecordPaymentModal';

const PAGE_SIZE = 50;

function extractMethod(note?: string): string {
  if (!note) return '—';
  const match = note.match(/Method:\s*([A-Z_]+)/i);
  return match ? match[1].toUpperCase() : '—';
}

export function Payments(): React.JSX.Element {
  const navigate = useNavigate();
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [recording, setRecording] = useState(false);
  const [reversing, setReversing] = useState<Payment | null>(null);
  const [reverseReason, setReverseReason] = useState('');

  const toast = useToast();
  const reversePayment = useReversePayment();
  const businesses = useBusinesses({ limit: 100 });

  const filterConfig: Filter[] = [
    { key: 'search', label: 'Search', type: 'text', placeholder: 'Payment ID, business, or note' },
    {
      key: 'status',
      label: 'Status',
      type: 'select',
      options: [
        { value: 'ALL', label: 'All statuses' },
        { value: 'COMPLETED', label: 'COMPLETED' },
        { value: 'REVERSED', label: 'REVERSED' },
      ],
    },
    {
      key: 'currency',
      label: 'Currency',
      type: 'select',
      options: [
        { value: 'ALL', label: 'All currencies' },
        { value: 'INR', label: 'INR' },
        { value: 'USD', label: 'USD' },
        { value: 'EUR', label: 'EUR' },
        { value: 'GBP', label: 'GBP' },
      ],
    },
  ];

  const { values: filterValues, setFilter, clearFilters } = useFilters({
    search: '',
    status: 'ALL',
    currency: 'ALL',
  });

  const currentCursor = cursorStack[pageIndex];
  const payments = usePayments({
    limit: PAGE_SIZE,
    cursor: currentCursor,
    currency: filterValues.currency !== 'ALL' ? String(filterValues.currency) : undefined,
  });

  const businessMap = useMemo(() => {
    const map = new Map<string, string>();
    for (const b of businesses.data?.items ?? []) {
      map.set(b.id, formatBusinessLabel(b));
    }
    return map;
  }, [businesses.data?.items]);

  const items = payments.data?.items ?? [];
  const hasMore = Boolean(payments.data?.hasMore && payments.data?.cursor);

  const reversedPaymentIds = useMemo(() => {
    const ids = new Set<string>();
    for (const p of items) {
      if (p.reversalOf) ids.add(p.reversalOf);
    }
    return ids;
  }, [items]);

  const getPaymentStatus = (p: Payment): 'COMPLETED' | 'REVERSED' =>
    p.isReversal || reversedPaymentIds.has(p.id) ? 'REVERSED' : 'COMPLETED';

  const filteredItems = useMemo(() => {
    let result = items;

    const search = String(filterValues.search || '').trim().toLowerCase();
    if (search) {
      result = result.filter((p) => {
        const bizName = (businessMap.get(p.businessId) || '').toLowerCase();
        return (
          p.id.toLowerCase().includes(search) ||
          p.businessId.toLowerCase().includes(search) ||
          bizName.includes(search) ||
          (p.note ?? '').toLowerCase().includes(search)
        );
      });
    }

    if (filterValues.status && filterValues.status !== 'ALL') {
      result = result.filter((p) => getPaymentStatus(p) === filterValues.status);
    }

    return result;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [items, filterValues, businessMap, reversedPaymentIds]);

  const {
    selectedIds,
    toggleAll,
    toggleItem,
    isSelected,
    isAllSelected,
    clearSelection,
  } = useBulkSelection<Payment>((p) => p.id);

  const handleToggleAll = () => toggleAll(filteredItems);

  const handleFilterChange = (key: string, value: unknown) => {
    if (key === 'currency') {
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

  const handleReverseSubmit = async () => {
    if (!reversing) return;
    const trimmedReason = reverseReason.trim();
    if (!trimmedReason) {
      toast.warning('Please enter a reason for reversing this payment.');
      return;
    }
    try {
      await reversePayment.mutate(reversing.id, trimmedReason);
      toast.success('Payment reversed');
      setReversing(null);
      setReverseReason('');
      payments.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to reverse payment');
    }
  };

  const convertToCSV = (data: Payment[]): string => {
    const headers = ['Payment ID', 'Business ID', 'Business Name', 'Amount Minor', 'Currency', 'Method', 'Status', 'Paid At', 'Note'];
    const rows = data.map((p) => [
      p.id,
      p.businessId,
      businessMap.get(p.businessId) || '',
      String(p.amountMinor),
      p.currency,
      extractMethod(p.note),
      getPaymentStatus(p),
      p.paidAt,
      p.note ?? '',
    ]);
    return [headers, ...rows]
      .map((row) => row.map((cell) => `"${String(cell).replace(/"/g, '""')}"`).join(','))
      .join('\n');
  };

  const bulkActions: BulkAction[] = [
    {
      label: 'Export CSV',
      variant: 'secondary',
      onClick: async (ids) => {
        const selected = filteredItems.filter((p) => ids.includes(p.id));
        const csv = convertToCSV(selected);
        const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = 'payments-export.csv';
        link.click();
        URL.revokeObjectURL(url);
        toast.success('CSV exported');
      },
    },
  ];

  const columns: Column<Payment>[] = [
    {
      key: 'businessId',
      label: 'BUSINESS',
      sortable: true,
      render: (row) => (
        <div>
          <button
            className="text-action"
            style={{ fontWeight: 700, padding: 0, textAlign: 'left' }}
            onClick={() => navigate(`/businesses/${row.businessId}`)}
          >
            {businessMap.get(row.businessId) || row.businessId}
          </button>
          <div>
            <small className="muted">{row.id}</small>
          </div>
        </div>
      ),
    },
    {
      key: 'amountMinor',
      label: 'AMOUNT',
      sortable: true,
      render: (row) => <strong>{formatMinor(row.amountMinor, row.currency)}</strong>,
    },
    {
      key: 'currency',
      label: 'CURRENCY',
      sortable: true,
    },
    {
      key: 'note',
      label: 'METHOD / NOTE',
      sortable: false,
      render: (row) => (
        <div>
          <Badge value={extractMethod(row.note)} />
          {row.note ? (
            <div>
              <small className="muted">{row.note}</small>
            </div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'isReversal',
      label: 'STATUS',
      sortable: true,
      render: (row) => <Badge value={getPaymentStatus(row)} />,
    },
    {
      key: 'paidAt',
      label: 'DATE',
      sortable: true,
      render: (row) => formatDate(new Date(row.paidAt).getTime(), reportingTimeZone),
    },
    {
      key: 'actions',
      label: 'ACTIONS',
      sortable: false,
      render: (row) =>
        !row.isReversal && !reversedPaymentIds.has(row.id) ? (
          <CapabilityGate capability="payment.reverse">
            <button
              className="text-action text-danger"
              onClick={() => {
                setReverseReason('');
                setReversing(row);
              }}
            >
              Reverse
            </button>
          </CapabilityGate>
        ) : (
          <span className="muted">{row.isReversal ? 'Reversal entry' : 'Reversed'}</span>
        ),
    },
  ];

  const completedItems = filteredItems.filter((p) => !p.isReversal && !reversedPaymentIds.has(p.id));
  const netMinor = filteredItems.reduce((sum, p) => sum + p.amountMinor, 0);
  const primaryCurrency = filteredItems[0]?.currency || 'INR';
  const currentPage = pageIndex + 1;
  const totalPages = hasMore ? currentPage + 1 : currentPage;

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">COLLECTIONS</div>
          <h1>Payments</h1>
          <p>Record and audit subscription payments.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability="payment.record">
            <button className="button button-primary" onClick={() => setRecording(true)}>
              <Plus size={14} strokeWidth={2.2} /> Record payment
            </button>
          </CapabilityGate>
        </div>
      </div>

      {payments.error ? <ErrorState message={payments.error} onRetry={payments.reload} /> : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card">
          <div className="metric-top">
            <span>Net on page</span>
            <span className="metric-icon green"><IndianRupee size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">
            {payments.loading ? '—' : formatMinor(netMinor, primaryCurrency)}
          </div>
          <div className="metric-foot"><span className="muted">Completed minus reversals</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top">
            <span>Completed</span>
            <span className="metric-icon blue"><CheckCircle2 size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">{payments.loading ? '—' : completedItems.length}</div>
          <div className="metric-foot"><span className="muted">Active payment records</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top">
            <span>Reversals</span>
            <span className="metric-icon amber"><RotateCcw size={17} strokeWidth={2} /></span>
          </div>
          <div className="metric-value">
            {payments.loading ? '—' : filteredItems.filter((p) => p.isReversal).length}
          </div>
          <div className="metric-foot"><span className="muted">Negative adjustment entries</span></div>
        </article>
      </div>

      <article className="panel list-panel">
        <FilterPanel
          filters={filterConfig}
          values={filterValues}
          onChange={handleFilterChange}
          onClear={handleClearFilters}
        />

        {selectedIds.length > 0 ? (
          <BulkActionsBar
            selectedIds={selectedIds}
            actions={bulkActions}
            onCancel={clearSelection}
          />
        ) : null}

        <div className="table-wrap">
          {payments.loading ? (
            <LoadingRows count={5} />
          ) : payments.error ? (
            <ErrorState message={payments.error} onRetry={payments.reload} />
          ) : (
            <SortableTable
              columns={columns}
              data={filteredItems}
              keyExtractor={(row) => row.id}
              emptyMessage="Recorded payments will appear here."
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
            } else if (nextIdx > pageIndex && hasMore && payments.data?.cursor) {
              const nextStack = cursorStack.slice(0, pageIndex + 1);
              nextStack.push(payments.data.cursor);
              setCursorStack(nextStack);
              setPageIndex(nextIdx);
            }
          }}
        />
      </article>

      <Notice>
        <strong>Revenue data policy</strong> — Payments are append-only. Reversals create negative ledger entries and automatically deduct the corresponding subscription extension.
      </Notice>

      {recording ? (
        <RecordPaymentModal
          businesses={businesses.data?.items}
          onClose={() => setRecording(false)}
          onSaved={() => {
            setRecording(false);
            setPageIndex(0);
            setCursorStack([undefined]);
            payments.reload();
          }}
        />
      ) : null}

      {reversing ? (
        <Modal
          title="Reverse payment"
          subtitle="Are you sure? This cannot be undone."
          onClose={() => setReversing(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setReversing(null)}>
                Cancel
              </button>
              <button
                className="button button-danger"
                onClick={() => void handleReverseSubmit()}
                disabled={reversePayment.loading}
              >
                {reversePayment.loading ? 'Reversing…' : 'Confirm reversal'}
              </button>
            </>
          }
        >
          <div className="form-grid">
            <div className="form-field">
              <label>Payment ID</label>
              <code>{reversing.id}</code>
            </div>
            <div className="form-field">
              <label>Amount</label>
              <strong>{formatMinor(reversing.amountMinor, reversing.currency)}</strong>
            </div>
            <div className="form-field full">
              <label htmlFor="reverse-reason">
                Reason <b>*</b>
              </label>
              <textarea
                id="reverse-reason"
                value={reverseReason}
                onChange={(e) => setReverseReason(e.target.value)}
                placeholder="Explain why this payment is being reversed"
                required
              />
            </div>
          </div>
          <Notice>
            Reversing creates an offsetting negative payment entry and reduces the business subscription expiry by 30 days.
          </Notice>
        </Modal>
      ) : null}
    </section>
  );
}
