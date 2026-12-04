import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  type AdminNotification,
} from '../lib/api-client';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge } from './ui';

const NOTIFICATION_EVENT = 'markos:notifications-updated';

export function notifyNotificationsUpdated(): void {
  window.dispatchEvent(new CustomEvent(NOTIFICATION_EVENT));
}

export function NotificationBell(): React.JSX.Element {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [items, setItems] = useState<AdminNotification[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(false);
  const wrapperRef = useRef<HTMLDivElement | null>(null);

  const fetchNotifications = useCallback(async () => {
    setLoading(true);
    try {
      const res = await listNotifications(25);
      setItems(res.notifications);
      setUnreadCount(res.unreadCount);
    } catch {
      // Non-blocking in topbar
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void fetchNotifications();
    const timer = window.setInterval(() => {
      void fetchNotifications();
    }, 30_000);
    const handler = () => {
      void fetchNotifications();
    };
    window.addEventListener(NOTIFICATION_EVENT, handler);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener(NOTIFICATION_EVENT, handler);
    };
  }, [fetchNotifications]);

  useEffect(() => {
    if (!open) return;
    const handleOutside = (e: MouseEvent) => {
      if (wrapperRef.current && !wrapperRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, [open]);

  const handleMarkRead = async (item: AdminNotification) => {
    if (!item.read) {
      setItems((prev) => prev.map((n) => (n.id === item.id ? { ...n, read: true } : n)));
      setUnreadCount((c) => Math.max(0, c - 1));
      try {
        await markNotificationRead(item.id);
      } catch {
        // Ignore transient failure
      }
    }
    setOpen(false);
    if (item.link) {
      navigate(item.link);
    }
  };

  const handleMarkAllRead = async () => {
    setItems((prev) => prev.map((n) => ({ ...n, read: true })));
    setUnreadCount(0);
    try {
      await markAllNotificationsRead();
    } catch {
      void fetchNotifications();
    }
  };

  return (
    <div className="notification-wrapper" ref={wrapperRef}>
      <button
        type="button"
        className="button button-secondary notification-bell-btn"
        aria-label="Notifications"
        aria-expanded={open}
        onClick={() => {
          const next = !open;
          setOpen(next);
          if (next) void fetchNotifications();
        }}
        data-testid="notification-bell"
      >
        🔔
        {unreadCount > 0 ? (
          <span className="notification-badge" data-testid="notification-count">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        ) : null}
      </button>

      {open ? (
        <div className="notification-dropdown" role="menu" aria-label="Admin notifications">
          <div className="notification-dropdown-head">
            <strong>Notifications</strong>
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              {unreadCount > 0 ? (
                <button
                  type="button"
                  className="text-action"
                  onClick={() => void handleMarkAllRead()}
                >
                  Mark all read
                </button>
              ) : null}
              <button
                type="button"
                className="text-action"
                onClick={() => void fetchNotifications()}
                disabled={loading}
              >
                {loading ? '…' : 'Refresh'}
              </button>
            </div>
          </div>

          {items.length === 0 ? (
            <div style={{ padding: '1rem', textAlign: 'center' }} className="muted">
              No notifications yet. New plans and plan assignments will appear here.
            </div>
          ) : (
            items.map((item) => (
              <button
                key={item.id}
                type="button"
                className={`notification-item ${item.read ? '' : 'unread'}`}
                onClick={() => void handleMarkRead(item)}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem', alignItems: 'center' }}>
                  <strong>{item.title}</strong>
                  <Badge value={item.type.replace('PLAN_', '')} />
                </div>
                <span style={{ fontSize: '0.8rem' }}>{item.message}</span>
                <small className="muted">
                  {formatDate(new Date(item.createdAt).getTime(), reportingTimeZone)}
                </small>
              </button>
            ))
          )}
        </div>
      ) : null}
    </div>
  );
}
