import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';

vi.mock('../auth/AuthProvider', () => ({
  useAuth: () => ({
    status: 'ready',
    email: 'aidhuntinformatics@gmail.com',
    isAdmin: true,
    admin: {
      uid: 'admin_1',
      email: 'aidhuntinformatics@gmail.com',
      role: 'SUPER_ADMIN',
      capabilities: ['*'],
      status: 'ACTIVE',
      createdAt: '2026-01-01T00:00:00.000Z',
      version: 1,
    },
    adminProfile: {
      id: 'admin_1',
      email: 'aidhuntinformatics@gmail.com',
      role: 'SUPER_ADMIN',
      capabilities: ['*'],
      status: 'ACTIVE',
      createdAt: '2026-01-01T00:00:00.000Z',
      updatedAt: '2026-01-01T00:00:00.000Z',
      createdBy: 'admin_1',
      version: 1,
    },
    idToken: 'tok',
    error: null,
    signIn: vi.fn(),
    signInWithGoogle: vi.fn(),
    signOut: vi.fn(),
  }),
}));

vi.mock('../lib/firebase', () => ({
  auth: { currentUser: null },
  reportingTimeZone: 'Asia/Kolkata',
}));

vi.mock('../lib/api-client', () => ({
  listBusinesses: vi.fn().mockResolvedValue({ items: [], hasMore: false }),
  listSubscriptions: vi.fn().mockResolvedValue({ items: [], hasMore: false }),
  listPayments: vi.fn().mockResolvedValue({ items: [], hasMore: false }),
  listAuditLogs: vi.fn().mockResolvedValue({ logs: [], hasMore: false }),
  listAdmins: vi.fn().mockResolvedValue({ admins: [] }),
  listPlans: vi.fn().mockResolvedValue({ plans: [] }),
  getEntitlementCatalog: vi.fn().mockResolvedValue({
    version: '1.0.0',
    groups: [
      {
        id: 'analytics',
        label: 'Analytics',
        capabilities: [{ key: 'pos.reports', label: 'Reports', type: 'boolean', defaultValue: false }],
      },
    ],
  }),
  listNotifications: vi.fn().mockResolvedValue({ notifications: [], unreadCount: 0 }),
  markNotificationRead: vi.fn().mockResolvedValue({ id: 'n1', read: true }),
  markAllNotificationsRead: vi.fn().mockResolvedValue({ updated: 0 }),
  deleteNotification: vi.fn().mockResolvedValue(undefined),
  clearNotifications: vi.fn().mockResolvedValue({ deleted: 0 }),
  listBroadcasts: vi.fn().mockResolvedValue({ broadcasts: [] }),
  createBroadcast: vi.fn(),
  deleteBroadcast: vi.fn(),
  listBusinessErrors: vi.fn().mockResolvedValue({ errors: [] }),
  resolveBusinessError: vi.fn(),
  deleteBusinessError: vi.fn(),
  clearBusinessErrors: vi.fn().mockResolvedValue({ deleted: 0 }),
  getBusiness: vi.fn().mockResolvedValue(null),
  getAccount: vi.fn().mockResolvedValue(null),
  enableAccount: vi.fn(),
  resetAccountPassword: vi.fn(),
  archiveBusiness: vi.fn(),
  recoverBusiness: vi.fn(),
  terminateBusiness: vi.fn(),
  getBusinessControls: vi.fn().mockResolvedValue({ members: [], devices: [], forceReauthAt: null }),
  getBusinessDiagnostics: vi.fn().mockResolvedValue({
    businessId: 'biz_sec_1',
    checkedAt: '2026-12-07T09:00:00.000Z',
    overallStatus: 'DEGRADED',
    score: { passed: 7, warned: 2, broken: 1, total: 10 },
    pillars: {
      adminBackend: {
        status: 'DEGRADED',
        summary: 'Partial sync: client heartbeat or device registration lacking.',
        syncAgeHours: null,
        activeDevices: 1,
        revokedDevices: 0,
        forceReauthPending: false,
      },
      cloud: {
        status: 'DISCONNECTED',
        summary: 'Cloud Auth or Firestore ownership link broken.',
        hasPosAccount: true,
        accountStatus: 'DISABLED',
        authUserExists: true,
        authDisabled: true,
        activeMembersCount: 1,
        revokedMembersCount: 0,
        ownerMembershipIndexed: true,
        hasValidPhoneE164: true,
      },
      operations: {
        status: 'HEALTHY',
        summary: 'Workspace, subscription & POS runtime operating normally.',
        businessStatus: 'ACTIVE',
        subscriptionStatus: 'PAID',
        planName: 'Monthly Plan',
        hasAssignedPlan: true,
        unresolvedErrorCount: 0,
        unresolvedFatalCount: 0,
        policyBlocked: false,
      },
    },
    checks: [
      {
        id: 'firebase_auth_account',
        pillar: 'CLOUD',
        label: 'Firebase Auth & POS Account',
        status: 'BROKEN',
        detail: 'POS login account is DISABLED in Firebase Auth / accounts collection.',
        actionHint: 'Click Re-enable account to restore login.',
      },
      {
        id: 'client_ack',
        pillar: 'ADMIN_BACKEND',
        label: 'Android App Sync Handshake (/client/ack)',
        status: 'WARN',
        detail: 'No /client/ack handshake received from Android POS app yet.',
        actionHint: 'Connect Android POS app to POST /client/ack.',
      },
    ],
    brokenConnections: [
      {
        id: 'firebase_auth_account',
        pillar: 'CLOUD',
        label: 'Firebase Auth & POS Account',
        status: 'BROKEN',
        detail: 'POS login account is DISABLED in Firebase Auth / accounts collection.',
        actionHint: 'Click Re-enable account to restore login.',
      },
    ],
    missingItems: [
      {
        id: 'client_ack',
        pillar: 'ADMIN_BACKEND',
        label: 'Android App Sync Handshake (/client/ack)',
        status: 'WARN',
        detail: 'No /client/ack handshake received from Android POS app yet.',
        actionHint: 'Connect Android POS app to POST /client/ack.',
      },
    ],
  }),
  updateBusinessMemberStatus: vi.fn(),
  revokeBusinessDevice: vi.fn(),
  forceLogoutBusiness: vi.fn().mockResolvedValue({ revokedUidsCount: 1, forceReauthAt: '2026-12-07T09:30:00.000Z' }),
  getClientAppPolicy: vi.fn().mockResolvedValue({
    minSupportedAppVersion: '1.0.0',
    latestAppVersion: '1.2.0',
    forceUpdate: false,
    maintenanceMode: false,
    maintenanceMessage: 'Scheduled maintenance',
  }),
  updateClientAppPolicy: vi.fn(),
  getSubscription: vi.fn().mockResolvedValue(null),
  updateBusinessAccess: vi.fn(),
  updateBusiness: vi.fn(),
  repairBusinessLinks: vi.fn().mockResolvedValue({
    businessId: 'biz_sec_1',
    ownerUid: 'owner_1',
    syncedMembers: 2,
    demotedExtraOwners: 0,
    createdMainOutlet: false,
  }),
  sendBusinessSyncPush: vi.fn().mockResolvedValue({ businessId: 'biz_sec_1', pushedAt: '2026-12-07T09:30:00.000Z' }),
  downloadBusinessReport: vi.fn(),
  searchSubscriptionByPhone: vi.fn().mockResolvedValue(null),
  deleteSingleAuditLog: vi.fn().mockResolvedValue(undefined),
  deleteAuditLogs: vi.fn().mockResolvedValue({ deleted: 0, hasMore: false }),
  createBusiness: vi.fn(),
  assignSubscription: vi.fn(),
  recordPayment: vi.fn().mockResolvedValue({
    id: 'pay_1',
    businessId: 'biz_sec_1',
    subscriptionId: 'biz_sec_1',
    amountMinor: 40000,
    currency: 'INR',
    paidAt: '2026-12-12T10:00:00.000Z',
    recordedBy: 'admin_1',
    isReversal: false,
    createdAt: '2026-12-12T10:00:00.000Z',
  }),
  createAdmin: vi.fn(),
  createPlan: vi.fn(),
  deletePlan: vi.fn(),
  getStats: vi.fn(),
  getHealthMetrics: vi.fn(),
  exportData: vi.fn(),
  listAppReleases: vi.fn().mockResolvedValue({ releases: [] }),
  createAppRelease: vi.fn(),
  deleteAppRelease: vi.fn().mockResolvedValue(undefined),
  listAppRollouts: vi.fn().mockResolvedValue({ rollouts: [] }),
  triggerAppRollout: vi.fn(),
  deactivateAppRollout: vi.fn(),
}));

