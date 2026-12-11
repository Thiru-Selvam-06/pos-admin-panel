import { useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useAuth } from '../auth/AuthProvider';
import { CapabilityGate } from '../components/CapabilityGate';
import { Badge, Panel } from '../components/ui';
import { functionsApiClient as api, type PosUserDirectoryEntry } from '../lib/functions-api-client';

type Membership = PosUserDirectoryEntry['businesses'][number];
type Action = 'block' | 'unblock' | 'logout';

export function Users() {
  const { adminProfile } = useAuth();
  const [params] = useSearchParams();
  const [query, setQuery] = useState('');
  const [searched, setSearched] = useState('');
  const [user, setUser] = useState<PosUserDirectoryEntry | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function run(operation: () => Promise<void>) {
    setBusy(true);
    setError('');
    setMessage('');
    try {
      await operation();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'The request failed');
    } finally {
      setBusy(false);
    }
  }

  async function search(event: FormEvent) {
    event.preventDefault();
    const input = query.trim();
    setSearched('');
    setUser(null);
    await run(async () => {
      setUser(await api.findPosUser(input));
      setSearched(input);
    });
  }

  function withUser(operation: (user: PosUserDirectoryEntry) => Promise<unknown>, feedback: string) {
    if (!user) return;
    void run(async () => {
      await operation(user);
      setUser(await api.findPosUser(searched));
      setMessage(feedback);
    });
  }

  function changeLogin(action: Action) {
    if (!window.confirm('Apply this action to the user’s Firebase login across all businesses?')) return;
    withUser(current => api.updatePosUser(current.uid, action), 'Login access updated');
  }

  return (
    <section className="page active">
      <div className="heading-bar"><h1>POS users</h1></div>
      <Panel title="Find a user">
        <form onSubmit={search}>
          <label className="form-field">Email or phone
            <input value={query} onChange={event => setQuery(event.target.value)} placeholder="name@example.com or +919876543210" required />
          </label>
          <button className="button button-primary" disabled={busy}>Search</button>
        </form>
        {error && <p role="alert">{error}</p>}
        {message && <p role="status">{message}</p>}
        {searched && !user && <p>No Firebase login matches {searched}.</p>}
      </Panel>
      {user && <Panel title={user.name || user.email || user.phone || 'POS user'}>
        <Badge value={user.disabled ? 'DISABLED' : 'ACTIVE'} />
        {user.name && user.email && <p>{user.email}</p>}
        {user.phone && <p>{user.phone}</p>}
        <p>Last login {user.lastLogin ? new Date(user.lastLogin).toLocaleString() : 'unavailable'}</p>
        {adminProfile?.role === 'SUPER_ADMIN' && <div className="heading-actions">
          <button className="button button-secondary" disabled={busy} onClick={() => changeLogin(user.disabled ? 'unblock' : 'block')}>
            {user.disabled ? 'Unblock login' : 'Block login'}
          </button>
          <button className="button button-secondary" disabled={busy} onClick={() => changeLogin('logout')}>Force user sign-out</button>
        </div>}
        <h2>Business memberships</h2>
        {!user.businesses.length && <p>No linked businesses.</p>}
        {user.businesses.map(business => (
          <details key={business.businessId}>
            <summary>{business.name} · {business.role} · {business.status}</summary>
            <Link to={'/businesses/' + encodeURIComponent(business.businessId)}>Business details</Link>
            <p>Outlets {business.assignedOutletIds.length ? business.outlets.filter(outlet => business.assignedOutletIds.includes(outlet.id)).map(outlet => outlet.name).join(', ') : 'All outlets'}</p>
            <ul>{business.devices.map(device => <li key={device.id}>
              {device.model || 'Android device'} · {device.status === 'REVOKED' ? 'Access revoked' : 'Active'}
              {(device.lastSeenAt || device.lastSyncAt) && ' · ' + new Date((device.lastSeenAt || device.lastSyncAt)!).toLocaleString()}
            </li>)}</ul>
            <CapabilityGate capability="biz.edit">
              <button className="button button-secondary" disabled={busy}
                onClick={() => withUser(current => api.updateBusinessMemberStatus(business.businessId, current.uid, business.status === 'ACTIVE' ? 'REVOKED' : 'ACTIVE'), 'Business access updated')}>
                {business.status === 'ACTIVE' ? 'Remove access' : 'Restore membership'}
              </button>
              {business.role !== 'OWNER' && business.status === 'ACTIVE' && <StaffForm key={business.businessId} membership={business} busy={busy}
                save={payload => withUser(current => api.savePosStaff({ ...payload, uid: current.uid }), 'Staff access updated')} />}
            </CapabilityGate>
          </details>
        ))}
        <h2>Recent access activity</h2>
        {user.activity.length ? <ul>{user.activity.map((entry, index) => <li key={index}>
          {entry.action.replaceAll('.', ' ')} · {new Date(entry.at).toLocaleString()}
        </li>)}</ul> : <p>No recorded access activity.</p>}
      </Panel>}
      <CapabilityGate capability="biz.edit">
        <Panel title="Add or invite staff">
          <StaffForm busy={busy} defaultBusinessId={params.get('business') || ''} knownUser={Boolean(user)} save={payload => {
            if (payload.phone) void run(async () => { await api.savePosStaff(payload); setMessage('Invitation available in MarkOS'); });
            else withUser(current => api.savePosStaff({ ...payload, uid: current.uid }), 'Business membership added');
          }} />
        </Panel>
      </CapabilityGate>
    </section>
  );
}

