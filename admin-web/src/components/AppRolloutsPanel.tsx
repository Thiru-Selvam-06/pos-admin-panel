import { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Layers,
  Plus,
  RefreshCw,
  Rocket,
  ShieldAlert,
  Sparkles,
  StopCircle,
  Trash2,
} from 'lucide-react';
import {
  useAppReleases,
  useAppRollouts,
  useCreateAppRelease,
  useDeactivateAppRollout,
  useDeleteAppRelease,
  useTriggerAppRollout,
} from '../data/useAdminData';
import type { AppRolloutAudience, AppRolloutMode, Business, BusinessDevice } from '../types/api';
import { formatBusinessLabel, formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Panel } from './ui';
import { CapabilityGate } from './CapabilityGate';
import { useToast } from './Toast';
import { useConfirm } from './ConfirmDialog';

function parseFlagsInput(text: string): Record<string, boolean | string | number> | undefined {
  const trimmed = text.trim();
  if (!trimmed) return undefined;
  const out: Record<string, boolean | string | number> = {};
  for (const line of trimmed.split(/\r?\n/)) {
    const clean = line.trim();
    if (!clean) continue;
    const eqIdx = clean.indexOf('=');
    if (eqIdx <= 0) continue;
    const key = clean.slice(0, eqIdx).trim();
    const rawVal = clean.slice(eqIdx + 1).trim();
    if (!key) continue;
    if (rawVal === 'true') out[key] = true;
    else if (rawVal === 'false') out[key] = false;
    else if (/^-?\d+(\.\d+)?$/.test(rawVal)) out[key] = Number(rawVal);
    else out[key] = rawVal;
  }
  return Object.keys(out).length > 0 ? out : undefined;
}

const AUDIENCE_LABELS: Record<AppRolloutAudience, string> = {
  ALL: 'All users (fleet-wide)',
  TRIAL: 'Trial users only',
  PAID: 'Paid & expiring users only',
  SPECIFIC_BUSINESS: 'Specific business',
  SPECIFIC_DEVICE: 'Specific device',
};

const MODE_LABELS: Record<AppRolloutMode, string> = {
  SILENT_CONFIG: 'Silent Config / UI & Icon Sync',
  OPTIONAL: 'Optional Update Prompt',
  FORCE: 'Force Update (Block until updated)',
};

