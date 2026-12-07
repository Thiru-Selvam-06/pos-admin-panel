import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  useAdminNotifications,
  useBroadcasts,
  useClearAdminNotifications,
  useCreateBroadcast,
  useDeleteAdminNotification,
  useDeleteBroadcast,
  useMarkAllAdminNotificationsRead,
  useMarkAdminNotificationRead,
} from '../data/useAdminData';
import type {
  AdminNotification,
  BroadcastAudience,
  BroadcastNotification,
  BroadcastPriority,
  BroadcastSendMode,
} from '../types/api';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Modal, Notice, Panel } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { notifyNotificationsUpdated } from '../components/NotificationBell';
import { useToast } from '../components/Toast';
import { useConfirm } from '../components/ConfirmDialog';

async function compressImageFileToDataUrl(file: File): Promise<string> {
  const rawUrl = await new Promise<string>((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result || ''));
    reader.onerror = () => reject(new Error('Failed to read image file'));
    reader.readAsDataURL(file);
  });

  if (rawUrl.length <= 350_000) {
    return rawUrl;
  }

  return await new Promise<string>((resolve, reject) => {
    const img = new Image();
    img.onload = () => {
      const maxDim = 1080;
      const scale = Math.min(1, maxDim / Math.max(img.width || 1, img.height || 1));
      const canvas = document.createElement('canvas');
      canvas.width = Math.max(1, Math.round(img.width * scale));
      canvas.height = Math.max(1, Math.round(img.height * scale));
      const ctx = canvas.getContext('2d');
      if (!ctx) {
        resolve(rawUrl);
        return;
      }
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
      const compressed = canvas.toDataURL('image/jpeg', 0.82);
      resolve(compressed.length < rawUrl.length ? compressed : rawUrl);
    };
    img.onerror = () => reject(new Error('Invalid image file'));
    img.src = rawUrl;
  });
}

