import { useState } from 'react';
import { apiClient, type OfflineTicket } from '../lib/api-client';
import { useBusinesses } from '../data/useAdminData';
import { formatBusinessLabel, formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, ErrorState, Notice, Panel } from '../components/ui';
import { useToast } from '../components/Toast';

export function Tickets(): React.JSX.Element {
  const [businessId, setBusinessId] = useState('');
  const [ticket, setTicket] = useState<OfflineTicket | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const businesses = useBusinesses({ limit: 100 });
  const toast = useToast();

  const handleGenerateTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!businessId.trim()) {
      toast.warning('Select or enter a Business ID');
      return;
    }

    setLoading(true);
    setError(null);
    try {
      const result = await apiClient.issueTicket(businessId.trim());
      setTicket(result);
      toast.success('Offline ticket generated successfully');
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to generate ticket';
      setError(msg);
      toast.error(msg);
    } finally {
      setLoading(false);
    }
  };

  const handleCopyTicket = async () => {
    if (!ticket) return;
    try {
      await navigator.clipboard.writeText(ticket.ticket);
      toast.success('Ticket copied to clipboard');
    } catch {
      toast.error('Failed to copy to clipboard');
    }
  };

  const bizItems = businesses.data?.items ?? [];

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">OFFLINE ACCESS</div>
          <h1>Offline Tickets</h1>
          <p>Generate signed offline entitlement JWT tickets (72-hour maximum offline window).</p>
        </div>
      </div>

      {error ? <ErrorState message={error} onRetry={() => setError(null)} /> : null}

      <Panel title="Generate Ticket" subtitle="Choose a business with an active subscription">
        <div style={{ padding: 'var(--space-4)' }}>
          <form onSubmit={(e) => void handleGenerateTicket(e)} className="form-grid">
            <div className="form-field full">
              <label htmlFor="ticket-business-select">Business <b>*</b></label>
              {bizItems.length > 0 ? (
                <select
                  id="ticket-business-select"
                  value={businessId}
                  onChange={(e) => setBusinessId(e.target.value)}
                  disabled={loading}
                  required
                >
                  <option value="">Select a business</option>
                  {bizItems.map((b) => (
                    <option key={b.id} value={b.id}>
                      {formatBusinessLabel(b)} — {b.id}
                    </option>
                  ))}
                </select>
              ) : (
                <input
                  id="ticket-business-select"
                  type="text"
                  placeholder="Enter Business ID"
                  value={businessId}
                  onChange={(e) => setBusinessId(e.target.value)}
                  disabled={loading}
                  required
                />
              )}
            </div>
            <div className="form-field full">
              <button
                type="submit"
                className="button button-primary"
                disabled={loading || !businessId.trim()}
              >
                {loading ? 'Generating…' : 'Generate Offline Ticket'}
              </button>
            </div>
          </form>
        </div>
      </Panel>

      {ticket ? (
        <div style={{ marginTop: 'var(--space-4)' }}>
          <Panel
            title="Generated Entitlement Ticket"
            subtitle={`Valid until ${formatDate(new Date(ticket.expiresAt).getTime(), reportingTimeZone)}`}
            action={
              <button className="button button-secondary" onClick={() => void handleCopyTicket()}>
                Copy JWT
              </button>
            }
          >
            <div className="form-grid" style={{ padding: 'var(--space-4)' }}>
              <div className="form-field">
                <label>Business ID</label>
                <code>{ticket.businessId}</code>
              </div>
              <div className="form-field">
                <label>State</label>
                <span><Badge value={ticket.state} /></span>
              </div>
              <div className="form-field">
                <label>Plan</label>
                <strong>{ticket.planId} (v{ticket.planVersion})</strong>
              </div>
              <div className="form-field">
                <label>Must Sync Before</label>
                <span>{formatDate(new Date(ticket.mustSyncBefore).getTime(), reportingTimeZone)}</span>
              </div>
              <div className="form-field full">
                <label>Signed JWT</label>
                <textarea
                  value={ticket.ticket}
                  readOnly
                  rows={6}
                  className="json-diff-block"
                  style={{ width: '100%' }}
                />
              </div>
              <div className="form-field">
                <label>Capabilities</label>
                <pre className="json-diff-block">{JSON.stringify(ticket.capabilities, null, 2)}</pre>
              </div>
              <div className="form-field">
                <label>Limits</label>
                <pre className="json-diff-block">{JSON.stringify(ticket.limits, null, 2)}</pre>
              </div>
            </div>
            <Notice>
              This ticket is server-signed and enforces the 72-hour maximum offline window (<code>mustSyncBefore</code>).
            </Notice>
          </Panel>
        </div>
      ) : null}
    </section>
  );
}
