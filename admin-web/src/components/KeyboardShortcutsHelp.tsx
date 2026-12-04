import { useEffect } from 'react';
import { useKeyboardShortcuts, SHORTCUT_KEYS, formatShortcut } from '../hooks/useKeyboardShortcuts';

interface ShortcutGroup {
  category: string;
  shortcuts: { key: string; description: string }[];
}

export function KeyboardShortcutsHelp({ isOpen, onClose }: { isOpen: boolean; onClose: () => void }): React.JSX.Element | null {
  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    document.body.style.overflow = 'hidden';
    return () => {
      document.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = '';
    };
  }, [isOpen, onClose]);

  if (!isOpen) return null;

  const shortcutGroups: ShortcutGroup[] = [
    {
      category: 'Navigation',
      shortcuts: [
        { key: SHORTCUT_KEYS.NAV_DASHBOARD, description: 'Go to Dashboard' },
        { key: SHORTCUT_KEYS.NAV_BUSINESSES, description: 'Go to Businesses' },
        { key: SHORTCUT_KEYS.NAV_SUBSCRIPTIONS, description: 'Go to Subscriptions' },
        { key: SHORTCUT_KEYS.NAV_PAYMENTS, description: 'Go to Payments' },
        { key: SHORTCUT_KEYS.NAV_ACTIVITY, description: 'Go to Activity' },
        { key: SHORTCUT_KEYS.NAV_ADMINS, description: 'Go to Admin Management' },
        { key: SHORTCUT_KEYS.NAV_PLANS, description: 'Go to Plan Editor' },
        { key: SHORTCUT_KEYS.NAV_AUDIT, description: 'Go to Audit Logs' },
      ],
    },
    {
      category: 'Actions',
      shortcuts: [
        { key: SHORTCUT_KEYS.SEARCH, description: 'Focus search' },
        { key: SHORTCUT_KEYS.NEW, description: 'Create new (context-aware)' },
        { key: SHORTCUT_KEYS.EXPORT, description: 'Export current page' },
      ],
    },
    {
      category: 'General',
      shortcuts: [
        { key: SHORTCUT_KEYS.ESCAPE, description: 'Close modal / clear selection' },
        { key: SHORTCUT_KEYS.HELP, description: 'Show this help' },
      ],
    },
  ];

  return (
    <div className="modal-backdrop open" aria-hidden="false" onClick={onClose}>
      <div className="modal modal-lg keyboard-shortcuts-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-head">
          <div>
            <div className="eyebrow">MARK OS ADMIN</div>
            <h2>Keyboard Shortcuts</h2>
            <p>Press <kbd>Ctrl</kbd> + <kbd>/</kbd> anytime to show this help</p>
          </div>
          <button className="close-button" onClick={onClose} aria-label="Close">×</button>
        </div>
        <div className="modal-body">
          {shortcutGroups.map((group) => (
            <div key={group.category} className="shortcut-group">
              <h3 className="shortcut-category">{group.category}</h3>
              <div className="shortcut-list">
                {group.shortcuts.map((shortcut) => (
                  <div key={shortcut.key} className="shortcut-item">
                    <kbd className="shortcut-key">{formatShortcut(shortcut.key)}</kbd>
                    <span className="shortcut-description">{shortcut.description}</span>
                  </div>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}

export function useGlobalShortcuts(actions: {
  onSearch?: () => void;
  onNew?: () => void;
  onExport?: () => void;
  onHelp?: () => void;
  onEscape?: () => void;
  onNavigate?: (page: number) => void;
}) {
  const shortcuts = {
    [SHORTCUT_KEYS.SEARCH]: actions.onSearch || (() => {}),
    [SHORTCUT_KEYS.NEW]: actions.onNew || (() => {}),
    [SHORTCUT_KEYS.EXPORT]: actions.onExport || (() => {}),
    [SHORTCUT_KEYS.HELP]: actions.onHelp || (() => {}),
    [SHORTCUT_KEYS.ESCAPE]: actions.onEscape || (() => {}),
    [SHORTCUT_KEYS.NAV_DASHBOARD]: () => actions.onNavigate?.(1),
    [SHORTCUT_KEYS.NAV_BUSINESSES]: () => actions.onNavigate?.(2),
    [SHORTCUT_KEYS.NAV_SUBSCRIPTIONS]: () => actions.onNavigate?.(3),
    [SHORTCUT_KEYS.NAV_PAYMENTS]: () => actions.onNavigate?.(4),
    [SHORTCUT_KEYS.NAV_ACTIVITY]: () => actions.onNavigate?.(5),
    [SHORTCUT_KEYS.NAV_ADMINS]: () => actions.onNavigate?.(6),
    [SHORTCUT_KEYS.NAV_PLANS]: () => actions.onNavigate?.(7),
    [SHORTCUT_KEYS.NAV_AUDIT]: () => actions.onNavigate?.(8),
  };

  useKeyboardShortcuts(shortcuts);
}
