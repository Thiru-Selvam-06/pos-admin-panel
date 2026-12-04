import { useState } from 'react';
import { createBusiness, type Business } from '../lib/api-client';
import { Modal } from './ui';
import { useToast } from './Toast';

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function CreateBusinessModal({
  onClose,
  onCreated,
}: {
  onClose: () => void;
  onCreated: (business: Business) => void;
}): React.JSX.Element {
  const [name, setName] = useState('');
  const [ownerEmail, setOwnerEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);

    const trimmedName = name.trim();
    const trimmedEmail = ownerEmail.trim();

    if (!trimmedName || trimmedName.length > 100) {
      setError('Business name must be 1–100 characters.');
      return;
    }

    if (!EMAIL_REGEX.test(trimmedEmail)) {
      setError('Please enter a valid owner email address.');
      return;
    }

    setSubmitting(true);
    try {
      const business = await createBusiness({
        name: trimmedName,
        ownerEmail: trimmedEmail,
      });
      toast.success('Business created successfully');
      onCreated(business);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to create business.';
      setError(msg);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Create business"
      subtitle="Register a new merchant business."
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button
            className="button button-primary"
            onClick={() => void submit()}
            disabled={submitting}
            data-testid="submit-create-business"
          >
            {submitting ? 'Creating…' : 'Create business'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="create-business-name">
            Business Name <b>*</b>
          </label>
          <input
            id="create-business-name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="e.g. Sharma Kirana Store"
            maxLength={100}
            disabled={submitting}
            required
          />
        </div>
        <div className="form-field full">
          <label htmlFor="create-business-owner-email">
            Owner Email <b>*</b>
          </label>
          <input
            id="create-business-owner-email"
            type="email"
            value={ownerEmail}
            onChange={(e) => setOwnerEmail(e.target.value)}
            placeholder="owner@example.com"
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
