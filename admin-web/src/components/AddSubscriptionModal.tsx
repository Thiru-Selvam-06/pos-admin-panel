import { useEffect, useState } from 'react';
import {
  assignSubscription,
  listBusinesses,
  listPlans,
  type Business,
  type DynamicPlan,
} from '../lib/api-client';
import { Modal, Notice } from './ui';
import {
  defaultScheduleWindow,
  ScheduleTimePicker,
  toLocalDateTimeInput,
  validateScheduleWindow,
} from './ScheduleTimePicker';
import { formatBusinessLabel } from '../lib/format';
import { notifyNotificationsUpdated } from './NotificationBell';
import { useToast } from './Toast';

const DEFAULT_PLANS = [
  { id: 'MONTHLY', label: 'Monthly (30 days)', days: 30, version: 1 },
  { id: 'QUARTERLY', label: 'Quarterly (90 days)', days: 90, version: 1 },
  { id: 'YEARLY', label: 'Yearly (365 days)', days: 365, version: 1 },
];

export function AddSubscriptionModal({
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
  const today = new Date().toISOString().slice(0, 10);
  const [businesses, setBusinesses] = useState<Business[]>(propBusinesses ?? []);
  const [dynamicPlans, setDynamicPlans] = useState<DynamicPlan[]>([]);
  const [loadingBusinesses, setLoadingBusinesses] = useState(!propBusinesses && !initialBusinessId);
  const [businessId, setBusinessId] = useState(initialBusinessId);
  const [planId, setPlanId] = useState<string>('MONTHLY');
  const [startDate, setStartDate] = useState(today);
  const [durationDays, setDurationDays] = useState<string>('30');
  const [trialDays, setTrialDays] = useState<string>('0');
  const [planVersion, setPlanVersion] = useState<string>('1');
  const initialWindow = defaultScheduleWindow(2);
  const [useExactTime, setUseExactTime] = useState(false);
  const [exactStartLocal, setExactStartLocal] = useState(initialWindow.startLocal);
  const [exactEndLocal, setExactEndLocal] = useState(initialWindow.endLocal);
  const [submitting, setSubmitting] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const toast = useToast();

  useEffect(() => {
    let active = true;
    listPlans()
      .then((res) => {
        if (active) setDynamicPlans(res.plans.filter((p) => p.status === 'ACTIVE'));
      })
      .catch(() => {
        // Built-in presets remain available if catalog fetch fails
      });
    return () => {
      active = false;
    };
  }, []);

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
        // Fallback: user can still enter business ID manually
      })
      .finally(() => {
        if (active) setLoadingBusinesses(false);
      });
    return () => {
      active = false;
    };
  }, [propBusinesses, initialBusinessId]);

  const planOptions = [
    ...dynamicPlans
      .filter((p) => p.visibility !== 'EXCLUSIVE' || (businessId && p.exclusiveBusinessIds.includes(businessId)))
      .map((p) => ({
        id: p.planId,
        label: `${p.name}${p.visibility === 'EXCLUSIVE' ? ' [EXCLUSIVE]' : ''} (${p.billingCycleDays} days, v${p.currentVersion})`,
        days: p.billingCycleDays || 30,
        version: p.currentVersion || 1,
      })),
    ...DEFAULT_PLANS.filter((d) => !dynamicPlans.some((p) => p.planId === d.id)),
  ];

  const handlePlanChange = (nextPlan: string) => {
    setPlanId(nextPlan);
    const preset = planOptions.find((p) => p.id === nextPlan);
    if (preset) {
      setDurationDays(String(preset.days));
      setPlanVersion(String(preset.version));
    }
    const dynamic = dynamicPlans.find((p) => p.planId === nextPlan);
    if (dynamic?.scheduledStartAt && dynamic?.scheduledEndAt) {
      setUseExactTime(true);
      setExactStartLocal(toLocalDateTimeInput(dynamic.scheduledStartAt));
      setExactEndLocal(toLocalDateTimeInput(dynamic.scheduledEndAt));
    } else if (dynamic?.durationMinutes && dynamic.durationMinutes > 0) {
      const win = defaultScheduleWindow(dynamic.durationMinutes);
      setUseExactTime(true);
      setExactStartLocal(win.startLocal);
      setExactEndLocal(win.endLocal);
    } else {
      setUseExactTime(false);
    }
  };

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setServerError(null);

    if (!businessId.trim()) {
      setServerError('Please select a business.');
      return;
    }

    const version = Number(planVersion) || 1;
    const trialCount = Number(trialDays);
    let startIso: string;
    let expiresIso: string;
    let effectiveDays: number;

    if (useExactTime) {
      const scheduleCheck = validateScheduleWindow(true, exactStartLocal, exactEndLocal);
      if (!scheduleCheck.valid || !scheduleCheck.startIso || !scheduleCheck.endIso) {
        setServerError(scheduleCheck.error || 'Invalid Start or End time.');
        return;
      }
      startIso = scheduleCheck.startIso;
      expiresIso = scheduleCheck.endIso;
      effectiveDays = Math.max(1, Math.ceil((new Date(expiresIso).getTime() - new Date(startIso).getTime()) / 86_400_000));
    } else {
      const days = Number(durationDays);
      if (!Number.isFinite(days) || days < 1) {
        setServerError('Duration must be at least 1 day.');
        return;
      }
      const start = startDate ? new Date(`${startDate}T00:00:00.000Z`) : new Date();
      const expires = new Date(start.getTime() + Math.floor(days) * 86_400_000);
      startIso = start.toISOString();
      expiresIso = expires.toISOString();
      effectiveDays = Math.floor(days);
    }

    const trialEndsAt =
      Number.isFinite(trialCount) && trialCount > 0
        ? new Date(
            new Date(startIso).getTime() + Math.min(Math.floor(trialCount), effectiveDays) * 86_400_000,
          ).toISOString()
        : undefined;

    setSubmitting(true);
    try {
      await assignSubscription({
        businessId: businessId.trim(),
        planId,
        planVersion: version,
        startsAt: startIso,
        expiresAt: expiresIso,
        trialEndsAt,
      });
      const selectedPlan = planOptions.find((p) => p.id === planId);
      toast.success(`Assigned "${selectedPlan?.label || planId}" successfully`);
      notifyNotificationsUpdated();
      onSaved();
    } catch (error) {
      const msg = error instanceof Error ? error.message : 'Unable to assign subscription.';
      setServerError(msg);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Assign subscription"
      subtitle="Assign a subscription plan to a registered business."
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
            {submitting ? 'Assigning…' : 'Assign subscription'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="assign-business">
            Business <b>*</b>
          </label>
          {initialBusinessId ? (
            <input
              id="assign-business"
              value={(() => {
                const match = businesses.find((b) => b.id === initialBusinessId);
                return match ? `${formatBusinessLabel(match)} — ${match.id}` : initialBusinessId;
              })()}
              disabled
              readOnly
            />
          ) : businesses.length > 0 ? (
            <select
              id="assign-business"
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
              id="assign-business"
              value={businessId}
              onChange={(e) => setBusinessId(e.target.value)}
              placeholder="Enter Business ID"
              disabled={submitting}
              required
            />
          )}
        </div>

        <div className="form-field">
          <label htmlFor="assign-plan">
            Plan <b>*</b>
          </label>
          <select
            id="assign-plan"
            value={planId}
            onChange={(e) => handlePlanChange(e.target.value)}
            disabled={submitting}
          >
            {planOptions.map((p) => (
              <option key={p.id} value={p.id}>
                {p.label}
              </option>
            ))}
          </select>
        </div>

        <div className="form-field">
          <label htmlFor="assign-version">
            Plan Version <b>*</b>
          </label>
          <input
            id="assign-version"
            type="number"
            min="1"
            value={planVersion}
            onChange={(e) => setPlanVersion(e.target.value)}
            disabled={submitting}
          />
        </div>

        {!useExactTime ? (
          <>
            <div className="form-field">
              <label htmlFor="assign-start-date">
                Start Date <b>*</b>
              </label>
              <input
                id="assign-start-date"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                disabled={submitting}
                required
              />
            </div>

            <div className="form-field">
              <label htmlFor="assign-duration">
                Duration (days) <b>*</b>
              </label>
              <input
                id="assign-duration"
                type="number"
                min="1"
                value={durationDays}
                onChange={(e) => setDurationDays(e.target.value)}
                disabled={submitting}
                required
              />
            </div>
          </>
        ) : null}

        <ScheduleTimePicker
          enabled={useExactTime}
          startLocal={exactStartLocal}
          endLocal={exactEndLocal}
          onToggle={(next) => {
            if (next && (!exactStartLocal || !exactEndLocal)) {
              const win = defaultScheduleWindow(2);
              setExactStartLocal(win.startLocal);
              setExactEndLocal(win.endLocal);
            }
            setUseExactTime(next);
          }}
          onChangeStart={setExactStartLocal}
          onChangeEnd={setExactEndLocal}
        />

        <div className="form-field full">
          <label htmlFor="assign-trial-days">
            Trial Period (days, optional — leave 0 for immediate active plan)
          </label>
          <input
            id="assign-trial-days"
            type="number"
            min="0"
            value={trialDays}
            onChange={(e) => setTrialDays(e.target.value)}
            disabled={submitting}
          />
        </div>
      </form>

      {serverError ? (
        <div className="field-error" role="alert" style={{ marginTop: '0.75rem' }}>
          {serverError}
        </div>
      ) : null}

      <Notice>
        A business can hold one active subscription record. Use Renew or Resume on existing subscriptions.
      </Notice>
    </Modal>
  );
}
