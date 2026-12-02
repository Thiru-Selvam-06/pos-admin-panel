import type { ReactNode } from 'react';

type Tone = 'purple' | 'blue' | 'green' | 'amber';

export function MetricCard({ label, value, hint, tone = 'purple', tag, trend }: {
  label: string;
  value: string;
  hint: string;
  tone?: Tone;
  tag?: string;
  trend?: string;
}): React.JSX.Element {
  return (
    <article className="metric-card">
      <div className="metric-top"><span>{label}</span><span className={`metric-icon ${tone}`}>◈</span></div>
      <div className="metric-value">{value}</div>
      <div className="metric-foot">
        <span className="muted">{hint}</span>
        {trend ? <span className="trend-placeholder">{trend}</span> : tag ? <span className="mini-tag">{tag}</span> : null}
      </div>
    </article>
  );
}

export function Panel({ title, subtitle, action, children, className = '' }: {
  title: string;
  subtitle?: string;
  action?: ReactNode;
  children: ReactNode;
  className?: string;
}): React.JSX.Element {
  return (
    <article className={`panel ${className}`.trim()}>
      <div className="panel-heading">
        <div><h2>{title}</h2>{subtitle ? <p>{subtitle}</p> : null}</div>
        {action}
      </div>
      {children}
    </article>
  );
}

export function EmptyState({ title, message, action }: {
  title: string;
  message: string;
  action?: ReactNode;
}): React.JSX.Element {
  return (
    <div className="table-empty">
      <div className="empty-symbol">▤</div>
      <strong>{title}</strong>
      <span>{message}</span>
      {action}
    </div>
  );
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }): React.JSX.Element {
  return (
    <div className="table-empty" role="alert">
      <div className="empty-symbol">!</div>
      <strong>Could not load live data</strong>
      <span>{message}</span>
      {onRetry ? <button className="button button-secondary" onClick={onRetry}>Retry</button> : null}
    </div>
  );
}

export function LoadingRows({ count = 5 }: { count?: number }): React.JSX.Element {
  return (
    <div className="loading-rows" aria-label="Loading" aria-busy="true">
      {Array.from({ length: count }, (_, index) => <div className="loading-row" key={index} />)}
    </div>
  );
}

const BADGE_TONES: Record<string, string> = {
  ACTIVE: 'green-tag', TRIAL: 'blue-tag', PENDING_CLAIM: 'amber-tag', PENDING_BUSINESS: 'amber-tag',
  EXPIRED: 'grey-tag', SUSPENDED: 'amber-tag', CANCELLED: 'grey-tag', PRO: 'purple-tag',
  ENTERPRISE: 'purple-tag', FREE: 'grey-tag', CONFIRMED: 'green-tag', VOID: 'grey-tag',
};

export function Badge({ value }: { value: string }): React.JSX.Element {
  return <span className={`status-badge ${BADGE_TONES[value.toUpperCase()] ?? 'grey-tag'}`}>{value || '—'}</span>;
}

export function SearchInput({ value, onChange, placeholder }: {
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
}): React.JSX.Element {
  return (
    <div className="search-box">
      <span>⌕</span>
      <input value={value} onChange={(event) => onChange(event.target.value)} placeholder={placeholder} aria-label={placeholder} />
    </div>
  );
}

export function Pagination({ offset, limit, hasMore, onPrev, onNext }: {
  offset: number;
  limit: number;
  hasMore: boolean;
  onPrev: () => void;
  onNext: () => void;
}): React.JSX.Element {
  return (
    <div className="table-footer">
      <span>Showing <b>{offset + 1}–{offset + limit}</b></span>
      <div>
        <button onClick={onPrev} disabled={offset === 0} aria-label="Previous page">←</button>
        <button onClick={onNext} disabled={!hasMore} aria-label="Next page">→</button>
      </div>
    </div>
  );
}

export function Modal({ title, subtitle, onClose, children, footer }: {
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: ReactNode;
  footer: ReactNode;
}): React.JSX.Element {
  return (
    <div className="modal-backdrop open" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={title}>
        <div className="modal-head">
          <div><div className="eyebrow">MARK OS ADMIN</div><h2>{title}</h2>{subtitle ? <p>{subtitle}</p> : null}</div>
          <button className="close-button" onClick={onClose} aria-label="Close">×</button>
        </div>
        <div className="modal-body">{children}</div>
        <div className="modal-footer"><span className="required-note">* Required fields</span><div>{footer}</div></div>
      </div>
    </div>
  );
}

export function Notice({ children }: { children: ReactNode }): React.JSX.Element {
  return <div className="notice"><span>ⓘ</span><p>{children}</p></div>;
}
