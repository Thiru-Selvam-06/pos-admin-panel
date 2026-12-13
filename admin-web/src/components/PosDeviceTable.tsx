import { Fragment, useState } from 'react';
import {
  Activity,
  Ban,
  CheckCircle2,
  ChevronDown,
  Clock,
  RefreshCw,
  RotateCcw,
  Search,
  Send,
  ShieldAlert,
  Smartphone,
  Terminal,
  User,
  Wifi,
  WifiOff,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import type { BusinessDevice, DeviceSupportAction } from '../types/api';
import { CapabilityGate } from './CapabilityGate';
import { Badge } from './ui';
import './pos-controls.css';

const endpoints = {
  entitlements: 'GET /client/entitlements',
  ticket: 'POST /client/ticket',
  ack: 'POST /client/ack',
  notifications: 'GET /client/notifications',
  push: 'POST /client/notifications/register',
};
const displayTime = (time?: string) => (time && Date.parse(time) > 0 ? formatDate(time, reportingTimeZone) : '—');
const supportActions: Record<DeviceSupportAction, string> = {
  CHECK_CONNECTION: 'Run diagnostics',
  REFRESH_ACCESS: 'Refresh access',
  REGISTER_PUSH: 'Retry push registration',
};
const diagnosticChecks = {
  network: 'Network',
  auth: 'Sign-in',
  entitlements: 'Load access',
  ticket: 'Offline ticket',
  ack: 'Apply access',
  notifications: 'Fetch notifications',
  push: 'Push registration',
  sync: 'POS data sync',
};
const checkStatus = { PASSED: 'Passed', FAILED: 'Failed', SKIPPED: 'Skipped' };

function getLatestActivityIso(device: BusinessDevice): string | undefined {
  const candidates = [
    device.lastSeenAt,
    device.lastSyncAt,
    ...(device.endpointActivity ? Object.values(device.endpointActivity) : []),
  ].filter((v): v is string => typeof v === 'string' && Number.isFinite(Date.parse(v)) && Date.parse(v) > 0);
  if (candidates.length === 0) return undefined;
  return candidates.sort((a, b) => Date.parse(b) - Date.parse(a))[0];
}

function formatAgo(ms: number): string {
  const mins = Math.floor(ms / 60_000);
  if (mins < 1) return 'Active now';
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  return `${days}d ago`;
}

function formatDeviceTitle(device: BusinessDevice): string {
  const mfg = (device.manufacturer || '').trim();
  const model = (device.model || '').trim();
  const isBareNumeric = /^\d+$/.test(model);
  if (model && !isBareNumeric) {
    if (mfg && !model.toLowerCase().startsWith(mfg.toLowerCase())) {
      return `${mfg} ${model}`;
    }
    return model;
  }
  if (mfg) return `${mfg} Android Device`;
  return 'Android POS Mobile';
}

function getMobilePresence(device: BusinessDevice): {
  kind: 'revoked' | 'online' | 'idle' | 'offline';
  label: string;
  latestIso?: string;
} {
  const latestIso = getLatestActivityIso(device);
  if (device.status === 'REVOKED') {
    return { kind: 'revoked', label: 'Access revoked', latestIso };
  }
  if (!latestIso) {
    return { kind: 'offline', label: 'Never synced', latestIso: undefined };
  }
  const ageMs = Math.max(0, Date.now() - Date.parse(latestIso));
  if (ageMs < 5 * 60_000) {
    return { kind: 'online', label: 'Online · Active now', latestIso };
  }
  if (ageMs < 60 * 60_000) {
    return { kind: 'idle', label: `Idle · ${formatAgo(ageMs)}`, latestIso };
  }
  return { kind: 'offline', label: `Offline · ${formatAgo(ageMs)}`, latestIso };
}

export function PosDeviceTable({
  devices,
  currentVersion,
  busy,
  onRevoke,
  onRestore,
  onSupport,
  businessId,
}: {
  devices: BusinessDevice[];
  currentVersion?: string;
  busy: boolean;
  onRevoke: (id: string) => void;
  onRestore: (id: string) => void;
  onSupport?: (id: string, action: DeviceSupportAction) => Promise<void>;
  businessId?: string;
}) {
  const [query, setQuery] = useState('');
  const [expanded, setExpanded] = useState<string>();
  const [supportBusy, setSupportBusy] = useState(false);
  const [diagnosticReference, setDiagnosticReference] = useState('');
  const term = query.trim().toLowerCase();
  const rows = devices.filter(
    (device) =>
      [
        device.manufacturer,
        device.model,
        device.assignedName,
        device.assignedPhone,
        device.email,
        device.appVersion,
        device.deviceId,
        device.support?.diagnostic?.referenceId,
        ...(device.support?.recentDiagnostics || []).map((report) => report.referenceId),
      ].some((value) => value?.toLowerCase().includes(term)) || !term,
  );
  if (!devices.length) return <p className="muted">No Android devices have connected yet.</p>;
  return (
    <>
      <div className="pos-device-toolbar">
        <span className="muted" style={{ fontWeight: 600 }}>
          {devices.length} {devices.length === 1 ? 'registered device' : 'registered devices'}
        </span>
        <div className="pos-device-search">
          <Search size={14} strokeWidth={2} aria-hidden="true" />
          <input
            type="search"
            aria-label="Search devices"
            placeholder="Search device, user, or phone"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </div>
      </div>
      {rows.length === 0 ? (
        <p className="muted">No matching devices.</p>
      ) : (
        <div className="table-wrap">
          <table className="pos-device-table">
            <thead>
              <tr>
                <th>MOBILE DEVICE</th>
                <th>OPERATOR / PHONE</th>
                <th>ACCESS</th>
                <th>MOBILE STATUS</th>
                <th>DETAILS</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((device) => {
                const open = expanded === device.deviceId;
                const presence = getMobilePresence(device);
                const command = device.support?.command;
                const reports = device.support?.recentDiagnostics || [];
                const diagnostic =
                  reports.find((report) => report.referenceId === (diagnosticReference || term)) ||
                  device.support?.diagnostic;
                const expired = command?.status === 'PENDING' && Date.parse(command.expiresAt) <= Date.now();
                const pending = command?.status === 'PENDING' && !expired;
                const policySynced =
                  device.acknowledgedPolicyVersion && currentVersion === device.acknowledgedPolicyVersion;

                const appVersionText = device.appVersion
                  ? `v${device.appVersion}${device.appVersionCode ? ` (${device.appVersionCode})` : ''}`
                  : 'Not reported';
                const androidVersionText = device.androidVersion
                  ? `Android ${device.androidVersion}${device.androidSdkInt ? ` (API ${device.androidSdkInt})` : ''}`
                  : device.androidSdkInt
                    ? `API ${device.androidSdkInt}`
                    : 'Not reported';
                const mobileModelText = formatDeviceTitle(device) !== 'Android POS Mobile'
                  ? formatDeviceTitle(device)
                  : device.model || device.manufacturer || 'Not reported';

                return (
                  <Fragment key={device.deviceId}>
                    <tr>
                      <td>
                        <div className="pos-device-name">
                          <span className={`pos-device-avatar ${presence.kind}`}>
                            <Smartphone size={17} strokeWidth={1.9} aria-hidden="true" />
                          </span>
                          <div>
                            <strong>{formatDeviceTitle(device)}</strong>
                            <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap', marginTop: '0.2rem' }}>
                              <span className="pos-outlet-pill" style={{ fontSize: '0.72rem', padding: '0.12rem 0.45rem' }}>
                                Mobile: {mobileModelText}
                              </span>
                              <span className="pos-outlet-pill" style={{ fontSize: '0.72rem', padding: '0.12rem 0.45rem' }}>
                                Android OS: {androidVersionText}
                              </span>
                              <span className="pos-outlet-pill" style={{ fontSize: '0.72rem', padding: '0.12rem 0.45rem' }}>
                                App: {appVersionText}
                              </span>
                            </div>
                          </div>
                        </div>
                      </td>
                      <td>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem' }}>
                          <User size={13} strokeWidth={2} className="muted" aria-hidden="true" />
                          <strong>{device.assignedName || device.email || device.assignedPhone || 'Signed-in POS user'}</strong>
                        </div>
                        {(device.assignedName && (device.assignedPhone || device.email)) ? (
                          <small>{[device.assignedPhone, device.email].filter(Boolean).join(' · ')}</small>
                        ) : !device.assignedName && device.email && device.assignedPhone ? (
                          <small>{device.assignedPhone}</small>
                        ) : null}
                      </td>
                      <td>
                        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem', alignItems: 'flex-start' }}>
                          <Badge value={device.status} />
                          {device.status === 'ACTIVE' && (
                            <small style={{ display: 'inline-flex', alignItems: 'center', gap: '0.25rem' }}>
                              <CheckCircle2 size={11} strokeWidth={2.2} />
                              {policySynced
                                ? 'Policy synced'
                                : device.acknowledgedPolicyVersion
                                  ? `Policy v${device.acknowledgedPolicyVersion}`
                                  : 'Sync pending'}
                            </small>
                          )}
                        </div>
                      </td>
                      <td>
                        <span className={`pos-connection ${presence.kind}`}>
                          {presence.kind === 'online' ? (
                            <Wifi size={13} strokeWidth={2.1} aria-hidden="true" />
                          ) : presence.kind === 'idle' ? (
                            <Clock size={13} strokeWidth={2.1} aria-hidden="true" />
                          ) : presence.kind === 'revoked' ? (
                            <ShieldAlert size={13} strokeWidth={2.1} aria-hidden="true" />
                          ) : (
                            <WifiOff size={13} strokeWidth={2.1} aria-hidden="true" />
                          )}
                          {presence.label}
                        </span>
                        <small>{displayTime(presence.latestIso)}</small>
                      </td>
                      <td>
                        <button
                          type="button"
                          className="button button-secondary"
                          aria-expanded={open}
                          onClick={() => {
                            setExpanded(open ? undefined : device.deviceId);
                            setDiagnosticReference('');
                          }}
                        >
                          {open ? 'Hide details' : 'View details'}{' '}
                          <ChevronDown
                            size={13}
                            aria-hidden="true"
                            style={{ transform: open ? 'rotate(180deg)' : undefined, transition: 'transform .15s' }}
                          />
                        </button>
                      </td>
                    </tr>
                    {open && (
                      <tr className="pos-device-detail">
                        <td colSpan={5}>
                          <dl>
                            <div>
                              <dt>Mobile model</dt>
                              <dd>{mobileModelText}</dd>
                            </div>
                            <div>
                              <dt>Android OS version</dt>
                              <dd>{androidVersionText}</dd>
                            </div>
                            <div>
                              <dt>App version</dt>
                              <dd>{appVersionText}</dd>
                            </div>
                            <div>
                              <dt>Last policy acknowledgment</dt>
                              <dd>{displayTime(device.lastSyncAt)}</dd>
                            </div>
                            <div>
                              <dt>Report access policy</dt>
                              <dd>
                                {device.acknowledgedPolicyVersion
                                  ? currentVersion === device.acknowledgedPolicyVersion
                                    ? 'Current'
                                    : 'Version ' + device.acknowledgedPolicyVersion
                                  : 'Awaiting acknowledgment'}
                              </dd>
                            </div>
                          </dl>
                          <strong style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem', marginBottom: '0.25rem' }}>
                            <Activity size={14} strokeWidth={2} /> Last successful contact by endpoint
                          </strong>
                          <dl className="pos-endpoints">
                            {Object.entries(endpoints).map(([key, label]) => (
                              <div key={key}>
                                <dt>
                                  <code>{label}</code>
                                </dt>
                                <dd>{displayTime(device.endpointActivity?.[key] || (key === 'ack' ? device.lastSyncAt : undefined))}</dd>
                              </div>
                            ))}
                          </dl>
                          <details className="pos-technical pos-identity-detail">
                            <summary>Diagnostics and support actions</summary>
                            {command && (
                              <p aria-live="polite">
                                {supportActions[command.action]} ·{' '}
                                {expired
                                  ? 'Expired without confirmation'
                                  : command.status === 'PENDING'
                                    ? 'Pending device confirmation'
                                    : command.status === 'APPLIED'
                                      ? 'Applied'
                                      : 'Failed'}
                                {command.detail && ' · ' + command.detail}
                              </p>
                            )}
                            {diagnostic && (
                              <p>
                                Support reference <code>{diagnostic.referenceId}</code> · {displayTime(diagnostic.occurredAt)}
                              </p>
                            )}
                            {reports.length > 1 && (
                              <label className="form-field">
                                Recent diagnostic runs
                                <select
                                  value={diagnostic?.referenceId}
                                  onChange={(event) => setDiagnosticReference(event.target.value)}
                                >
                                  {reports.map((report) => (
                                    <option key={report.referenceId} value={report.referenceId}>
                                      {report.referenceId} · {displayTime(report.occurredAt)}
                                    </option>
                                  ))}
                                </select>
                              </label>
                            )}
                            <dl className="pos-endpoints">
                              {Object.entries(diagnosticChecks).map(([id, label]) => {
                                const check = diagnostic?.checks.find((item) => item.id === id);
                                return (
                                  <div key={id}>
                                    <dt>{label}</dt>
                                    <dd>
                                      {check ? checkStatus[check.status] : diagnostic ? 'Not checked' : 'Never run'}
                                      {check?.httpStatus && ' · HTTP ' + check.httpStatus}
                                      {check?.detail && <small>{check.detail}</small>}
                                    </dd>
                                  </div>
                                );
                              })}
                            </dl>
                            {onSupport && device.status === 'ACTIVE' && (
                              <CapabilityGate capability="biz.edit">
                                <div className="pos-support-actions">
                                  {(Object.entries(supportActions) as [DeviceSupportAction, string][]).map(
                                    ([action, label]) => (
                                      <button
                                        key={action}
                                        className="button button-secondary"
                                        disabled={pending || supportBusy}
                                        onClick={async () => {
                                          setSupportBusy(true);
                                          try {
                                            await onSupport(device.deviceId, action);
                                          } finally {
                                            setSupportBusy(false);
                                          }
                                        }}
                                      >
                                        <RefreshCw size={13} strokeWidth={2} /> {label}
                                      </button>
                                    ),
                                  )}
                                  {businessId && (
                                    <Link
                                      className="button button-secondary"
                                      to={`/notifications?businessId=${encodeURIComponent(businessId)}&deviceId=${encodeURIComponent(device.deviceId)}`}
                                    >
                                      <Send size={13} strokeWidth={2} /> Send test notification
                                    </Link>
                                  )}
                                </div>
                              </CapabilityGate>
                            )}
                          </details>
                          <details className="pos-technical pos-identity-detail">
                            <summary>
                              <Terminal size={13} strokeWidth={2} style={{ verticalAlign: 'middle', marginRight: '0.35rem' }} />
                              Technical details
                            </summary>
                            <dl>
                              <div>
                                <dt>Device ID</dt>
                                <dd>
                                  <code>{device.deviceId}</code>
                                </dd>
                              </div>
                              <div>
                                <dt>User UID</dt>
                                <dd>
                                  <code>{device.uid || '—'}</code>
                                </dd>
                              </div>
                              <div>
                                <dt>Manufacturer</dt>
                                <dd>{device.manufacturer || '—'}</dd>
                              </div>
                              <div>
                                <dt>Android SDK level</dt>
                                <dd>{device.androidSdkInt || '—'}</dd>
                              </div>
                              <div>
                                <dt>Build number</dt>
                                <dd>{device.appVersionCode || '—'}</dd>
                              </div>
                            </dl>
                          </details>
                          <CapabilityGate capability="biz.edit">
                            <button
                              type="button"
                              className={'button ' + (device.status === 'REVOKED' ? 'button-secondary' : 'button-danger')}
                              disabled={busy}
                              onClick={() =>
                                device.status === 'REVOKED' ? onRestore(device.deviceId) : onRevoke(device.deviceId)
                              }
                            >
                              {device.status === 'REVOKED' ? (
                                <>
                                  <RotateCcw size={14} strokeWidth={2} /> Restore device
                                </>
                              ) : (
                                <>
                                  <Ban size={14} strokeWidth={2} /> Revoke device
                                </>
                              )}
                            </button>
                          </CapabilityGate>
                        </td>
                      </tr>
                    )}
                  </Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
