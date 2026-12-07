import { useState } from 'react';
import { Info } from 'lucide-react';
import { callAdmin } from '../lib/api';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { AdminRow, ManageAction } from '../lib/types';
import { Modal, Notice } from './ui';

const ACTIONS: { value: ManageAction; label: string }[] = [
  { value: 'RENEW', label: 'Renew / extend' },
  { value: 'CHANGE_PLAN', label: 'Change plan' },
  { value: 'SUSPEND', label: 'Suspend' },
  { value: 'REACTIVATE', label: 'Reactivate' },
  { value: 'CANCEL', label: 'Cancel' },
];

export function ManageSubscriptionModal({ subscription, onClose, onSaved }: {
  subscription: AdminRow;
  onClose: () => void;
  onSaved: () => void;
}): React.JSX.Element {
  const [action, setAction] = useState<ManageAction>('RENEW');
  const [planTier, setPlanTier] = useState('PRO');
  const [durationDays, setDurationDays] = useState('30');
  const [note, setNote] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async () => {
    setSubmitting(true);
    setError(null);
    try {
      await callAdmin('manageSubscription', {
        subscriptionId: subscription.id,
        action,
        planTier: action === 'CHANGE_PLAN' ? planTier : undefined,
        durationDays: action === 'RENEW' ? Number(durationDays) : undefined,
        note,
      });
      onSaved();
    } catch (submitError) {
      setError(submitError instanceof Error ? submitError.message : 'Unable to update the subscription.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal title="Manage subscription" subtitle={String(subscription['phoneE164'] ?? subscription.id)} onClose={onClose}
      footer={<>
        <button className="button button-secondary" onClick={onClose} disabled={submitting}>Cancel</button>
        <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>{submitting ? 'Saving…' : 'Apply change'}</button>
      </>}>
      <div className="form-grid">
        <div className="form-field">
          <label>Action <b>*</b></label>
          <select value={action} onChange={(event) => setAction(event.target.value as ManageAction)}>
            {ACTIONS.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
          </select>
        </div>
        {action === 'CHANGE_PLAN' ? (
          <div className="form-field"><label>New plan <b>*</b></label><select value={planTier} onChange={(event) => setPlanTier(event.target.value)}><option>PRO</option><option>ENTERPRISE</option></select></div>
        ) : null}
        {action === 'RENEW' ? (
          <div className="form-field"><label>Extend by (days) <b>*</b></label><input type="number" min="1" value={durationDays} onChange={(event) => setDurationDays(event.target.value)} /></div>
        ) : null}
        <div className="form-field full"><label>Reason / note</label><textarea value={note} onChange={(event) => setNote(event.target.value)} placeholder="Optional audit note" /></div>
      </div>
      <div className="modal-info"><span><Info size={14} strokeWidth={2} /></span><p>Current expiry: {formatDate(subscription['expiresAtMs'], reportingTimeZone)}. Changes are recorded in the audit log and never overwrite payment history.</p></div>
      {error ? <div className="field-error" role="alert">{error}</div> : null}
      <Notice>Every lifecycle change is written by the trusted backend using server time.</Notice>
    </Modal>
  );
}
