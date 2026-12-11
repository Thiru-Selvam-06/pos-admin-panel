import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import {
  Activity,
  AlertTriangle,
  ArrowLeft,
  Building2,
  CheckCircle2,
  Cloud,
  Cpu,
  Lock,
  LogOut,
  RefreshCw,
  Rocket,
  Server,
  ServerCog,
  ShieldAlert,
  Smartphone,
  Trash2,
  Users,
  Wrench,
} from 'lucide-react';
import {
  useBusiness,
  useBusinessControls,
  useBusinessDiagnostics,
  useBusinessErrors,
  useBusinesses,
  useClearBusinessErrors,
  useDeleteBusinessError,
  useForceLogoutBusiness,
  useResolveBusinessError,
  useRevokeBusinessDevice,
  useUpdateBusinessMemberStatus,
} from '../data/useAdminData';
import { functionsApiClient } from '../lib/functions-api-client';
import { formatBusinessLabel, formatBusinessName, formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, MetricCard, Panel } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { PosDeviceTable } from '../components/PosDeviceTable';
import { ErrorLogDetails, ErrorLogPager } from '../components/ErrorLogSupport';
import { useToast } from '../components/Toast';
import { useConfirm } from '../components/ConfirmDialog';
import { AppRolloutsPanel } from '../components/AppRolloutsPanel';

type OperationsTab = 'all' | 'diagnostics' | 'devices' | 'team' | 'errors' | 'rollouts';

