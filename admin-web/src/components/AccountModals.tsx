import { useState } from 'react';
import { createAccount, updateAccount, type Account } from '../lib/api-client';
import { Modal, Notice } from './ui';
import { useToast } from './Toast';

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function CreateAccountModal({
  businessId,
  businessName,
  defaultEmail = '',
  onClose,
  onCreated,
}: {
  businessId: string;
  businessName: string;
  defaultEmail?: string;
  onClose: () => void;
  onCreated: (account: Account) => void;
}): React.JSX.Element {
  const [email, setEmail] = useState(defaultEmail);
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);

    const trimmedEmail = email.trim();
    if (!EMAIL_REGEX.test(trimmedEmail)) {
      setError('Please enter a valid email address.');
      return;
    }
    if (password.length < 6) {
      setError('Password must be at least 6 characters.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await createAccount(businessId, { email: trimmedEmail, password });
      toast.success(`POS account created (UID: ${created.firebaseUid || created.id})`);
      onCreated(created);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create POS account.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Create POS account"
      subtitle={`For ${businessName}`}
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>
            {submitting ? 'Creating…' : 'Create POS account'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="pos-account-email">
            Email <b>*</b>
          </label>
          <input
            id="pos-account-email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="pos@business.com"
            disabled={submitting}
            required
          />
        </div>
        <div className="form-field full">
          <label htmlFor="pos-account-password">
            Password <b>*</b>
          </label>
          <input
            id="pos-account-password"
            type="password"
            minLength={6}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="Minimum 6 characters"
            disabled={submitting}
            required
          />
        </div>
      </form>
      {error ? (
        <div className="field-error" role="alert" style={{ marginTop: '0.75rem' }}>
          {error}
        </div>
      ) : null}
      <Notice>
        This creates both a Firebase Authentication user and a linked Firestore account document.
      </Notice>
    </Modal>
  );
}

export function UpdateAccountEmailModal({
  businessId,
  account,
  onClose,
  onUpdated,
}: {
  businessId: string;
  account: Account;
  onClose: () => void;
  onUpdated: (account: Account) => void;
}): React.JSX.Element {
  const [email, setEmail] = useState(account.email);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);

    const trimmedEmail = email.trim();
    if (!EMAIL_REGEX.test(trimmedEmail)) {
      setError('Please enter a valid email address.');
      return;
    }

    setSubmitting(true);
    try {
      const updated = await updateAccount(businessId, { email: trimmedEmail });
      toast.success('POS account email updated');
      onUpdated(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update account email.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Update account email"
      subtitle={`Current email: ${account.email}`}
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>
            {submitting ? 'Updating…' : 'Update email'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="update-account-email">
            New Email <b>*</b>
          </label>
          <input
            id="update-account-email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            disabled={submitting}
            required
          />
        </div>
      </form>
      {error ? (
        <div className="field-error" role="alert" style={{ marginTop: '0.75rem' }}>
          {error}
        </div>
      ) : null}
    </Modal>
  );
}
