import { Navigate, Outlet, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { memo } from 'react';
import { useAuth } from './auth/AuthProvider';
import { AppShell } from './components/AppShell';
import { Dashboard } from './pages/Dashboard';
import { Businesses } from './pages/Businesses';
import { BusinessDetails } from './pages/BusinessDetails';
import { Subscriptions } from './pages/Subscriptions';
import { PhoneSearch } from './pages/PhoneSearch';
import { Payments } from './pages/Payments';
import { Activity } from './pages/Activity';
import { AdminManagement } from './pages/AdminManagement';
import { PlanEditor } from './pages/PlanEditor';
import { AuditLogs } from './pages/AuditLogs';
import { Tickets } from './pages/Tickets';
import { Login } from './pages/Login';
import type { PageId } from './lib/types';

function resolvePageId(pathname: string): PageId {
  if (pathname === '/' || pathname === '/dashboard') return 'dashboard';
  if (pathname.startsWith('/businesses')) return 'businesses';
  if (pathname.startsWith('/subscriptions')) return 'subscriptions';
  if (pathname.startsWith('/phone-search')) return 'phone-search';
  if (pathname.startsWith('/payments')) return 'payments';
  if (pathname.startsWith('/audit-logs')) return 'audit-logs';
  if (pathname.startsWith('/activity')) return 'activity';
  if (pathname.startsWith('/admin-management')) return 'admin-management';
  if (pathname.startsWith('/plan-editor')) return 'plan-editor';
  if (pathname.startsWith('/tickets')) return 'tickets';
  return 'dashboard';
}

const LoadingScreen = memo(function LoadingScreen(): React.JSX.Element {
  return (
    <div className="auth-screen">
      <div className="auth-card">
        <div className="brand-name">mark<span>OS</span></div>
        <p>Checking administrator access…</p>
      </div>
    </div>
  );
});

function ProtectedLayout(): React.JSX.Element {
  const auth = useAuth();
  const location = useLocation();

  if (auth.status === 'loading') return <LoadingScreen />;
  if (auth.status === 'signed-out') {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }
  if (auth.status === 'denied') {
    return (
      <div className="auth-screen">
        <div className="auth-card">
          <div className="eyebrow">ACCESS RESTRICTED</div>
          <h1>Administrator access required</h1>
          <p>
            Signed in as {auth.email || 'this account'}, but administrator verification failed.
          </p>
          {auth.error ? (
            <div className="field-error" role="alert" style={{ marginBottom: '0.75rem' }}>
              {auth.error}
            </div>
          ) : null}
          <p className="muted">
            The <code>admin: true</code> custom claim and an active <code>admins</code> Firestore record must be provisioned from a trusted environment.
          </p>
          <button className="button button-secondary" onClick={() => void auth.signOut()}>
            Sign out
          </button>
        </div>
      </div>
    );
  }
  return <Outlet />;
}

function Layout(): React.JSX.Element {
  const auth = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const page = resolvePageId(location.pathname);

  return (
    <AppShell
      page={page}
      onNavigate={(next) => {
        navigate(next === 'dashboard' ? '/' : `/${next}`);
      }}
      email={auth.email}
      onSignOut={() => {
        void auth.signOut();
      }}
    >
      <Outlet />
    </AppShell>
  );
}

export function App(): React.JSX.Element {
  return (
    <Routes>
      <Route path="/login" element={<Login />} />
      <Route element={<ProtectedLayout />}>
        <Route element={<Layout />}>
          <Route index element={<Dashboard />} />
          <Route path="dashboard" element={<Dashboard />} />
          <Route path="businesses" element={<Businesses />} />
          <Route path="businesses/:id" element={<BusinessDetails />} />
          <Route path="subscriptions" element={<Subscriptions />} />
          <Route path="phone-search" element={<PhoneSearch />} />
          <Route path="payments" element={<Payments />} />
          <Route path="audit-logs" element={<AuditLogs />} />
          <Route path="activity" element={<Activity />} />
          <Route path="admin-management" element={<AdminManagement />} />
          <Route path="plan-editor" element={<PlanEditor />} />
          <Route path="tickets" element={<Tickets />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
