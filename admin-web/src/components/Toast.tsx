import { createContext, useContext, useReducer, type ReactNode, type FC } from 'react';
import { AlertTriangle, Check, Info, X } from 'lucide-react';
import { ConfirmProvider } from './ConfirmDialog';

export type ToastType = 'success' | 'error' | 'warning' | 'info';

export interface Toast {
  id: string;
  message: string;
  type: ToastType;
  duration?: number;
}

interface ToastContextValue {
  toasts: Toast[];
  addToast: (toast: Omit<Toast, 'id'>) => string;
  removeToast: (id: string) => void;
}

const ToastContext = createContext<ToastContextValue | null>(null);

export function useToastContext(): ToastContextValue {
  const context = useContext(ToastContext);
  if (!context) {
    throw new Error('useToastContext must be used within a ToastProvider');
  }
  return context;
}

type ToastAction =
  | { type: 'ADD'; payload: Toast }
  | { type: 'REMOVE'; payload: string };

function toastReducer(state: Toast[], action: ToastAction): Toast[] {
  switch (action.type) {
    case 'ADD':
      return [...state, action.payload];
    case 'REMOVE':
      return state.filter((toast) => toast.id !== action.payload);
    default:
      return state;
  }
}

export function ToastProvider({ children }: { children: ReactNode }): React.JSX.Element {
  const [toasts, dispatch] = useReducer(toastReducer, []);

  const addToast = (toast: Omit<Toast, 'id'>): string => {
    const id = `${Date.now()}-${Math.random().toString(36).slice(2, 9)}`;
    dispatch({ type: 'ADD', payload: { ...toast, id } });

    // Auto-dismiss after duration (default 5 seconds)
    const duration = toast.duration ?? 5000;
    if (duration > 0) {
      setTimeout(() => {
        dispatch({ type: 'REMOVE', payload: id });
      }, duration);
    }

    return id;
  };

  const removeToast = (id: string): void => {
    dispatch({ type: 'REMOVE', payload: id });
  };

  return (
    <ToastContext.Provider value={{ toasts, addToast, removeToast }}>
      <ConfirmProvider>
        {children}
        <ToastContainer toasts={toasts} onRemove={removeToast} />
      </ConfirmProvider>
    </ToastContext.Provider>
  );
}

interface ToastContainerProps {
  toasts: Toast[];
  onRemove: (id: string) => void;
}

const ToastContainer: FC<ToastContainerProps> = ({ toasts, onRemove }) => {
  if (toasts.length === 0) return null;

  return (
    <div className="toast-container" role="region" aria-label="Notifications" aria-live="polite">
      {toasts.map((toast) => (
        <div
          key={toast.id}
          className={`toast toast-${toast.type}`}
          role="alert"
          aria-live="assertive"
        >
          <div className="toast-content">
            <span className="toast-icon" aria-hidden="true">
              {toast.type === 'success' && <Check size={14} strokeWidth={2.3} />}
              {toast.type === 'error' && <X size={14} strokeWidth={2.3} />}
              {toast.type === 'warning' && <AlertTriangle size={14} strokeWidth={2.1} />}
              {toast.type === 'info' && <Info size={14} strokeWidth={2.1} />}
            </span>
            <span className="toast-message">{toast.message}</span>
          </div>
          <button
            className="toast-close"
            onClick={() => onRemove(toast.id)}
            aria-label="Dismiss notification"
          >
            ×
          </button>
        </div>
      ))}
    </div>
  );
};

export function useToast() {
  const { addToast } = useToastContext();

  return {
    success: (message: string, duration?: number) => addToast({ message, type: 'success', duration }),
    error: (message: string, duration?: number) => addToast({ message, type: 'error', duration }),
    warning: (message: string, duration?: number) => addToast({ message, type: 'warning', duration }),
    info: (message: string, duration?: number) => addToast({ message, type: 'info', duration }),
  };
}