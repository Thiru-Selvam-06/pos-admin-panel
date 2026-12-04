import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthProvider';

export function Login(): React.JSX.Element {
  const { signIn, signInWithGoogle, error, status, signOut } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: { pathname?: string } } | null)?.from?.pathname || '/';
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (status === 'ready') {
      navigate(from === '/login' ? '/' : from, { replace: true });
    }
  }, [status, from, navigate]);

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      await signIn(email, password);
      navigate(from === '/login' ? '/' : from, { replace: true });
    } catch {
      // Displayed via AuthProvider error state.
    } finally {
      setBusy(false);
    }
  };

  const google = async () => {
    setBusy(true);
    try {
      await signInWithGoogle();
      navigate(from === '/login' ? '/' : from, { replace: true });
    } catch {
      // Displayed via AuthProvider error state.
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth-screen">
      <div className="auth-card">
        <div className="brand-name">mark<span>OS</span></div>
        <div className="eyebrow">ADMIN CONSOLE</div>
        <h1>Sign in to continue</h1>
        <p className="muted">Only accounts with the administrator claim and active admin profile can access live data.</p>
        {error ? (
          <div className="field-error" role="alert" data-testid="login-error" style={{ marginBottom: '0.75rem' }}>
            {error}
          </div>
        ) : null}
        {status === 'denied' ? (
          <div style={{ marginBottom: '0.75rem' }}>
            <button type="button" className="button button-secondary" onClick={() => void signOut()}>
              Switch account
            </button>
          </div>
        ) : null}
        <form onSubmit={(event) => void submit(event)}>
          <div className="form-field">
            <label htmlFor="login-email">Email</label>
            <input
              id="login-email"
              type="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              autoComplete="username"
              placeholder="admin@example.com"
              required
              disabled={busy}
              data-testid="login-email"
            />
          </div>
          <div className="form-field">
            <label htmlFor="login-password">Password</label>
            <input
              id="login-password"
              type="password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              autoComplete="current-password"
              placeholder="Enter password"
              required
              disabled={busy}
              data-testid="login-password"
            />
          </div>
          <button className="button button-primary" type="submit" disabled={busy} data-testid="login-submit">
            {busy ? 'Signing in…' : 'Sign in'}
          </button>
        </form>
        <button className="button button-secondary google-button" onClick={() => void google()} disabled={busy}>
          Continue with Google
        </button>
        <p className="muted" style={{ marginTop: '0.75rem' }}>
          Access requires the <code>admin: true</code> custom claim and an active entry in <code>admins</code>.
        </p>
      </div>
    </div>
  );
}
