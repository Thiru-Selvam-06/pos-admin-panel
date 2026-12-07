import { createContext, useCallback, useContext, useRef, useState, type ReactNode } from 'react';
import { Modal } from './ui';

export interface ConfirmOptions {
  title: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  danger?: boolean;
}

type ConfirmFn = (options: ConfirmOptions) => Promise<boolean>;

const ConfirmContext = createContext<ConfirmFn | null>(null);

/**
 * Reliable in-app confirmation modal hook. Avoids browser window.confirm() popups
 * which can be silently suppressed in embedded views or rapid UI flows.
 */
export function useConfirm(): ConfirmFn {
  const ctx = useContext(ConfirmContext);
  if (ctx) return ctx;
  return async (options) => {
    if (typeof window !== 'undefined' && typeof window.confirm === 'function') {
      return window.confirm(`${options.title}\n\n${options.message}`);
    }
    return true;
  };
}

export function ConfirmProvider({ children }: { children: ReactNode }): React.JSX.Element {
  const [pending, setPending] = useState<ConfirmOptions | null>(null);
  const resolverRef = useRef<((value: boolean) => void) | null>(null);

  const confirmAction = useCallback<ConfirmFn>((options) => {
    if (resolverRef.current) {
      resolverRef.current(false);
    }
    return new Promise<boolean>((resolve) => {
      resolverRef.current = resolve;
      setPending(options);
    });
  }, []);

  const settle = (accepted: boolean) => {
    const resolve = resolverRef.current;
    resolverRef.current = null;
    setPending(null);
    if (resolve) resolve(accepted);
  };

  return (
    <ConfirmContext.Provider value={confirmAction}>
      {children}
      {pending ? (
        <Modal
          title={pending.title}
          onClose={() => settle(false)}
          footer={
            <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => settle(false)}
              >
                {pending.cancelLabel || 'Cancel'}
              </button>
              <button
                type="button"
                className={`button ${pending.danger ? 'button-danger' : 'button-primary'}`}
                onClick={() => settle(true)}
              >
                {pending.confirmLabel || 'Confirm'}
              </button>
            </div>
          }
        >
          <p style={{ whiteSpace: 'pre-wrap', lineHeight: 1.5 }}>{pending.message}</p>
        </Modal>
      ) : null}
    </ConfirmContext.Provider>
  );
}