function StaffForm({ membership, busy, knownUser = false, defaultBusinessId = '', save }: {
  membership?: Membership;
  busy: boolean;
  knownUser?: boolean;
  defaultBusinessId?: string;
  save: (payload: Parameters<typeof api.savePosStaff>[0]) => void;
}) {
  const [businessId, setBusinessId] = useState(membership?.businessId || defaultBusinessId);
  const [role, setRole] = useState(membership?.role || 'CASHIER');
  const [phone, setPhone] = useState('');
  const [outlets, setOutlets] = useState(membership?.assignedOutletIds || []);
  const [permissions, setPermissions] = useState(membership?.permissions.join(', ') || '');
  const [custom, setCustom] = useState(membership?.permissionsCustomized || false);
  const [selectedBusiness, setSelectedBusiness] = useState<Awaited<ReturnType<typeof api.getStaffOutlets>> | null>(null);
  const [outletError, setOutletError] = useState('');
  const [loadingOutlets, setLoadingOutlets] = useState(false);
  const availableOutlets = membership?.outlets ?? selectedBusiness?.outlets ?? [];

  async function loadOutlets() {
    setLoadingOutlets(true);
    setOutletError('');
    try {
      setSelectedBusiness(await api.getStaffOutlets(businessId.trim()));
    } catch (error) {
      setOutletError(error instanceof Error ? error.message : 'Could not load outlets');
    } finally {
      setLoadingOutlets(false);
    }
  }
  return (
    <form onSubmit={event => {
      event.preventDefault();
      save({ businessId: businessId.trim(), role, phone: phone.trim() || undefined, assignedOutletIds: outlets,
        permissionKeys: custom ? permissions.split(/[,\s]+/).filter(Boolean) : undefined });
    }}>
      {!membership && <>
        <label className="form-field">Business ID
          <input required value={businessId} disabled={loadingOutlets} onChange={event => {
            setBusinessId(event.target.value);
            setSelectedBusiness(null);
            setOutlets([]);
          }} />
        </label>
        <button type="button" className="button button-secondary" disabled={!businessId.trim() || loadingOutlets} onClick={loadOutlets}>
          {loadingOutlets ? 'Loading outlets…' : 'Load business outlets'}
        </button>
        {selectedBusiness && <p>{selectedBusiness.name}</p>}
        {outletError && <p role="alert">{outletError}</p>}
        <label className="form-field">{knownUser ? 'Phone for invitation (optional)' : 'Phone for invitation'}
          <input value={phone} onChange={event => setPhone(event.target.value)} required={!knownUser} placeholder="+919876543210" />
        </label>
      </>}
      <label className="form-field">Staff role
        <select value={role} onChange={event => setRole(event.target.value)}>
          <option value="CASHIER">Cashier</option><option value="ACCOUNTANT">Accountant</option><option value="MANAGER">Manager</option>
        </select>
      </label>
      {!!availableOutlets.length && <fieldset><legend>Outlet access (none selected gives all outlets)</legend>
        {availableOutlets.map(outlet => <label key={outlet.id}>
          <input type="checkbox" checked={outlets.includes(outlet.id)} onChange={event => setOutlets(event.target.checked
            ? [...outlets, outlet.id] : outlets.filter(id => id !== outlet.id))} /> {outlet.name}
        </label>)}
      </fieldset>}
      <label><input type="checkbox" checked={custom} onChange={event => setCustom(event.target.checked)} /> Customize staff permissions</label>
      {custom && <label className="form-field">MarkOS permission keys, separated by commas
        <input value={permissions} onChange={event => setPermissions(event.target.value)} placeholder="VIEW_REPORT_SALE_SUMMARY" />
      </label>}
      <button className="button button-primary" disabled={busy}>{membership ? 'Save staff access' : phone ? 'Create invitation' : 'Add user to business'}</button>
    </form>
  );
}
