import { useEffect, useState } from 'react';
import { listBusinesses, recordPayment, type Business, type PaymentMethod } from '../lib/api-client';
import { Modal, Notice } from './ui';
import { formatBusinessLabel } from '../lib/format';
import { useToast } from './Toast';

const METHODS: { value: PaymentMethod; label: string }[] = [
  { value: 'CASH', label: 'Cash' },
  { value: 'UPI', label: 'UPI' },
  { value: 'CARD', label: 'Card' },
  { value: 'BANK_TRANSFER', label: 'Bank Transfer' },
  { value: 'OTHER', label: 'Other' },
];

export function RecordPaymentModal({
  initialBusinessId = '',
  businesses: propBusinesses,
  onClose,
  onSaved,
}: {
  initialBusinessId?: string;
  businesses?: Business[];
  onClose: () => void;
  onSaved: () => void;
}): React.JSX.Element {
  const [businesses, setBusinesses] = useState<Business[]>(propBusinesses ?? []);
  const [loadingBusinesses, setLoadingBusinesses] = useState(!propBusinesses && !initialBusinessId);
  const [businessId, setBusinessId] = useState(initialBusinessId);
  const [amount, setAmount] = useState('');
  const [currency, setCurrency] = useState('INR');
  const [method, setMethod] = useState<PaymentMethod>('UPI');
  const [referenceId, setReferenceId] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const toast = useToast();

  useEffect(() => {
    if (propBusinesses) {
      setBusinesses(propBusinesses);
      return;
    }
    if (initialBusinessId) return;

    let active = true;
    setLoadingBusinesses(true);
    listBusinesses({ limit: 100 })
      .then((res) => {
        if (active) setBusinesses(res.items);
      })
      .catch(() => {
        // User can fall back to manual ID entry
      })
      .finally(() => {
        if (active) setLoadingBusinesses(false);
      });
    return () => {
      active = false;
    };
  }, [propBusinesses, initialBusinessId]);

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);

    if (!businessId.trim()) {
      setError('Please select a business.');
      return;
    }

    const numericAmount = Number(amount);
    if (!Number.isFinite(numericAmount) || numericAmount < 0.01) {
      setError('Amount must be at least 0.01.');
      return;
    }

    const amountMinor = Math.round(numericAmount * 100);
    const noteParts: string[] = [`Method: ${method}`];
    if (referenceId.trim()) noteParts.push(`Ref: ${referenceId.trim()}`);
    if (notes.trim()) noteParts.push(notes.trim());

    setSubmitting(true);
    try {
      await recordPayment({
        businessId: businessId.trim(),
        amountMinor,
        currency: currency.trim().toUpperCase() || 'INR',
        paidAt: new Date().toISOString(),
        note: noteParts.join(' | '),
      });
      toast.success('Payment recorded successfully');
      onSaved();
    } catch (submitError) {
      const msg = submitError instanceof Error ? submitError.message : 'Unable to record payment.';
      setError(msg);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Record payment"
      subtitle="Record a subscription payment and extend subscription expiry by 30 days."
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button
            className="button button-primary"
            onClick={() => void submit()}
            disabled={submitting}
          >
            {submitting ? 'Recording…' : 'Record payment'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="payment-business">
            Business <b>*</b>
          </label>
          {businesses.length > 0 && !initialBusinessId ? (
            <select
              id="payment-business"
              value={businessId}
              onChange={(e) => setBusinessId(e.target.value)}
              disabled={submitting || loadingBusinesses}
              required
            >
              <option value="">
                {loadingBusinesses ? 'Loading businesses…' : 'Select a business'}
              </option>
              {businesses.map((biz) => (
                <option key={biz.id} value={biz.id}>
                  {formatBusinessLabel(biz)}
                </option>
              ))}
            </select>
          ) : (
            <input
              id="payment-business"
              value={businessId}
              onChange={(e) => setBusinessId(e.target.value)}
              placeholder="Enter Business ID"
              disabled={submitting || Boolean(initialBusinessId)}
              required
            />
          )}
        </div>

        <div className="form-field">
          <label htmlFor="payment-amount">
            Amount <b>*</b>
          </label>
          <input
            id="payment-amount"
            type="number"
            min="0.01"
            step="0.01"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            placeholder="999.00"
            disabled={submitting}
            required
          />
        </div>

        <div className="form-field">
          <label htmlFor="payment-currency">
            Currency <b>*</b>
          </label>
          <select
            id="payment-currency"
            value={currency}
            onChange={(e) => setCurrency(e.target.value)}
            disabled={submitting}
          >
            <option value="INR">INR</option>
            <option value="USD">USD</option>
            <option value="EUR">EUR</option>
            <option value="GBP">GBP</option>
          </select>
        </div>

        <div className="form-field">
          <label htmlFor="payment-method">
            Payment Method <b>*</b>
          </label>
          <select
            id="payment-method"
            value={method}
            onChange={(e) => setMethod(e.target.value as PaymentMethod)}
            disabled={submitting}
          >
            {METHODS.map((m) => (
              <option key={m.value} value={m.value}>
                {m.label}
              </option>
            ))}
          </select>
        </div>

        <div className="form-field">
          <label htmlFor="payment-reference">Reference ID</label>
          <input
            id="payment-reference"
            value={referenceId}
            onChange={(e) => setReferenceId(e.target.value)}
            placeholder="Optional UPI / txn reference"
            disabled={submitting}
          />
        </div>

        <div className="form-field full">
          <label htmlFor="payment-notes">Notes</label>
          <textarea
            id="payment-notes"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Optional payment note"
            disabled={submitting}
          />
        </div>
      </form>

      {error ? (
        <div className="field-error" role="alert" style={{ marginTop: '0.75rem' }}>
          {error}
        </div>
      ) : null}

      <Notice>
        Payments are append-only and automatically extend the business subscription in an atomic transaction.
      </Notice>
    </Modal>
  );
}
