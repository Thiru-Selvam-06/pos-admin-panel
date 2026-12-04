import { useEffect, useState } from 'react';
import { changeSubscriptionPlan, listPlans, type DynamicPlan, type Subscription } from '../lib/api-client';
import { Modal, Notice } from './ui';
import { notifyNotificationsUpdated } from './NotificationBell';
import { useToast } from './Toast';

const FALLBACK_PLANS = [
  { id: 'MONTHLY', label: 'Monthly (30 days)', version: 1, days: 30 },
  { id: 'QUARTERLY', label: 'Quarterly (90 days)', version: 1, days: 90 },
  { id: 'YEARLY', label: 'Yearly (365 days)', version: 1, days: 365 },
];

export function ChangePlanModal({
  subscription,
  businessName,
  onClose,
  onSaved,
}: {
  subscription: Subscription;
  businessName?: string;
  onClose: () => void;
  onSaved: () => void;
}): React.JSX.Element {
  const [dynamicPlans, setDynamicPlans] = useState<DynamicPlan[]>([]);
  const [planId, setPlanId] = useState(subscription.planId);
  const [planVersion, setPlanVersion] = useState(String(subscription.planVersion));
  const [extensionDays, setExtensionDays] = useState('0');
  const [note, setNote] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();

  useEffect(() => {
    let active = true;
    listPlans()
      .then((res) => {
        if (active) setDynamicPlans(res.plans.filter((p) => p.status === 'ACTIVE'));
      })
      .catch(() => {
        // Fallback presets remain available
      });
    return () => {
      active = false;
    };
  }, []);

  const options = [
    ...dynamicPlans
      .filter(
        (p) =>
          p.visibility !== 'EXCLUSIVE' || p.exclusiveBusinessIds.includes(subscription.businessId),
      )
      .map((p) => ({
        id: p.planId,
        label: `${p.name}${p.visibility === 'EXCLUSIVE' ? ' [EXCLUSIVE]' : ''} (v${p.currentVersion})`,
        version: p.currentVersion,
        days: p.billingCycleDays,
      })),
    ...FALLBACK_PLANS.filter((f) => !dynamicPlans.some((p) => p.planId === f.id)),
  ];

  const handlePlanChange = (nextId: string) => {
    setPlanId(nextId);
    const match = options.find((o) => o.id === nextId);
    if (match) {
      setPlanVersion(String(match.version));
    }
  };

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await changeSubscriptionPlan(subscription.businessId, {
        planId,
        planVersion: Number(planVersion) || 1,
        extensionDays: Number(extensionDays) > 0 ? Number(extensionDays) : undefined,
        note: note.trim() || undefined,
      });
      toast.success(`Updated subscription to "${planId}"`);
      notifyNotificationsUpdated();
      onSaved();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to change subscription plan');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Change subscription plan"
      subtitle={businessName || subscription.businessId}
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>
            {submitting ? 'Updating…' : 'Apply plan change'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field">
          <label htmlFor="cp-plan">New Plan <b>*</b></label>
          <select id="cp-plan" value={planId} onChange={(e) => handlePlanChange(e.target.value)}>
            {options.map((o) => (
              <option key={o.id} value={o.id}>{o.label}</option>
            ))}
          </select>
        </div>
        <div className="form-field">
          <label htmlFor="cp-version">Plan Version <b>*</b></label>
          <input
            id="cp-version"
            type="number"
            min="1"
            value={planVersion}
            onChange={(e) => setPlanVersion(e.target.value)}
          />
        </div>
        <div className="form-field">
          <label htmlFor="cp-extend">Optional Extend Days</label>
          <input
            id="cp-extend"
            type="number"
            min="0"
            value={extensionDays}
            onChange={(e) => setExtensionDays(e.target.value)}
          />
        </div>
        <div className="form-field">
          <label htmlFor="cp-note">Note / Reason</label>
          <input
            id="cp-note"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Upgrade / downgrade reason"
          />
        </div>
      </form>
      {error ? <div className="field-error" role="alert" style={{ marginTop: '0.75rem' }}>{error}</div> : null}
      <Notice>
        Exclusive plans are only selectable when this business has been granted access in Plan Editor.
      </Notice>
    </Modal>
  );
}
