import { useState } from 'react';
import {
  EmailAuthProvider,
  GoogleAuthProvider,
  reauthenticateWithCredential,
  reauthenticateWithPopup,
} from 'firebase/auth';
import { auth } from '../lib/firebase';
import { Modal } from './ui';

interface RecentAuthModalProps {
  onSuccess: () => void;
  onCancel: () => void;
  message?: string;
}

export function RecentAuthModal({
  onSuccess,
  onCancel,
  message,
}: RecentAuthModalProps): React.JSX.Element {
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const user = auth.currentUser;
  const hasGoogleProvider = Boolean(
    user?.providerData?.some((p) => p.providerId === 'google.com'),
  );
  const hasPasswordProvider = Boolean(
    user?.providerData?.some((p) => p.providerId === 'password'),
  );

  const handlePasswordReauth = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      if (!user || !user.email) {
        throw new Error('No authenticated user found');
      }
      const credential = EmailAuthProvider.credential(user.email, password);
      await reauthenticateWithCredential(user, credential);
      onSuccess();
    } catch (reauthError) {
      setError(reauthError instanceof Error ? reauthError.message : 'Re-authentication failed');
    } finally {
      setLoading(false);
    }
  };

  const handleGoogleReauth = async () => {
    setError(null);
    setLoading(true);
    try {
      if (!user) {
        throw new Error('No authenticated user found');
      }
      await reauthenticateWithPopup(user, new GoogleAuthProvider());
      onSuccess();
    } catch (reauthError) {
      setError(reauthError instanceof Error ? reauthError.message : 'Google re-authentication failed');
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal
      title="Recent authentication required"
      subtitle={user?.email || undefined}
      onClose={onCancel}
      footer={
        <button type="button" className="button button-secondary" onClick={onCancel} disabled={loading}>
          Cancel
        </button>
      }
    >
      <p style={{ marginBottom: '1rem' }}>
        {message || 'This sensitive action requires recent authentication. Please verify your identity to continue.'}
      </p>

      {error ? (
        <div className="field-error" role="alert" style={{ marginBottom: '0.75rem' }}>
          {error}
        </div>
      ) : null}

      {hasGoogleProvider ? (
        <div style={{ marginBottom: hasPasswordProvider ? '1rem' : 0 }}>
          <button
            type="button"
            className="button button-primary"
            onClick={() => void handleGoogleReauth()}
            disabled={loading}
          >
            {loading ? 'Verifying…' : 'Verify with Google'}
          </button>
        </div>
      ) : null}

      {hasPasswordProvider || !hasGoogleProvider ? (
        <form onSubmit={(e) => void handlePasswordReauth(e)} className="form-grid">
          <div className="form-field full">
            <label htmlFor="reauth-password">Password <b>*</b></label>
            <input
              id="reauth-password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
              required
              disabled={loading}
            />
          </div>
          <div className="form-field full">
            <button type="submit" className="button button-primary" disabled={loading}>
              {loading ? 'Verifying…' : 'Verify password'}
            </button>
          </div>
        </form>
      ) : null}
    </Modal>
  );
}
