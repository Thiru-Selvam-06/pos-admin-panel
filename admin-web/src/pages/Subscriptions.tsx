import { useState } from 'react';
import { useStats } from '../data/useAdminData';
import { apiClient } from '../lib/api-client';
import type { Subscription } from '@pos-admin/shared';
import { LoadingRows, SearchInput, Modal, ErrorState } from '../components/ui';

const STATUS_TABS = ['ALL', 'TRIAL', 'PAID', 'EXPIRING', 'FROZEN'] as const;
type StatusTab = typeof STATUS_TABS[number];

export function Subscriptions(): React.JSX.Element {
  const [activeTab, setActiveTab] = useState<StatusTab>('ALL');
  const [search, setSearch] = useState('');
  const [adding, setAdding] = useState(false);
  const [suspending, setSuspending] = useState<string | null>(null);
  const [resuming, setResuming] = useState<string | null>(null);
  const [viewing, setViewing] = useState<Subscription | null>(null);

  const stats = useStats();

  const counts = stats.data?.subscriptionCounts;
  const total = counts?.total ?? 0;
  const trial = counts?.TRIAL ?? 0;
  const paid = counts?.PAID ?? 0;
  const expiring = counts?.EXPIRING ?? 0;
  const frozen = counts?.FROZEN ?? 0;

  const metric = (value: number): string =>
    stats.loading || stats.error ? '—' : String(value);

  const handleAssign = async (businessId: string, planId: string, planVersion: number) => {
    try {
      await apiClient.assignPlan(businessId, { planId, planVersion });
      stats.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to assign plan');
    }
  };

  const handleSuspend = async (businessId: string, reason: string) => {
    try {
      await apiClient.suspendSubscription(businessId, reason);
      setSuspending(null);
      stats.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to suspend subscription');
    }
  };

  const handleResume = async (businessId: string) => {
    try {
      await apiClient.resumeSubscription(businessId);
      setResuming(null);
      stats.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to resume subscription');
    }
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ACCESS & PLANS</div>
          <h1>Subscriptions</h1>
          <p>Assign and manage subscription plans for businesses.</p>
        </div>
        <div className="heading-actions">
          <button className="button button-primary" onClick={() => setAdding(true)}>
            ＋ Assign plan
          </button>
        </div>
      </div>

      {stats.error ? <ErrorState message={stats.error} onRetry={stats.reload} /> : null}

      <div className="metric-grid compact-metrics">
        <article className="metric-card"><div className="metric-top"><span>Active</span><span className="metric-icon green">✓</span></div><div className="metric-value">{metric(paid)}</div><div className="metric-foot"><span className="muted">Currently valid</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Trial</span><span className="metric-icon blue">◷</span></div><div className="metric-value">{metric(trial)}</div><div className="metric-foot"><span className="muted">Trial access</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Expiring in 7 days</span><span className="metric-icon amber">⌛</span></div><div className="metric-value">{metric(expiring)}</div><div className="metric-foot"><span className="muted">Renewal attention</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Frozen</span><span className="metric-icon purple">◎</span></div><div className="metric-value">{metric(frozen)}</div><div className="metric-foot"><span className="muted">Suspended or expired</span></div></article>
        <article className="metric-card"><div className="metric-top"><span>Total</span><span className="metric-icon amber">▤</span></div><div className="metric-value">{metric(total)}</div><div className="metric-foot"><span className="muted">All subscriptions</span></div></article>
      </div>

      <article className="panel list-panel">
        <div className="list-toolbar">
          <div className="tab-filters" role="tablist">
            {STATUS_TABS.map((tab) => (
              <button key={tab} role="tab" aria-selected={activeTab === tab}
                className={`filter-tab ${activeTab === tab ? 'active' : ''}`}
                onClick={() => { setActiveTab(tab); }}>
                {tab.replaceAll('_', ' ')}
              </button>
            ))}
          </div>
          <div className="toolbar-actions">
            <SearchInput value={search} onChange={(value) => { setSearch(value); }} placeholder="Search business ID or plan" />
          </div>
        </div>

        <div className="table-wrap">
          {stats.loading ? (
            <LoadingRows count={5} />
          ) : stats.error ? (
            <ErrorState message={stats.error} onRetry={stats.reload} />
          ) : (
            <div className="empty-compact">
              <div className="calendar-symbol">▣</div>
              <strong>Per-business subscription management</strong>
              <p>Subscription details are managed per business. Use the Businesses page to view a business, then assign, suspend, or resume its subscription from the business detail view.</p>
              <p className="muted">Global subscription counts are shown above. Individual subscription CRUD is available via the API endpoints per business ID.</p>
            </div>
          )}
        </div>

        <div className="table-footer">
          <span>Total subscriptions: <b>{total}</b></span>
        </div>
      </article>

      {adding ? (
        <Modal title="Assign plan" subtitle="Assign a subscription plan to a business." onClose={() => setAdding(false)}
          footer={<>
            <button className="button button-secondary" onClick={() => setAdding(false)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const businessId = (document.getElementById('assign-business-id') as HTMLInputElement).value;
              const planId = (document.getElementById('assign-plan-id') as HTMLInputElement).value;
              const planVersion = Number((document.getElementById('assign-plan-version') as HTMLInputElement).value);
              if (!businessId || !planId || !planVersion) { alert('Fill all fields'); return; }
              void handleAssign(businessId, planId, planVersion);
            }}>Assign</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Business ID <b>*</b></label><input id="assign-business-id" /></div>
            <div className="form-field"><label>Plan ID <b>*</b></label><input id="assign-plan-id" /></div>
            <div className="form-field"><label>Plan version <b>*</b></label><input type="number" value={1} id="assign-plan-version" /></div>
          </div>
        </Modal>
      ) : null}

      {suspending ? (
        <Modal title="Suspend subscription" subtitle="Suspend the subscription for a business." onClose={() => setSuspending(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setSuspending(null)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const businessId = (document.getElementById('suspend-business-id') as HTMLInputElement).value;
              const reason = (document.getElementById('suspend-reason') as HTMLInputElement).value;
              if (!businessId || !reason) { alert('Fill all fields'); return; }
              void handleSuspend(businessId, reason);
            }}>Suspend</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Business ID <b>*</b></label><input id="suspend-business-id" /></div>
            <div className="form-field"><label>Reason <b>*</b></label><input id="suspend-reason" /></div>
          </div>
        </Modal>
      ) : null}

      {resuming ? (
        <Modal title="Resume subscription" subtitle="Resume a suspended subscription." onClose={() => setResuming(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setResuming(null)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const businessId = (document.getElementById('resume-business-id') as HTMLInputElement).value;
              if (!businessId) { alert('Enter business ID'); return; }
              void handleResume(businessId);
            }}>Resume</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Business ID <b>*</b></label><input id="resume-business-id" /></div>
          </div>
        </Modal>
      ) : null}

      {viewing ? (
        <Modal title="Subscription details" subtitle={viewing.businessId} onClose={() => setViewing(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setViewing(null)}>Close</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Business ID</label><span>{viewing.businessId}</span></div>
            <div className="form-field"><label>Plan ID</label><span>{viewing.planId}</span></div>
            <div className="form-field"><label>Plan version</label><span>{String(viewing.planVersion)}</span></div>
            <div className="form-field"><label>State</label><span>{viewing.state ?? '—'}</span></div>
            <div className="form-field"><label>Trial ends at</label><span>{viewing.trialEndsAt ?? '—'}</span></div>
            <div className="form-field"><label>Paid until</label><span>{viewing.paidUntil ?? '—'}</span></div>
            <div className="form-field"><label>Admin override</label><span>{viewing.adminOverride ?? '—'}</span></div>
            <div className="form-field"><label>Computed at</label><span>{viewing.stateComputedAt ?? '—'}</span></div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
