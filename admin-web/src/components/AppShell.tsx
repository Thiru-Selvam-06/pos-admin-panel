import { useEffect, useRef, useState, type ReactNode } from 'react';
import {
  Activity,
  AlertTriangle,
  ArrowUpRight,
  Bell,
  ClipboardList,
  CreditCard,
  HelpCircle,
  Layers,
  LayoutDashboard,
  Menu,
  Moon,
  PanelLeftClose,
  PanelLeftOpen,
  Receipt,
  Search,
  ServerCog,
  ShieldCheck,
  Store,
  Sun,
  UsersRound,
} from 'lucide-react';
import type { PageId } from '../lib/types';
import { KeyboardShortcutsHelp, useGlobalShortcuts } from './KeyboardShortcutsHelp';
import { NotificationBell } from './NotificationBell';
import { useTheme } from '../hooks/useTheme';
import { useAuth } from '../auth/AuthProvider';

const NAV: { id: PageId; label: string; icon: ReactNode }[] = [
  { id: 'dashboard', label: 'Dashboard', icon: <LayoutDashboard size={17} strokeWidth={1.85} /> },
  { id: 'users', label: 'Users', icon: <UsersRound size={17} strokeWidth={1.85} /> },
  { id: 'businesses', label: 'Businesses', icon: <Store size={17} strokeWidth={1.85} /> },
  { id: 'operations', label: 'Operations', icon: <ServerCog size={17} strokeWidth={1.85} /> },
  { id: 'subscriptions', label: 'Subscriptions', icon: <CreditCard size={17} strokeWidth={1.85} /> },
  { id: 'phone-search', label: 'Phone Search', icon: <Search size={17} strokeWidth={1.85} /> },
  { id: 'payments', label: 'Payments', icon: <Receipt size={17} strokeWidth={1.85} /> },
  { id: 'audit-logs', label: 'Audit Logs', icon: <ClipboardList size={17} strokeWidth={1.85} /> },
  { id: 'activity', label: 'Activity', icon: <Activity size={17} strokeWidth={1.85} /> },
  { id: 'errors', label: 'Error Logs', icon: <AlertTriangle size={17} strokeWidth={1.85} /> },
  { id: 'admin-management', label: 'Admins', icon: <ShieldCheck size={17} strokeWidth={1.85} /> },
  { id: 'plan-editor', label: 'Plans', icon: <Layers size={17} strokeWidth={1.85} /> },
  { id: 'notifications', label: 'Notifications', icon: <Bell size={17} strokeWidth={1.85} /> },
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
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => {
    try {
      return window.localStorage.getItem('markos_sidebar_collapsed') === 'true';
    } catch {
      return false;
    }
  });
  const [showShortcutsHelp, setShowShortcutsHelp] = useState(false);

  const toggleSidebarCollapsed = () => {
    setSidebarCollapsed((prev) => {
      const next = !prev;
      try {
        window.localStorage.setItem('markos_sidebar_collapsed', String(next));
      } catch {
        // ignore storage errors
      }
      return next;
    });
  };
  const [userMenuOpen, setUserMenuOpen] = useState(false);
  const userMenuRef = useRef<HTMLDivElement | null>(null);
  const { theme, toggleTheme } = useTheme();
  const { adminProfile } = useAuth();
  const title = NAV.find((item) => item.id === page)?.label ?? 'Dashboard';

  useEffect(() => {
    if (!userMenuOpen) return;
    const handleOutside = (e: MouseEvent) => {
      if (userMenuRef.current && !userMenuRef.current.contains(e.target as Node)) {
        setUserMenuOpen(false);
      }
    };
    const handleEscape = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setUserMenuOpen(false);
    };
    document.addEventListener('mousedown', handleOutside);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleOutside);
      document.removeEventListener('keydown', handleEscape);
    };
  }, [userMenuOpen]);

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
      <aside className={`sidebar ${mobileOpen ? 'mobile-open' : ''} ${sidebarCollapsed ? 'collapsed' : ''}`}>
        <div className="brand-row">
          <div className="brand-identity">
            <div className="brand-mark"><span /><span /><span /><span /></div>
            <div>
              <div className="brand-name">mark<span>OS</span></div>
              <div className="brand-caption">ADMIN CONSOLE</div>
            </div>
          </div>
          <button
            type="button"
            className="sidebar-collapse-btn"
            aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            title={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            onClick={toggleSidebarCollapsed}
          >
            {sidebarCollapsed ? <PanelLeftOpen size={16} strokeWidth={2} /> : <PanelLeftClose size={16} strokeWidth={2} />}
          </button>
        </div>
        <div className="workspace-label">WORKSPACE</div>
        <nav className="nav-list" aria-label="Main navigation">
          {NAV.map((item) => (
            <button
              key={item.id}
              className={`nav-item ${page === item.id ? 'active' : ''}`}
              aria-current={page === item.id ? 'page' : undefined}
              title={item.label}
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
          <button
            type="button"
            className="support-card"
            onClick={() => {
              setMobileOpen(false);
              setShowShortcutsHelp(true);
            }}
            title="View keyboard shortcuts (?)"
          >
            <div className="support-icon"><HelpCircle size={16} strokeWidth={2} /></div>
            <div>
              <strong>Need a hand?</strong>
              <span>Shortcuts &amp; quick help (?)</span>
            </div>
            <span className="arrow"><ArrowUpRight size={14} /></span>
          </button>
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
            ><Menu size={18} strokeWidth={2} /></button>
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
              {theme === 'light' ? <Moon size={16} strokeWidth={1.9} /> : <Sun size={16} strokeWidth={1.9} />}
            </button>
            <div className="notification-wrapper" ref={userMenuRef}>
              <button
                type="button"
                className="top-avatar"
                data-testid="user-menu"
                aria-label="User menu"
                aria-expanded={userMenuOpen}
                onClick={() => setUserMenuOpen((prev) => !prev)}
              >
                {(email || 'A').charAt(0).toUpperCase()}
              </button>
              {userMenuOpen ? (
                <div className="notification-dropdown" style={{ width: '240px', padding: '0.75rem' }}>
                  <div style={{ marginBottom: '0.6rem' }}>
                    <strong style={{ display: 'block', fontSize: '0.85rem', wordBreak: 'break-all' }}>{email || 'Admin'}</strong>
                    <small className="muted">{adminProfile?.role ? adminProfile.role.replace(/_/g, ' ') : 'ADMIN'}</small>
                  </div>
                  <button
                    type="button"
                    className="button button-secondary"
                    style={{ width: '100%' }}
                    data-testid="logout-button"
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