export function AppRolloutsPanel({
  businesses,
  selectedBusinessId,
  devices,
}: {
  businesses: Business[];
  selectedBusinessId?: string;
  devices: BusinessDevice[];
}): React.JSX.Element {
  const toast = useToast();
  const confirmAction = useConfirm();

  const releases = useAppReleases();
  const rollouts = useAppRollouts();
  const createRelease = useCreateAppRelease();
  const deleteRelease = useDeleteAppRelease();
  const triggerRollout = useTriggerAppRollout();
  const deactivateRollout = useDeactivateAppRollout();

  // New version form state
  const [versionName, setVersionName] = useState('');
  const [versionCode, setVersionCode] = useState('');
  const [downloadUrl, setDownloadUrl] = useState('');
  const [releaseNotes, setReleaseNotes] = useState('');
  const [flagsText, setFlagsText] = useState('');

  // Trigger rollout state
  const [selectedReleaseId, setSelectedReleaseId] = useState('');
  const [targetAudience, setTargetAudience] = useState<AppRolloutAudience>('ALL');
  const [rolloutMode, setRolloutMode] = useState<AppRolloutMode>('SILENT_CONFIG');
  const [targetBusinessId, setTargetBusinessId] = useState(selectedBusinessId || '');
  const [targetDeviceId, setTargetDeviceId] = useState('');

  const releaseList = releases.data?.releases ?? [];
  const rolloutList = rollouts.data?.rollouts ?? [];

  useEffect(() => {
    if (!selectedReleaseId && releaseList.length > 0) {
      setSelectedReleaseId(releaseList[0].id);
    }
  }, [releaseList, selectedReleaseId]);

  useEffect(() => {
    if (selectedBusinessId && !targetBusinessId) {
      setTargetBusinessId(selectedBusinessId);
    }
  }, [selectedBusinessId, targetBusinessId]);

  const handleCreateRelease = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const created = await createRelease.mutate({
        versionName: versionName.trim(),
        versionCode: versionCode.trim() ? Number(versionCode) : undefined,
        downloadUrl: downloadUrl.trim() || undefined,
        releaseNotes: releaseNotes.trim() || undefined,
        remoteFlags: parseFlagsInput(flagsText),
      });
      toast.success(`Registered release v${created.versionName}`);
      setVersionName('');
      setVersionCode('');
      setDownloadUrl('');
      setReleaseNotes('');
      setFlagsText('');
      setSelectedReleaseId(created.id);
      releases.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to register release');
    }
  };

  const handleDeleteRelease = async (id: string, ver: string) => {
    const ok = await confirmAction({
      title: 'Delete registered version',
      message: `Remove version v${ver} from the release registry? Existing active rollouts remain until deactivated.`,
      confirmLabel: 'Delete version',
      danger: true,
    });
    if (!ok) return;
    try {
      await deleteRelease.mutate(id);
      toast.success(`Removed v${ver}`);
      releases.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to remove version');
    }
  };

  const handleTriggerRollout = async () => {
    if (!selectedReleaseId) {
      toast.warning('Register or select an app version first.');
      return;
    }
    const rel = releaseList.find((r) => r.id === selectedReleaseId);
    const ok = await confirmAction({
      title: 'Trigger App Rollout',
      message: `Roll out v${rel?.versionName || 'selected'} (${MODE_LABELS[rolloutMode]}) to "${AUDIENCE_LABELS[targetAudience]}"? Online Android POS devices will receive a silent sync trigger immediately.`,
      confirmLabel: 'Trigger Rollout',
      danger: rolloutMode === 'FORCE',
    });
    if (!ok) return;
    try {
      const rule = await triggerRollout.mutate({
        releaseId: selectedReleaseId,
        mode: rolloutMode,
        targetAudience,
        targetBusinessId:
          targetAudience === 'SPECIFIC_BUSINESS' || targetAudience === 'SPECIFIC_DEVICE'
            ? targetBusinessId.trim()
            : undefined,
        targetDeviceId: targetAudience === 'SPECIFIC_DEVICE' ? targetDeviceId.trim() : undefined,
      });
      toast.success(
        `Rollout v${rule.versionName} activated (${rule.pushedCount ?? 0} push signal(s) dispatched).`,
      );
      rollouts.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to trigger rollout');
    }
  };

  const handleDeactivateRollout = async (id: string) => {
    try {
      await deactivateRollout.mutate(id);
      toast.success('Rollout deactivated');
      rollouts.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to deactivate rollout');
    }
  };

  return (
    <div style={{ display: 'grid', gap: '1.25rem' }}>
      <div className="dashboard-grid">
        <Panel
          title="Register App Version"
          subtitle="Maintain your list of Android app versions, remote UI/icon flags, and optional update URLs"
          action={<Layers size={17} strokeWidth={1.9} className="muted" />}
        >
          <CapabilityGate
            capability="plan.write"
            fallback={
              <div style={{ padding: 'var(--space-4)' }}>
                <p className="muted">Super Admin privileges are required to register releases.</p>
              </div>
            }
          >
            <form onSubmit={(e) => void handleCreateRelease(e)} style={{ padding: 'var(--space-4)', display: 'grid', gap: '0.85rem' }}>
              <div className="form-grid">
                <div className="form-field">
                  <label htmlFor="rel-version">Version Name (X.Y.Z) <b>*</b></label>
                  <input
                    id="rel-version"
                    value={versionName}
                    onChange={(e) => setVersionName(e.target.value)}
                    placeholder="1.5.0"
                    required
                  />
                </div>
                <div className="form-field">
                  <label htmlFor="rel-code">Build Code</label>
                  <input
                    id="rel-code"
                    type="number"
                    min={1}
                    value={versionCode}
                    onChange={(e) => setVersionCode(e.target.value)}
                    placeholder="15"
                  />
                </div>
                <div className="form-field full">
                  <label htmlFor="rel-url">Play Store / Update URL (optional)</label>
                  <input
                    id="rel-url"
                    value={downloadUrl}
                    onChange={(e) => setDownloadUrl(e.target.value)}
                    placeholder="https://play.google.com/store/apps/details?id=..."
                  />
                </div>
                <div className="form-field full">
                  <label htmlFor="rel-notes">Release Notes (optional)</label>
                  <input
                    id="rel-notes"
                    value={releaseNotes}
                    onChange={(e) => setReleaseNotes(e.target.value)}
                    placeholder="GST speed fix, festive app icon & new billing bar"
                    maxLength={600}
                  />
                </div>
                <div className="form-field full">
                  <label htmlFor="rel-flags">Silent Remote Flags / UI Config (key=value per line, optional)</label>
                  <textarea
                    id="rel-flags"
                    rows={3}
                    value={flagsText}
                    onChange={(e) => setFlagsText(e.target.value)}
                    placeholder={'appIcon=festive\nnewBillingUi=true\npromoBanner=Year End Offer'}
                  />
                </div>
              </div>
              <div>
                <button type="submit" className="button button-secondary" disabled={createRelease.loading}>
                  <Plus size={14} strokeWidth={2.2} /> {createRelease.loading ? 'Saving…' : 'Add to version list'}
                </button>
              </div>
            </form>
          </CapabilityGate>
        </Panel>

        <Panel
          title="Trigger Update or Silent Config Rollout"
          subtitle="Pick a version from your list, target All / Trial / Paid / Business / Device, and push immediately"
          action={<Rocket size={17} strokeWidth={1.9} className="muted" />}
        >
          <CapabilityGate
            capability="plan.write"
            fallback={
              <div style={{ padding: 'var(--space-4)' }}>
                <p className="muted">Super Admin privileges are required to trigger rollouts.</p>
              </div>
            }
          >
            <div style={{ padding: 'var(--space-4)', display: 'grid', gap: '0.9rem' }}>
              <div className="form-field">
                <label htmlFor="rollout-release">Choose Version <b>*</b></label>
                <select
                  id="rollout-release"
                  value={selectedReleaseId}
                  onChange={(e) => setSelectedReleaseId(e.target.value)}
                >
                  {releaseList.length === 0 ? (
                    <option value="">Register a version on the left first</option>
                  ) : (
                    releaseList.map((rel) => (
                      <option key={rel.id} value={rel.id}>
                        v{rel.versionName}
                        {rel.versionCode ? ` (build ${rel.versionCode})` : ''}
                        {rel.remoteFlags ? ` · ${Object.keys(rel.remoteFlags).length} flag(s)` : ''}
                      </option>
                    ))
                  )}
                </select>
              </div>

              <div className="form-grid">
                <div className="form-field">
                  <label htmlFor="rollout-audience">Target Users</label>
                  <select
                    id="rollout-audience"
                    value={targetAudience}
                    onChange={(e) => setTargetAudience(e.target.value as AppRolloutAudience)}
                  >
                    {Object.entries(AUDIENCE_LABELS).map(([k, label]) => (
                      <option key={k} value={k}>
                        {label}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="form-field">
                  <label htmlFor="rollout-mode">Rollout Mode</label>
                  <select
                    id="rollout-mode"
                    value={rolloutMode}
                    onChange={(e) => setRolloutMode(e.target.value as AppRolloutMode)}
                  >
                    <option value="SILENT_CONFIG">Silent Config / UI &amp; Icon Sync</option>
                    <option value="OPTIONAL">Optional Update Prompt</option>
                    <option value="FORCE">Force Update (Block until updated)</option>
                  </select>
                </div>
              </div>

              {(targetAudience === 'SPECIFIC_BUSINESS' || targetAudience === 'SPECIFIC_DEVICE') && (
                <div className="form-field">
                  <label htmlFor="rollout-biz">Target Business <b>*</b></label>
                  {businesses.length > 0 ? (
                    <select
                      id="rollout-biz"
                      value={targetBusinessId}
                      onChange={(e) => setTargetBusinessId(e.target.value)}
                    >
                      <option value="">Select a business…</option>
                      {businesses.map((b) => (
                        <option key={b.id} value={b.id}>
                          {formatBusinessLabel(b)}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <input
                      id="rollout-biz"
                      value={targetBusinessId}
                      onChange={(e) => setTargetBusinessId(e.target.value)}
                      placeholder="biz_..."
                    />
                  )}
                </div>
              )}

              {targetAudience === 'SPECIFIC_DEVICE' && (
                <div className="form-field">
                  <label htmlFor="rollout-dev">Target Device ID <b>*</b></label>
                  {devices.length > 0 ? (
                    <select
                      id="rollout-dev"
                      value={targetDeviceId}
                      onChange={(e) => setTargetDeviceId(e.target.value)}
                    >
                      <option value="">Select a connected device…</option>
                      {devices.map((d) => (
                        <option key={d.deviceId} value={d.deviceId}>
                          {d.manufacturer ? `${d.manufacturer} ` : ''}
                          {d.model || d.deviceId} ({d.deviceId})
                        </option>
                      ))}
                    </select>
                  ) : (
                    <input
                      id="rollout-dev"
                      value={targetDeviceId}
                      onChange={(e) => setTargetDeviceId(e.target.value)}
                      placeholder="android-device-id"
                    />
                  )}
                </div>
              )}

              <div className="notice">
                <span>
                  {rolloutMode === 'FORCE' ? (
                    <ShieldAlert size={14} strokeWidth={2} />
                  ) : rolloutMode === 'SILENT_CONFIG' ? (
                    <Sparkles size={14} strokeWidth={2} />
                  ) : (
                    <CheckCircle2 size={14} strokeWidth={2} />
                  )}
                </span>
                <p style={{ fontSize: '0.84rem' }}>
                  {rolloutMode === 'SILENT_CONFIG'
                    ? 'Sends silent FCM data + updates /client/entitlements remoteFlags so MarkOS switches pre-bundled UI/icons silently.'
                    : rolloutMode === 'FORCE'
                      ? 'Blocks matching devices below this version from POS writes until updated.'
                      : 'Prompts matching devices that a newer version is ready without blocking billing.'}
                </p>
              </div>

              <div>
                <button
                  type="button"
                  className={rolloutMode === 'FORCE' ? 'button button-danger' : 'button button-primary'}
                  disabled={triggerRollout.loading || !selectedReleaseId}
                  onClick={() => void handleTriggerRollout()}
                >
                  <Rocket size={14} strokeWidth={2} />
                  {triggerRollout.loading ? 'Triggering…' : 'Trigger Rollout Now'}
                </button>
              </div>
            </div>
          </CapabilityGate>
        </Panel>
      </div>

      <Panel
        title="Registered Versions"
        subtitle="Selectable versions available for rollouts"
        action={
          <button type="button" className="button button-secondary" onClick={releases.reload}>
            <RefreshCw size={14} strokeWidth={2} /> Refresh
          </button>
        }
      >
        {releases.loading && !releases.data ? (
          <LoadingRows count={3} />
        ) : releases.error ? (
          <ErrorState message={releases.error} onRetry={releases.reload} />
        ) : releaseList.length === 0 ? (
          <EmptyState
            title="No versions registered yet"
            message="Add an app version above (e.g. 1.5.0) to trigger silent config or update rollouts."
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>VERSION</th>
                  <th>REMOTE FLAGS</th>
                  <th>NOTES / URL</th>
                  <th>CREATED</th>
                  <th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {releaseList.map((rel) => (
                  <tr key={rel.id}>
                    <td>
                      <strong>v{rel.versionName}</strong>
                      {rel.versionCode && <div className="table-sub">Build {rel.versionCode}</div>}
                    </td>
                    <td>
                      {rel.remoteFlags ? (
                        <code style={{ fontSize: '0.78rem' }}>{JSON.stringify(rel.remoteFlags)}</code>
                      ) : (
                        <span className="muted">—</span>
                      )}
                    </td>
                    <td>
                      <div>{rel.releaseNotes || '—'}</div>
                      {rel.downloadUrl && <small className="muted">{rel.downloadUrl}</small>}
                    </td>
                    <td>{formatDate(rel.createdAt, reportingTimeZone)}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                        <button
                          type="button"
                          className="text-action"
                          onClick={() => setSelectedReleaseId(rel.id)}
                        >
                          Select
                        </button>
                        <CapabilityGate capability="plan.write">
                          <button
                            type="button"
                            className="text-action text-danger"
                            onClick={() => void handleDeleteRelease(rel.id, rel.versionName)}
                          >
                            <Trash2 size={13} strokeWidth={2} /> Delete
                          </button>
                        </CapabilityGate>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      <Panel
        title="Active & Past Rollout Triggers"
        subtitle="Targeted version & silent-config rules evaluated dynamically by /client/entitlements"
        action={
          <button type="button" className="button button-secondary" onClick={rollouts.reload}>
            <RefreshCw size={14} strokeWidth={2} /> Refresh
          </button>
        }
      >
        {rollouts.loading && !rollouts.data ? (
          <LoadingRows count={3} />
        ) : rollouts.error ? (
          <ErrorState message={rollouts.error} onRetry={rollouts.reload} />
        ) : rolloutList.length === 0 ? (
          <EmptyState
            title="No rollouts triggered yet"
            message="Choose a registered version above and click Trigger Rollout Now."
          />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>VERSION</th>
                  <th>MODE</th>
                  <th>TARGET</th>
                  <th>STATUS</th>
                  <th>PUSHED / TIME</th>
                  <th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {rolloutList.map((rule) => (
                  <tr key={rule.id}>
                    <td><strong>v{rule.versionName}</strong></td>
                    <td><Badge value={rule.mode} label={MODE_LABELS[rule.mode]} /></td>
                    <td>
                      <div>{AUDIENCE_LABELS[rule.targetAudience]}</div>
                      {(rule.targetBusinessId || rule.targetDeviceId) && (
                        <small className="muted">
                          {[rule.targetBusinessId, rule.targetDeviceId].filter(Boolean).join(' · ')}
                        </small>
                      )}
                    </td>
                    <td><Badge value={rule.active ? 'ACTIVE' : 'DISABLED'} label={rule.active ? 'ACTIVE' : 'STOPPED'} /></td>
                    <td>
                      <div>{rule.pushedCount ?? 0} device(s) pushed</div>
                      <small className="muted">{formatDate(rule.triggeredAt, reportingTimeZone)}</small>
                    </td>
                    <td>
                      {rule.active ? (
                        <CapabilityGate capability="plan.write">
                          <button
                            type="button"
                            className="button button-secondary"
                            disabled={deactivateRollout.loading}
                            onClick={() => void handleDeactivateRollout(rule.id)}
                          >
                            <StopCircle size={13} strokeWidth={2} /> Stop
                          </button>
                        </CapabilityGate>
                      ) : (
                        <span className="muted">—</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>
    </div>
  );
}
