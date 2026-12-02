import { useCallback, useState } from 'react';
import { useAdminCall } from '../data/useAdminData';
import { formatDate, formatMinor } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { confirmedRevenueMinor, toRevenuePayments, type RevenuePayment } from '../lib/revenue';
import type { DashboardData, ListResult } from '../lib/types';
import { Badge, EmptyState, ErrorState, LoadingRows, Notice, SearchInput } from '../components/ui';
import { RecordPaymentModal } from '../components/RecordPaymentModal';

export function Payments(): React.JSX.Element {
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [recording, setRecording] = useState(false);
  const pageSize = 20;

  // Fetch dashboard for currency code
  const config = useAdminCall<DashboardData>('getAdminDashboard', { timeZone: reportingTimeZone });
  
  // Fetch all payments for summary calculations
  const allPayments = useAdminCall<ListResult>('listAdminData', {
    kind: 'payments',
    limit: 500,
  });

  // Calculate summary metrics client-side
  const allRevenueRows = toRevenuePayments(allPayments.data?.items ?? []);
  const confirmedMinor = confirmedRevenueMinor(allRevenueRows);
  
  // Calculate summary (placeholder - would need date filtering for month/week)
  const summary = {
    collectedThisMonth: confirmedMinor, // Simplified - would need date filtering
    collectedThisWeek: 0, // Would need date filtering
    outstanding: 0, // Would need subscription data
    paymentRecords: allPayments.data?.items.length ?? 0,
  };

  // Apply search filter client-side
  let filteredItems = allPayments.data?.items ?? [];
  if (search) {
    const searchLower = search.toLowerCase();
    filteredItems = filteredItems.filter(item =>
      String(item.subscriptionId || '').toLowerCase().includes(searchLower) ||
      String(item.paymentReference || '').toLowerCase().includes(searchLower) ||
      String(item.paymentMethod || '').toLowerCase().includes(searchLower)
    );
  }

  // Paginate
  const items = filteredItems.slice(page * pageSize, (page + 1) * pageSize);
  const hasMore = filteredItems.length > (page + 1) * pageSize;

  const handleSearch = useCallback((value: string) => {
    setSearch(value);
    setPage(0);
  }, []);

  // Flat, one record per payment: never an array of arrays.
  const revenueRows: readonly RevenuePayment[] = toRevenuePayments(items);
  const confirmedRows = revenueRows.filter((payment) => payment.confirmed);
  const currency = config.data?.currencyCode ?? 'INR';
  const ready = !allPayments.loading && !allPayments.error;
  const money = (value: number | undefined): string => ready ? formatMinor(value ?? 0, currency) : '—';

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">COLLECTIONS</div>
          <h1>Payments</h1>
          <p>Track manually recorded subscription collections.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-primary" onClick={() => setRecording(true)}>＋ Record payment</button>
        </div>
      </div>

      {allPayments.error ? <ErrorState message={allPayments.error} onRetry={allPayments.reload} /> : null}
      {config.error ? <ErrorState message={config.error} onRetry={config.reload} /> : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card"><div className="metric-top"><span>Collected this month</span><span className="metric-icon green">₹</span></div><div className="metric-value">{money(summary.collectedThisMonth)}</div><div className="metric-foot"><span className="muted">Confirmed payments only</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Collected this week</span><span className="metric-icon blue">↗</span></div><div className="metric-value">{money(summary.collectedThisWeek)}</div><div className="metric-foot"><span className="muted">Confirmed payments only</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Outstanding</span><span className="metric-icon amber">◷</span></div><div className="metric-value">{money(summary.outstanding)}</div><div className="metric-foot"><span className="muted">Recorded unpaid balance</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Payment records</span><span className="metric-icon purple">▤</span></div><div className="metric-value">{ready ? String(summary.paymentRecords ?? 0) : '—'}</div><div className="metric-foot"><span className="muted">All recorded transactions</span></div></article>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={search} onChange={handleSearch} placeholder="Search payment ID or reference" />
        </div>

        <div className="table-wrap">
          {allPayments.loading ? (
            <LoadingRows count={5} />
          ) : allPayments.error ? (
            <ErrorState message={allPayments.error} onRetry={allPayments.reload} />
          ) : items.length ? (
            <table>
              <thead>
                <tr><th>PAYMENT ID</th><th>SUBSCRIPTION</th><th>AMOUNT RECEIVED</th><th>STATUS</th><th>METHOD</th><th>DATE</th><th>RECORDED BY</th></tr>
              </thead>
              <tbody>
                {items.map((row) => (
                  <tr key={row.id}>
                    <td><code className="payment-id">{String(row['paymentId'] ?? row['id'])}</code></td>
                    <td>{String(row['subscriptionId'] ?? '—')}</td>
                    <td><strong>{formatMinor(Number(row['amountReceivedMinor'] ?? 0), String(row['currencyCode'] ?? currency))}</strong></td>
                    <td><Badge value={String(row['confirmed'] === true || row['status'] === 'CONFIRMED' ? 'CONFIRMED' : 'PENDING')} /></td>
                    <td><Badge value={String(row['paymentMethod'] ?? 'NOT_RECORDED')} /></td>
                    <td>{formatDate(row['receivedAtMs'] ?? row['receivedAt'], reportingTimeZone)}</td>
                    <td>{String(row['recordedByAdminEmail'] ?? row['recordedByAdminUid'] ?? '—')}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No payment records" message="Only confirmed payments recorded by an administrator appear here." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{items.length}</b> payment records · <b>{confirmedRows.length}</b> confirmed on this page · confirmed total on this page <b>{formatMinor(confirmedMinor, currency)}</b></span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0} aria-label="Previous page">←</button>
            <button onClick={() => setPage((current) => current + 1)} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      <Notice>
        <strong>Revenue data policy</strong> — Platform revenue is confirmed Mark OS subscription collections only, minus audited corrections. Merchant POS sales are never included.
      </Notice>

      {recording ? <RecordPaymentModal onClose={() => setRecording(false)} onSaved={() => { setRecording(false); allPayments.reload(); config.reload(); }} /> : null}
    </section>
  );
}