export function BroadcastNotifications(): React.JSX.Element {
  const navigate = useNavigate();
  const broadcastsQuery = useBroadcasts(50);
  const createBroadcast = useCreateBroadcast();
  const deleteBroadcast = useDeleteBroadcast();
  const adminAlertsQuery = useAdminNotifications(100);
  const markAlertRead = useMarkAdminNotificationRead();
  const markAllAlertsRead = useMarkAllAdminNotificationsRead();
  const deleteAlert = useDeleteAdminNotification();
  const clearAlerts = useClearAdminNotifications();
  const toast = useToast();

  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const [imageUrl, setImageUrl] = useState('');
  const [priority, setPriority] = useState<BroadcastPriority>('INFO');
  const [targetAudience, setTargetAudience] = useState<BroadcastAudience>('ALL');
  const [sendMode, setSendMode] = useState<BroadcastSendMode>('IMMEDIATE');
  const [scheduledFor, setScheduledFor] = useState('');
  const [expiresAt, setExpiresAt] = useState('');
  const [showAsPopup, setShowAsPopup] = useState(true);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [deletingAlertId, setDeletingAlertId] = useState<string | null>(null);
  const confirmAction = useConfirm();
  const [viewing, setViewing] = useState<BroadcastNotification | null>(null);
  const [viewingAlert, setViewingAlert] = useState<AdminNotification | null>(null);

  const items: BroadcastNotification[] = broadcastsQuery.data?.broadcasts ?? [];
  const adminAlerts: AdminNotification[] = adminAlertsQuery.data?.notifications ?? [];
  const adminUnreadCount = adminAlertsQuery.data?.unreadCount ?? 0;

  const handleOpenAlert = async (alert: AdminNotification) => {
    setViewingAlert(alert);
    if (!alert.read) {
      try {
        await markAlertRead.mutate(alert.id);
        adminAlertsQuery.reload();
        notifyNotificationsUpdated();
      } catch {
        // Non-blocking
      }
    }
  };

  const handleDeleteAlert = async (alert: AdminNotification) => {
    setDeletingAlertId(alert.id);
    try {
      await deleteAlert.mutate(alert.id);
      toast.success('Notification alert deleted');
      if (viewingAlert?.id === alert.id) {
        setViewingAlert(null);
      }
      adminAlertsQuery.reload();
      notifyNotificationsUpdated();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to delete alert');
    } finally {
      setDeletingAlertId(null);
    }
  };

  const handleClearAlerts = async (readOnly: boolean) => {
    const label = readOnly ? 'Delete all read alert notifications?' : 'Delete ALL admin alert notifications?';
    const ok = await confirmAction({
      title: 'Clear admin alerts',
      message: label,
      confirmLabel: 'Clear alerts',
      danger: true,
    });
    if (!ok) return;
    try {
      const res = await clearAlerts.mutate(readOnly);
      toast.success(`Removed ${res.deleted} notification(s)`);
      adminAlertsQuery.reload();
      notifyNotificationsUpdated();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to clear alert history');
    }
  };

  const handleMarkAllAlertsRead = async () => {
    try {
      await markAllAlertsRead.mutate();
      toast.success('Marked all alerts as read');
      adminAlertsQuery.reload();
      notifyNotificationsUpdated();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to mark all read');
    }
  };

  const handleImageFile = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      toast.warning('Please select a PNG, JPG, WEBP, or GIF image file.');
      return;
    }
    try {
      const dataUrl = await compressImageFileToDataUrl(file);
      if (dataUrl.length > 600_000) {
        toast.warning('Image is still over 450 KB after compression. Use a smaller image or paste an https:// image URL.');
        return;
      }
      setImageUrl(dataUrl);
      toast.success('Image attached to notification');
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Unable to process selected image');
    } finally {
      e.target.value = '';
    }
  };

  const openDraftPreview = () => {
    setViewing({
      id: 'preview',
      title: title.trim() || 'Sample Popup Notification',
      message: message.trim() || 'Your full notification message will appear here in the popup viewer for users.',
      imageUrl: imageUrl.trim() || null,
      priority,
      targetAudience,
      sendMode,
      scheduledFor:
        sendMode === 'SCHEDULED' && scheduledFor
          ? new Date(scheduledFor).toISOString()
          : new Date().toISOString(),
      expiresAt: expiresAt ? new Date(expiresAt).toISOString() : undefined,
      showAsPopup,
      status: sendMode === 'SCHEDULED' ? 'SCHEDULED' : 'SENT',
      createdAt: new Date().toISOString(),
      createdByUid: 'preview',
      createdByEmail: 'Admin preview',
    });
  };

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
        imageUrl: imageUrl.trim() || undefined,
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
      setImageUrl('');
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
    const ok = await confirmAction({
      title: 'Delete broadcast notification',
      message: label,
      confirmLabel: 'Delete broadcast',
      danger: true,
    });
    if (!ok) return;
    setDeletingId(item.id);
    try {
      await deleteBroadcast.mutate(item.id);
      toast.success('Notification removed');
      if (viewing?.id === item.id) {
        setViewing(null);
      }
      broadcastsQuery.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to remove notification');
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">USER ANNOUNCEMENTS</div>
          <h1>Notifications</h1>
          <p>
            Send immediate or scheduled popup announcements (with optional images) to POS app users across all, trial, or paid businesses.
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

      <div style={{ marginBottom: 'var(--space-5)' }}>
        <Notice>
          <strong>How user popups work:</strong> Immediate notifications become active right away for matching POS users. Scheduled notifications become active once the scheduled date &amp; time is reached, and open as a full popup with your message and optional image until dismissed or expired.
        </Notice>
      </div>

      <div className="dashboard-grid">
        <Panel title="Send Notification" subtitle="Compose a user-wide announcement, popup, or image banner">
          <CapabilityGate
            capability="biz.edit"
            fallback={
              <div style={{ padding: 'var(--space-5)' }}>
                <p className="muted">You need edit permissions to publish user-wide notifications.</p>
              </div>
            }
          >
            <form onSubmit={(e) => void handleSubmit(e)} style={{ display: 'flex', flexDirection: 'column', gap: '1rem', padding: 'var(--space-5)' }}>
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
                  placeholder="Write the full popup announcement shown to POS users..."
                  rows={5}
                  maxLength={2000}
                  required
                />
              </div>

              <div className="form-field">
                <label htmlFor="broadcast-image-url">Notification image (optional URL or upload)</label>
                <div style={{ display: 'flex', gap: 'var(--space-2)', alignItems: 'center', flexWrap: 'wrap' }}>
                  <input
                    id="broadcast-image-url"
                    type="url"
                    style={{ flex: '1 1 220px' }}
                    value={imageUrl.startsWith('data:image/') ? '' : imageUrl}
                    onChange={(e) => setImageUrl(e.target.value)}
                    placeholder="https://example.com/banner.png (or choose an image file)"
                  />
                  <label className="button button-secondary" style={{ margin: 0, cursor: 'pointer' }}>
                    Upload image
                    <input
                      type="file"
                      accept="image/png,image/jpeg,image/webp,image/gif"
                      style={{ display: 'none' }}
                      aria-label="Upload notification image"
                      onChange={(e) => void handleImageFile(e)}
                    />
                  </label>
                  {imageUrl ? (
                    <button
                      type="button"
                      className="button button-secondary"
                      onClick={() => setImageUrl('')}
                    >
                      Remove image
                    </button>
                  ) : null}
                </div>
                {imageUrl ? (
                  <div
                    style={{
                      marginTop: '0.65rem',
                      padding: '0.5rem',
                      border: '1px solid var(--color-border)',
                      borderRadius: 'var(--radius-md)',
                      backgroundColor: 'var(--color-canvas)',
                    }}
                  >
                    <img
                      src={imageUrl}
                      alt="Notification banner preview"
                      style={{
                        display: 'block',
                        width: '100%',
                        maxHeight: '220px',
                        objectFit: 'contain',
                        borderRadius: 'var(--radius-sm)',
                      }}
                    />
                  </div>
                ) : (
                  <small className="muted">Paste any public image URL or upload an image file (up to ~450 KB) to send as part of the popup notification.</small>
                )}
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

              <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'flex-end', flexWrap: 'wrap' }}>
                <button
                  type="button"
                  className="button button-secondary"
                  onClick={openDraftPreview}
                >
                  Preview full popup
                </button>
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

        <div style={{ display: 'flex', flexDirection: 'column', gap: 'var(--space-5)' }}>
          <Panel
            title="Sent & Scheduled Broadcasts"
            subtitle={`${items.length} announcement(s) — click Full view to open the full popup viewer`}
          >
            {broadcastsQuery.loading ? (
              <LoadingRows count={4} />
            ) : broadcastsQuery.error ? (
              <ErrorState message={broadcastsQuery.error} onRetry={broadcastsQuery.reload} />
            ) : items.length === 0 ? (
              <EmptyState
                title="No broadcast notifications yet"
                message="Announcements sent or scheduled from the composer will appear here."
              />
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>NOTIFICATION</th>
                      <th>AUDIENCE</th>
                      <th>STATUS / SCHEDULE</th>
                      <th>ACTIONS</th>
                    </tr>
                  </thead>
                  <tbody>
                    {items.map((item) => (
                      <tr key={item.id}>
                        <td>
                          <button
                            type="button"
                            className="text-action"
                            style={{ padding: 0, textAlign: 'left', fontWeight: 700 }}
                            onClick={() => setViewing(item)}
                          >
                            {item.title}
                          </button>
                          {item.imageUrl ? (
                            <div style={{ marginTop: '0.4rem' }}>
                              <img
                                src={item.imageUrl}
                                alt={item.title}
                                onClick={() => setViewing(item)}
                                style={{
                                  maxWidth: '140px',
                                  maxHeight: '72px',
                                  objectFit: 'cover',
                                  borderRadius: 'var(--radius-sm)',
                                  border: '1px solid var(--color-border)',
                                  cursor: 'pointer',
                                }}
                              />
                            </div>
                          ) : null}
                          <p
                            className="muted"
                            style={{
                              margin: '0.3rem 0 0',
                              fontSize: '0.82rem',
                              display: '-webkit-box',
                              WebkitLineClamp: 2,
                              WebkitBoxOrient: 'vertical',
                              overflow: 'hidden',
                            }}
                          >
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
                          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem', alignItems: 'flex-start' }}>
                            <button
                              type="button"
                              className="text-action"
                              onClick={() => setViewing(item)}
                            >
                              Full view
                            </button>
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
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Panel>

          <Panel
            title="Admin Alert History (Top-Right Bell)"
            subtitle={`${adminAlerts.length} alert(s) · ${adminUnreadCount} unread`}
            action={
              <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                {adminUnreadCount > 0 ? (
                  <button
                    type="button"
                    className="button button-secondary"
                    onClick={() => void handleMarkAllAlertsRead()}
                  >
                    Mark all read
                  </button>
                ) : null}
                {adminAlerts.length > 0 ? (
                  <>
                    <button
                      type="button"
                      className="button button-secondary"
                      onClick={() => void handleClearAlerts(true)}
                    >
                      Clear read
                    </button>
                    <button
                      type="button"
                      className="button button-danger"
                      onClick={() => void handleClearAlerts(false)}
                    >
                      Delete all
                    </button>
                  </>
                ) : null}
              </div>
            }
          >
            {adminAlertsQuery.loading ? (
              <LoadingRows count={4} />
            ) : adminAlertsQuery.error ? (
              <ErrorState message={adminAlertsQuery.error} onRetry={adminAlertsQuery.reload} />
            ) : adminAlerts.length === 0 ? (
              <EmptyState
                title="No admin alerts yet"
                message="Alerts from plan creation, assignments, and billing updates appear here."
              />
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>ALERT DETAILS</th>
                      <th>STATUS</th>
                      <th>TIME</th>
                      <th>ACTIONS</th>
                    </tr>
                  </thead>
                  <tbody>
                    {adminAlerts.map((alert) => (
                      <tr key={alert.id} data-testid={`admin-alert-row-${alert.id}`}>
                        <td>
                          <button
                            type="button"
                            className="text-action"
                            style={{ padding: 0, textAlign: 'left', fontWeight: alert.read ? 600 : 800 }}
                            onClick={() => void handleOpenAlert(alert)}
                          >
                            {alert.title}
                          </button>
                          <p className="muted" style={{ margin: '0.25rem 0 0', fontSize: '0.82rem' }}>
                            {alert.message}
                          </p>
                          <small className="muted">
                            {alert.type} · by {alert.actorEmail}
                          </small>
                        </td>
                        <td>
                          <Badge
                            value={alert.read ? 'ACTIVE' : 'TRIAL'}
                            label={alert.read ? 'Read' : 'Unread'}
                          />
                        </td>
                        <td style={{ whiteSpace: 'nowrap' }}>
                          {formatDate(new Date(alert.createdAt).getTime(), reportingTimeZone)}
                        </td>
                        <td>
                          <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem', alignItems: 'flex-start' }}>
                            <button
                              type="button"
                              className="text-action"
                              onClick={() => void handleOpenAlert(alert)}
                            >
                              Full view
                            </button>
                            {alert.link ? (
                              <button
                                type="button"
                                className="text-action"
                                onClick={() => navigate(alert.link!)}
                              >
                                Open resource
                              </button>
                            ) : null}
                            <button
                              type="button"
                              className="text-action text-danger"
                              disabled={deletingAlertId === alert.id}
                              onClick={() => void handleDeleteAlert(alert)}
                            >
                              {deletingAlertId === alert.id ? 'Deleting…' : 'Delete'}
                            </button>
                          </div>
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

      {viewing ? (
        <Modal
          title={viewing.title}
          onClose={() => setViewing(null)}
          subtitle={`${viewing.showAsPopup ? 'Full Popup Dialog' : 'Banner Notification'} · Audience: ${viewing.targetAudience}`}
          wide
          footer={
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              {viewing.id !== 'preview' ? (
                <CapabilityGate capability="biz.edit">
                  <button
                    type="button"
                    className="button button-danger"
                    disabled={deletingId === viewing.id}
                    onClick={() => void handleCancelOrDelete(viewing)}
                  >
                    {deletingId === viewing.id ? 'Deleting…' : 'Delete notification'}
                  </button>
                </CapabilityGate>
              ) : null}
              <button
                type="button"
                className="button button-primary"
                onClick={() => setViewing(null)}
              >
                Close viewer
              </button>
            </div>
          }
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: 'var(--space-4)' }}>
            <div style={{ display: 'flex', gap: 'var(--space-2)', flexWrap: 'wrap', alignItems: 'center' }}>
              <Badge value={viewing.priority} />
              <Badge value={viewing.status} />
              <Badge value={viewing.targetAudience} />
              <span className="muted" style={{ fontSize: 'var(--font-size-xs)', marginLeft: 'auto' }}>
                {viewing.sendMode === 'SCHEDULED' ? 'Scheduled for ' : 'Sent '}
                {formatDate(new Date(viewing.scheduledFor).getTime(), reportingTimeZone)}
              </span>
            </div>

            {viewing.imageUrl ? (
              <div
                style={{
                  border: '1px solid var(--color-border)',
                  borderRadius: 'var(--radius-md)',
                  backgroundColor: 'var(--color-canvas)',
                  padding: 'var(--space-3)',
                  textAlign: 'center',
                }}
              >
                <img
                  src={viewing.imageUrl}
                  alt={viewing.title}
                  style={{
                    maxWidth: '100%',
                    maxHeight: '420px',
                    objectFit: 'contain',
                    borderRadius: 'var(--radius-sm)',
                  }}
                />
              </div>
            ) : null}

            <div
              data-testid="popup-full-message"
              style={{
                padding: 'var(--space-4)',
                borderRadius: 'var(--radius-md)',
                border: '1px solid var(--color-border)',
                backgroundColor: 'var(--color-canvas)',
                whiteSpace: 'pre-wrap',
                wordBreak: 'break-word',
                lineHeight: 1.65,
                fontSize: 'var(--font-size-base)',
                maxHeight: '50vh',
                overflowY: 'auto',
              }}
            >
              {viewing.message}
            </div>

            <small className="muted">
              Published by {viewing.createdByEmail}
              {viewing.expiresAt
                ? ` · Expires ${formatDate(new Date(viewing.expiresAt).getTime(), reportingTimeZone)}`
                : ''}
            </small>
          </div>
        </Modal>
      ) : null}

      {viewingAlert ? (
        <Modal
          title={viewingAlert.title}
          subtitle={`${viewingAlert.type} · Actor: ${viewingAlert.actorEmail}`}
          onClose={() => setViewingAlert(null)}
          wide
          footer={
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              <button
                type="button"
                className="button button-danger"
                disabled={deletingAlertId === viewingAlert.id}
                onClick={() => void handleDeleteAlert(viewingAlert)}
              >
                {deletingAlertId === viewingAlert.id ? 'Deleting…' : 'Delete alert'}
              </button>
              {viewingAlert.link ? (
                <button
                  type="button"
                  className="button button-secondary"
                  onClick={() => {
                    const dest = viewingAlert.link!;
                    setViewingAlert(null);
                    navigate(dest);
                  }}
                >
                  Open resource
                </button>
              ) : null}
              <button
                type="button"
                className="button button-primary"
                onClick={() => setViewingAlert(null)}
              >
                Close viewer
              </button>
            </div>
          }
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: 'var(--space-4)' }}>
            <div style={{ display: 'flex', gap: 'var(--space-2)', alignItems: 'center', flexWrap: 'wrap' }}>
              <Badge value={viewingAlert.type} />
              <Badge value={viewingAlert.read ? 'ACTIVE' : 'TRIAL'} label={viewingAlert.read ? 'Read' : 'Unread'} />
              <span className="muted" style={{ fontSize: 'var(--font-size-xs)', marginLeft: 'auto' }}>
                {formatDate(new Date(viewingAlert.createdAt).getTime(), reportingTimeZone)}
              </span>
            </div>
            <div
              data-testid="alert-full-message"
              style={{
                padding: 'var(--space-4)',
                borderRadius: 'var(--radius-md)',
                border: '1px solid var(--color-border)',
                backgroundColor: 'var(--color-canvas)',
                whiteSpace: 'pre-wrap',
                wordBreak: 'break-word',
                lineHeight: 1.65,
              }}
            >
              {viewingAlert.message}
            </div>
            {viewingAlert.metadata && Object.keys(viewingAlert.metadata).length > 0 ? (
              <div>
                <div className="eyebrow" style={{ marginBottom: '0.35rem' }}>METADATA</div>
                <pre className="json-diff-block">{JSON.stringify(viewingAlert.metadata, null, 2)}</pre>
              </div>
            ) : null}
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
