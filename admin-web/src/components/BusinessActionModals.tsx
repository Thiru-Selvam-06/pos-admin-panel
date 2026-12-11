import { useState } from 'react';
import { transferBusiness, updateBusiness, type Business } from '../lib/api-client';
import { Modal, Notice } from './ui';
import { useToast } from './Toast';

const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function EditBusinessModal({
  business,
  onClose,
  onSaved,
}: {
  business: Business;
  onClose: () => void;
  onSaved: (updated: Business) => void;
}): React.JSX.Element {
  const [name, setName] = useState(business.name);
  const [ownerEmail, setOwnerEmail] = useState(business.ownerEmail);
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

    if (trimmedEmail && !EMAIL_REGEX.test(trimmedEmail)) {
      setError('Valid owner email is required.');
      return;
    }

    setSubmitting(true);
    try {
      const updated = await updateBusiness(business.id, {
        name: trimmedName,
        ...(trimmedEmail && trimmedEmail !== business.ownerEmail ? { ownerEmail: trimmedEmail } : {}),
      });
      toast.success('Business updated successfully');
      onSaved(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update business.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Edit business"
      subtitle={business.name}
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>
            {submitting ? 'Saving…' : 'Save changes'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="edit-business-name">
            Business Name <b>*</b>
          </label>
          <input
            id="edit-business-name"
            value={name}
            onChange={(e) => setName(e.target.value)}
            maxLength={100}
            disabled={submitting}
            required
          />
        </div>
        <div className="form-field full">
          <label htmlFor="edit-business-email">
            Owner Email <b>*</b>
          </label>
          <input
            id="edit-business-email"
            type="email"
            value={ownerEmail}
            onChange={(e) => setOwnerEmail(e.target.value)}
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

export function TransferBusinessModal({
  business,
  onClose,
  onTransferred,
}: {
  business: Business;
  onClose: () => void;
  onTransferred: (updated: Business) => void;
}): React.JSX.Element {
  const [newOwnerEmail, setNewOwnerEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const toast = useToast();

  const submit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    setError(null);

    const trimmedEmail = newOwnerEmail.trim();
    if (!EMAIL_REGEX.test(trimmedEmail)) {
      setError('Please enter a valid new owner email address.');
      return;
    }
    if (trimmedEmail.toLowerCase() === business.ownerEmail.toLowerCase()) {
      setError('New owner email must differ from the current owner email.');
      return;
    }

    setSubmitting(true);
    try {
      const updated = await transferBusiness(business.id, { newOwnerEmail: trimmedEmail });
      toast.success('Business ownership transferred');
      onTransferred(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to transfer ownership.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Transfer ownership"
      subtitle={`Current owner: ${business.ownerEmail}`}
      onClose={onClose}
      footer={
        <>
          <button className="button button-secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </button>
          <button className="button button-primary" onClick={() => void submit()} disabled={submitting}>
            {submitting ? 'Transferring…' : 'Transfer ownership'}
          </button>
        </>
      }
    >
      <form onSubmit={(e) => void submit(e)} className="form-grid">
        <div className="form-field full">
          <label htmlFor="transfer-new-owner-email">
            New Owner Email <b>*</b>
          </label>
          <input
            id="transfer-new-owner-email"
            type="email"
            value={newOwnerEmail}
            onChange={(e) => setNewOwnerEmail(e.target.value)}
            placeholder="new-owner@example.com"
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
        Transferring ownership updates the business owner email and clears the previous owner UID until re-linked.
      </Notice>
    </Modal>
  );
}
