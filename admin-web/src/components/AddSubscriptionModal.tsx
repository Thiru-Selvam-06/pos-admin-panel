import { useState } from 'react';
import { callAdmin } from '../lib/api';
import { validateSubscriptionForm, type FormErrors } from '../lib/form';
import { Modal, Notice } from './ui';

const DURATIONS = [
  { value: '30', label: '1 month (30 days)' },
  { value: '90', label: '3 months (90 days)' },
  { value: '180', label: '6 months (180 days)' },
  { value: '365', label: '12 months (365 days)' },
  { value: 'custom', label: 'Custom expiry date' },
];

export function AddSubscriptionModal({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }): React.JSX.Element {
  const today = new Date().toISOString().slice(0, 10);
  const [phone, setPhone] = useState('');
  const [plan, setPlan] = useState('');
  const [duration, setDuration] = useState('');
  const [startDate, setStartDate] = useState(today);
  const [customExpiry, setCustomExpiry] = useState('');
  const [amountCharged, setAmountCharged] = useState('');
  const [amountReceived, setAmountReceived] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('');
  const [paymentReference, setPaymentReference] = useState('');
  const [note, setNote] = useState('');
  const [errors, setErrors] = useState<FormErrors>({});
  const [submitting, setSubmitting] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);

  const submit = async () => {
    const result = validateSubscriptionForm({ phone, plan, duration, startDate, customExpiry, amountCharged, amountReceived });
    setErrors(result.errors);
    setServerError(null);
    if (!result.payload) return;
    setSubmitting(true);
    try {
      await callAdmin('createSubscription', {
        ...result.payload,
        paymentMethod,
        paymentReference,
        note,
      });
      onSaved();
    } catch (error) {
      setServerError(error instanceof Error ? error.message : 'Unable to save the subscription.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal title="Add subscription" subtitle="Assign a plan to a verified mobile number." onClose={onClose}
      footer={<>
        <button className="button button-secondary" onClick={onClose} disabled={submitting}>Cancel</button>
        <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>
          {submitting ? 'Saving…' : 'Save subscription'}
        </button>
      </>}>
      <div className="form-grid">
        <div className="form-field full">
          <label>Customer mobile number <b>*</b></label>
          <div className="phone-input"><span>🇮🇳 +91</span><input value={phone} onChange={(event) => setPhone(event.target.value)} placeholder="Enter 10-digit mobile number" /></div>
          {errors.phone ? <small className="field-error">{errors.phone}</small> : <small>Use the number the customer will verify in the Mark OS app.</small>}
        </div>
        <div className="form-field">
          <label>Plan <b>*</b></label>
          <select value={plan} onChange={(event) => setPlan(event.target.value)}>
            <option value="">Select a plan</option><option>PRO</option><option>ENTERPRISE</option><option>TRIAL</option>
          </select>
          {errors.plan ? <small className="field-error">{errors.plan}</small> : null}
        </div>
        <div className="form-field">
          <label>Subscription duration <b>*</b></label>
          <select value={duration} onChange={(event) => setDuration(event.target.value)}>
            <option value="">Select duration</option>{DURATIONS.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
          </select>
          {errors.duration ? <small className="field-error">{errors.duration}</small> : null}
        </div>
        <div className="form-field">
          <label>Start date <b>*</b></label>
          <input type="date" value={startDate} onChange={(event) => setStartDate(event.target.value)} />
          {errors.startDate ? <small className="field-error">{errors.startDate}</small> : null}
        </div>
        {duration === 'custom' ? (
          <div className="form-field"><label>Custom expiry date <b>*</b></label><input type="date" value={customExpiry} onChange={(event) => setCustomExpiry(event.target.value)} /></div>
        ) : null}
        <div className="form-field">
          <label>Amount charged (₹)</label>
          <div className="currency-input"><span>₹</span><input value={amountCharged} onChange={(event) => setAmountCharged(event.target.value)} placeholder="0.00" inputMode="decimal" /></div>
          {errors.amountCharged ? <small className="field-error">{errors.amountCharged}</small> : null}
        </div>
        <div className="form-field">
          <label>Amount received (₹)</label>
          <div className="currency-input"><span>₹</span><input value={amountReceived} onChange={(event) => setAmountReceived(event.target.value)} placeholder="0.00" inputMode="decimal" /></div>
          {errors.amountReceived ? <small className="field-error">{errors.amountReceived}</small> : null}
        </div>
        <div className="form-field">
          <label>Payment method</label>
          <select value={paymentMethod} onChange={(event) => setPaymentMethod(event.target.value)}>
            <option value="">Not recorded</option><option>Cash</option><option>Bank transfer</option><option>UPI</option><option>Other</option>
          </select>
        </div>
        <div className="form-field">
          <label>Payment reference</label>
          <input value={paymentReference} onChange={(event) => setPaymentReference(event.target.value)} placeholder="Optional receipt or transaction ID" />
        </div>
        <div className="form-field full">
          <label>Internal note</label>
          <textarea value={note} onChange={(event) => setNote(event.target.value)} placeholder="Optional note for administrators" />
        </div>
      </div>
      {serverError ? <div className="field-error" role="alert">{serverError}</div> : null}
      <Notice>The subscription can be created before the customer registers. Access activates only after the same mobile number is verified in the app and linked to an eligible business.</Notice>
    </Modal>
  );
}
