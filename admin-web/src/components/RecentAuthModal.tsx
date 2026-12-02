import { useState } from 'react';
import { EmailAuthProvider, reauthenticateWithCredential } from 'firebase/auth';
import { auth } from '../lib/firebase';

interface RecentAuthModalProps {
  onSuccess: () => void;
  onCancel: () => void;
  message?: string;
}

export function RecentAuthModal({ onSuccess, onCancel, message }: RecentAuthModalProps): React.JSX.Element {
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleReauth = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);

    try {
      const user = auth.currentUser;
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

  return (
    <div className="modal-backdrop" onClick={onCancel}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>Recent authentication required</h2>
          <button className="close-button" onClick={onCancel} aria-label="Close">×</button>
        </div>

        <div className="modal-body">
          <p>{message || 'This action requires recent authentication. Please re-enter your password to continue.'}</p>
          
          {error && <div className="error-banner">{error}</div>}

          <form onSubmit={handleReauth}>
            <div className="form-field">
              <label htmlFor="reauth-password">Password</label>
              <input
                id="reauth-password"
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Enter your password"
                required
                autoFocus
              />
            </div>

            <div className="modal-actions">
              <button type="button" className="button button-secondary" onClick={onCancel} disabled={loading}>
                Cancel
              </button>
              <button type="submit" className="button button-primary" disabled={loading}>
                {loading ? 'Authenticating...' : 'Confirm'}
              </button>
            </div>
          </form>
        </div>
      </div>
    </div>
  );
}
