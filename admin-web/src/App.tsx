import { Navigate, Outlet, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from './auth/AuthProvider';
import { AppShell } from './components/AppShell';
import { Dashboard } from './pages/Dashboard';
import { Businesses } from './pages/Businesses';
import { Subscriptions } from './pages/Subscriptions';
import { Payments } from './pages/Payments';
import { Activity } from './pages/Activity';
import { AdminManagement } from './pages/AdminManagement';
import { PlanEditor } from './pages/PlanEditor';
import { AuditLogs } from './pages/AuditLogs';
import { Login } from './pages/Login';
import type { PageId } from './lib/types';

const PAGE_BY_PATH: Record<string, PageId> = {
  '/': 'dashboard',
  '/businesses': 'businesses',
  '/subscriptions': 'subscriptions',
  '/payments': 'payments',
  '/activity': 'activity',
  '/admin-management': 'admin-management',
  '/plan-editor': 'plan-editor',
  '/audit-logs': 'audit-logs',
};

function LoadingScreen(): React.JSX.Element {
  return (
    <div className="auth-screen"><div className="auth-card">
      <div className="brand-name">mark<span>OS</span></div>
      <p>Checking administrator access…</p>
    </div></div>
  );
}

/** UX guard only. The admin claim is enforced again by every callable on the server. */
function ProtectedLayout(): React.JSX.Element {
  const { status, email, signOut } = useAuth();
  const location = useLocation();

  if (status === 'loading') return <LoadingScreen />;
  if (status === 'signed-out') return <Navigate to="/login" state={{ from: location }} replace />;
  if (status === 'denied') {
    return (
      <div className="auth-screen"><div className="auth-card">
        <div className="eyebrow">ACCESS RESTRICTED</div>
        <h1>Administrator access required</h1>
        <p>Signed in as {email || 'this account'}, but the <code>admin</code> custom claim is missing.</p>
        <p className="muted">The claim must be provisioned by a project owner from a trusted environment. It cannot be granted from the browser.</p>
        <button className="button button-secondary" onClick={() => void signOut()}>Sign out</button>
      </div></div>
    );
  }
  return <Outlet />;
}

function Layout(): React.JSX.Element {
  const { email, signOut } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const page = PAGE_BY_PATH[location.pathname] ?? 'dashboard';

  return (
    <AppShell
      page={page}
      onNavigate={(next) => { navigate(next === 'dashboard' ? '/' : `/${next}`); }}
      email={email}
      onSignOut={() => { void signOut(); }}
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
          <Route path="businesses" element={<Businesses />} />
          <Route path="subscriptions" element={<Subscriptions />} />
          <Route path="payments" element={<Payments />} />
          <Route path="activity" element={<Activity />} />
          <Route path="admin-management" element={<AdminManagement />} />
          <Route path="plan-editor" element={<PlanEditor />} />
          <Route path="audit-logs" element={<AuditLogs />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
