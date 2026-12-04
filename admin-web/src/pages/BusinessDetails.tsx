import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  useAccount,
  useBusiness,
  useDisableAccount,
  useRenewSubscription,
  useResumeBusiness,
  useResumeSubscription,
  useSubscription,
  useSuspendBusiness,
  useSuspendSubscription,
} from '../data/useAdminData';
import type { Account } from '../types/api';
import { formatBusinessName, formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Modal, Panel } from '../components/ui';
import { useToast } from '../components/Toast';
import { EditBusinessModal, TransferBusinessModal } from '../components/BusinessActionModals';
import { CreateAccountModal, UpdateAccountEmailModal } from '../components/AccountModals';
import { AddSubscriptionModal } from '../components/AddSubscriptionModal';
import { ChangePlanModal } from '../components/ChangePlanModal';
import { CapabilityGate } from '../components/CapabilityGate';

export function BusinessDetails(): React.JSX.Element {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const toast = useToast();

  const business = useBusiness(id);
  const account = useAccount(id);
  const subscription = useSubscription(id);

  const suspendBiz = useSuspendBusiness();
  const resumeBiz = useResumeBusiness();
  const disableAcc = useDisableAccount();
  const suspendSub = useSuspendSubscription();
  const resumeSub = useResumeSubscription();
  const renewSub = useRenewSubscription();

  const [editingBiz, setEditingBiz] = useState(false);
  const [transferringBiz, setTransferringBiz] = useState(false);
  const [creatingAccount, setCreatingAccount] = useState(false);
  const [createdAccountBanner, setCreatedAccountBanner] = useState<Account | null>(null);
  const [updatingEmail, setUpdatingEmail] = useState(false);
  const [assigningSub, setAssigningSub] = useState(false);
  const [changingPlanSub, setChangingPlanSub] = useState(false);
  const [renewingSub, setRenewingSub] = useState(false);
  const [extensionDays, setExtensionDays] = useState('30');
  const [renewNote, setRenewNote] = useState('');

  if (!id) {
    return (
      <section className="page active">
        <ErrorState message="Missing business ID." onRetry={() => navigate('/businesses')} />
      </section>
    );
  }

  const biz = business.data;
  const acc = account.data;
  const sub = subscription.data;
  const hasAssignedPlan = Boolean(sub && !sub.isUnassignedTrial);

  const handleSuspendBusiness = async () => {
    if (!biz || !confirm(`Suspend "${formatBusinessName(biz)}"? POS access will be blocked.`)) return;
    try {
      await suspendBiz.mutate(biz.id);
      toast.success('Business suspended');
      business.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to suspend business');
    }
  };

  const handleResumeBusiness = async () => {
    if (!biz || !confirm(`Resume "${formatBusinessName(biz)}"?`)) return;
    try {
      await resumeBiz.mutate(biz.id);
      toast.success('Business resumed');
      business.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to resume business');
    }
  };

  const handleDisableAccount = async () => {
    if (!acc || !confirm(`Disable POS account "${acc.email}"? They will no longer be able to log in.`)) {
      return;
    }
    try {
      await disableAcc.mutate(id);
      toast.success('POS account disabled');
      account.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to disable account');
    }
  };

  const handleSuspendSubscription = async () => {
    if (!confirm('Suspend this subscription immediately?')) return;
    try {
      await suspendSub.mutate(id);
      toast.success('Subscription suspended');
      subscription.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to suspend subscription');
    }
  };

  const handleResumeSubscription = async () => {
    try {
      await resumeSub.mutate(id, 30);
      toast.success('Subscription resumed for 30 days');
      subscription.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to resume subscription');
    }
  };

  const handleRenewSubmit = async () => {
    const days = Number(extensionDays);
    if (!Number.isFinite(days) || days <= 0) {
      toast.warning('Extension days must be greater than 0');
      return;
    }
    try {
      await renewSub.mutate(id, { extensionDays: days, note: renewNote.trim() || undefined });
      toast.success(`Subscription extended by ${days} days`);
      setRenewingSub(false);
      setRenewNote('');
      subscription.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to renew subscription');
    }
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">BUSINESS DETAILS</div>
          <h1>{biz ? formatBusinessName(biz) : 'Loading business…'}</h1>
          <p>
            <button className="text-action" style={{ padding: 0 }} onClick={() => navigate('/businesses')}>
              ← Back to Businesses
            </button>
          </p>
        </div>
        {biz ? (
          <div className="heading-actions">
            <CapabilityGate capability="biz.edit">
              <button className="button button-secondary" onClick={() => setEditingBiz(true)}>
                Edit business
              </button>
            </CapabilityGate>
            <CapabilityGate capability="biz.transfer">
              <button className="button button-secondary" onClick={() => setTransferringBiz(true)}>
                Transfer ownership
              </button>
            </CapabilityGate>
            {biz.status === 'ACTIVE' ? (
              <CapabilityGate capability="biz.suspend">
                <button className="button button-danger" onClick={() => void handleSuspendBusiness()}>
                  Suspend business
                </button>
              </CapabilityGate>
            ) : biz.status === 'SUSPENDED' ? (
              <CapabilityGate capability="biz.resume">
                <button className="button button-primary" onClick={() => void handleResumeBusiness()}>
                  Resume business
                </button>
              </CapabilityGate>
            ) : null}
          </div>
        ) : null}
      </div>

      {business.loading ? (
        <LoadingRows count={4} />
      ) : business.error ? (
        <ErrorState message={business.error} onRetry={business.reload} />
      ) : biz ? (
        <div className="dashboard-grid">
          <Panel title="Business Information" subtitle="Core registration details">
            <div className="form-grid" style={{ padding: 'var(--space-4)' }}>
              <div className="form-field">
                <label>Business ID</label>
                <code>{biz.id}</code>
              </div>
              <div className="form-field">
                <label>Status</label>
                <span><Badge value={biz.status} /></span>
              </div>
              <div className="form-field">
                <label>Business Name</label>
                <strong>{formatBusinessName(biz)}</strong>
              </div>
              <div className="form-field">
                <label>Mobile / Phone</label>
                <span>{biz.phone || '—'}</span>
              </div>
              <div className="form-field">
                <label>Owner Email</label>
                <span>{biz.ownerEmail || '—'}</span>
              </div>
              <div className="form-field">
                <label>Owner UID</label>
                <code>{biz.ownerUid || '—'}</code>
              </div>
              <div className="form-field">
                <label>Account ID</label>
                <code>{biz.accountId || '—'}</code>
              </div>
              <div className="form-field">
                <label>Created At</label>
                <span>{formatDate(new Date(biz.createdAt).getTime(), reportingTimeZone)}</span>
              </div>
              <div className="form-field">
                <label>Updated At</label>
                <span>{formatDate(new Date(biz.updatedAt).getTime(), reportingTimeZone)}</span>
              </div>
              <div className="form-field full">
                <label>Last Android App Sync / Ack</label>
                {biz.lastClientSync ? (
                  <span>
                    {formatDate(new Date(biz.lastClientSync.at).getTime(), reportingTimeZone)} ·{' '}
                    <code>{biz.lastClientSync.deviceId}</code> ({biz.lastClientSync.appVersion}) ·{' '}
                    <strong>{biz.lastClientSync.acknowledgedPlanId || '—'}</strong>{' '}
                    <small className="muted">({biz.lastClientSync.acknowledgedState || 'SYNCED'})</small>
                  </span>
                ) : (
                  <span className="muted">No Android client sync recorded yet</span>
                )}
              </div>
            </div>
          </Panel>

          <Panel
            title="Linked POS Account"
            subtitle="Firebase Auth & POS login credentials"
            action={
              acc ? (
                <div style={{ display: 'flex', gap: '0.5rem' }}>
                  <CapabilityGate capability="account.edit">
                    <button className="button button-secondary" onClick={() => setUpdatingEmail(true)}>
                      Update email
                    </button>
                  </CapabilityGate>
                  {acc.status !== 'DISABLED' ? (
                    <CapabilityGate capability="account.disable">
                      <button
                        className="button button-danger"
                        onClick={() => void handleDisableAccount()}
                        disabled={disableAcc.loading}
                      >
                        Disable account
                      </button>
                    </CapabilityGate>
                  ) : null}
                </div>
              ) : (
                <CapabilityGate capability="account.create">
                  <button className="button button-primary" onClick={() => setCreatingAccount(true)}>
                    ＋ Create POS Account
                  </button>
                </CapabilityGate>
              )
            }
          >
            {createdAccountBanner ? (
              <div className="notice" style={{ margin: 'var(--space-3)' }}>
                <span>✓</span>
                <p>
                  POS Account created! Firebase UID:{' '}
                  <strong><code>{createdAccountBanner.firebaseUid || createdAccountBanner.id}</code></strong>
                </p>
              </div>
            ) : null}

            {account.loading ? (
              <LoadingRows count={4} />
            ) : account.error ? (
              <ErrorState message={account.error} onRetry={account.reload} />
            ) : acc ? (
              <div className="form-grid" style={{ padding: 'var(--space-4)' }}>
                <div className="form-field">
                  <label>Email</label>
                  <strong>{acc.email}</strong>
                </div>
                <div className="form-field">
                  <label>Status</label>
                  <span><Badge value={acc.status} /></span>
                </div>
                <div className="form-field full">
                  <label>Firebase UID</label>
                  <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center' }}>
                    <code>{acc.firebaseUid || '—'}</code>
                    {acc.firebaseUid ? (
                      <button
                        className="text-action"
                        onClick={() => {
                          void navigator.clipboard.writeText(acc.firebaseUid!);
                          toast.success('Firebase UID copied');
                        }}
                      >
                        Copy
                      </button>
                    ) : null}
                  </div>
                </div>
                <div className="form-field">
                  <label>Account ID</label>
                  <code>{acc.id}</code>
                </div>
                <div className="form-field">
                  <label>Created At</label>
                  <span>{formatDate(new Date(acc.createdAt).getTime(), reportingTimeZone)}</span>
                </div>
              </div>
            ) : (
              <EmptyState
                title="No POS account linked"
                message="Create a POS account to provision Firebase Auth login for this business."
                action={
                  <CapabilityGate capability="account.create">
                    <button className="button button-primary" onClick={() => setCreatingAccount(true)}>
                      Create POS Account
                    </button>
                  </CapabilityGate>
                }
              />
            )}
          </Panel>

          <Panel
            title="Subscription"
            subtitle="Active plan and validity window"
            action={
              hasAssignedPlan && sub ? (
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <CapabilityGate capability="sub.assign">
                    <button className="button button-secondary" onClick={() => setChangingPlanSub(true)}>
                      Change plan
                    </button>
                  </CapabilityGate>
                  <CapabilityGate capability="sub.renew">
                    <button className="button button-secondary" onClick={() => setRenewingSub(true)}>
                      Extend / Renew
                    </button>
                  </CapabilityGate>
                  {sub.status !== 'FROZEN' ? (
                    <CapabilityGate capability="sub.suspend">
                      <button className="button button-danger" onClick={() => void handleSuspendSubscription()}>
                        Suspend
                      </button>
                    </CapabilityGate>
                  ) : (
                    <CapabilityGate capability="sub.resume">
                      <button className="button button-primary" onClick={() => void handleResumeSubscription()}>
                        Resume
                      </button>
                    </CapabilityGate>
                  )}
                </div>
              ) : (
                <CapabilityGate capability="sub.assign">
                  <button className="button button-primary" onClick={() => setAssigningSub(true)}>
                    ＋ Assign plan
                  </button>
                </CapabilityGate>
              )
            }
          >
            {subscription.loading ? (
              <LoadingRows count={4} />
            ) : subscription.error ? (
              <ErrorState message={subscription.error} onRetry={subscription.reload} />
            ) : sub ? (
              <div className="form-grid" style={{ padding: 'var(--space-4)' }}>
                <div className="form-field">
                  <label>Plan</label>
                  {sub.isUnassignedTrial ? (
                    <span>
                      <strong>Free Trial</strong>{' '}
                      <small className="muted">(No plan assigned yet)</small>
                    </span>
                  ) : (
                    <strong>{sub.planName || sub.planId} ({sub.planId} v{sub.planVersion})</strong>
                  )}
                </div>
                <div className="form-field">
                  <label>Status</label>
                  <span><Badge value={sub.status} /></span>
                </div>
                <div className="form-field">
                  <label>Start Date</label>
                  <span>{formatDate(new Date(sub.startsAt).getTime(), reportingTimeZone)}</span>
                </div>
                <div className="form-field">
                  <label>End Date</label>
                  <span>{formatDate(new Date(sub.expiresAt).getTime(), reportingTimeZone)}</span>
                </div>
                {sub.trialEndsAt ? (
                  <div className="form-field">
                    <label>Trial Ends At</label>
                    <span>{formatDate(new Date(sub.trialEndsAt).getTime(), reportingTimeZone)}</span>
                  </div>
                ) : null}
                <div className="form-field">
                  <label>Updated At</label>
                  <span>{formatDate(new Date(sub.updatedAt).getTime(), reportingTimeZone)}</span>
                </div>
              </div>
            ) : (
              <EmptyState
                title="No subscription assigned"
                message="Assign a subscription plan to enable paid or trial access."
                action={
                  <CapabilityGate capability="sub.assign">
                    <button className="button button-primary" onClick={() => setAssigningSub(true)}>
                      Assign subscription
                    </button>
                  </CapabilityGate>
                }
              />
            )}
          </Panel>
        </div>
      ) : null}

      {editingBiz && biz ? (
        <EditBusinessModal
          business={biz}
          onClose={() => setEditingBiz(false)}
          onSaved={() => {
            setEditingBiz(false);
            business.reload();
          }}
        />
      ) : null}

      {transferringBiz && biz ? (
        <TransferBusinessModal
          business={biz}
          onClose={() => setTransferringBiz(false)}
          onTransferred={() => {
            setTransferringBiz(false);
            business.reload();
          }}
        />
      ) : null}

      {creatingAccount && biz ? (
        <CreateAccountModal
          businessId={biz.id}
          businessName={formatBusinessName(biz)}
          defaultEmail={biz.ownerEmail}
          onClose={() => setCreatingAccount(false)}
          onCreated={(created) => {
            setCreatingAccount(false);
            setCreatedAccountBanner(created);
            account.reload();
            business.reload();
          }}
        />
      ) : null}

      {updatingEmail && acc ? (
        <UpdateAccountEmailModal
          businessId={id}
          account={acc}
          onClose={() => setUpdatingEmail(false)}
          onUpdated={() => {
            setUpdatingEmail(false);
            account.reload();
          }}
        />
      ) : null}

      {assigningSub && biz ? (
        <AddSubscriptionModal
          initialBusinessId={biz.id}
          onClose={() => setAssigningSub(false)}
          onSaved={() => {
            setAssigningSub(false);
            subscription.reload();
          }}
        />
      ) : null}

      {changingPlanSub && sub ? (
        <ChangePlanModal
          subscription={sub}
          businessName={biz?.name}
          onClose={() => setChangingPlanSub(false)}
          onSaved={() => {
            setChangingPlanSub(false);
            subscription.reload();
          }}
        />
      ) : null}

      {renewingSub && sub ? (
        <Modal
          title="Renew subscription"
          subtitle={`Extend ${sub.planId} subscription for ${biz?.name || id}`}
          onClose={() => setRenewingSub(false)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setRenewingSub(false)}>
                Cancel
              </button>
              <button
                className="button button-primary"
                onClick={() => void handleRenewSubmit()}
                disabled={renewSub.loading}
              >
                {renewSub.loading ? 'Renewing…' : 'Renew'}
              </button>
            </>
          }
        >
          <div className="form-grid">
            <div className="form-field full">
              <label htmlFor="detail-renew-days">
                Extension Days <b>*</b>
              </label>
              <input
                id="detail-renew-days"
                type="number"
                min="1"
                value={extensionDays}
                onChange={(e) => setExtensionDays(e.target.value)}
              />
            </div>
            <div className="form-field full">
              <label htmlFor="detail-renew-note">Note (optional)</label>
              <input
                id="detail-renew-note"
                value={renewNote}
                onChange={(e) => setRenewNote(e.target.value)}
                placeholder="Reason for renewal"
              />
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
