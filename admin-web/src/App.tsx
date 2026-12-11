import { Navigate, Outlet, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { lazy, memo, Suspense, type ComponentType } from 'react';
import { useAuth } from './auth/AuthProvider';
import { AppShell } from './components/AppShell';
import { ErrorBoundary } from './components/ErrorBoundary';
import { Login } from './pages/Login';
import type { PageId } from './lib/types';

function lazyWithRetry<T extends ComponentType<any>>(
  importer: () => Promise<{ default: T }>,
): React.LazyExoticComponent<T> {
  return lazy(async () => {
    try {
      const mod = await importer();
      sessionStorage.removeItem('chunk-reload-attempted');
      return mod;
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      const isChunkError =
        msg.includes('Failed to fetch dynamically imported module') ||
        msg.includes('Importing a module script failed') ||
        msg.includes('Loading chunk') ||
        msg.includes('text/html');
      if (isChunkError && !sessionStorage.getItem('chunk-reload-attempted')) {
        sessionStorage.setItem('chunk-reload-attempted', '1');
        window.location.reload();
        return new Promise<never>(() => undefined);
      }
      throw err;
    }
  });
}

// Lazy-load route components for code splitting with stale-chunk recovery
const Dashboard = lazyWithRetry(() => import('./pages/Dashboard').then(m => ({ default: m.Dashboard })));
const Users = lazyWithRetry(() => import('./pages/Users').then(m => ({ default: m.Users })));
const Businesses = lazyWithRetry(() => import('./pages/Businesses').then(m => ({ default: m.Businesses })));
const BusinessDetails = lazyWithRetry(() => import('./pages/BusinessDetails').then(m => ({ default: m.BusinessDetails })));
const Operations = lazyWithRetry(() => import('./pages/Operations').then(m => ({ default: m.Operations })));
const Subscriptions = lazyWithRetry(() => import('./pages/Subscriptions').then(m => ({ default: m.Subscriptions })));
const PhoneSearch = lazyWithRetry(() => import('./pages/PhoneSearch').then(m => ({ default: m.PhoneSearch })));
const Payments = lazyWithRetry(() => import('./pages/Payments').then(m => ({ default: m.Payments })));
const Activity = lazyWithRetry(() => import('./pages/Activity').then(m => ({ default: m.Activity })));
const AdminManagement = lazyWithRetry(() => import('./pages/AdminManagement').then(m => ({ default: m.AdminManagement })));
const PlanEditor = lazyWithRetry(() => import('./pages/PlanEditor').then(m => ({ default: m.PlanEditor })));
const AuditLogs = lazyWithRetry(() => import('./pages/AuditLogs').then(m => ({ default: m.AuditLogs })));
const BroadcastNotifications = lazyWithRetry(() => import('./pages/BroadcastNotifications').then(m => ({ default: m.BroadcastNotifications })));

function resolvePageId(pathname: string): PageId {
  if (pathname === '/' || pathname === '/dashboard') return 'dashboard';
  if (pathname.startsWith('/operations') || /^\/businesses\/[^/]+\/operations/.test(pathname)) return 'operations';
  if (pathname.startsWith('/businesses')) return 'businesses';
  if (pathname.startsWith('/users')) return 'users';
  if (pathname.startsWith('/subscriptions')) return 'subscriptions';
  if (pathname.startsWith('/phone-search')) return 'phone-search';
  if (pathname.startsWith('/payments')) return 'payments';
  if (pathname.startsWith('/audit-logs')) return 'audit-logs';
  if (pathname.startsWith('/activity')) return 'activity';
  if (pathname.startsWith('/errors')) return 'errors';
  if (pathname.startsWith('/admin-management')) return 'admin-management';
  if (pathname.startsWith('/plan-editor')) return 'plan-editor';
  if (pathname.startsWith('/notifications')) return 'notifications';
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

const RouteLoadingFallback = memo(function RouteLoadingFallback(): React.JSX.Element {
  return (
    <div style={{ padding: '2rem', textAlign: 'center', color: '#6b7280' }}>
      <p>Loading…</p>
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
      <ErrorBoundary resetKey={location.pathname}>
        <Outlet />
      </ErrorBoundary>
    </AppShell>
  );
}

export function App(): React.JSX.Element {
  return (
    <ErrorBoundary>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route element={<ProtectedLayout />}>
          <Route element={<Layout />}>
            <Route index element={<Suspense fallback={<RouteLoadingFallback />}><Dashboard /></Suspense>} />
            <Route path="dashboard" element={<Suspense fallback={<RouteLoadingFallback />}><Dashboard /></Suspense>} />
            <Route path="businesses" element={<Suspense fallback={<RouteLoadingFallback />}><Businesses /></Suspense>} />
            <Route path="users" element={<Suspense fallback={<RouteLoadingFallback />}><Users /></Suspense>} />
            <Route path="businesses/:id" element={<Suspense fallback={<RouteLoadingFallback />}><BusinessDetails /></Suspense>} />
            <Route path="businesses/:id/operations" element={<Suspense fallback={<RouteLoadingFallback />}><Operations /></Suspense>} />
            <Route path="operations" element={<Suspense fallback={<RouteLoadingFallback />}><Operations /></Suspense>} />
            <Route path="subscriptions" element={<Suspense fallback={<RouteLoadingFallback />}><Subscriptions /></Suspense>} />
            <Route path="phone-search" element={<Suspense fallback={<RouteLoadingFallback />}><PhoneSearch /></Suspense>} />
            <Route path="payments" element={<Suspense fallback={<RouteLoadingFallback />}><Payments /></Suspense>} />
            <Route path="audit-logs" element={<Suspense fallback={<RouteLoadingFallback />}><AuditLogs /></Suspense>} />
            <Route path="activity" element={<Suspense fallback={<RouteLoadingFallback />}><Activity /></Suspense>} />
            <Route path="errors" element={<Suspense fallback={<RouteLoadingFallback />}><Activity initialView="errors" /></Suspense>} />
            <Route path="admin-management" element={<Suspense fallback={<RouteLoadingFallback />}><AdminManagement /></Suspense>} />
            <Route path="plan-editor" element={<Suspense fallback={<RouteLoadingFallback />}><PlanEditor /></Suspense>} />
            <Route path="notifications" element={<Suspense fallback={<RouteLoadingFallback />}><BroadcastNotifications /></Suspense>} />
          </Route>
        </Route>
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </ErrorBoundary>
  );
}
