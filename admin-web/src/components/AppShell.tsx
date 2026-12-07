import { useState, type ReactNode } from 'react';
import type { PageId } from '../lib/types';
import { KeyboardShortcutsHelp, useGlobalShortcuts } from './KeyboardShortcutsHelp';
import { NotificationBell } from './NotificationBell';
import { useTheme } from '../hooks/useTheme';
import { useAuth } from '../auth/AuthProvider';

const NAV: { id: PageId; label: string; icon: string }[] = [
  { id: 'dashboard', label: 'Dashboard', icon: '▦' },
  { id: 'businesses', label: 'Businesses', icon: '♙' },
  { id: 'subscriptions', label: 'Subscriptions', icon: '◈' },
  { id: 'phone-search', label: 'Phone Search', icon: '⌕' },
  { id: 'payments', label: 'Payments', icon: '▤' },
  { id: 'audit-logs', label: 'Audit Logs', icon: '◰' },
  { id: 'activity', label: 'Activity', icon: '◷' },
  { id: 'errors', label: 'Error Logs', icon: '⚠' },
  { id: 'admin-management', label: 'Admins', icon: '◑' },
  { id: 'plan-editor', label: 'Plans', icon: '◇' },
  { id: 'notifications', label: 'Notifications', icon: '🔔' },
];

export function AppShell({
  page,
  onNavigate,
  children,
  email,
  onSignOut,
}: {
  page: PageId;
  onNavigate: (page: PageId) => void;
  children: ReactNode;
  email?: string;
  onSignOut: () => void;
}): React.JSX.Element {
  const [mobileOpen, setMobileOpen] = useState(false);
  const [showShortcutsHelp, setShowShortcutsHelp] = useState(false);
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const { theme, toggleTheme } = useTheme();
  const { adminProfile } = useAuth();
  const title = NAV.find((item) => item.id === page)?.label ?? 'Dashboard';

  const navigate = (id: PageId) => {
    setMobileOpen(false);
    onNavigate(id);
  };

  // Global keyboard shortcuts
  useGlobalShortcuts({
    onSearch: () => {
      const searchInput = document.querySelector('.search-box input') as HTMLInputElement;
      searchInput?.focus();
    },
    onNew: () => {
      const createButton = document.querySelector('.heading-actions .button-primary') as HTMLButtonElement;
      createButton?.click();
    },
    onExport: () => {
      // Trigger export - would need to be implemented per page
      console.log('Export triggered for page:', page);
    },
    onHelp: () => setShowShortcutsHelp(true),
    onEscape: () => {
      // Close any open modal
      const closeButton = document.querySelector('.modal-backdrop.open .close-button') as HTMLButtonElement;
      closeButton?.click();
    },
    onNavigate: (pageNum) => {
      const targetPage = NAV[pageNum - 1];
      if (targetPage) navigate(targetPage.id);
    },
  });

  return (
    <div className="app-shell">
      <aside className={`sidebar ${mobileOpen ? 'mobile-open' : ''}`}>
        <div className="brand-row">
          <div className="brand-mark"><span /><span /><span /><span /></div>
          <div>
            <div className="brand-name">mark<span>OS</span></div>
            <div className="brand-caption">ADMIN CONSOLE</div>
          </div>
        </div>
        <div className="workspace-label">WORKSPACE</div>
        <nav className="nav-list" aria-label="Main navigation">
          {NAV.map((item) => (
            <button
              key={item.id}
              className={`nav-item ${page === item.id ? 'active' : ''}`}
              aria-current={page === item.id ? 'page' : undefined}
              onClick={() => navigate(item.id)}
            >
              <span className="nav-icon">{item.icon}</span><span>{item.label}</span>
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="admin-mini" title={email || 'Admin access'}>
            <div className="avatar">{(email || 'A').charAt(0).toUpperCase()}</div>
            <div className="admin-copy">
              <strong>{adminProfile?.role ? adminProfile.role.replace(/_/g, ' ') : 'Administrator'}</strong>
              <span>{email || 'Admin access'}</span>
            </div>
          </div>
          <div className="support-card">
            <div className="support-icon">?</div>
            <div>
              <strong>Need a hand?</strong>
              <span>Contact project owner</span>
            </div>
          </div>
        </div>
      </aside>
      {mobileOpen ? <button className="mobile-nav-backdrop" aria-label="Close navigation" onClick={() => setMobileOpen(false)} /> : null}
      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumb">
            <button
              className="mobile-nav-button"
              aria-label="Open navigation"
              onClick={() => setMobileOpen((open) => !open)}
            >☰</button>
            <span>Mark OS</span><b>/</b><strong>{title}</strong>
          </div>
          <div className="top-actions">
            <div className="live-pill"><i /> ADMIN CONSOLE</div>
            <NotificationBell />
            <button
              className="button button-secondary theme-toggle"
              onClick={toggleTheme}
              aria-label={theme === 'light' ? 'Switch to dark mode' : 'Switch to light mode'}
              title={theme === 'light' ? 'Dark mode (Ctrl+Shift+L)' : 'Light mode (Ctrl+Shift+L)'}
            >
              {theme === 'light' ? '🌙' : '☀️'}
            </button>
            <button className="button button-secondary" onClick={onSignOut} data-testid="logout-button">Sign out</button>
            <div className="notification-wrapper">
              <button
                className="top-avatar"
                data-testid="user-menu"
                aria-label="User menu"
                onClick={() => setUserMenuOpen((prev) => !prev)}
              >
                {(email || 'A').charAt(0).toUpperCase()}
              </button>
              {userMenuOpen ? (
                <div className="notification-dropdown" style={{ width: '240px', padding: '0.75rem' }}>
                  <div style={{ marginBottom: '0.5rem' }}>
                    <strong style={{ display: 'block', fontSize: '0.85rem' }}>{email || 'Admin'}</strong>
                    <small className="muted">{adminProfile?.role || 'ADMIN'}</small>
                  </div>
                  <button
                    type="button"
                    className="button button-secondary"
                    style={{ width: '100%' }}
                    onClick={() => {
                      setUserMenuOpen(false);
                      onSignOut();
                    }}
                  >
                    Sign out
                  </button>
                </div>
              ) : null}
            </div>
          </div>
        </header>
        {children}
        <footer className="footer-note"><span>Mark OS Admin</span><span>Live Firebase data · No sample records</span></footer>
      </main>
      <KeyboardShortcutsHelp isOpen={showShortcutsHelp} onClose={() => setShowShortcutsHelp(false)} />
    </div>
  );
}
