import { useState, type FormEvent } from 'react';
import {
  useBroadcasts,
  useCreateBroadcast,
  useDeleteBroadcast,
} from '../data/useAdminData';
import type {
  BroadcastAudience,
  BroadcastNotification,
  BroadcastPriority,
  BroadcastSendMode,
} from '../types/api';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Notice, Panel } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { useToast } from '../components/Toast';

export function BroadcastNotifications(): React.JSX.Element {
  const broadcastsQuery = useBroadcasts(50);
  const createBroadcast = useCreateBroadcast();
  const deleteBroadcast = useDeleteBroadcast();
  const toast = useToast();

  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [priority, setPriority] = useState<BroadcastPriority>('INFO');
  const [targetAudience, setTargetAudience] = useState<BroadcastAudience>('ALL');
  const [sendMode, setSendMode] = useState<BroadcastSendMode>('IMMEDIATE');
  const [scheduledFor, setScheduledFor] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [showAsPopup, setShowAsPopup] = useState(true);
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const items: BroadcastNotification[] = broadcastsQuery.data?.broadcasts ?? [];

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !message.trim()) {
      toast.warning('Title and message are required.');
      return;
    }
    if (sendMode === 'SCHEDULED' && !scheduledFor) {
      toast.warning('Please select a scheduled date & time.');
      return;
    }

    try {
      const scheduledIso =
        sendMode === 'SCHEDULED' && scheduledFor
          ? new Date(scheduledFor).toISOString()
          : undefined;
      const expiresIso = expiresAt ? new Date(expiresAt).toISOString() : undefined;

      await createBroadcast.mutate({
        title: title.trim(),
        message: message.trim(),
        priority,
        targetAudience,
        sendMode,
        scheduledFor: scheduledIso,
        expiresAt: expiresIso,
        showAsPopup,
      });

      toast.success(
        sendMode === 'IMMEDIATE'
          ? 'Broadcast notification sent to users.'
          : 'Broadcast notification scheduled.',
      );
      setTitle('');
      setMessage('');
      setPriority('INFO');
      setTargetAudience('ALL');
      setSendMode('IMMEDIATE');
      setScheduledFor('');
      setExpiresAt('');
      setShowAsPopup(true);
      broadcastsQuery.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to publish notification');
    }
  };

  const handleCancelOrDelete = async (item: BroadcastNotification) => {
    const label = item.status === 'SCHEDULED' ? 'Cancel & delete scheduled broadcast?' : 'Delete broadcast notification?';
    if (!confirm(label)) return;
    setDeletingId(item.id);
    try {
      await deleteBroadcast.mutate(item.id);
      toast.success('Notification removed');
      broadcastsQuery.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to remove notification');
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <div className="page-stack">
      <div className="page-heading">
        <div>
          <div className="eyebrow">USER ANNOUNCEMENTS</div>
          <h1>Notifications</h1>
          <p>
            Send immediate or scheduled popup announcements to POS app users across all, trial, or paid businesses.
          </p>
        </div>
        <div className="heading-actions">
          <button
            type="button"
            className="button button-secondary"
            onClick={() => broadcastsQuery.reload()}
          >
            Refresh
          </button>
        </div>
      </div>

      <Notice>
        <strong>How user popups work:</strong> Immediate notifications become active right away for matching POS users. Scheduled notifications become active once the scheduled date &amp; time is reached, and appear as an in-app popup on the user&apos;s next sync or launch until dismissed or expired.
      </Notice>

      <div className="dashboard-grid">
        <Panel title="Send Notification" subtitle="Compose a user-wide announcement or popup">
          <CapabilityGate
            capability="biz.edit"
            fallback={
              <p className="muted">You need edit permissions to publish user-wide notifications.</p>
            }
          >
            <form onSubmit={(e) => void handleSubmit(e)} style={{ display: 'flex', flexDirection: 'column', gap: '1rem', padding: 'var(--space-4)' }}>
              <div className="form-field">
                <label htmlFor="broadcast-title">Title</label>
                <input
                  id="broadcast-title"
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g., Scheduled Maintenance or New Billing Update"
                  maxLength={140}
                  required
                />
              </div>

              <div className="form-field">
                <label htmlFor="broadcast-message">Message</label>
                <textarea
                  id="broadcast-message"
                  value={message}
                  onChange={(e) => setMessage(e.target.value)}
                  placeholder="Write the popup announcement shown to POS users..."
                  rows={4}
                  maxLength={2000}
                  required
                />
              </div>

              <div className="form-grid">
                <div className="form-field">
                  <label htmlFor="broadcast-audience">Target audience</label>
                  <select
                    id="broadcast-audience"
                    value={targetAudience}
                    onChange={(e) => setTargetAudience(e.target.value as BroadcastAudience)}
                  >
                    <option value="ALL">All users (Trial + Paid + Expiring)</option>
                    <option value="TRIAL">Trial users only</option>
                    <option value="PAID">Paid users only</option>
                  </select>
                </div>

                <div className="form-field">
                  <label htmlFor="broadcast-priority">Priority</label>
                  <select
                    id="broadcast-priority"
                    value={priority}
                    onChange={(e) => setPriority(e.target.value as BroadcastPriority)}
                  >
                    <option value="INFO">Info</option>
                    <option value="WARNING">Warning</option>
                    <option value="URGENT">Urgent</option>
                  </select>
                </div>
              </div>

              <div className="form-grid">
                <div className="form-field">
                  <label htmlFor="broadcast-send-mode">Delivery schedule</label>
                  <select
                    id="broadcast-send-mode"
                    value={sendMode}
                    onChange={(e) => setSendMode(e.target.value as BroadcastSendMode)}
                  >
                    <option value="IMMEDIATE">Send immediately</option>
                    <option value="SCHEDULED">Schedule for later</option>
                  </select>
                </div>

                {sendMode === 'SCHEDULED' ? (
                  <div className="form-field">
                    <label htmlFor="broadcast-scheduled-for">Scheduled date &amp; time</label>
                    <input
                      id="broadcast-scheduled-for"
                      type="datetime-local"
                      value={scheduledFor}
                      onChange={(e) => setScheduledFor(e.target.value)}
                      required
                    />
                  </div>
                ) : (
                  <div className="form-field">
                    <label htmlFor="broadcast-expires-at">Auto-expire after (optional)</label>
                    <input
                      id="broadcast-expires-at"
                      type="datetime-local"
                      value={expiresAt}
                      onChange={(e) => setExpiresAt(e.target.value)}
                    />
                  </div>
                )}
              </div>

              {sendMode === 'SCHEDULED' ? (
                <div className="form-field">
                  <label htmlFor="broadcast-expires-at-scheduled">Auto-expire after (optional)</label>
                  <input
                    id="broadcast-expires-at-scheduled"
                    type="datetime-local"
                    value={expiresAt}
                    onChange={(e) => setExpiresAt(e.target.value)}
                  />
                </div>
              ) : null}

              <label style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', cursor: 'pointer', fontSize: 'var(--font-size-sm)' }}>
                <input
                  type="checkbox"
                  checked={showAsPopup}
                  onChange={(e) => setShowAsPopup(e.target.checked)}
                />
                <span>Show as full popup dialog to every matching app user</span>
              </label>

              <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end' }}>
                <button
                  type="submit"
                  className="button button-primary"
                  disabled={createBroadcast.loading}
                >
                  {createBroadcast.loading
                    ? 'Publishing…'
                    : sendMode === 'IMMEDIATE'
                      ? 'Send notification now'
                      : 'Schedule notification'}
                </button>
              </div>
            </form>
          </CapabilityGate>
        </Panel>

        <Panel
          title="Sent & Scheduled Broadcasts"
          subtitle={`${items.length} announcement(s)`}
        >
          {broadcastsQuery.loading ? (
            <LoadingRows count={5} />
          ) : broadcastsQuery.error ? (
            <ErrorState message={broadcastsQuery.error} onRetry={broadcastsQuery.reload} />
          ) : items.length === 0 ? (
            <EmptyState
              title="No broadcast notifications yet"
              message="Announcements sent or scheduled from this console will appear here."
            />
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>NOTIFICATION</th>
                    <th>AUDIENCE</th>
                    <th>STATUS / SCHEDULE</th>
                    <th>ACTION</th>
                  </tr>
                </thead>
                <tbody>
                  {items.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <strong>{item.title}</strong>
                        <p className="muted" style={{ margin: '0.25rem 0 0', fontSize: '0.82rem' }}>
                          {item.message}
                        </p>
                        <small className="muted">
                          {item.priority} {item.showAsPopup ? '· Popup' : '· Banner'} · by {item.createdByEmail}
                        </small>
                      </td>
                      <td>
                        <Badge value={item.targetAudience} />
                      </td>
                      <td>
                        <Badge value={item.status} />
                        <div style={{ marginTop: '0.25rem' }}>
                          <small className="muted">
                            {item.sendMode === 'SCHEDULED' ? 'Starts: ' : 'Sent: '}
                            {formatDate(new Date(item.scheduledFor).getTime(), reportingTimeZone)}
                          </small>
                        </div>
                        {item.expiresAt ? (
                          <div>
                            <small className="muted">
                              Expires: {formatDate(new Date(item.expiresAt).getTime(), reportingTimeZone)}
                            </small>
                          </div>
                        ) : null}
                      </td>
                      <td>
                        <CapabilityGate capability="biz.edit">
                          <button
                            type="button"
                            className="text-action text-danger"
                            disabled={deletingId === item.id}
                            onClick={() => void handleCancelOrDelete(item)}
                          >
                            {deletingId === item.id ? 'Removing…' : 'Delete'}
                          </button>
                        </CapabilityGate>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Panel>
      </div>
    </div>
  );
}
