import { useEffect, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Activity,
  Building2,
  CheckCircle2,
  KeyRound,
  LogOut,
  Plus,
  Search,
  ShieldAlert,
  ShieldCheck,
  Smartphone,
  UserPlus,
  UsersRound,
} from 'lucide-react';
import { useAuth } from '../auth/AuthProvider';
import { CapabilityGate } from '../components/CapabilityGate';
import { useConfirm } from '../components/ConfirmDialog';
import { useToast } from '../components/Toast';
import { Badge, EmptyState, Notice, Panel } from '../components/ui';
import { useBusinesses } from '../data/useAdminData';
import { formatBusinessLabel } from '../lib/format';
import type { Business, BusinessMember } from '../types/api';
import { functionsApiClient as api, type PosUserDirectoryEntry } from '../lib/functions-api-client';
import '../components/pos-controls.css';

const ROLE_DEFAULT_ACCESS: Record<
  string,
  { title: string; summary: string; grants: string[] }
> = {
  CASHIER: {
    title: 'Cashier — Android Backend Default Access',
    summary: 'Allows point-of-sale checkout, receipt printing, customer lookup, and basic shift actions.',
    grants: ['Billing & Checkout', 'Create Invoices & Receipts', 'Customer Selection', 'View Assigned Outlets'],
  },
  ACCOUNTANT: {
    title: 'Accountant — Android Backend Default Access',
    summary: 'Allows financial oversight, GST/tax reporting, ledger summaries, and read-only sales review.',
    grants: ['Sales & Revenue Summary', 'GST / Tax Summary', 'Finance & Accounting Reports', 'Export Summaries'],
  },
  MANAGER: {
    title: 'Manager — Android Backend Default Access',
    summary: 'Allows full operational store management across billing, stock, reports, and staff shifts.',
    grants: ['Full POS Billing', 'Inventory & Stock Control', 'All Operational Reports', 'Manage Store Shifts'],
  },
};

const COMMON_PERMISSION_KEYS = [
  'VIEW_BILLING',
  'CREATE_INVOICE',
  'MANAGE_INVENTORY',
  'VIEW_REPORT_SALE_SUMMARY',
  'VIEW_REPORT_TAX_SUMMARY',
  'MANAGE_SHIFTS',
];

type Membership = PosUserDirectoryEntry['businesses'][number];
type Action = 'block' | 'unblock' | 'logout';

