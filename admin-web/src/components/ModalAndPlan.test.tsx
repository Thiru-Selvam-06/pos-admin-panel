import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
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
  getEntitlementCatalog: vi.fn().mockResolvedValue({ version: '1.0.0', groups: [] }),
  listNotifications: vi.fn().mockResolvedValue({ notifications: [], unreadCount: 0 }),
  createBusiness: vi.fn(),
  assignSubscription: vi.fn(),
  createAdmin: vi.fn(),
  createPlan: vi.fn(),
  deletePlan: vi.fn(),
  getStats: vi.fn(),
  getHealthMetrics: vi.fn(),
  exportData: vi.fn(),
}));

import { ToastProvider } from './Toast';
import { Businesses } from '../pages/Businesses';
import { Subscriptions } from '../pages/Subscriptions';
import { AdminManagement } from '../pages/AdminManagement';
import { PlanEditor } from '../pages/PlanEditor';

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

    fireEvent.change(screen.getByLabelText(/Role/i), { target: { value: 'SUPER_ADMIN' } });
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
});
