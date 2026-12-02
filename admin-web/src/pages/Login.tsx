import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthProvider';

export function Login(): React.JSX.Element {
  const { signIn, signInWithGoogle, error } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: { pathname?: string } } | null)?.from?.pathname || '/';
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    setBusy(true);
    try {
      await signIn(email, password);
      navigate(from, { replace: true });
    } catch {
      // The provider error is displayed from auth state in the form below.
    } finally {
      setBusy(false);
    }
  };

  const google = async () => {
    setBusy(true);
    try {
      await signInWithGoogle();
      navigate(from, { replace: true });
    } catch {
      // The provider error is displayed from auth state in the form below.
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
        <p className="muted">Only accounts with the administrator claim can access live data.</p>
        {error ? <div className="field-error" role="alert">{error}</div> : null}
        <form onSubmit={(event) => void submit(event)}>
          <div className="form-field">
            <label htmlFor="login-email">Email</label>
            <input id="login-email" type="email" value={email} onChange={(event) => setEmail(event.target.value)} autoComplete="username" required disabled={busy} />
          </div>
          <div className="form-field">
            <label htmlFor="login-password">Password</label>
            <input id="login-password" type="password" value={password} onChange={(event) => setPassword(event.target.value)} autoComplete="current-password" required disabled={busy} />
          </div>
          <button className="button button-primary" type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
        </form>
        <button className="button button-secondary google-button" onClick={() => void google()} disabled={busy}>Continue with Google</button>
        <p className="muted">Access requires the <code>admin</code> custom claim. It cannot be granted from the browser.</p>
      </div>
    </div>
  );
}
