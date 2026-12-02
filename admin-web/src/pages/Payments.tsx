import { useCallback, useState } from 'react';
import { useStats, usePayments } from '../data/useAdminData';
import { apiClient } from '../lib/api-client';
import { formatDate, formatMinor } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Notice, SearchInput, Modal } from '../components/ui';

export function Payments(): React.JSX.Element {
  const [search, setSearch] = useState('');
  const [cursor, setCursor] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [recording, setRecording] = useState(false);
  const [reversing, setReversing] = useState<string | null>(null);
  const pageSize = 25;

  const stats = useStats();
  const payments = usePayments({ pageSize, cursor: cursor ?? undefined });

  const items = payments.data?.payments ?? [];
  const hasMore = payments.data?.nextCursor != null;

  // Apply search filter client-side on the current page
  let filteredItems = items;
  if (search) {
    const searchLower = search.toLowerCase();
    filteredItems = filteredItems.filter(item =>
      item.paymentId.toLowerCase().includes(searchLower) ||
      item.businessId.toLowerCase().includes(searchLower) ||
      item.method.toLowerCase().includes(searchLower) ||
      (item.reference ?? '').toLowerCase().includes(searchLower)
    );
  }

  const confirmedItems = filteredItems.filter(p => p.reversedAt === null);
  const confirmedMinor = confirmedItems.reduce((sum, p) => sum + p.amount, 0);

  const handleSearch = useCallback((value: string) => {
    setSearch(value);
    setPage(0);
    setCursor(null);
  }, []);

  const handleRecord = async (data: {
    paymentId: string;
    businessId: string;
    amount: number;
    currency: string;
    days: number;
    method: string;
    reference?: string;
  }) => {
    try {
      await apiClient.recordPayment(data);
      setRecording(false);
      payments.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to record payment');
    }
  };

  const handleReverse = async (paymentId: string, reason: string) => {
    try {
      await apiClient.reversePayment(paymentId, reason);
      setReversing(null);
      payments.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to reverse payment');
    }
  };

  const currency = stats.data?.revenue ? Object.keys(stats.data.revenue)[0] : 'INR';
  const ready = !payments.loading && !payments.error;

  const money = (value: number): string => ready ? formatMinor(value, currency) : '—';

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">COLLECTIONS</div>
          <h1>Payments</h1>
          <p>Record and manage subscription payments.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-primary" onClick={() => setRecording(true)}>
            ＋ Record payment
          </button>
        </div>
      </div>

      {payments.error ? <ErrorState message={payments.error} onRetry={payments.reload} /> : null}
      {stats.error ? <ErrorState message={stats.error} onRetry={stats.reload} /> : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card"><div className="metric-top"><span>Collected</span><span className="metric-icon green">₹</span></div><div className="metric-value">{money(confirmedMinor)}</div><div className="metric-foot"><span className="muted">Confirmed payments on this page</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Reversed</span><span className="metric-icon amber">↩</span></div><div className="metric-value">{ready ? String(filteredItems.length - confirmedItems.length) : '—'}</div><div className="metric-foot"><span className="muted">Reversed on this page</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Payment records</span><span className="metric-icon purple">▤</span></div><div className="metric-value">{ready ? String(filteredItems.length) : '—'}</div><div className="metric-foot"><span className="muted">All records on this page</span></div></article>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={search} onChange={handleSearch} placeholder="Search payment ID, business or method" />
        </div>

        <div className="table-wrap">
          {payments.loading ? (
            <LoadingRows count={5} />
          ) : payments.error ? (
            <ErrorState message={payments.error} onRetry={payments.reload} />
          ) : filteredItems.length ? (
            <table>
              <thead>
                <tr><th>PAYMENT ID</th><th>BUSINESS</th><th>AMOUNT</th><th>STATUS</th><th>METHOD</th><th>DATE</th><th>ACTIONS</th></tr>
              </thead>
              <tbody>
                {filteredItems.map((row) => (
                  <tr key={row.paymentId}>
                    <td><code className="payment-id">{row.paymentId}</code></td>
                    <td>{row.businessId}</td>
                    <td><strong>{formatMinor(row.amount, row.currency)}</strong></td>
                    <td><Badge value={row.reversedAt ? 'REVERSED' : 'CONFIRMED'} /></td>
                    <td><Badge value={row.method} /></td>
                    <td>{formatDate(new Date(row.createdAt).getTime(), reportingTimeZone)}</td>
                    <td>
                      {row.reversedAt === null ? (
                        <button className="text-action" onClick={() => { setReversing(row.paymentId); }}>Reverse</button>
                      ) : (
                        <span className="muted">Reversed</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No payment records" message="Recorded payments appear here." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{filteredItems.length}</b> payment records · confirmed total on this page <b>{money(confirmedMinor)}</b></span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0 || !cursor} aria-label="Previous page">←</button>
            <button onClick={() => { setPage((current) => current + 1); setCursor(payments.data?.nextCursor ?? null); }} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      <Notice>
        <strong>Revenue data policy</strong> — Platform revenue is confirmed Mark OS subscription collections only, minus audited corrections. Merchant POS sales are never included.
      </Notice>

      {recording ? (
        <Modal title="Record payment" subtitle="Record a new subscription payment." onClose={() => setRecording(false)}
          footer={<>
            <button className="button button-secondary" onClick={() => setRecording(false)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const paymentId = (document.getElementById('record-payment-id') as HTMLInputElement).value;
              const businessId = (document.getElementById('record-business-id') as HTMLInputElement).value;
              const amount = Number((document.getElementById('record-amount') as HTMLInputElement).value);
              const currency = (document.getElementById('record-currency') as HTMLInputElement).value;
              const days = Number((document.getElementById('record-days') as HTMLInputElement).value);
              const method = (document.getElementById('record-method') as HTMLInputElement).value;
              const reference = (document.getElementById('record-reference') as HTMLInputElement).value;
              if (!paymentId || !businessId || !amount || !currency || !days || !method) { alert('Fill all required fields'); return; }
              void handleRecord({ paymentId, businessId, amount, currency, days, method, reference: reference || undefined });
            }}>Record</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Payment ID <b>*</b></label><input id="record-payment-id" /></div>
            <div className="form-field"><label>Business ID <b>*</b></label><input id="record-business-id" /></div>
            <div className="form-field"><label>Amount <b>*</b></label><input type="number" step="0.01" id="record-amount" /></div>
            <div className="form-field"><label>Currency <b>*</b></label><input value="INR" id="record-currency" /></div>
            <div className="form-field"><label>Days <b>*</b></label><input type="number" value={30} id="record-days" /></div>
            <div className="form-field"><label>Method <b>*</b></label><input value="UPI" id="record-method" /></div>
            <div className="form-field"><label>Reference</label><input id="record-reference" /></div>
          </div>
        </Modal>
      ) : null}

      {reversing ? (
        <Modal title="Reverse payment" subtitle="Reverse a previously recorded payment." onClose={() => setReversing(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setReversing(null)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const reason = (document.getElementById('reverse-reason') as HTMLInputElement).value;
              if (!reason) { alert('Enter a reason'); return; }
              void handleReverse(reversing, reason);
            }}>Reverse</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Payment ID</label><span>{reversing}</span></div>
            <div className="form-field"><label>Reason <b>*</b></label><input id="reverse-reason" /></div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
