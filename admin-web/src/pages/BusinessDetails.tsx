import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  useAccount,
  useBusiness,
  useBusinessErrors,
  useClearBusinessErrors,
  useDeleteBusinessError,
  useDisableAccount,
  useEntitlementCatalog,
  usePlans,
  useRenewSubscription,
  useResolveBusinessError,
  useResumeBusiness,
  useResumeSubscription,
  useSubscription,
  useSuspendBusiness,
  useSuspendSubscription,
  useUpdateBusinessAccess,
} from '../data/useAdminData';
import { downloadBusinessReport } from '../lib/api-client';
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
  const catalog = useEntitlementCatalog();
  const plans = usePlans();
  const businessErrors = useBusinessErrors({ businessId: id, limit: 50 }, Boolean(id));

  const suspendBiz = useSuspendBusiness();
  const resumeBiz = useResumeBusiness();
  const disableAcc = useDisableAccount();
  const suspendSub = useSuspendSubscription();
  const resumeSub = useResumeSubscription();
  const renewSub = useRenewSubscription();
  const updateAccess = useUpdateBusinessAccess();
  const resolveErr = useResolveBusinessError();
  const deleteErr = useDeleteBusinessError();
  const clearErrs = useClearBusinessErrors();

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

  const [capOverrides, setCapOverrides] = useState<Record<string, 'inherit' | 'allow' | 'restrict'>>({});
  const [bizLimitOverride, setBizLimitOverride] = useState('');
  const [deviceLimitOverride, setDeviceLimitOverride] = useState('');
  const [userLimitOverride, setUserLimitOverride] = useState('');
  const [overrideNote, setOverrideNote] = useState('');
  const [downloadingKey, setDownloadingKey] = useState<string | null>(null);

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

  useEffect(() => {
    const ov = biz?.accessOverrides;
    const nextCaps: Record<string, 'inherit' | 'allow' | 'restrict'> = {};
    if (ov?.capabilities) {
      for (const [k, val] of Object.entries(ov.capabilities)) {
        if (typeof val === 'boolean') {
          nextCaps[k] = val ? 'allow' : 'restrict';
        }
      }
    }
    setCapOverrides(nextCaps);
    setBizLimitOverride(ov?.limits?.businessLimit !== undefined ? String(ov.limits.businessLimit) : '');
    setDeviceLimitOverride(ov?.limits?.deviceLimit !== undefined ? String(ov.limits.deviceLimit) : '');
    setUserLimitOverride(ov?.limits?.userLimit !== undefined ? String(ov.limits.userLimit) : '');
    setOverrideNote(ov?.note ?? '');
  }, [biz]);

  const assignedPlanCapabilities = useMemo(() => {
    if (!sub || sub.isUnassignedTrial) return {} as Record<string, boolean | number | string>;
    const planDoc = (plans.data?.plans ?? []).find((p) => p.planId === sub.planId);
    const ver = planDoc?.versions.find((v) => v.version === sub.planVersion) ?? planDoc?.versions[0];
    return ver?.capabilities ?? {};
  }, [plans.data?.plans, sub]);

  const featureItems = useMemo(() => {
    const groups = catalog.data?.groups ?? [];
    const seen = new Set<string>();
    const list: { key: string; label: string; category: string }[] = [];
    for (const group of groups) {
      for (const cap of group.capabilities) {
        if (!seen.has(cap.key)) {
          seen.add(cap.key);
          list.push({ key: cap.key, label: cap.label, category: group.label });
        }
      }
    }
    for (const key of Object.keys(capOverrides)) {
      if (!seen.has(key)) {
        seen.add(key);
        list.push({ key, label: key, category: 'Custom' });
      }
    }
    return list;
  }, [catalog.data?.groups, capOverrides]);

  const handleDownloadReport = async (type: 'full' | 'sales30d', format: 'csv' | 'json') => {
    if (!biz) return;
    const key = `${type}-${format}`;
    setDownloadingKey(key);
    try {
      const result = await downloadBusinessReport(biz.id, type, format);
      const url = URL.createObjectURL(result.blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = result.filename;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      toast.success(`Downloaded ${result.filename}`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to generate report');
    } finally {
      setDownloadingKey(null);
    }
  };

  const handleSaveOverrides = async () => {
    if (!biz) return;
    const capabilities: Record<string, boolean> = {};
    for (const [key, mode] of Object.entries(capOverrides)) {
      if (mode === 'allow') capabilities[key] = true;
      else if (mode === 'restrict') capabilities[key] = false;
    }

    const limits: { businessLimit?: number; deviceLimit?: number; userLimit?: number } = {};
    if (bizLimitOverride.trim() !== '') {
      const n = Number(bizLimitOverride);
      if (!Number.isFinite(n) || n < 1) {
        toast.warning('Business limit must be at least 1.');
        return;
      }
      limits.businessLimit = Math.floor(n);
    }
    if (deviceLimitOverride.trim() !== '') {
      const n = Number(deviceLimitOverride);
      if (!Number.isFinite(n) || n < 1) {
        toast.warning('Device limit must be at least 1.');
        return;
      }
      limits.deviceLimit = Math.floor(n);
    }
    if (userLimitOverride.trim() !== '') {
      const n = Number(userLimitOverride);
      if (!Number.isFinite(n) || n < 1) {
        toast.warning('User limit must be at least 1.');
        return;
      }
      limits.userLimit = Math.floor(n);
    }

    try {
      await updateAccess.mutate(biz.id, {
        capabilities,
        limits,
        note: overrideNote.trim() || undefined,
      });
      toast.success('Business access overrides saved');
      business.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to update access overrides');
    }
  };

  const handleResetOverrides = async () => {
    if (!biz || !confirm('Reset all custom overrides so this business follows its assigned plan defaults?')) return;
    try {
      await updateAccess.mutate(biz.id, { capabilities: {}, limits: {}, note: '' });
      toast.success('Access overrides cleared');
      business.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to reset access overrides');
    }
  };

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
        <>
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

          <Panel
            title="On-Demand Reports"
            subtitle="Generated live when downloaded — nothing is stored in Firebase or the admin console"
          >
            <div style={{ padding: 'var(--space-4)', display: 'flex', flexDirection: 'column', gap: '0.75rem' }}>
              <p className="muted" style={{ margin: 0, fontSize: '0.88rem' }}>
                Export live inventory items, stock ledger entries, outlets, team members, or last 30 days sales records directly to your computer.
              </p>
              <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="button button-primary"
                  disabled={downloadingKey !== null}
                  onClick={() => void handleDownloadReport('full', 'csv')}
                >
                  {downloadingKey === 'full-csv' ? 'Generating CSV…' : 'Download Full Business Report (CSV)'}
                </button>
                <button
                  type="button"
                  className="button button-secondary"
                  disabled={downloadingKey !== null}
                  onClick={() => void handleDownloadReport('full', 'json')}
                >
                  {downloadingKey === 'full-json' ? 'Generating JSON…' : 'Download Full Business Report (JSON)'}
                </button>
                <button
                  type="button"
                  className="button button-primary"
                  disabled={downloadingKey !== null}
                  onClick={() => void handleDownloadReport('sales30d', 'csv')}
                >
                  {downloadingKey === 'sales30d-csv' ? 'Generating CSV…' : 'Download Last 30 Days Sales (CSV)'}
                </button>
                <button
                  type="button"
                  className="button button-secondary"
                  disabled={downloadingKey !== null}
                  onClick={() => void handleDownloadReport('sales30d', 'json')}
                >
                  {downloadingKey === 'sales30d-json' ? 'Generating JSON…' : 'Download Last 30 Days Sales (JSON)'}
                </button>
              </div>
            </div>
          </Panel>
        </div>

          <Panel
            title="Feature Access & Limit Overrides"
            subtitle="Extend or restrict specific features regardless of the assigned plan allowances"
          >
            <CapabilityGate
              capability="biz.edit"
              fallback={<p className="muted">You need business edit permissions to configure access overrides.</p>}
            >
              <div style={{ padding: 'var(--space-4)', display: 'flex', flexDirection: 'column', gap: '1rem' }}>
                {featureItems.length > 0 ? (
                  <div className="table-wrap">
                    <table>
                      <thead>
                        <tr>
                          <th>FEATURE</th>
                          <th>PLAN ALLOWANCE</th>
                          <th>OVERRIDE</th>
                        </tr>
                      </thead>
                      <tbody>
                        {featureItems.map((feat) => {
                          const planVal = assignedPlanCapabilities[feat.key];
                          const mode = capOverrides[feat.key] ?? 'inherit';
                          return (
                            <tr key={feat.key}>
                              <td>
                                <strong>{feat.label}</strong>
                                <div><small className="muted"><code>{feat.key}</code> · {feat.category}</small></div>
                              </td>
                              <td>
                                {hasAssignedPlan ? (
                                  <Badge
                                    value={planVal ? 'ACTIVE' : 'DISABLED'}
                                    label={planVal ? 'Allowed by plan' : 'Not in plan'}
                                  />
                                ) : (
                                  <span className="muted">Trial / Unassigned</span>
                                )}
                              </td>
                              <td>
                                <select
                                  aria-label={`Override ${feat.label}`}
                                  value={mode}
                                  onChange={(e) =>
                                    setCapOverrides((prev) => ({
                                      ...prev,
                                      [feat.key]: e.target.value as 'inherit' | 'allow' | 'restrict',
                                    }))
                                  }
                                >
                                  <option value="inherit">Inherit from plan</option>
                                  <option value="allow">Allow (Extend access)</option>
                                  <option value="restrict">Restrict (Block access)</option>
                                </select>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <p className="muted">No entitlement catalog features loaded yet.</p>
                )}

                <div className="form-grid">
                  <div className="form-field">
                    <label htmlFor="override-biz-limit">Business limit override</label>
                    <input
                      id="override-biz-limit"
                      type="number"
                      min={1}
                      placeholder="Inherit from plan"
                      value={bizLimitOverride}
                      onChange={(e) => setBizLimitOverride(e.target.value)}
                    />
                  </div>
                  <div className="form-field">
                    <label htmlFor="override-device-limit">Device limit override</label>
                    <input
                      id="override-device-limit"
                      type="number"
                      min={1}
                      placeholder="Inherit from plan"
                      value={deviceLimitOverride}
                      onChange={(e) => setDeviceLimitOverride(e.target.value)}
                    />
                  </div>
                  <div className="form-field">
                    <label htmlFor="override-user-limit">User limit override</label>
                    <input
                      id="override-user-limit"
                      type="number"
                      min={1}
                      placeholder="Inherit from plan"
                      value={userLimitOverride}
                      onChange={(e) => setUserLimitOverride(e.target.value)}
                    />
                  </div>
                </div>

                <div className="form-field">
                  <label htmlFor="override-note">Override note (audit reason)</label>
                  <input
                    id="override-note"
                    value={overrideNote}
                    onChange={(e) => setOverrideNote(e.target.value)}
                    placeholder="e.g., Extended multi-outlet report access for pilot store"
                    maxLength={280}
                  />
                </div>

                <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="button button-secondary"
                    disabled={updateAccess.loading}
                    onClick={() => void handleResetOverrides()}
                  >
                    Reset to plan defaults
                  </button>
                  <button
                    type="button"
                    className="button button-primary"
                    disabled={updateAccess.loading}
                    onClick={() => void handleSaveOverrides()}
                  >
                    {updateAccess.loading ? 'Saving…' : 'Save access overrides'}
                  </button>
                </div>
              </div>
            </CapabilityGate>
          </Panel>

          <Panel
            title="Business Error & Crash Logs"
            subtitle="App crash, sync, and runtime telemetry reported from this business's POS devices"
            action={
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button
                  type="button"
                  className="button button-secondary"
                  onClick={() => businessErrors.reload()}
                >
                  Refresh
                </button>
                {(businessErrors.data?.errors ?? []).length > 0 ? (
                  <CapabilityGate capability="biz.edit">
                    <button
                      type="button"
                      className="button button-danger"
                      onClick={() => {
                        if (!confirm('Clear all error logs for this business?')) return;
                        void clearErrs.mutate(biz.id).then(() => {
                          toast.success('Business error logs cleared');
                          businessErrors.reload();
                        }).catch((e) => toast.error(e instanceof Error ? e.message : 'Failed to clear logs'));
                      }}
                    >
                      Clear all
                    </button>
                  </CapabilityGate>
                ) : null}
              </div>
            }
          >
            {businessErrors.loading ? (
              <LoadingRows count={3} />
            ) : businessErrors.error ? (
              <ErrorState message={businessErrors.error} onRetry={businessErrors.reload} />
            ) : (businessErrors.data?.errors ?? []).length === 0 ? (
              <EmptyState
                title="No reported errors"
                message="Errors reported by the Android POS app via POST /client/errors will appear here."
              />
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>SEVERITY / STATUS</th>
                      <th>ERROR MESSAGE &amp; SCREEN</th>
                      <th>DEVICE / APP</th>
                      <th>TIME</th>
                      <th>ACTIONS</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(businessErrors.data?.errors ?? []).map((errLog) => (
                      <tr key={errLog.id}>
                        <td>
                          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', alignItems: 'flex-start' }}>
                            <Badge value={errLog.severity} />
                            {errLog.resolved ? <Badge value="RESOLVED" /> : null}
                          </div>
                        </td>
                        <td>
                          <strong>{errLog.message}</strong>
                          {(errLog.code || errLog.screen) ? (
                            <div>
                              <small className="muted">
                                {[errLog.code, errLog.screen].filter(Boolean).join(' · ')}
                              </small>
                            </div>
                          ) : null}
                          {errLog.stackTrace ? (
                            <details style={{ marginTop: '0.25rem' }}>
                              <summary className="text-action" style={{ display: 'inline', cursor: 'pointer' }}>
                                Stack trace
                              </summary>
                              <pre className="json-diff-block" style={{ marginTop: '0.35rem' }}>{errLog.stackTrace}</pre>
                            </details>
                          ) : null}
                        </td>
                        <td>
                          <div>{errLog.deviceId || '—'}</div>
                          {errLog.appVersion ? <small className="muted">v{errLog.appVersion}</small> : null}
                        </td>
                        <td>{formatDate(new Date(errLog.createdAt).getTime(), reportingTimeZone)}</td>
                        <td>
                          <CapabilityGate capability="biz.edit">
                            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem', alignItems: 'flex-start' }}>
                              <button
                                type="button"
                                className="text-action"
                                onClick={() => {
                                  void resolveErr.mutate(errLog.id, !errLog.resolved).then(() => {
                                    toast.success(errLog.resolved ? 'Marked unresolved' : 'Marked resolved');
                                    businessErrors.reload();
                                  }).catch((e) => toast.error(e instanceof Error ? e.message : 'Failed to update status'));
                                }}
                              >
                                {errLog.resolved ? 'Reopen' : 'Resolve'}
                              </button>
                              <button
                                type="button"
                                className="text-action text-danger"
                                onClick={() => {
                                  void deleteErr.mutate(errLog.id).then(() => {
                                    toast.success('Error log deleted');
                                    businessErrors.reload();
                                  }).catch((e) => toast.error(e instanceof Error ? e.message : 'Failed to delete log'));
                                }}
                              >
                                Delete
                              </button>
                            </div>
                          </CapabilityGate>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Panel>
        </>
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