export function Operations(): React.JSX.Element {
  const { id: routeBusinessId } = useParams<{ id: string }>();
  const [searchParams, setSearchParams] = useSearchParams();
  const navigate = useNavigate();
  const toast = useToast();
  const confirmAction = useConfirm();

  const initialTab = (searchParams.get('tab') as OperationsTab | null) || 'all';
  const [activeTab, setActiveTab] = useState<OperationsTab>(
    ['all', 'diagnostics', 'devices', 'team', 'errors', 'rollouts'].includes(initialTab) ? initialTab : 'all',
  );

  const businesses = useBusinesses({ limit: 100 });
  const businessList = businesses.data?.items ?? [];

  const queryBusinessId = searchParams.get('businessId') || '';
  const selectedId = routeBusinessId || queryBusinessId || businessList[0]?.id || '';

  const business = useBusiness(selectedId || undefined);
  const controls = useBusinessControls(selectedId || undefined);
  const diagnostics = useBusinessDiagnostics(selectedId || undefined);
  const [errorPages, setErrorPages] = useState<string[]>([]);
  useEffect(() => setErrorPages([]), [selectedId]);
  const businessErrors = useBusinessErrors(
    { businessId: selectedId || undefined, limit: 50, cursor: errorPages.at(-1) },
    Boolean(selectedId),
  );

  const forceLogout = useForceLogoutBusiness();
  const updateMemberStatus = useUpdateBusinessMemberStatus();
  const revokeDevice = useRevokeBusinessDevice();
  const resolveErr = useResolveBusinessError();
  const deleteErr = useDeleteBusinessError();
  const clearErrs = useClearBusinessErrors();

  const biz = business.data;
  const reloadControls = controls.reload;

  useEffect(() => {
    if (!selectedId) return;
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') reloadControls();
    }, 30_000);
    return () => window.clearInterval(timer);
  }, [reloadControls, selectedId]);

  const handleSelectBusiness = (nextId: string) => {
    if (!nextId) return;
    if (routeBusinessId) {
      navigate(`/businesses/${encodeURIComponent(nextId)}/operations`);
    } else {
      setSearchParams(nextId ? { businessId: nextId } : {});
    }
  };

  const handleTabChange = (tab: OperationsTab) => {
    setActiveTab(tab);
    if (!routeBusinessId) {
      if (selectedId) {
        setSearchParams(tab === 'all' ? { businessId: selectedId } : { businessId: selectedId, tab });
      } else if (tab === 'rollouts') {
        setSearchParams({ tab: 'rollouts' });
      }
    }
  };

  const handleForceLogout = async () => {
    if (!selectedId || !biz) return;
    const ok = await confirmAction({
      title: 'Force logout all POS sessions',
      message: `Immediately revoke active Firebase refresh tokens for all team members of "${formatBusinessName(biz)}"? Users will need to sign in again.`,
      confirmLabel: 'Force logout all',
      danger: true,
    });
    if (!ok) return;
    try {
      const res = await forceLogout.mutate(selectedId);
      toast.success(`Forced sign-out across ${res.revokedUidsCount} user account(s).`);
      controls.reload();
      diagnostics.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to force logout sessions');
    }
  };

  const handleToggleMemberStatus = async (uid: string, currentStatus: 'ACTIVE' | 'REVOKED') => {
    if (!selectedId) return;
    const nextStatus = currentStatus === 'REVOKED' ? 'ACTIVE' : 'REVOKED';
    const ok = await confirmAction({
      title: nextStatus === 'REVOKED' ? 'Revoke member access' : 'Restore member access',
      message:
        nextStatus === 'REVOKED'
          ? `Revoke POS access for team member "${uid}" immediately?`
          : `Restore POS access for team member "${uid}"?`,
      confirmLabel: nextStatus === 'REVOKED' ? 'Revoke access' : 'Restore access',
      danger: nextStatus === 'REVOKED',
    });
    if (!ok) return;
    try {
      await updateMemberStatus.mutate(selectedId, uid, nextStatus);
      toast.success(nextStatus === 'REVOKED' ? 'Member access revoked' : 'Member access restored');
      controls.reload();
      diagnostics.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to update member access');
    }
  };

  const handleRevokeDevice = async (deviceId: string) => {
    if (!selectedId) return;
    const ok = await confirmAction({
      title: 'Revoke registered device',
      message: `Revoke device "${deviceId}"? This POS device will be blocked on its next entitlement/ticket check.`,
      confirmLabel: 'Revoke device',
      danger: true,
    });
    if (!ok) return;
    try {
      await revokeDevice.mutate(selectedId, deviceId);
      toast.success('POS device revoked');
      controls.reload();
      diagnostics.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to revoke device');
    }
  };

  const devicesList = controls.data?.devices ?? [];
  const membersList = controls.data?.members ?? [];
  const errorsList = businessErrors.data?.errors ?? [];

  const activeDevicesCount = useMemo(
    () => devicesList.filter((d) => d.status === 'ACTIVE').length,
    [devicesList],
  );
  const onlineDevicesCount = useMemo(() => {
    const now = Date.now();
    return devicesList.filter((d) => {
      if (d.status !== 'ACTIVE') return false;
      const endpointTimes = Object.values(d.endpointActivity ?? {})
        .map((ts) => (ts ? Date.parse(ts) : 0))
        .filter((ms) => Number.isFinite(ms));
      const latestMs = Math.max(
        d.lastSeenAt ? Date.parse(d.lastSeenAt) || 0 : 0,
        d.lastSyncAt ? Date.parse(d.lastSyncAt) || 0 : 0,
        ...endpointTimes,
      );
      return latestMs > 0 && now - latestMs < 300_000;
    }).length;
  }, [devicesList]);

  const unresolvedErrorsCount = useMemo(
    () => errorsList.filter((e) => !e.resolved).length,
    [errorsList],
  );

  const showDiagnostics = activeTab === 'all' || activeTab === 'diagnostics';
  const showDevices = activeTab === 'all' || activeTab === 'devices';
  const showTeam = activeTab === 'all' || activeTab === 'team';
  const showErrors = activeTab === 'all' || activeTab === 'errors';

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">OPERATIONS &amp; FLEET</div>
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem', flexWrap: 'wrap' }}>
            <h1>
              {biz ? `${formatBusinessName(biz)} — Operations` : 'POS Operations & Diagnostics'}
            </h1>
            {diagnostics.data ? (
              <Badge
                value={diagnostics.data.overallStatus}
                label={`${diagnostics.data.overallStatus} · ${diagnostics.data.score.passed}/${diagnostics.data.score.total} OK`}
              />
            ) : null}
          </div>
          <p>
            {routeBusinessId ? (
              <button
                type="button"
                className="text-action"
                style={{ padding: 0, display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }}
                onClick={() => navigate(`/businesses/${encodeURIComponent(routeBusinessId)}`)}
              >
                <ArrowLeft size={14} strokeWidth={2} /> Back to Business Profile
              </button>
            ) : (
              'Inspect backend & cloud connectivity, real mobile device status, team access, and crash telemetry.'
            )}
          </p>
        </div>

        <div className="heading-actions">
          {businessList.length > 0 ? (
            <label className="pos-inline-select" aria-label="Select business">
              <Building2 size={15} strokeWidth={2} />
              <select
                value={selectedId}
                onChange={(e) => handleSelectBusiness(e.target.value)}
              >
                {businessList.map((item) => (
                  <option key={item.id} value={item.id}>
                    {formatBusinessLabel(item)}
                  </option>
                ))}
              </select>
            </label>
          ) : null}
          {selectedId ? (
            <button
              type="button"
              className="button button-secondary"
              onClick={() => navigate(`/businesses/${encodeURIComponent(selectedId)}`)}
            >
              <Building2 size={14} strokeWidth={2} /> Business Profile
            </button>
          ) : null}
          {selectedId ? (
            <button
              type="button"
              className="button button-primary"
              onClick={() => {
                diagnostics.reload();
                controls.reload();
                businessErrors.reload();
              }}
            >
              <RefreshCw size={14} strokeWidth={2} /> Refresh All
            </button>
          ) : null}
        </div>
      </div>

      {!selectedId && activeTab !== 'rollouts' && businesses.loading ? (
        <LoadingRows count={4} />
      ) : !selectedId && activeTab !== 'rollouts' ? (
        <Panel title="No business selected">
          <EmptyState
            title="No businesses found"
            message="Create or select a business first to inspect its devices, diagnostics, and team access."
          />
        </Panel>
      ) : !selectedId && activeTab === 'rollouts' ? (
        <AppRolloutsPanel businesses={businessList} selectedBusinessId="" devices={[]} />
      ) : (
        <>
          <div className="metric-grid compact-metrics">
            <MetricCard
              label="Backend & Cloud"
              value={
                diagnostics.loading && !diagnostics.data
                  ? '—'
                  : diagnostics.data
                    ? `${diagnostics.data.score.passed}/${diagnostics.data.score.total} OK`
                    : 'Unknown'
              }
              hint={
                diagnostics.data
                  ? `${diagnostics.data.brokenConnections.length} broken · ${diagnostics.data.missingItems.length} missing`
                  : 'Click to inspect connection health'
              }
              tone={diagnostics.data?.overallStatus === 'HEALTHY' ? 'green' : 'amber'}
              icon={<ServerCog size={17} strokeWidth={1.9} />}
              onClick={() => handleTabChange('diagnostics')}
            />
            <MetricCard
              label="Connected Mobiles"
              value={controls.loading && !controls.data ? '—' : `${activeDevicesCount}`}
              hint={`${onlineDevicesCount} active now · ${devicesList.length - activeDevicesCount} revoked`}
              tone="blue"
              icon={<Smartphone size={17} strokeWidth={1.9} />}
              onClick={() => handleTabChange('devices')}
            />
            <MetricCard
              label="Team Access"
              value={controls.loading && !controls.data ? '—' : `${membersList.length}`}
              hint={`${membersList.filter((m) => m.status === 'ACTIVE').length} active · ${membersList.filter((m) => m.status === 'REVOKED').length} revoked`}
              tone="purple"
              icon={<Users size={17} strokeWidth={1.9} />}
              onClick={() => handleTabChange('team')}
            />
            <MetricCard
              label="Open Crash / Errors"
              value={businessErrors.loading && !businessErrors.data ? '—' : `${unresolvedErrorsCount}`}
              hint={`${errorsList.length} total recorded event(s)`}
              tone={unresolvedErrorsCount > 0 ? 'amber' : 'green'}
              icon={<AlertTriangle size={17} strokeWidth={1.9} />}
              onClick={() => handleTabChange('errors')}
            />
          </div>

          <div className="pos-ops-tabs" role="tablist" aria-label="Operations sections">
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'all'}
              className={`pos-ops-tab ${activeTab === 'all' ? 'active' : ''}`}
              onClick={() => handleTabChange('all')}
            >
              <Cpu size={14} strokeWidth={2} /> All Sections
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'diagnostics'}
              className={`pos-ops-tab ${activeTab === 'diagnostics' ? 'active' : ''}`}
              onClick={() => handleTabChange('diagnostics')}
            >
              <Server size={14} strokeWidth={2} /> Diagnostics
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'devices'}
              className={`pos-ops-tab ${activeTab === 'devices' ? 'active' : ''}`}
              onClick={() => handleTabChange('devices')}
            >
              <Smartphone size={14} strokeWidth={2} /> Connected Devices ({devicesList.length})
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'team'}
              className={`pos-ops-tab ${activeTab === 'team' ? 'active' : ''}`}
              onClick={() => handleTabChange('team')}
            >
              <Users size={14} strokeWidth={2} /> Team Access ({membersList.length})
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'errors'}
              className={`pos-ops-tab ${activeTab === 'errors' ? 'active' : ''}`}
              onClick={() => handleTabChange('errors')}
            >
              <AlertTriangle size={14} strokeWidth={2} /> Errors ({unresolvedErrorsCount})
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={activeTab === 'rollouts'}
              className={`pos-ops-tab ${activeTab === 'rollouts' ? 'active' : ''}`}
              onClick={() => handleTabChange('rollouts')}
            >
              <Rocket size={14} strokeWidth={2} /> App Rollouts
            </button>
          </div>

          {activeTab === 'rollouts' ? (
            <AppRolloutsPanel
              businesses={businessList}
              selectedBusinessId={selectedId}
              devices={devicesList}
            />
          ) : null}

          {showDiagnostics ? (
            <div id="diagnostics" style={{ marginBottom: '1.25rem' }}>
              <Panel
                title="Backend, Cloud & Operations Connection"
                subtitle="Live diagnostic inspector showing connection health, broken paths, and what configuration is missing"
                action={
                  <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    {diagnostics.data ? (
                      <Badge
                        value={diagnostics.data.overallStatus}
                        label={`${diagnostics.data.overallStatus} · ${diagnostics.data.score.passed}/${diagnostics.data.score.total} OK`}
                      />
                    ) : null}
                    <button
                      type="button"
                      className="button button-secondary"
                      onClick={() => diagnostics.reload()}
                    >
                      <RefreshCw size={14} strokeWidth={2} /> Re-run check
                    </button>
                  </div>
                }
              >
                {diagnostics.loading && !diagnostics.data ? (
                  <LoadingRows count={4} />
                ) : diagnostics.error ? (
                  <ErrorState message={diagnostics.error} onRetry={diagnostics.reload} />
                ) : diagnostics.data ? (
                  <div style={{ padding: 'var(--space-4)', display: 'grid', gap: '1.25rem' }}>
                    <div
                      style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
                        gap: '0.9rem',
                      }}
                    >
                      <div className="pos-pillar-card">
                        <div className="pos-pillar-head">
                          <span className="pos-pillar-title">
                            <Server size={15} strokeWidth={2} /> Admin Backend
                          </span>
                          <Badge value={diagnostics.data.pillars.adminBackend.status} />
                        </div>
                        <small className="muted">{diagnostics.data.pillars.adminBackend.summary}</small>
                        <small className="muted">
                          Sync:{' '}
                          {diagnostics.data.pillars.adminBackend.lastSyncAt
                            ? formatDate(diagnostics.data.pillars.adminBackend.lastSyncAt, reportingTimeZone)
                            : 'Never'}{' '}
                          · Devices: {diagnostics.data.pillars.adminBackend.activeDevices} active /{' '}
                          {diagnostics.data.pillars.adminBackend.revokedDevices} revoked
                        </small>
                      </div>

                      <div className="pos-pillar-card">
                        <div className="pos-pillar-head">
                          <span className="pos-pillar-title">
                            <Cloud size={15} strokeWidth={2} /> Cloud (Auth &amp; Firestore)
                          </span>
                          <Badge value={diagnostics.data.pillars.cloud.status} />
                        </div>
                        <small className="muted">{diagnostics.data.pillars.cloud.summary}</small>
                        <small className="muted">
                          Auth:{' '}
                          {diagnostics.data.pillars.cloud.authUserExists
                            ? diagnostics.data.pillars.cloud.authDisabled
                              ? 'Disabled'
                              : 'Active'
                            : 'Missing'}{' '}
                          · Members: {diagnostics.data.pillars.cloud.activeMembersCount} active
                        </small>
                      </div>

                      <div className="pos-pillar-card">
                        <div className="pos-pillar-head">
                          <span className="pos-pillar-title">
                            <Activity size={15} strokeWidth={2} /> Operations &amp; Billing
                          </span>
                          <Badge value={diagnostics.data.pillars.operations.status} />
                        </div>
                        <small className="muted">{diagnostics.data.pillars.operations.summary}</small>
                        <small className="muted">
                          Plan: {diagnostics.data.pillars.operations.planName} (
                          {diagnostics.data.pillars.operations.subscriptionStatus}) · Open errors:{' '}
                          {diagnostics.data.pillars.operations.unresolvedErrorCount}
                        </small>
                      </div>
                    </div>

                    <div
                      style={{
                        display: 'grid',
                        gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))',
                        gap: '1rem',
                      }}
                    >
                      <div className="pos-pillar-card" data-testid="broken-connections-box">
                        <h4 style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', marginBottom: '0.5rem' }}>
                          <ShieldAlert size={15} strokeWidth={2} />
                          Broken Connections ({diagnostics.data.brokenConnections.length})
                        </h4>
                        {diagnostics.data.brokenConnections.length === 0 ? (
                          <p className="muted" style={{ fontSize: '0.875rem', display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                            <CheckCircle2 size={14} strokeWidth={2} /> No broken connections detected.
                          </p>
                        ) : (
                          <ul style={{ margin: 0, paddingLeft: '1.15rem', display: 'grid', gap: '0.5rem', fontSize: '0.875rem' }}>
                            {diagnostics.data.brokenConnections.map((item) => (
                              <li key={item.id}>
                                <strong>{item.label}:</strong> {item.detail}
                                {item.actionHint ? (
                                  <div className="muted" style={{ marginTop: '0.15rem' }}>
                                    Fix: {item.actionHint}
                                  </div>
                                ) : null}
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>

                      <div className="pos-pillar-card" data-testid="missing-items-box">
                        <h4 style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', marginBottom: '0.5rem' }}>
                          <Wrench size={15} strokeWidth={2} />
                          Missing / Lacking Setup ({diagnostics.data.missingItems.length})
                        </h4>
                        {diagnostics.data.missingItems.length === 0 ? (
                          <p className="muted" style={{ fontSize: '0.875rem', display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                            <CheckCircle2 size={14} strokeWidth={2} /> Nothing missing across backend sync, cloud, or operations.
                          </p>
                        ) : (
                          <ul style={{ margin: 0, paddingLeft: '1.15rem', display: 'grid', gap: '0.5rem', fontSize: '0.875rem' }}>
                            {diagnostics.data.missingItems.map((item) => (
                              <li key={item.id}>
                                <strong>{item.label}:</strong> {item.detail}
                                {item.actionHint ? (
                                  <div className="muted" style={{ marginTop: '0.15rem' }}>
                                    Action: {item.actionHint}
                                  </div>
                                ) : null}
                              </li>
                            ))}
                          </ul>
                        )}
                      </div>
                    </div>

                    <div className="table-wrap">
                      <table>
                        <thead>
                          <tr>
                            <th>PILLAR</th>
                            <th>CHECK</th>
                            <th>STATUS</th>
                            <th>DETAIL &amp; REMEDIATION</th>
                          </tr>
                        </thead>
                        <tbody>
                          {diagnostics.data.checks.map((chk) => (
                            <tr key={chk.id}>
                              <td><code>{chk.pillar.replace('_', ' ')}</code></td>
                              <td><strong>{chk.label}</strong></td>
                              <td><Badge value={chk.status} /></td>
                              <td>
                                <div>{chk.detail}</div>
                                {chk.actionHint ? (
                                  <small className="muted">Fix: {chk.actionHint}</small>
                                ) : null}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  </div>
                ) : null}
              </Panel>
            </div>
          ) : null}

          {showDevices ? (
            <section id="business-devices" className="pos-section-anchor" style={{ marginBottom: '1.25rem' }}>
              <Panel
                title="Connected devices"
                subtitle="Real Android mobile status, sync heartbeat, app version, and remote diagnostics"
                action={
                  <button type="button" className="button button-secondary" onClick={reloadControls}>
                    <RefreshCw size={14} strokeWidth={2} /> Refresh devices
                  </button>
                }
              >
                <div style={{ padding: 'var(--space-4)' }}>
                  {controls.loading && !controls.data ? (
                    <LoadingRows count={3} />
                  ) : controls.error ? (
                    <ErrorState message={controls.error} onRetry={reloadControls} />
                  ) : (
                    <PosDeviceTable
                      key={selectedId}
                      devices={devicesList}
                      currentVersion={controls.data?.reportPolicyVersion}
                      busy={revokeDevice.loading}
                      onRevoke={(deviceId) => void handleRevokeDevice(deviceId)}
                      businessId={selectedId}
                      onSupport={
                        biz?.status === 'ACTIVE'
                          ? async (deviceId, action) => {
                              try {
                                await functionsApiClient.requestDeviceSupport(selectedId, deviceId, action);
                                toast.success('Support action queued for this device');
                                await controls.reload();
                              } catch (error) {
                                toast.error(
                                  error instanceof Error ? error.message : 'Could not queue the support action',
                                );
                              }
                            }
                          : undefined
                      }
                      onRestore={(deviceId) =>
                        void functionsApiClient
                          .restorePosDevice(selectedId, deviceId)
                          .then(() => {
                            reloadControls();
                            toast.success('POS device restored');
                          })
                          .catch((error) =>
                            toast.error(error instanceof Error ? error.message : 'Device restore failed'),
                          )
                      }
                    />
                  )}
                </div>
              </Panel>
            </section>
          ) : null}

          {showTeam ? (
            <section id="business-team-access" className="pos-section-anchor" style={{ marginBottom: '1.25rem' }}>
              <Panel
                title="Team access"
                subtitle="Review and control which users can open this business on Android POS"
                action={
                  <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                    <CapabilityGate capability="biz.edit">
                      <Link
                        className="button button-secondary"
                        to={`/users?business=${encodeURIComponent(selectedId)}`}
                      >
                        <Users size={14} strokeWidth={2} /> Manage staff access
                      </Link>
                    </CapabilityGate>
                    <button
                      type="button"
                      className="button button-secondary"
                      onClick={() => controls.reload()}
                    >
                      <RefreshCw size={14} strokeWidth={2} /> Refresh
                    </button>
                    <CapabilityGate capability="biz.edit">
                      <button
                        type="button"
                        className="button button-danger"
                        disabled={forceLogout.loading}
                        onClick={() => void handleForceLogout()}
                      >
                        <LogOut size={14} strokeWidth={2} />
                        {forceLogout.loading ? 'Signing out…' : 'Force logout all sessions'}
                      </button>
                    </CapabilityGate>
                  </div>
                }
              >
                {controls.loading && !controls.data ? (
                  <LoadingRows count={3} />
                ) : controls.error ? (
                  <ErrorState message={controls.error} onRetry={controls.reload} />
                ) : (
                  <div style={{ padding: 'var(--space-4)', display: 'grid', gap: '1.25rem' }}>
                    {controls.data?.forceReauthAt ? (
                      <div className="notice">
                        <span><Lock size={14} strokeWidth={2} /></span>
                        <p>
                          Last forced sign-out:{' '}
                          <strong>{formatDate(controls.data.forceReauthAt, reportingTimeZone)}</strong>
                        </p>
                      </div>
                    ) : null}

                    <div>
                      <h4 style={{ marginBottom: '0.5rem', display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                        <Users size={15} strokeWidth={2} /> Team Members ({membersList.length})
                      </h4>
                      {membersList.length === 0 ? (
                        <p className="muted" style={{ fontSize: '0.875rem' }}>
                          No team member records found beyond owner metadata.
                        </p>
                      ) : (
                        <div className="table-wrap">
                          <table>
                            <thead>
                              <tr>
                                <th>USER / EMAIL</th>
                                <th>ROLE</th>
                                <th>STATUS</th>
                                <th>UPDATED</th>
                                <th>ACTIONS</th>
                              </tr>
                            </thead>
                            <tbody>
                              {membersList.map((member) => (
                                <tr key={member.uid}>
                                  <td>
                                    <strong>
                                      {member.displayName ||
                                        member.email ||
                                        member.phone ||
                                        (member.role === 'OWNER' ? 'Business owner' : 'Staff member')}
                                    </strong>
                                    {(member.email || member.phone) && (
                                      <div className="table-sub">{[member.email, member.phone].filter(Boolean).join(' · ')}</div>
                                    )}
                                    <details className="pos-technical pos-identity-detail">
                                      <summary>Account ID</summary>
                                      <code>{member.uid}</code>
                                    </details>
                                  </td>
                                  <td><Badge value={member.role} /></td>
                                  <td><Badge value={member.status} /></td>
                                  <td>{formatDate(member.updatedAt || member.joinedAt, reportingTimeZone)}</td>
                                  <td>
                                    <CapabilityGate capability="biz.edit">
                                      <button
                                        type="button"
                                        className={member.status === 'REVOKED' ? 'button button-primary' : 'button button-danger'}
                                        disabled={updateMemberStatus.loading}
                                        onClick={() =>
                                          void handleToggleMemberStatus(
                                            member.uid,
                                            member.status === 'REVOKED' ? 'REVOKED' : 'ACTIVE',
                                          )
                                        }
                                      >
                                        {member.status === 'REVOKED' ? 'Restore access' : 'Revoke access'}
                                      </button>
                                    </CapabilityGate>
                                  </td>
                                </tr>
                              ))}
                            </tbody>
                          </table>
                        </div>
                      )}
                    </div>
                  </div>
                )}
              </Panel>
            </section>
          ) : null}

          {showErrors ? (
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
                    <RefreshCw size={14} strokeWidth={2} /> Refresh
                  </button>
                  {errorsList.length > 0 ? (
                    <CapabilityGate capability="biz.edit">
                      <button
                        type="button"
                        className="button button-danger"
                        onClick={() => {
                          void confirmAction({
                            title: 'Clear business error logs',
                            message: 'Clear all error logs for this business?',
                            confirmLabel: 'Clear all',
                            danger: true,
                          }).then((ok) => {
                            if (!ok) return;
                            void clearErrs
                              .mutate(selectedId)
                              .then(() => {
                                toast.success('Business error logs cleared');
                                businessErrors.reload();
                              })
                              .catch((e) =>
                                toast.error(e instanceof Error ? e.message : 'Failed to clear logs'),
                              );
                          });
                        }}
                      >
                        <Trash2 size={14} strokeWidth={2} /> Clear all
                      </button>
                    </CapabilityGate>
                  ) : null}
                </div>
              }
            >
              {businessErrors.loading && !businessErrors.data ? (
                <LoadingRows count={3} />
              ) : businessErrors.error ? (
                <ErrorState message={businessErrors.error} onRetry={businessErrors.reload} />
              ) : errorsList.length === 0 ? (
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
                      {errorsList.map((errLog) => (
                        <tr key={errLog.id}>
                          <td>
                            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', alignItems: 'flex-start' }}>
                              <Badge value={errLog.severity} />
                              {errLog.resolved ? <Badge value="RESOLVED" /> : null}
                            </div>
                          </td>
                          <td>
                            <strong>{errLog.message}</strong>
                            {errLog.code || errLog.screen ? (
                              <div>
                                <small className="muted">
                                  {[errLog.code, errLog.screen].filter(Boolean).join(' · ')}
                                </small>
                              </div>
                            ) : null}
                            <ErrorLogDetails
                              error={errLog}
                              onSaveNote={async (note) => {
                                await resolveErr.mutate(errLog.id, errLog.resolved, note);
                                businessErrors.reload();
                              }}
                            />
                          </td>
                          <td>
                            <div>{errLog.model || errLog.deviceId || '—'}</div>
                            {errLog.appVersion ? (
                              <small className="muted">
                                v{errLog.appVersion}
                                {errLog.appVersionCode && ` · build ${errLog.appVersionCode}`}
                              </small>
                            ) : null}
                          </td>
                          <td>{formatDate(errLog.occurredAt || errLog.createdAt, reportingTimeZone)}</td>
                          <td>
                            <CapabilityGate capability="biz.edit">
                              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem', alignItems: 'flex-start' }}>
                                <button
                                  type="button"
                                  className="text-action"
                                  onClick={() => {
                                    void resolveErr
                                      .mutate(errLog.id, !errLog.resolved)
                                      .then(() => {
                                        toast.success(errLog.resolved ? 'Marked unresolved' : 'Marked resolved');
                                        businessErrors.reload();
                                      })
                                      .catch((e) =>
                                        toast.error(e instanceof Error ? e.message : 'Failed to update status'),
                                      );
                                  }}
                                >
                                  {errLog.resolved ? 'Reopen' : 'Resolve'}
                                </button>
                                <button
                                  type="button"
                                  className="text-action text-danger"
                                  onClick={() => {
                                    void deleteErr
                                      .mutate(errLog.id)
                                      .then(() => {
                                        toast.success('Error log deleted');
                                        businessErrors.reload();
                                      })
                                      .catch((e) =>
                                        toast.error(e instanceof Error ? e.message : 'Failed to delete log'),
                                      );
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
              <ErrorLogPager
                hasPrevious={errorPages.length > 0}
                hasNext={Boolean(businessErrors.data?.cursor)}
                busy={businessErrors.loading}
                onPrevious={() => setErrorPages((pages) => pages.slice(0, -1))}
                onNext={() => {
                  if (businessErrors.data?.cursor) {
                    setErrorPages([...errorPages, businessErrors.data.cursor]);
                  }
                }}
              />
            </Panel>
          ) : null}
        </>
      )}
    </section>
  );
}
