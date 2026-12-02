import { useState } from 'react';
import { callAdmin } from '../lib/api';
import { parseMinorInput } from '../lib/form';
import { Modal, Notice } from './ui';

export function RecordPaymentModal({ subscriptionId: initialSubscriptionId = '', onClose, onSaved }: {
  subscriptionId?: string;
  onClose: () => void;
  onSaved: () => void;
}): React.JSX.Element {
  const [subscriptionId, setSubscriptionId] = useState(initialSubscriptionId);
  const [amountReceived, setAmountReceived] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('');
  const [paymentReference, setPaymentReference] = useState('');
  const [note, setNote] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const submit = async () => {
    const minor = parseMinorInput(amountReceived);
    if (!subscriptionId.trim()) { setError('Enter the subscription ID.'); return; }
    if (minor === null || minor <= 0) { setError('Enter a positive amount received.'); return; }
    setError(null);
    setSubmitting(true);
    try {
      await callAdmin('recordSubscriptionPayment', {
        subscriptionId: subscriptionId.trim(),
        amountReceivedMinor: minor,
        paymentMethod,
        paymentReference,
        note,
      });
      onSaved();
    } catch (submitError) {
      setError(submitError instanceof Error ? submitError.message : 'Unable to record the collection.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal title="Record collection" subtitle="Add a confirmed subscription payment to the append-only ledger." onClose={onClose}
      footer={<>
        <button className="button button-secondary" onClick={onClose} disabled={submitting}>Cancel</button>
        <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>{submitting ? 'Saving…' : 'Record payment'}</button>
      </>}>
      <div className="form-grid">
        <div className="form-field full"><label>Subscription ID <b>*</b></label><input value={subscriptionId} onChange={(event) => setSubscriptionId(event.target.value)} placeholder="Subscription document ID" /></div>
        <div className="form-field"><label>Amount received <b>*</b></label><div className="currency-input"><span>₹</span><input value={amountReceived} onChange={(event) => setAmountReceived(event.target.value)} inputMode="decimal" placeholder="0.00" /></div></div>
        <div className="form-field"><label>Payment method</label><select value={paymentMethod} onChange={(event) => setPaymentMethod(event.target.value)}><option value="">Not recorded</option><option>Cash</option><option>Bank transfer</option><option>UPI</option><option>Other</option></select></div>
        <div className="form-field"><label>Payment reference</label><input value={paymentReference} onChange={(event) => setPaymentReference(event.target.value)} placeholder="Receipt or transaction ID" /></div>
        <div className="form-field full"><label>Internal note</label><textarea value={note} onChange={(event) => setNote(event.target.value)} /></div>
      </div>
      {error ? <div className="field-error" role="alert">{error}</div> : null}
      <Notice>Payments are append-only. Corrections are recorded as separate audited entries rather than silently overwriting history. The backend applies its configured reporting currency.</Notice>
    </Modal>
  );
}
