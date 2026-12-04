import { useEffect, useCallback, useRef } from 'react';

export interface KeyboardShortcut {
  key: string;
  description: string;
  action: () => void;
  preventDefault?: boolean;
}

export function useKeyboardShortcuts(shortcuts: Record<string, () => void>, enabled = true) {
  const shortcutsRef = useRef(shortcuts);
  shortcutsRef.current = shortcuts;

  const handleKeyDown = useCallback((event: KeyboardEvent) => {
    if (!enabled) return;

    // Don't trigger shortcuts when typing in input fields
    const target = event.target as HTMLElement;
    if (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT' || target.isContentEditable) {
      // Allow Escape to close modals even in inputs
      if (event.key !== 'Escape') return;
    }

    const keyParts: string[] = [];
    if (event.ctrlKey || event.metaKey) keyParts.push('Ctrl');
    if (event.shiftKey) keyParts.push('Shift');
    if (event.altKey) keyParts.push('Alt');
    keyParts.push(event.key);

    const shortcutKey = keyParts.join('+');
    const action = shortcutsRef.current[shortcutKey];

    if (action) {
      // Always prevent default for keyboard shortcuts to avoid browser defaults
      event.preventDefault();
      action();
    }
  }, [enabled]);

  useEffect(() => {
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [handleKeyDown]);
}

// Common shortcut keys
export const SHORTCUT_KEYS = {
  SEARCH: 'Ctrl+K',
  NEW: 'Ctrl+N',
  EXPORT: 'Ctrl+E',
  HELP: 'Ctrl+/',
  ESCAPE: 'Escape',
  NAV_DASHBOARD: 'Ctrl+1',
  NAV_BUSINESSES: 'Ctrl+2',
  NAV_SUBSCRIPTIONS: 'Ctrl+3',
  NAV_PAYMENTS: 'Ctrl+4',
  NAV_ACTIVITY: 'Ctrl+5',
  NAV_ADMINS: 'Ctrl+6',
  NAV_PLANS: 'Ctrl+7',
  NAV_AUDIT: 'Ctrl+8',
} as const;

// Helper to format shortcut for display
export function formatShortcut(key: string): string {
  return key
    .replace('Ctrl', '⌘')
    .replace('Shift', '⇧')
    .replace('Alt', '⌥')
    .replace('/', '/');
}