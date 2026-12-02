import { useState, type ReactNode } from 'react';
import type { PageId } from '../lib/types';

const NAV: { id: PageId; label: string; icon: string }[] = [
  { id: 'dashboard', label: 'Dashboard', icon: '▦' },
  { id: 'businesses', label: 'Businesses', icon: '♙' },
  { id: 'subscriptions', label: 'Subscriptions', icon: '◈' },
  { id: 'payments', label: 'Payments', icon: '▤' },
  { id: 'activity', label: 'Activity', icon: '◷' },
  { id: 'admin-management', label: 'Admins', icon: '◑' },
  { id: 'plan-editor', label: 'Plans', icon: '◇' },
  { id: 'audit-logs', label: 'Audit logs', icon: '◰' },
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
  const title = NAV.find((item) => item.id === page)?.label ?? 'Dashboard';

  const navigate = (id: PageId) => {
    setMobileOpen(false);
    onNavigate(id);
  };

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
          <div className="support-card">
            <div className="support-icon">?</div>
            <div>
              <strong>Need a hand?</strong>
              <span>Ask your project owner about the admin claim</span>
            </div>
          </div>
          <div className="admin-mini">
            <div className="avatar">{(email || 'A').charAt(0).toUpperCase()}</div>
            <div className="admin-copy">
              <strong>Administrator</strong>
              <span>{email || 'Admin access'}</span>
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
            <button className="button button-secondary" onClick={onSignOut}>Sign out</button>
            <div className="top-avatar">{(email || 'A').charAt(0).toUpperCase()}</div>
          </div>
        </header>
        {children}
        <footer className="footer-note"><span>Mark OS Admin</span><span>Live Firebase data · No sample records</span></footer>
      </main>
    </div>
  );
}