import { ToastProvider } from './Toast';
import { AppShell } from './AppShell';
import { Businesses } from '../pages/Businesses';
import { Users } from '../pages/Users';
import { Subscriptions } from '../pages/Subscriptions';
import { AdminManagement } from '../pages/AdminManagement';
import { PlanEditor } from '../pages/PlanEditor';
import { BroadcastNotifications } from '../pages/BroadcastNotifications';
import { Dashboard } from '../pages/Dashboard';
import { BusinessDetails } from '../pages/BusinessDetails';
import { Operations } from '../pages/Operations';
import { PhoneSearch } from '../pages/PhoneSearch';
import { AuditLogs } from '../pages/AuditLogs';
import { Activity } from '../pages/Activity';

function renderWithProviders(node: React.ReactElement) {
  return render(
    <MemoryRouter>
      <ToastProvider>{node}</ToastProvider>
    </MemoryRouter>,
  );
}

describe('Admin action buttons and visible modals', () => {
  it('opens Create business modal with visible aria-hidden="false"', () => {
    renderWithProviders(<Businesses />);
    fireEvent.click(screen.getByTestId('create-business-button'));
    const dialog = screen.getByRole('dialog', { name: 'Create business' });
    expect(dialog).toBeInTheDocument();
    expect(dialog.parentElement).toHaveAttribute('aria-hidden', 'false');
    expect(dialog.parentElement).toHaveClass('open');
  });

  it('opens Assign subscription modal from Subscriptions page', () => {
    renderWithProviders(<Subscriptions />);
    fireEvent.click(screen.getByRole('button', { name: /Assign subscription/i }));
    const dialog = screen.getByRole('dialog', { name: 'Assign subscription' });
    expect(dialog).toBeInTheDocument();
    expect(dialog.parentElement).toHaveAttribute('aria-hidden', 'false');
  });

  it('opens Create admin modal from Admin Management page and auto-ticks all actions for Super Admin', () => {
    renderWithProviders(<AdminManagement />);
    fireEvent.click(screen.getByRole('button', { name: /Create admin/i }));
    const dialog = screen.getByRole('dialog', { name: 'Create admin' });
    expect(dialog).toBeInTheDocument();
    expect(dialog.parentElement).toHaveAttribute('aria-hidden', 'false');

    fireEvent.change(within(dialog).getByLabelText(/Role/i), { target: { value: 'SUPER_ADMIN' } });
    expect(screen.getByLabelText('Delete Audit Records')).toBeChecked();
    expect(screen.getByLabelText('Make, Edit & Delete Plans')).toBeChecked();
    expect(screen.getByLabelText('Assign & Change Plans')).toBeChecked();
  });

  it('opens Create plan modal from Plan Editor page and auto-generates Plan Code from Plan Name', () => {
    renderWithProviders(<PlanEditor />);
    fireEvent.click(screen.getByRole('button', { name: /Create plan/i }));
    const dialog = screen.getByRole('dialog', { name: 'Create plan' });
    expect(dialog).toBeInTheDocument();
    expect(dialog.parentElement).toHaveAttribute('aria-hidden', 'false');

    fireEvent.change(screen.getByLabelText(/Plan Name/i), { target: { value: 'Starter Pack' } });
    expect(screen.getByLabelText(/Plan Code/i)).toHaveValue('STARTER_PACK');
  });

  it('opens Delete plan confirmation modal even when active subscriptions exist and invokes deletePlan', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listPlans).mockResolvedValueOnce({
      plans: [
        {
          id: 'WEEKLY_PROMO',
          planId: 'WEEKLY_PROMO',
          name: 'Weekly Promo',
          description: '7 day plan',
          currency: 'INR',
          billingCycleDays: 7,
          priceMinor: 29900,
          currentVersion: 1,
          versions: [],
          features: [],
          visibility: 'PUBLIC',
          exclusiveBusinessIds: [],
          status: 'ACTIVE',
          activeSubscriptionCount: 2,
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin_1',
        },
      ],
    });
    vi.mocked(api.deletePlan).mockResolvedValueOnce(undefined);

    renderWithProviders(<PlanEditor />);
    const deleteBtn = await screen.findByRole('button', { name: 'Delete' });
    expect(deleteBtn).not.toBeDisabled();
    fireEvent.click(deleteBtn);

    const modal = screen.getByRole('dialog', { name: 'Delete plan' });
    expect(modal).toBeInTheDocument();
    expect(modal).toHaveTextContent(/2.*business subscription/i);

    fireEvent.click(screen.getByRole('button', { name: 'Reassign & delete plan' }));
    await vi.waitFor(() => {
      expect(api.deletePlan).toHaveBeenCalledWith('WEEKLY_PROMO', 'FREE_TRIAL');
    });
  });

  it('opens Create plan preset modal from Subscriptions page', () => {
    renderWithProviders(<Subscriptions />);
    fireEvent.click(screen.getByRole('button', { name: /Create plan preset/i }));
    const dialog = screen.getByRole('dialog', { name: 'Create plan preset' });
    expect(dialog).toBeInTheDocument();
    expect(dialog.parentElement).toHaveAttribute('aria-hidden', 'false');
  });

  it('never renders a Delete button for the protected default root Super Admin', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listAdmins).mockResolvedValueOnce({
      admins: [
        {
          id: 'root_uid',
          email: 'aidhuntinformatics@gmail.com',
          role: 'SUPER_ADMIN',
          capabilities: ['*'],
          status: 'ACTIVE',
          isDefaultSuperAdmin: true,
          createdAt: '2026-12-04T07:50:05.229Z',
          updatedAt: '2026-12-04T07:50:05.229Z',
          createdBy: 'root_uid',
          version: 1,
        },
        {
          id: 'other_uid',
          email: 'second-super@example.com',
          role: 'SUPER_ADMIN',
          capabilities: ['*'],
          status: 'ACTIVE',
          isDefaultSuperAdmin: false,
          createdAt: '2026-12-04T08:00:00.000Z',
          updatedAt: '2026-12-04T08:00:00.000Z',
          createdBy: 'root_uid',
          version: 1,
        },
      ],
    });
    renderWithProviders(<AdminManagement />);
    await screen.findByText('aidhuntinformatics@gmail.com');
    expect(screen.getByText('Protected root')).toBeInTheDocument();
    const deleteButtons = screen.getAllByRole('button', { name: 'Delete' });
    expect(deleteButtons).toHaveLength(1);
  });

  it('renders PlanEditor safely even with partial plan fields', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listPlans).mockResolvedValueOnce({
      plans: [
        {
          id: 'PRO',
          planId: 'PRO',
          name: 'Pro Plan',
          description: undefined as unknown as string,
          currency: 'INR',
          billingCycleDays: 30,
          priceMinor: 99900,
          status: 'ACTIVE',
          visibility: 'EXCLUSIVE',
          exclusiveBusinessIds: undefined as unknown as string[],
          currentVersion: 1,
          versions: [],
          features: [],
          createdBy: 'admin_1',
          createdAt: '2026-12-04T08:00:00.000Z',
          updatedAt: '2026-12-04T08:00:00.000Z',
        },
      ],
    });
    renderWithProviders(<PlanEditor />);
    await screen.findByText('Pro Plan');
    expect(screen.getByText('PRO')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Delete' })).toBeInTheDocument();
  });

  it('replaces Offline Tickets with Notifications in AppShell navigation', () => {
    renderWithProviders(
      <AppShell page="dashboard" onNavigate={vi.fn()} email="admin@markos.test" onSignOut={vi.fn()}>
        <div>Body</div>
      </AppShell>,
    );
    const nav = screen.getByRole('navigation', { name: 'Main navigation' });
    expect(within(nav).getByRole('button', { name: /Notifications/i })).toBeInTheDocument();
    expect(within(nav).queryByRole('button', { name: /Offline Tickets/i })).not.toBeInTheDocument();
  });

  it('renders BroadcastNotifications with immediate & scheduled options', async () => {
    renderWithProviders(<BroadcastNotifications />);
    expect(screen.getByRole('heading', { name: 'Notifications' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Send notification now/i })).toBeInTheDocument();
    const deliverySelect = screen.getByLabelText('Delivery schedule');
    fireEvent.change(deliverySelect, { target: { value: 'SCHEDULED' } });
    expect(screen.getByLabelText(/Scheduled date/i)).toBeInTheDocument();
  });

  it('pre-selects TRIAL tab when Subscriptions is opened with ?status=TRIAL', async () => {
    render(
      <MemoryRouter initialEntries={['/subscriptions?status=TRIAL']}>
        <ToastProvider>
          <Subscriptions />
        </ToastProvider>
      </MemoryRouter>,
    );
    const trialTab = await screen.findByRole('tab', { name: 'TRIAL' });
    expect(trialTab).toHaveAttribute('aria-selected', 'true');
  });

  it('shows clickable trial filter link and New Businesses panel tab on Dashboard', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listBusinesses).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_new_1',
          name: 'Thiru Mart',
          phone: '+918939889471',
          ownerEmail: 'thiru@gmail.com',
          status: 'ACTIVE',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          createdBy: 'pos',
        },
      ],
      hasMore: false,
    });
    vi.mocked(api.listSubscriptions).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_new_1',
          businessId: 'biz_new_1',
          planId: 'FREE_TRIAL',
          planVersion: 1,
          startsAt: new Date().toISOString(),
          expiresAt: new Date(Date.now() + 7 * 86_400_000).toISOString(),
          status: 'TRIAL',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          createdBy: 'pos',
        },
      ],
      hasMore: false,
    });
    renderWithProviders(<Dashboard />);
    expect(await screen.findByText('Thiru Mart')).toBeInTheDocument();
    expect(screen.getAllByText('+918939889471').length).toBe(2);
    expect(screen.getAllByText('thiru@gmail.com').length).toBe(2);
    expect(screen.getByTestId('dashboard-trial-link')).toHaveTextContent('1 trial');
  });

  it('renders On-Demand Reports & Feature Access Overrides on BusinessDetails', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.getBusiness).mockResolvedValueOnce({
      id: 'biz_detail_1',
      name: 'Detail Store',
      ownerEmail: 'owner@example.com',
      status: 'ACTIVE',
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-01T00:00:00.000Z',
      createdBy: 'admin_1',
    });
    render(
      <MemoryRouter initialEntries={['/businesses/biz_detail_1']}>
        <ToastProvider>
          <Routes>
            <Route path="/businesses/:id" element={<BusinessDetails />} />
          </Routes>
        </ToastProvider>
      </MemoryRouter>,
    );
    expect(await screen.findByText('On-Demand Reports')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Download Full Business Report \(CSV\)/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Download Last 30 Days Sales \(CSV\)/i })).toBeInTheDocument();
    expect(screen.getByText('Feature Access & Limit Overrides')).toBeInTheDocument();
  });

  it.each([
    ['INFO', '', false],
    ['WARNING', '', false],
    ['URGENT', '', true],
    ['INFO', 'https://example.com/banner.png', true],
    ['WARNING', 'https://example.com/banner.png', true],
  ] as const)('publishes %s with image "%s" and the selected duration', async (priority, image, popup) => {
    const api = await import('../lib/api-client');
    renderWithProviders(<BroadcastNotifications />);
    fireEvent.change(screen.getByPlaceholderText(/Scheduled Maintenance/), { target: { value: 'Store update' } });
    fireEvent.change(screen.getByPlaceholderText(/full popup announcement/), { target: { value: 'New opening hours' } });
    fireEvent.change(screen.getByLabelText('Priority'), { target: { value: priority } });
    fireEvent.change(screen.getByLabelText('Notification type'), { target: { value: 'REMINDER' } });
    fireEvent.change(screen.getByLabelText('Notification image (optional URL or upload)'), { target: { value: image } });
    fireEvent.change(screen.getByLabelText('Display duration on device (seconds)'), { target: { value: '17' } });
    fireEvent.click(screen.getByRole('button', { name: /send notification now/i }));
    expect(api.createBroadcast).toHaveBeenLastCalledWith(expect.objectContaining({
      priority, kind: 'REMINDER', displaySeconds: 17, imageUrl: image || undefined, showAsPopup: popup,
    }));
  });

  it('supports notification image input and full popup viewer in BroadcastNotifications', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listBroadcasts).mockResolvedValueOnce({
      broadcasts: [
        {
          id: 'b_1',
          title: 'Mega Update',
          message: 'Line 1 of a detailed announcement\nLine 2 full viewer check',
          imageUrl: 'https://example.com/banner.png',
          priority: 'URGENT',
          targetAudience: 'ALL',
          sendMode: 'IMMEDIATE',
          scheduledFor: new Date().toISOString(),
          showAsPopup: true,
          status: 'SENT',
          createdAt: new Date().toISOString(),
          createdByUid: 'admin_1',
          createdByEmail: 'admin@markos.test',
        },
      ],
    });
    renderWithProviders(<BroadcastNotifications />);
    expect(screen.getByLabelText('Notification image (optional URL or upload)')).toBeInTheDocument();
    expect(screen.getByLabelText('Upload notification image')).toBeInTheDocument();
    const fullViewBtn = await screen.findByRole('button', { name: 'Full view' });
    fireEvent.click(fullViewBtn);
    expect(screen.getByTestId('popup-full-message')).toHaveTextContent('Line 2 full viewer check');
  });

  it('finds businesses by 10-digit phone number and lists directory in PhoneSearch', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listBusinesses).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_95da',
          name: 'Thiru',
          phone: '+918939889471',
          ownerEmail: '',
          status: 'ACTIVE',
          createdAt: '2026-12-07T08:13:00.000Z',
          updatedAt: '2026-12-07T08:13:00.000Z',
          createdBy: 'pos',
        },
        {
          id: 'biz_other',
          name: 'First Cry',
          phone: '8925624885',
          ownerEmail: 'first@example.com',
          status: 'ACTIVE',
          createdAt: '2026-11-30T17:36:00.000Z',
          updatedAt: '2026-11-30T17:36:00.000Z',
          createdBy: 'pos',
        },
      ],
      hasMore: false,
    });
    renderWithProviders(<PhoneSearch />);
    expect(await screen.findByText(/Thiru/)).toBeInTheDocument();
    expect(screen.getByText(/First Cry/)).toBeInTheDocument();
    const input = screen.getByLabelText('Phone Number');
    fireEvent.change(input, { target: { value: '8939889471' } });
    expect(screen.getByText(/Matching Businesses \(1\)/)).toBeInTheDocument();
    expect(screen.getByText(/Thiru/)).toBeInTheDocument();
    expect(screen.queryByText(/First Cry/)).not.toBeInTheDocument();
  });

  it('allows toggling optional exact start & end time schedule in PlanEditor for 2-minute expiry tests', () => {
    renderWithProviders(<PlanEditor />);
    fireEvent.click(screen.getByRole('button', { name: /Create plan/i }));
    const toggleBtn = screen.getByTestId('toggle-schedule-time-button');
    expect(screen.queryByLabelText(/Start Date & Time/i)).not.toBeInTheDocument();

    fireEvent.click(toggleBtn);
    const startInput = screen.getByLabelText(/Start Date & Time/i) as HTMLInputElement;
    const endInput = screen.getByLabelText(/End Date & Time/i) as HTMLInputElement;
    fireEvent.change(startInput, { target: { value: '2026-12-07T14:44' } });
    fireEvent.change(endInput, { target: { value: '2026-12-07T14:46' } });
    expect(screen.getByText('Duration: 2 min(s)')).toBeInTheDocument();
  });

  it('allows toggling optional exact start & end time schedule in Assign Subscription modal', () => {
    renderWithProviders(<Subscriptions />);
    fireEvent.click(screen.getByRole('button', { name: /Assign subscription/i }));
    const toggleBtn = screen.getByTestId('toggle-schedule-time-button');
    fireEvent.click(toggleBtn);
    fireEvent.click(screen.getByRole('button', { name: '+2 mins' }));
    expect(screen.getByText('Duration: 2 min(s)')).toBeInTheDocument();
  });

  it('displays Admin Alert History (top-right bell history) with Full view & Delete on Notifications page', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listNotifications).mockResolvedValueOnce({
      unreadCount: 1,
      notifications: [
        {
          id: 'alert_1',
          type: 'PLAN_ASSIGNED',
          title: 'Plan assigned: Weekly',
          message: 'Thiru was assigned to Weekly until 14 Dec',
          link: '/businesses/biz_1',
          read: false,
          actorEmail: 'aidhuntinformatics@gmail.com',
          createdAt: '2026-12-07T08:00:00.000Z',
          metadata: { businessId: 'biz_1', planId: 'WEEKLY' },
        },
      ],
    });
    renderWithProviders(<BroadcastNotifications />);
    expect(screen.getByText('Admin Alert History (Top-Right Bell)')).toBeInTheDocument();
    expect(await screen.findByText('Plan assigned: Weekly')).toBeInTheDocument();
    const row = screen.getByTestId('admin-alert-row-alert_1');
    fireEvent.click(within(row).getByRole('button', { name: 'Full view' }));
    expect(screen.getByTestId('alert-full-message')).toHaveTextContent('Thiru was assigned to Weekly until 14 Dec');
    expect(screen.getByRole('button', { name: 'Delete alert' })).toBeInTheDocument();
  });

  it('distinguishes verified PAID vs PLAN · UNPAID on Dashboard based on recorded payments', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listBusinesses).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_paid',
          name: 'Thiru',
          phone: '+918939889471',
          ownerEmail: '',
          status: 'ACTIVE',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          createdBy: 'pos',
        },
        {
          id: 'biz_unpaid',
          name: 'First Cry',
          phone: '8925624885',
          ownerEmail: 'fc@example.com',
          status: 'ACTIVE',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          createdBy: 'pos',
        },
      ],
      hasMore: false,
    });
    vi.mocked(api.listSubscriptions).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_paid',
          businessId: 'biz_paid',
          planId: 'WEEKLY',
          planName: 'Weekly',
          planVersion: 1,
          startsAt: new Date(Date.now() - 86_400_000).toISOString(),
          expiresAt: new Date(Date.now() + 6 * 86_400_000).toISOString(),
          status: 'PAID',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          createdBy: 'admin',
        },
        {
          id: 'biz_unpaid',
          businessId: 'biz_unpaid',
          planId: 'ENTERPRISE',
          planName: 'Enterprise',
          planVersion: 1,
          startsAt: new Date(Date.now() - 86_400_000).toISOString(),
          expiresAt: new Date(Date.now() + 29 * 86_400_000).toISOString(),
          status: 'PAID',
          createdAt: new Date().toISOString(),
          updatedAt: new Date().toISOString(),
          createdBy: 'admin',
        },
      ],
      hasMore: false,
    });
    vi.mocked(api.listPayments).mockResolvedValueOnce({
      items: [
        {
          id: 'pay_1',
          businessId: 'biz_paid',
          subscriptionId: 'biz_paid',
          amountMinor: 40000,
          currency: 'INR',
          paidAt: new Date().toISOString(),
          recordedBy: 'admin',
          isReversal: false,
          createdAt: new Date().toISOString(),
        },
      ],
      hasMore: false,
    });
    renderWithProviders(<Dashboard />);
    expect(await screen.findByText('ACTIVE · UNPAID')).toBeInTheDocument();
    expect(screen.getByText(/PAID ·/i)).toBeInTheDocument();
  });

  it('shows businesses under a clicked Plan Preset chip on Subscriptions page', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listPlans).mockResolvedValueOnce({
      plans: [
        {
          id: 'WEEKLY',
          planId: 'WEEKLY',
          name: 'Weekly',
          description: '7d',
          currency: 'INR',
          billingCycleDays: 7,
          priceMinor: 40000,
          currentVersion: 1,
          versions: [],
          features: [],
          visibility: 'PUBLIC',
          exclusiveBusinessIds: [],
          status: 'ACTIVE',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin',
        },
      ],
    });
    vi.mocked(api.listBusinesses).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_paid',
          name: 'Thiru',
          ownerEmail: '',
          status: 'ACTIVE',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'pos',
        },
      ],
      hasMore: false,
    });
    vi.mocked(api.listSubscriptions).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_paid',
          businessId: 'biz_paid',
          planId: 'WEEKLY',
          planName: 'Weekly',
          planVersion: 1,
          startsAt: new Date(Date.now() - 86_400_000).toISOString(),
          expiresAt: new Date(Date.now() + 6 * 86_400_000).toISOString(),
          status: 'PAID',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin',
        },
      ],
      hasMore: false,
    });
    renderWithProviders(<Subscriptions />);
    const presetBtn = await screen.findByTestId('plan-preset-chip-WEEKLY');
    fireEvent.click(presetBtn);
    expect(screen.getByText(/Businesses on WEEKLY:/i)).toBeInTheDocument();
  });

  it('displays reported Business Error & Crash Logs on BusinessDetails page', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.getBusiness).mockResolvedValueOnce({
      id: 'biz_err_1',
      name: 'Err Store',
      ownerEmail: 'err@example.com',
      status: 'ACTIVE',
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-01T00:00:00.000Z',
      createdBy: 'admin_1',
    });
    vi.mocked(api.listBusinessErrors).mockResolvedValueOnce({
      errors: [
        {
          id: 'err_1',
          businessId: 'biz_err_1',
          severity: 'FATAL',
          code: 'SYNC_FAILED',
          screen: 'BillingScreen',
          module: 'BILLING',
          databaseSchemaVersion: 28,
          screenshotAttached: true,
          screenshotFilename: 'crash.png',
          screenshotUrl: 'https://firebasestorage.googleapis.com/v0/b/test/o/crash.png?alt=media&token=1',
          diagnosticsJson: '{"databaseSchemaVersion":28,"appVersion":"1.4.2"}',
          message: 'Invoice upload rejected due to timeout',
          deviceId: 'pixel-7',
          appVersion: '1.4.2',
          resolved: false,
          createdAt: '2026-12-07T09:00:00.000Z',
        },
      ],
    });
    render(
      <MemoryRouter initialEntries={['/businesses/biz_err_1/operations']}>
        <ToastProvider>
          <Routes>
            <Route path="/businesses/:id/operations" element={<Operations />} />
          </Routes>
        </ToastProvider>
      </MemoryRouter>,
    );
    expect(await screen.findByText('Business Error & Crash Logs')).toBeInTheDocument();
    expect(await screen.findByText('Invoice upload rejected due to timeout')).toBeInTheDocument();
    expect(screen.getByText(/Module\/Screen: BILLING · Room v28/i)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /View uploaded screenshot/i })).toBeInTheDocument();
    expect(screen.getByText('Diagnostics JSON')).toBeInTheDocument();
  });

  it('shows per-row Delete buttons on AuditLogs & Activity rows and Error Logs nav item', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listAuditLogs).mockResolvedValue({
      logs: [
        {
          id: 'audit_row_1',
          timestamp: '2026-12-07T09:00:00.000Z',
          adminUid: 'admin_1',
          adminEmail: 'aidhuntinformatics@gmail.com',
          action: 'plan.update',
          resourceType: 'plan',
          resourceId: 'WEEKLY',
        },
      ],
      hasMore: false,
    });

    renderWithProviders(
      <AppShell page="errors" onNavigate={vi.fn()} email="admin@markos.test" onSignOut={vi.fn()}>
        <AuditLogs />
      </AppShell>,
    );
    const nav = screen.getByRole('navigation', { name: 'Main navigation' });
    expect(within(nav).getByRole('button', { name: /Error Logs/i })).toBeInTheDocument();
    expect(within(nav).getByRole('button', { name: /Operations/i })).toBeInTheDocument();
    await screen.findByText('WEEKLY');
    expect(screen.getByRole('button', { name: 'Delete' })).toBeInTheDocument();

    renderWithProviders(<Activity />);
    await screen.findByText(/WEEKLY/);
    expect(screen.getAllByRole('button', { name: 'Delete' }).length).toBeGreaterThanOrEqual(2);
  });

  it('renders POS devices, team member controls, account recovery, and Client App Policy modal', async () => {
    const api = await import('../lib/api-client');
    const mockBusiness = {
      id: 'biz_sec_1',
      name: 'Security Mart',
      ownerEmail: 'owner@securitymart.com',
      previousOwner: { uid: 'previous_owner', email: 'previous@securitymart.com', transferredAt: '2026-12-07T07:00:00.000Z' },
      status: 'ACTIVE' as const,
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-01T00:00:00.000Z',
      createdBy: 'admin_1',
    };
    const mockControls = {
      members: [
        {
          uid: 'uid_cashier_1',
          email: 'cashier@securitymart.com',
          role: 'CASHIER',
          status: 'ACTIVE' as const,
          updatedAt: '2026-12-07T08:00:00.000Z',
        },
      ],
      devices: [
        {
          deviceId: 'android-pixel7-01',
          model: 'Pixel 7',
          androidVersion: '14',
          androidSdkInt: 34,
          endpointActivity: { entitlements: '2026-12-07T08:30:00.000Z' },
          uid: 'uid_cashier_1',
          email: 'cashier@securitymart.com',
          appVersion: '1.4.0',
          status: 'ACTIVE' as const,
          lastSyncAt: '2026-12-07T08:30:00.000Z',
          support: {
            command: {
              id: 'command-test', action: 'CHECK_CONNECTION' as const, status: 'PENDING' as const,
              requestedAt: new Date().toISOString(), expiresAt: new Date(Date.now() + 900_000).toISOString(),
            },
            diagnostic: {
              referenceId: 'support-case-719', occurredAt: '2026-12-07T08:00:00.000Z',
              receivedAt: '2026-12-07T08:00:00.000Z',
              checks: [{ id: 'ticket' as const, status: 'FAILED' as const, httpStatus: 403, detail: 'Device access denied' },
                { id: 'push' as const, status: 'SKIPPED' as const, detail: 'Permission unavailable' }],
            },
          },
        },
      ],
      forceReauthAt: '2026-12-07T07:00:00.000Z',
    };

    vi.mocked(api.getBusiness).mockResolvedValueOnce(mockBusiness);
    vi.mocked(api.getAccount).mockResolvedValueOnce({
      id: 'acc_sec_1',
      businessId: 'biz_sec_1',
      email: 'owner@securitymart.com',
      status: 'DISABLED',
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-01T00:00:00.000Z',
      createdBy: 'admin_1',
    });
    vi.mocked(api.getBusinessControls).mockResolvedValueOnce(mockControls);

    render(
      <MemoryRouter initialEntries={['/businesses/biz_sec_1']}>
        <ToastProvider>
          <Routes>
            <Route path="/businesses/:id" element={<BusinessDetails />} />
            <Route path="/businesses/:id/operations" element={<Operations />} />
          </Routes>
        </ToastProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('Business Information')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Owners (0)' })).toBeInTheDocument();
    const staffBtn = await screen.findByRole('button', { name: 'Staff (1)' });
    fireEvent.click(staffBtn);
    expect(await screen.findByText('Role: CASHIER')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Re-enable account' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Reset password' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Archive business' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Move to Trash/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Restore previous owner' })).toBeInTheDocument();
    // Operational sections are isolated into the dedicated Operations workspace
    expect(screen.queryByRole('heading', { name: 'Connected devices' })).not.toBeInTheDocument();

    vi.mocked(api.getBusiness).mockResolvedValueOnce(mockBusiness);
    vi.mocked(api.getBusinessControls).mockResolvedValueOnce(mockControls);
    fireEvent.click(screen.getByRole('button', { name: /Open Operations Workspace/i }));

    expect(await screen.findByRole('heading', { name: 'Connected devices' })).toBeInTheDocument();
    expect(await screen.findByText('Backend, Cloud & Operations Connection')).toBeInTheDocument();
    expect(screen.getByTestId('broken-connections-box')).toHaveTextContent('POS login account is DISABLED');
    expect(screen.getByTestId('missing-items-box')).toHaveTextContent('No /client/ack handshake');
    expect(await screen.findByText('Pixel 7')).toBeInTheDocument();
    expect(screen.getByText('Mobile: Pixel 7')).toBeInTheDocument();
    expect(screen.getByText('Android OS: Android 14 (API 34)')).toBeInTheDocument();
    expect(screen.getByText('App: v1.4.0')).toBeInTheDocument();
    expect(screen.queryByText('android-pixel7-01')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'View details' }));
    expect(screen.getByText('GET /client/entitlements')).toBeVisible();
    fireEvent.click(screen.getByText('Diagnostics and support actions'));
    expect(screen.getByText(/Pending device confirmation/)).toBeVisible();
    expect(screen.getByText('support-case-719')).toBeVisible();
    expect(screen.getByText('Device access denied')).toBeVisible();
    expect(screen.getByRole('button', { name: 'Run diagnostics' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Revoke device' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Revoke access' })).toBeInTheDocument();

    renderWithProviders(<Dashboard />);
    const policyBtn = await screen.findByRole('button', { name: /Client App Policy/i });
    fireEvent.click(policyBtn);
    expect(screen.getByRole('dialog', { name: /Client App Policy/i })).toBeInTheDocument();
    expect(screen.getByLabelText('Minimum Supported Version')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Minimum Android build (optional)'), { target: { value: '10400' } });
    fireEvent.change(screen.getByLabelText('Android update link (optional)'), {
      target: { value: 'https://updates.example.com/markos' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save policy' }));
    await waitFor(() => expect(api.updateClientAppPolicy).toHaveBeenCalledWith(expect.objectContaining({
      minVersionCode: 10400,
      updateUrl: 'https://updates.example.com/markos',
    })));
  });

  it('shows Effective Access badge & saved banner for accessOverrides and avoids PAID+UNPAID conflict on Subscriptions', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.getBusiness).mockResolvedValueOnce({
      id: 'biz_ov_1',
      name: 'Override Cafe',
      ownerEmail: 'ov@cafe.com',
      status: 'ACTIVE',
      accessOverrides: {
        capabilities: { 'pos.reports': true },
        updatedAt: '2026-12-07T09:00:00.000Z',
        updatedBy: 'aidhuntinformatics@gmail.com',
      },
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-07T09:00:00.000Z',
      createdBy: 'admin_1',
    });

    render(
      <MemoryRouter initialEntries={['/businesses/biz_ov_1']}>
        <ToastProvider>
          <Routes>
            <Route path="/businesses/:id" element={<BusinessDetails />} />
          </Routes>
        </ToastProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByTestId('saved-overrides-banner')).toHaveTextContent(
      'Saved custom overrides are active for this business',
    );
    const reportAccess = await screen.findByRole('switch', { name: /^Reports$/ });
    expect(reportAccess).toBeChecked();
    const finance = screen.getByRole('switch', { name: 'Finance & Accounting' });
    expect(finance).toBeChecked();
    fireEvent.click(finance);
    expect(finance).not.toBeChecked();
    expect(screen.getByRole('switch', { name: 'Sales & Customers' })).toBeChecked();

    vi.mocked(api.listSubscriptions).mockResolvedValueOnce({
      items: [
        {
          id: 'biz_unpaid_plan',
          businessId: 'biz_unpaid_plan',
          planId: 'MONTHLY',
          planName: 'Monthly Plan',
          planVersion: 1,
          startsAt: '2026-12-04T00:00:00.000Z',
          expiresAt: '2027-01-03T00:00:00.000Z',
          status: 'PAID',
          isUnassignedTrial: false,
          createdAt: '2026-12-04T00:00:00.000Z',
          updatedAt: '2026-12-04T00:00:00.000Z',
          createdBy: 'admin_1',
        },
      ],
      hasMore: false,
    });
    vi.mocked(api.listPayments).mockResolvedValueOnce({ items: [], hasMore: false });

    renderWithProviders(<Subscriptions />);
    expect(await screen.findByText('ACTIVE · UNPAID')).toBeInTheDocument();
    expect(screen.queryByText('Unpaid (Plan assigned)')).not.toBeInTheDocument();
  });

  it('triggers a targeted app rollout from Operations App Rollouts tab', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listAppReleases).mockResolvedValueOnce({
      releases: [
        {
          id: 'rel_150',
          versionName: '1.5.0',
          versionCode: 15,
          remoteFlags: { appIcon: 'festive' },
          status: 'ACTIVE',
          createdAt: '2026-12-11T10:00:00.000Z',
          updatedAt: '2026-12-11T10:00:00.000Z',
          createdBy: 'admin_1',
        },
      ],
    });
    vi.mocked(api.listAppRollouts).mockResolvedValueOnce({ rollouts: [] });
    vi.mocked(api.triggerAppRollout).mockResolvedValueOnce({
      id: 'roll_1',
      releaseId: 'rel_150',
      versionName: '1.5.0',
      mode: 'SILENT_CONFIG',
      targetAudience: 'TRIAL',
      active: true,
      pushedCount: 4,
      triggeredAt: '2026-12-11T10:05:00.000Z',
      triggeredBy: 'admin_1',
    });

    render(
      <MemoryRouter initialEntries={['/operations?tab=rollouts']}>
        <ToastProvider>
          <Routes>
            <Route path="/operations" element={<Operations />} />
          </Routes>
        </ToastProvider>
      </MemoryRouter>,
    );

    expect(await screen.findByText('Trigger Update or Silent Config Rollout')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Target Users/i), { target: { value: 'TRIAL' } });
    fireEvent.click(screen.getByRole('button', { name: /Trigger Rollout Now/i }));

    // Confirm modal opens; confirm trigger
    const dialog = await screen.findByRole('dialog', { name: /Trigger App Rollout/i });
    fireEvent.click(within(dialog).getByRole('button', { name: /^Trigger Rollout$/i }));

    await waitFor(() => {
      expect(api.triggerAppRollout).toHaveBeenCalledWith({
        releaseId: 'rel_150',
        mode: 'SILENT_CONFIG',
        targetAudience: 'TRIAL',
        targetBusinessId: undefined,
        targetDeviceId: undefined,
      });
    });
  });

  it('shows Archived and Trash tabs with Unarchive and Restore buttons on Businesses page', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listBusinesses).mockImplementation(async (params) => {
      if (params?.status === 'ARCHIVED') {
        return {
          items: [
            {
              id: 'biz_arch_1',
              name: 'Archived Store',
              ownerEmail: 'arch@example.com',
              status: 'ARCHIVED',
              createdAt: '2026-12-01T00:00:00.000Z',
              updatedAt: '2026-12-01T00:00:00.000Z',
              createdBy: 'admin_1',
            },
          ],
          hasMore: false,
        };
      }
      if (params?.status === 'TRASH') {
        return {
          items: [
            {
              id: 'biz_trash_1',
              name: 'Trashed Store',
              ownerEmail: 'trash@example.com',
              status: 'ARCHIVED',
              trash: {
                movedAt: '2026-12-05T00:00:00.000Z',
                purgeAfter: '2027-01-04T00:00:00.000Z',
                previousStatus: 'ACTIVE',
              },
              createdAt: '2026-12-01T00:00:00.000Z',
              updatedAt: '2026-12-05T00:00:00.000Z',
              createdBy: 'admin_1',
            },
          ],
          hasMore: false,
        };
      }
      return { items: [], hasMore: false };
    });
    vi.mocked(api.recoverBusiness).mockResolvedValue({
      id: 'biz_arch_1',
      name: 'Archived Store',
      ownerEmail: 'arch@example.com',
      status: 'SUSPENDED',
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-11T00:00:00.000Z',
      createdBy: 'admin_1',
    });

    renderWithProviders(<Businesses />);

    const archivedTab = await screen.findByRole('tab', { name: 'Archived' });
    fireEvent.click(archivedTab);
    expect(await screen.findByText('Archived Store')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Unarchive' }));
    const unarchiveDialog = await screen.findByRole('dialog', { name: /Unarchive business/i });
    fireEvent.click(within(unarchiveDialog).getByRole('button', { name: /Unarchive business/i }));

    await waitFor(() => {
      expect(api.recoverBusiness).toHaveBeenCalledWith('biz_arch_1', 'unarchive');
    });

    const trashTab = screen.getByRole('tab', { name: 'Trash' });
    fireEvent.click(trashTab);
    expect(await screen.findByText('Trashed Store')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Restore' }));
    const restoreDialog = await screen.findByRole('dialog', { name: /Restore business from Trash/i });
    fireEvent.click(within(restoreDialog).getByRole('button', { name: /Restore business/i }));

    await waitFor(() => {
      expect(api.recoverBusiness).toHaveBeenCalledWith('biz_trash_1', 'restore');
    });

    vi.mocked(api.terminateBusiness).mockResolvedValueOnce({
      businessId: 'biz_trash_1',
      deletedMembers: 1,
      deletedDevices: 0,
      deletedPayments: 0,
      deletedErrors: 0,
      deletedAccount: false,
    });
    fireEvent.click(screen.getByRole('button', { name: 'Delete permanently' }));
    const deleteDialog = await screen.findByRole('dialog', { name: /Permanently delete business/i });
    fireEvent.change(within(deleteDialog).getByPlaceholderText('DELETE'), { target: { value: 'DELETE' } });
    fireEvent.click(within(deleteDialog).getByRole('button', { name: 'Delete permanently' }));

    await waitFor(() => {
      expect(api.terminateBusiness).toHaveBeenCalledWith('biz_trash_1', { force: true });
    });
  });

  it('shows Error Logs heading without Activity pagination in errors view and renders Showing 0 of 0 on empty lists', async () => {
    const { Activity } = await import('../pages/Activity');
    renderWithProviders(<Activity initialView="errors" />);
    expect(screen.getByRole('heading', { name: 'Error Logs' })).toBeInTheDocument();
    expect(screen.queryByText(/Showing \d+–\d+ of \d+/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Administrative actions are logged/i)).not.toBeInTheDocument();

    renderWithProviders(<Businesses />);
    expect(await screen.findByText((_, node) => node?.textContent === 'Showing 0 of 0')).toBeInTheDocument();
  });

  it('toggles main sidebar collapsed state via sidebar button and renders clear Operations fix controls & Users role access preview', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listBusinesses).mockResolvedValue({
      items: [
        {
          id: 'biz_sec_1',
          name: 'Fareed Store',
          ownerEmail: 'fareed@example.com',
          ownerUid: 'owner_1',
          status: 'ACTIVE',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-07T00:00:00.000Z',
          createdBy: 'admin_1',
        },
      ],
      hasMore: false,
    });

    const opsView = renderWithProviders(
      <AppShell page="operations" onNavigate={vi.fn()} onSignOut={vi.fn()}>
        <Operations />
      </AppShell>,
    );

    const collapseBtn = within(opsView.container).getByRole('button', { name: 'Collapse sidebar' });
    fireEvent.click(collapseBtn);
    expect(opsView.container.querySelector('aside.sidebar')).toHaveClass('collapsed');
    fireEvent.click(within(opsView.container).getByRole('button', { name: 'Expand sidebar' }));
    expect(opsView.container.querySelector('aside.sidebar')).not.toHaveClass('collapsed');

    const statusBadges = await within(opsView.container).findAllByText('Setup Incomplete · 7/10 passed');
    expect(statusBadges.length).toBeGreaterThanOrEqual(1);
    const fixBtn = await within(opsView.container).findAllByRole('button', { name: /Fix Hierarchy & Links/i });
    fireEvent.click(fixBtn[0]);
    await waitFor(() => {
      expect(api.repairBusinessLinks).toHaveBeenCalledWith('biz_sec_1');
    });
    opsView.unmount();

    renderWithProviders(<Users />);
    expect(await screen.findByText('Cashier — Android Backend Default Access')).toBeInTheDocument();
    expect(screen.getByRole('combobox', { name: /Select business/i })).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Staff role/i), { target: { value: 'MANAGER' } });
    expect(await screen.findByText('Manager — Android Backend Default Access')).toBeInTheDocument();
  });

  it('auto-fills Record Payment amount from selected plan, triggers Record payment from BusinessDetails header, and renders Dashboard analytics graphs', async () => {
    const api = await import('../lib/api-client');
    vi.mocked(api.listPlans).mockResolvedValue({
      plans: [
        {
          id: 'MONTHLY',
          planId: 'MONTHLY',
          name: 'Monthly Plan',
          description: '30d plan',
          currency: 'INR',
          billingCycleDays: 30,
          priceMinor: 40000,
          currentVersion: 1,
          versions: [],
          features: [],
          visibility: 'PUBLIC',
          exclusiveBusinessIds: [],
          status: 'ACTIVE',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin_1',
        },
      ],
    });
    vi.mocked(api.getBusiness).mockResolvedValueOnce({
      id: 'biz_sec_1',
      name: 'Security Mart',
      ownerEmail: 'owner@securitymart.com',
      status: 'ACTIVE',
      createdAt: '2026-12-01T00:00:00.000Z',
      updatedAt: '2026-12-01T00:00:00.000Z',
      createdBy: 'admin_1',
    });

    const bizView = render(
      <MemoryRouter initialEntries={['/businesses/biz_sec_1']}>
        <ToastProvider>
          <Routes>
            <Route path="/businesses/:id" element={<BusinessDetails />} />
          </Routes>
        </ToastProvider>
      </MemoryRouter>,
    );

    const recordBtn = await within(bizView.container).findByRole('button', { name: /Record payment/i });
    fireEvent.click(recordBtn);

    const dialog = await screen.findByRole('dialog', { name: 'Record payment' });
    const planSelect = within(dialog).getByLabelText(/Plan \(auto-fills amount/i);
    fireEvent.change(planSelect, { target: { value: 'MONTHLY' } });
    expect(within(dialog).getByLabelText(/^Amount/i)).toHaveValue(400);
    expect(within(dialog).getByLabelText(/Validity Extension/i)).toHaveValue(30);
    bizView.unmount();

    const dashView = renderWithProviders(<Dashboard />);
    expect(await within(dashView.container).findByText('Growth & Revenue Analytics')).toBeInTheDocument();
    expect(within(dashView.container).getByRole('tab', { name: '1 Week' })).toBeInTheDocument();
    expect(within(dashView.container).getByRole('tab', { name: '1 Month' })).toBeInTheDocument();
    expect(within(dashView.container).getByRole('tab', { name: 'Yearly' })).toBeInTheDocument();
    fireEvent.click(within(dashView.container).getByRole('tab', { name: 'Custom' }));
    expect(within(dashView.container).getByLabelText('Analytics start date')).toBeInTheDocument();
    expect(within(dashView.container).getByLabelText('Analytics end date')).toBeInTheDocument();
    expect(within(dashView.container).getByText('Plan Usage & Conversion Analytics')).toBeInTheDocument();
    expect(within(dashView.container).getByText('Paid Conversion')).toBeInTheDocument();
    dashView.unmount();

    const auditView = renderWithProviders(<AuditLogs />);
    expect(within(auditView.container).getByRole('search', { name: 'Filter audit logs' })).toHaveClass('audit-filter-bar');
    auditView.unmount();

    vi.mocked(api.getBusinessDiagnostics).mockResolvedValueOnce({
      businessId: 'biz_sec_1',
      checkedAt: '2026-12-13T10:00:00.000Z',
      overallStatus: 'DEGRADED',
      score: { passed: 9, warned: 1, broken: 0, total: 10 },
      pillars: {
        adminBackend: { status: 'CONNECTED', summary: 'Synced', syncAgeHours: 1, activeDevices: 1, revokedDevices: 0, forceReauthPending: false },
        cloud: { status: 'DEGRADED', summary: 'Contact gap', hasPosAccount: true, authUserExists: true, authDisabled: false, activeMembersCount: 1, revokedMembersCount: 0, ownerMembershipIndexed: true, hasValidPhoneE164: false },
        operations: { status: 'HEALTHY', summary: 'OK', businessStatus: 'ACTIVE', subscriptionStatus: 'PAID', planName: 'Monthly', hasAssignedPlan: true, unresolvedErrorCount: 0, unresolvedFatalCount: 0, policyBlocked: false },
      },
      checks: [
        { id: 'contact_directory', pillar: 'CLOUD', label: 'Contact & Phone Lookup Integrity', status: 'WARN', detail: 'Missing business phone number.' },
      ],
      brokenConnections: [],
      missingItems: [
        { id: 'contact_directory', pillar: 'CLOUD', label: 'Contact & Phone Lookup Integrity', status: 'WARN', detail: 'Missing business phone number.' },
      ],
    });
    vi.mocked(api.createBroadcast).mockResolvedValueOnce({
      id: 'bc_rem_1',
      kind: 'REMINDER',
      title: 'Complete Business Contact Info',
      message: 'Please add your contact info.',
      priority: 'WARNING',
      targetAudience: 'ALL',
      targetBusinessId: 'biz_sec_1',
      sendMode: 'IMMEDIATE',
      scheduledFor: '2026-12-13T10:00:00.000Z',
      showAsPopup: true,
      status: 'SENT',
      createdAt: '2026-12-13T10:00:00.000Z',
      createdByUid: 'admin_1',
      createdByEmail: 'aidhuntinformatics@gmail.com',
    });

    renderWithProviders(<Operations />);
    const remBtns = await screen.findAllByRole('button', { name: /Send Reminder Popup/i });
    fireEvent.click(remBtns[0]);
    const remDialog = await screen.findByRole('dialog', { name: /Send Contact Setup Reminder Popup/i });
    fireEvent.click(within(remDialog).getByRole('button', { name: /Send Popup Now/i }));
    await waitFor(() => {
      expect(api.createBroadcast).toHaveBeenCalledWith(
        expect.objectContaining({
          kind: 'REMINDER',
          targetBusinessId: 'biz_sec_1',
          showAsPopup: true,
          sendMode: 'IMMEDIATE',
        }),
      );
    });
  });
});
