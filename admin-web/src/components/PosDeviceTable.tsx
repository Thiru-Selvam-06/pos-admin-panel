import { Fragment, useState } from 'react';
import { ChevronDown, Smartphone } from 'lucide-react';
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
const displayTime = (time?: string) => time && Date.parse(time) > 0 ? formatDate(time, reportingTimeZone) : '—';
const supportActions: Record<DeviceSupportAction, string> = {
  CHECK_CONNECTION: 'Run diagnostics', REFRESH_ACCESS: 'Refresh access', REGISTER_PUSH: 'Retry push registration',
};
const diagnosticChecks = {
  network: 'Network', auth: 'Sign-in', entitlements: 'Load access', ticket: 'Offline ticket',
  ack: 'Apply access', notifications: 'Fetch notifications', push: 'Push registration', sync: 'POS data sync',
};
const checkStatus = { PASSED: 'Passed', FAILED: 'Failed', SKIPPED: 'Skipped' };

export function PosDeviceTable({ devices, currentVersion, busy, onRevoke, onRestore, onSupport, businessId }: {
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
  const rows = devices.filter(device =>
    [device.model, device.assignedName, device.assignedPhone, device.email, device.appVersion, device.deviceId,
      device.support?.diagnostic?.referenceId, ...(device.support?.recentDiagnostics || []).map(report => report.referenceId)]
      .some(value => value?.toLowerCase().includes(term)) || !term
  );
  if (!devices.length) return <p className="muted">No Android devices have connected yet.</p>;
  return <>
    <div className="pos-device-toolbar">
      <span>{devices.length} {devices.length === 1 ? 'device' : 'devices'}</span>
      <input type="search" aria-label="Search devices" placeholder="Search model, person, or device ID" value={query}
        onChange={event => setQuery(event.target.value)} />
    </div>
    {rows.length === 0 ? <p>No matching devices.</p> : <div className="table-wrap">
      <table className="pos-device-table">
        <thead><tr><th>Device</th><th>Last user</th><th>Access</th><th>Connection</th><th>Details</th></tr></thead>
        <tbody>{rows.map(device => {
          const open = expanded === device.deviceId;
          const seenRecently = Boolean(device.lastSeenAt && Date.now() - Date.parse(device.lastSeenAt) < 180_000);
          const connection = device.status === 'REVOKED' ? 'revoked' : seenRecently ? 'recent' : 'inactive';
          const command = device.support?.command;
          const reports = device.support?.recentDiagnostics || [];
          const diagnostic = reports.find(report => report.referenceId === (diagnosticReference || term))
            || device.support?.diagnostic;
          const expired = command?.status === 'PENDING' && Date.parse(command.expiresAt) <= Date.now();
          const pending = command?.status === 'PENDING' && !expired;
          return <Fragment key={device.deviceId}>
            <tr>
              <td><div className="pos-device-name"><Smartphone size={19} aria-hidden="true" />
                <div><strong>{device.model || 'Android device'}</strong>
                  <small>{[device.androidVersion && 'Android ' + device.androidVersion, device.appVersion && 'MarkOS ' + device.appVersion,
                    device.appVersionCode && 'build ' + device.appVersionCode].filter(Boolean).join(' · ') || 'Version unavailable'}</small>
                </div></div></td>
              <td><strong>{device.assignedName || device.email || device.assignedPhone || 'Unidentified user'}</strong>
                {device.assignedName && <small>{device.email || device.assignedPhone}</small>}</td>
              <td><Badge value={device.status} /></td>
              <td><span className={'pos-connection ' + connection}>
                {connection === 'revoked' ? 'Access revoked' : connection === 'recent' ? 'Connected recently' : device.lastSeenAt ? 'No recent contact' : 'Presence unavailable'}
              </span><small>{displayTime(device.lastSeenAt || device.lastSyncAt)}</small></td>
              <td><button type="button" className="button button-secondary" aria-expanded={open}
                  onClick={() => { setExpanded(open ? undefined : device.deviceId); setDiagnosticReference(''); }}>
                {open ? 'Hide details' : 'View details'} <ChevronDown size={13} aria-hidden="true" />
              </button></td>
            </tr>
            {open && <tr className="pos-device-detail">
              <td colSpan={5}>
                <dl>
                  <div><dt>Last policy acknowledgment</dt><dd>{displayTime(device.lastSyncAt)}</dd></div>
                  <div><dt>Report access policy</dt><dd>{device.acknowledgedPolicyVersion
                    ? (currentVersion === device.acknowledgedPolicyVersion ? 'Current' : 'Version ' + device.acknowledgedPolicyVersion) : 'Awaiting acknowledgment'}</dd></div>
                </dl>
                <strong>Last successful contact by endpoint</strong>
                <dl className="pos-endpoints">{Object.entries(endpoints).map(([key, label]) => <div key={key}>
                  <dt><code>{label}</code></dt><dd>{displayTime(device.endpointActivity?.[key] || (key === 'ack' ? device.lastSyncAt : undefined))}</dd>
                </div>)}</dl>
                <details className="pos-technical pos-identity-detail">
                  <summary>Diagnostics and support actions</summary>
                  {command && <p aria-live="polite">
                    {supportActions[command.action]} · {expired ? 'Expired without confirmation'
                      : command.status === 'PENDING' ? 'Pending device confirmation' : command.status === 'APPLIED' ? 'Applied' : 'Failed'}
                    {command.detail && ' · ' + command.detail}
                  </p>}
                  {diagnostic && <p>Support reference <code>{diagnostic.referenceId}</code> · {displayTime(diagnostic.occurredAt)}</p>}
                  {reports.length > 1 && <label className="form-field">Recent diagnostic runs
                    <select value={diagnostic?.referenceId} onChange={event => setDiagnosticReference(event.target.value)}>
                      {reports.map(report => <option key={report.referenceId} value={report.referenceId}>
                        {report.referenceId} · {displayTime(report.occurredAt)}
                      </option>)}
                    </select>
                  </label>}
                  <dl className="pos-endpoints">
                    {Object.entries(diagnosticChecks).map(([id, label]) => {
                      const check = diagnostic?.checks.find(item => item.id === id);
                      return <div key={id}><dt>{label}</dt><dd>{check ? checkStatus[check.status] : diagnostic ? 'Not checked' : 'Never run'}
                        {check?.httpStatus && ' · HTTP ' + check.httpStatus}
                        {check?.detail && <small>{check.detail}</small>}
                      </dd></div>;
                    })}
                  </dl>
                  {onSupport && device.status === 'ACTIVE' && <CapabilityGate capability="biz.edit">
                    <div className="pos-support-actions">
                      {(Object.entries(supportActions) as [DeviceSupportAction, string][]).map(([action, label]) =>
                        <button key={action} className="button button-secondary" disabled={pending || supportBusy}
                          onClick={async () => {
                            setSupportBusy(true);
                            try { await onSupport(device.deviceId, action); } finally { setSupportBusy(false); }
                          }}>{label}</button>)}
                      {businessId && <Link className="button button-secondary"
                        to={`/notifications?businessId=${encodeURIComponent(businessId)}&deviceId=${encodeURIComponent(device.deviceId)}`}>
                        Send test notification
                      </Link>}
                    </div>
                  </CapabilityGate>}
                </details>
                <details className="pos-technical pos-identity-detail"><summary>Technical details</summary>
                  <dl><div><dt>Device ID</dt><dd><code>{device.deviceId}</code></dd></div>
                    <div><dt>User UID</dt><dd><code>{device.uid || '—'}</code></dd></div>
                    <div><dt>Manufacturer</dt><dd>{device.manufacturer || '—'}</dd></div>
                    <div><dt>Android SDK level</dt><dd>{device.androidSdkInt || '—'}</dd></div></dl>
                </details>
                <CapabilityGate capability="biz.edit">
                  <button type="button" className={'button ' + (device.status === 'REVOKED' ? 'button-secondary' : 'button-danger')}
                    disabled={busy} onClick={() => device.status === 'REVOKED' ? onRestore(device.deviceId) : onRevoke(device.deviceId)}>
                    {device.status === 'REVOKED' ? 'Restore device' : 'Revoke device'}
                  </button>
                </CapabilityGate>
              </td>
            </tr>}
          </Fragment>;
        })}</tbody>
      </table>
    </div>}
  </>;
}