export function Users() {
  const { adminProfile } = useAuth();
  const confirmAction = useConfirm();
  const toast = useToast();
  const [params] = useSearchParams();
  const businessesQuery = useBusinesses({ limit: 100 });
  const businessList = (businessesQuery.data?.items ?? []).filter((b) => b.status !== 'ARCHIVED');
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
      const msg = err instanceof Error ? err.message : 'The request failed';
      setError(msg);
      toast.error(msg);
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

  function withUser(operation: (target: PosUserDirectoryEntry) => Promise<unknown>, feedback: string) {
    if (!user) return;
    void run(async () => {
      await operation(user);
      setUser(await api.findPosUser(searched));
      setMessage(feedback);
      toast.success(feedback);
    });
  }

  async function changeLogin(action: Action) {
    if (!user) return;
    const titles: Record<Action, string> = {
      block: 'Block POS user login',
      unblock: 'Unblock POS user login',
      logout: 'Force sign-out POS user',
    };
    const ok = await confirmAction({
      title: titles[action],
      message: 'Apply this action to the user’s Firebase login across all businesses?',
      confirmLabel: titles[action],
      danger: action !== 'unblock',
    });
    if (!ok) return;
    withUser((current) => api.updatePosUser(current.uid, action), 'Login access updated');
  }

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">IDENTITY &amp; ACCESS</div>
          <h1>POS Users &amp; Staff Invitations</h1>
          <p>Look up Firebase POS accounts by email or phone, control login status, and manage staff roles.</p>
        </div>
      </div>

      <div className="dashboard-grid">
        <Panel
          title="Find a POS user"
          subtitle="Search Firebase Auth accounts across all businesses"
          action={<UsersRound size={17} strokeWidth={1.9} className="muted" />}
        >
          <form onSubmit={search} style={{ padding: 'var(--space-4)', display: 'grid', gap: '1rem' }}>
            <div style={{ display: 'flex', gap: '0.75rem', alignItems: 'flex-end', flexWrap: 'wrap' }}>
              <label className="form-field" style={{ flex: 1, minWidth: '240px', marginBottom: 0 }}>
                Email or phone (E.164)
                <input
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                  placeholder="name@example.com or +919876543210"
                  required
                />
              </label>
              <button className="button button-primary" disabled={busy}>
                <Search size={14} strokeWidth={2} /> {busy ? 'Searching…' : 'Search user'}
              </button>
            </div>
            {error && <div className="field-error" role="alert">{error}</div>}
            {message && <Notice>{message}</Notice>}
            {searched && !user && (
              <EmptyState
                title="No matching POS user"
                message={`No Firebase login matches "${searched}".`}
              />
            )}
          </form>
        </Panel>

        <CapabilityGate capability="biz.edit">
          <Panel
            title="Add or invite staff"
            subtitle="Pick a business to see its team, add an existing POS user, or invite a new staff member by phone"
            action={<UserPlus size={17} strokeWidth={1.9} className="muted" />}
          >
            <div style={{ padding: 'var(--space-4)' }}>
              <StaffForm
                busy={busy}
                businesses={businessList}
                defaultBusinessId={params.get('business') || businessList[0]?.id || ''}
                knownUser={user}
                save={(payload) => {
                  if (payload.uid) {
                    void run(async () => {
                      await api.savePosStaff(payload);
                      const okMsg = 'Staff access updated for business';
                      setMessage(okMsg);
                      toast.success(okMsg);
                      if (searched) setUser(await api.findPosUser(searched));
                    });
                  } else if (payload.existingLookup) {
                    void run(async () => {
                      await api.savePosStaff(payload);
                      const okMsg = 'Existing POS user added to business with role defaults';
                      setMessage(okMsg);
                      toast.success(okMsg);
                      setUser(await api.findPosUser(payload.existingLookup!));
                      setSearched(payload.existingLookup!);
                      setQuery(payload.existingLookup!);
                    });
                  } else {
                    void run(async () => {
                      await api.savePosStaff(payload);
                      const okMsg = 'Staff phone invitation sent — applies automatically on first POS sign-in';
                      setMessage(okMsg);
                      toast.success(okMsg);
                    });
                  }
                }}
              />
            </div>
          </Panel>
        </CapabilityGate>
      </div>

      {user ? (
        <Panel
          title={user.name || user.email || user.phone || 'POS user'}
          subtitle={`Last sign-in: ${user.lastLogin ? new Date(user.lastLogin).toLocaleString() : 'Unavailable'}`}
          action={
            <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
              <Badge value={user.disabled ? 'DISABLED' : 'ACTIVE'} />
              {adminProfile?.role === 'SUPER_ADMIN' && (
                <>
                  <button
                    type="button"
                    className={user.disabled ? 'button button-primary' : 'button button-danger'}
                    disabled={busy}
                    onClick={() => void changeLogin(user.disabled ? 'unblock' : 'block')}
                  >
                    {user.disabled ? (
                      <>
                        <ShieldCheck size={14} strokeWidth={2} /> Unblock login
                      </>
                    ) : (
                      <>
                        <ShieldAlert size={14} strokeWidth={2} /> Block login
                      </>
                    )}
                  </button>
                  <button
                    type="button"
                    className="button button-secondary"
                    disabled={busy}
                    onClick={() => void changeLogin('logout')}
                  >
                    <LogOut size={14} strokeWidth={2} /> Force user sign-out
                  </button>
                </>
              )}
            </div>
          }
        >
          <div style={{ padding: 'var(--space-4)', display: 'grid', gap: '1.25rem' }}>
            <div className="form-grid">
              {user.email ? (
                <div className="form-field">
                  <label>Email</label>
                  <strong>{user.email}</strong>
                </div>
              ) : null}
              {user.phone ? (
                <div className="form-field">
                  <label>Phone</label>
                  <strong>{user.phone}</strong>
                </div>
              ) : null}
              <div className="form-field">
                <label>Firebase UID</label>
                <code>{user.uid}</code>
              </div>
            </div>

            <div>
              <h4 style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', marginBottom: '0.65rem' }}>
                <Building2 size={15} strokeWidth={2} /> Business Memberships ({user.businesses.length})
              </h4>
              {!user.businesses.length ? (
                <EmptyState title="No linked businesses" message="This user is not assigned to any business yet." />
              ) : (
                <div style={{ display: 'grid', gap: '0.85rem' }}>
                  {user.businesses.map((business) => (
                    <div key={business.businessId} className="pos-user-card">
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap' }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                          <strong>{business.name}</strong>
                          <Badge value={business.role} />
                          <Badge value={business.status} />
                        </div>
                        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                          <Link
                            className="button button-secondary"
                            to={'/businesses/' + encodeURIComponent(business.businessId)}
                          >
                            <Building2 size={13} strokeWidth={2} /> Business profile
                          </Link>
                          <Link
                            className="button button-secondary"
                            to={'/businesses/' + encodeURIComponent(business.businessId) + '/operations'}
                          >
                            <Activity size={13} strokeWidth={2} /> Operations
                          </Link>
                          <CapabilityGate capability="biz.edit">
                            <button
                              type="button"
                              className={business.status === 'ACTIVE' ? 'button button-danger' : 'button button-primary'}
                              disabled={busy}
                              onClick={() =>
                                withUser(
                                  (current) =>
                                    api.updateBusinessMemberStatus(
                                      business.businessId,
                                      current.uid,
                                      business.status === 'ACTIVE' ? 'REVOKED' : 'ACTIVE',
                                    ),
                                  'Business access updated',
                                )
                              }
                            >
                              {business.status === 'ACTIVE' ? 'Remove access' : 'Restore membership'}
                            </button>
                          </CapabilityGate>
                        </div>
                      </div>

                      <div className="muted" style={{ fontSize: '0.85rem' }}>
                        <strong>Outlets:</strong>{' '}
                        {business.assignedOutletIds.length
                          ? business.outlets
                              .filter((outlet) => business.assignedOutletIds.includes(outlet.id))
                              .map((outlet) => outlet.name)
                              .join(', ')
                          : 'All outlets'}
                      </div>

                      {business.devices.length > 0 && (
                        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                          {business.devices.map((device) => (
                            <span key={device.id} className="pos-outlet-pill">
                              <Smartphone size={13} strokeWidth={2} />
                              <span>{device.model || 'Android POS Mobile'}</span>
                              <span>· {device.status === 'REVOKED' ? 'Revoked' : 'Active'}</span>
                              {(device.lastSeenAt || device.lastSyncAt) && (
                                <span className="muted">
                                  · {new Date((device.lastSeenAt || device.lastSyncAt)!).toLocaleString()}
                                </span>
                              )}
                            </span>
                          ))}
                        </div>
                      )}

                      <CapabilityGate capability="biz.edit">
                        {business.role !== 'OWNER' && business.status === 'ACTIVE' && (
                          <details className="pos-technical">
                            <summary style={{ display: 'inline-flex', alignItems: 'center', gap: '0.35rem' }}>
                              <KeyRound size={13} strokeWidth={2} /> Edit role, outlets &amp; permissions
                            </summary>
                            <div style={{ marginTop: '0.75rem' }}>
                              <StaffForm
                                key={business.businessId}
                                membership={business}
                                busy={busy}
                                save={(payload) =>
                                  withUser(
                                    (current) => api.savePosStaff({ ...payload, uid: current.uid }),
                                    'Staff access updated',
                                  )
                                }
                              />
                            </div>
                          </details>
                        )}
                      </CapabilityGate>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div>
              <h4 style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', marginBottom: '0.5rem' }}>
                <Activity size={15} strokeWidth={2} /> Recent Access Activity
              </h4>
              {user.activity.length ? (
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>EVENT</th>
                        <th>TIME</th>
                      </tr>
                    </thead>
                    <tbody>
                      {user.activity.map((entry, index) => (
                        <tr key={index}>
                          <td>
                            <span style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem' }}>
                              <CheckCircle2 size={13} strokeWidth={2} className="muted" />
                              {entry.action.replaceAll('.', ' ')}
                            </span>
                          </td>
                          <td>{new Date(entry.at).toLocaleString()}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <p className="muted">No recorded access activity.</p>
              )}
            </div>
          </div>
        </Panel>
      ) : null}
    </section>
  );
}

function StaffForm({
  membership,
  businesses = [],
  busy,
  knownUser = null,
  defaultBusinessId = '',
  save,
}: {
  membership?: Membership;
  businesses?: Business[];
  busy: boolean;
  knownUser?: PosUserDirectoryEntry | null;
  defaultBusinessId?: string;
  save: (payload: Parameters<typeof api.savePosStaff>[0]) => void;
}) {
  const [businessId, setBusinessId] = useState(membership?.businessId || defaultBusinessId);
  const [mode, setMode] = useState<'existing' | 'invite'>(knownUser ? 'existing' : 'invite');
  const [selectedExistingUid, setSelectedExistingUid] = useState('');
  const [existingLookup, setExistingLookup] = useState('');
  const [role, setRole] = useState(membership?.role || 'CASHIER');
  const [phone, setPhone] = useState('');
  const [outlets, setOutlets] = useState(membership?.assignedOutletIds || []);
  const [permissions, setPermissions] = useState(membership?.permissions.join(', ') || '');
  const [custom, setCustom] = useState(membership?.permissionsCustomized || false);
  const [selectedBusiness, setSelectedBusiness] = useState<Awaited<ReturnType<typeof api.getStaffOutlets>> | null>(
    null,
  );
  const [teamMembers, setTeamMembers] = useState<BusinessMember[]>([]);
  const [outletError, setOutletError] = useState('');
  const [loadingOutlets, setLoadingOutlets] = useState(false);

  useEffect(() => {
    if (membership) return;
    if (!businessId && defaultBusinessId) {
      setBusinessId(defaultBusinessId);
    }
  }, [businessId, defaultBusinessId, membership]);

  useEffect(() => {
    if (knownUser) {
      setMode('existing');
      setSelectedExistingUid(knownUser.uid);
      setExistingLookup(knownUser.email || knownUser.phone || '');
    }
  }, [knownUser]);

  useEffect(() => {
    if (membership || !businessId.trim()) {
      setSelectedBusiness(null);
      setTeamMembers([]);
      return;
    }
    let active = true;
    setLoadingOutlets(true);
    setOutletError('');
    void Promise.all([
      api.getStaffOutlets(businessId.trim()),
      api.getBusinessControls(businessId.trim()).catch(() => null),
    ])
      .then(([outletRes, controlsRes]) => {
        if (!active) return;
        setSelectedBusiness(outletRes);
        setTeamMembers(controlsRes?.members ?? []);
      })
      .catch((error) => {
        if (!active) return;
        setOutletError(error instanceof Error ? error.message : 'Could not load business outlets & team');
      })
      .finally(() => {
        if (active) setLoadingOutlets(false);
      });
    return () => {
      active = false;
    };
  }, [businessId, membership]);

  const availableOutlets = membership?.outlets ?? selectedBusiness?.outlets ?? [];
  const existingStaffMembers = teamMembers.filter((m) => m.role !== 'OWNER');
  const rolePreview = ROLE_DEFAULT_ACCESS[role] ?? ROLE_DEFAULT_ACCESS.CASHIER;
  const activeCustomList = permissions
    .split(/[,\s]+/)
    .map((p) => p.trim())
    .filter(Boolean);

  const togglePermissionKey = (key: string) => {
    const next = activeCustomList.includes(key)
      ? activeCustomList.filter((item) => item !== key)
      : [...activeCustomList, key];
    setPermissions(next.join(', '));
  };

  return (
    <form
      style={{ display: 'grid', gap: '0.9rem' }}
      onSubmit={(event) => {
        event.preventDefault();
        const trimmedBiz = businessId.trim();
        const common = {
          businessId: trimmedBiz,
          role,
          assignedOutletIds: outlets,
          permissionKeys: custom ? activeCustomList : undefined,
        };
        if (membership) {
          save(common);
          return;
        }
        if (mode === 'existing') {
          if (selectedExistingUid) {
            save({ ...common, uid: selectedExistingUid });
          } else {
            save({ ...common, existingLookup: existingLookup.trim() });
          }
          return;
        }
        save({
          ...common,
          phone: phone.trim() || undefined,
        });
      }}
    >
      {!membership && (
        <>
          <label className="form-field" style={{ marginBottom: 0 }}>
            Select business *
            {businesses.length > 0 ? (
              <select
                required
                value={businessId}
                disabled={loadingOutlets}
                onChange={(event) => {
                  setBusinessId(event.target.value);
                  setSelectedExistingUid('');
                  setOutlets([]);
                }}
              >
                <option value="">Choose a business…</option>
                {businesses.map((b) => (
                  <option key={b.id} value={b.id}>
                    {formatBusinessLabel(b)}
                  </option>
                ))}
              </select>
            ) : (
              <input
                required
                value={businessId}
                disabled={loadingOutlets}
                placeholder="biz_..."
                onChange={(event) => {
                  setBusinessId(event.target.value);
                  setSelectedBusiness(null);
                  setOutlets([]);
                }}
              />
            )}
          </label>

          {loadingOutlets ? (
            <small className="muted">Loading outlets and existing team for this business…</small>
          ) : selectedBusiness ? (
            <div className="pos-role-preview" style={{ padding: '0.6rem 0.75rem' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                <strong style={{ fontSize: '0.84rem' }}>
                  {selectedBusiness.name} · {teamMembers.length} member(s) · {availableOutlets.length} outlet(s)
                </strong>
                {existingStaffMembers.length > 0 ? (
                  <span className="muted" style={{ fontSize: '0.78rem' }}>Click existing staff to update role:</span>
                ) : (
                  <span className="muted" style={{ fontSize: '0.78rem' }}>No staff added yet — invite new staff by phone below</span>
                )}
              </div>
              {existingStaffMembers.length > 0 ? (
                <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                  {existingStaffMembers.map((member) => {
                    const isPicked = mode === 'existing' && selectedExistingUid === member.uid;
                    return (
                      <button
                        key={member.uid}
                        type="button"
                        className={`pos-outlet-pill ${isPicked ? 'active' : ''}`}
                        style={
                          isPicked
                            ? { borderColor: 'var(--color-primary-purple)', fontWeight: 600 }
                            : undefined
                        }
                        onClick={() => {
                          setMode('existing');
                          setSelectedExistingUid(member.uid);
                          setExistingLookup(member.email || member.phone || member.uid);
                          if (['CASHIER', 'ACCOUNTANT', 'MANAGER'].includes(member.role)) {
                            setRole(member.role);
                          }
                        }}
                      >
                        {member.displayName || member.email || member.phone || member.uid.slice(0, 8)} ({member.role})
                      </button>
                    );
                  })}
                </div>
              ) : null}
            </div>
          ) : null}

          {outletError && <div className="field-error" role="alert">{outletError}</div>}

          <div className="pos-mode-tabs" role="tablist" aria-label="Staff onboarding mode">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'invite'}
              className={`pos-mode-tab ${mode === 'invite' ? 'active' : ''}`}
              onClick={() => {
                setMode('invite');
                setSelectedExistingUid('');
              }}
            >
              Invite new staff (no POS account yet)
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'existing'}
              className={`pos-mode-tab ${mode === 'existing' ? 'active' : ''}`}
              onClick={() => setMode('existing')}
            >
              Add existing POS user
            </button>
          </div>

          {mode === 'invite' ? (
            <label className="form-field" style={{ marginBottom: 0 }}>
              Staff phone number (E.164) *
              <input
                value={phone}
                onChange={(event) => setPhone(event.target.value)}
                required
                placeholder="+919876543210"
              />
              <small className="muted">
                Creates a pending invitation for a new staff member. When they sign in to MarkOS POS with this phone, they receive {role} access immediately.
              </small>
            </label>
          ) : (
            <label className="form-field" style={{ marginBottom: 0 }}>
              Existing user email, E.164 phone, or selected team member *
              <input
                value={existingLookup}
                onChange={(event) => {
                  setExistingLookup(event.target.value);
                  setSelectedExistingUid('');
                }}
                required
                placeholder="staff@example.com or +919876543210"
              />
              {knownUser && selectedExistingUid === knownUser.uid ? (
                <small className="muted">
                  Linked to searched POS account: <strong>{knownUser.name || knownUser.email || knownUser.phone}</strong>
                </small>
              ) : (
                <small className="muted">
                  Directly assigns or updates an existing registered Firebase POS account on this business.
                </small>
              )}
            </label>
          )}
        </>
      )}

      <label className="form-field" style={{ marginBottom: 0 }}>
        Staff role
        <select value={role} onChange={(event) => setRole(event.target.value)}>
          <option value="CASHIER">Cashier</option>
          <option value="ACCOUNTANT">Accountant</option>
          <option value="MANAGER">Manager</option>
        </select>
      </label>

      <div className="pos-role-preview">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
          <strong style={{ fontSize: '0.84rem' }}>{rolePreview.title}</strong>
          <Badge value={custom ? 'CUSTOM' : 'ACTIVE'} label={custom ? 'Custom Permissions' : 'Role Default Enabled'} />
        </div>
        <small className="muted">{rolePreview.summary}</small>
        <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
          {rolePreview.grants.map((grant) => (
            <span key={grant} className="pos-outlet-pill" style={{ fontSize: '0.75rem' }}>
              <CheckCircle2 size={12} strokeWidth={2} /> {grant}
            </span>
          ))}
        </div>
        <small className="muted">
          Business-wide section blocks configured in Business Details always apply across both Owner and Staff.
        </small>
      </div>

      {availableOutlets.length > 0 && (
        <div className="form-field" style={{ marginBottom: 0 }}>
          <label>Outlet access (leave unchecked for all outlets)</label>
          <div className="pos-outlet-grid">
            {availableOutlets.map((outlet) => (
              <label key={outlet.id} className="pos-outlet-pill">
                <input
                  type="checkbox"
                  checked={outlets.includes(outlet.id)}
                  onChange={(event) =>
                    setOutlets(
                      event.target.checked
                        ? [...outlets, outlet.id]
                        : outlets.filter((id) => id !== outlet.id),
                    )
                  }
                />
                {outlet.name}
              </label>
            ))}
          </div>
        </div>
      )}

      <label className="pos-outlet-pill" style={{ width: 'fit-content' }}>
        <input type="checkbox" checked={custom} onChange={(event) => setCustom(event.target.checked)} />
        Override Android default role permissions
      </label>

      {custom && (
        <div style={{ display: 'grid', gap: '0.5rem' }}>
          <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
            {COMMON_PERMISSION_KEYS.map((permKey) => (
              <button
                key={permKey}
                type="button"
                className="pos-outlet-pill"
                style={
                  activeCustomList.includes(permKey)
                    ? { borderColor: 'var(--color-primary-purple)', fontWeight: 600 }
                    : undefined
                }
                onClick={() => togglePermissionKey(permKey)}
              >
                {permKey}
              </button>
            ))}
          </div>
          <label className="form-field" style={{ marginBottom: 0 }}>
            Custom MarkOS permission keys (comma-separated)
            <input
              value={permissions}
              onChange={(event) => setPermissions(event.target.value)}
              placeholder="VIEW_REPORT_SALE_SUMMARY, VIEW_BILLING"
            />
          </label>
        </div>
      )}

      <div>
        <button className="button button-primary" disabled={busy || (!membership && !businessId.trim())}>
          <Plus size={14} strokeWidth={2.2} />
          {membership
            ? 'Save staff access'
            : mode === 'invite'
              ? 'Send phone invitation'
              : 'Assign existing user to business'}
        </button>
      </div>
    </form>
  );
}
