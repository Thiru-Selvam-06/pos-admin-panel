import { useState, type ReactNode } from 'react';
import { AlertCircle, ArrowDown, ArrowUp, Inbox, Info, Layers, Search } from 'lucide-react';

type Tone = 'purple' | 'blue' | 'green' | 'amber';

export function MetricCard({ label, value, hint, tone = 'purple', tag, trend, icon, onClick }: {
  label: string;
  value: string;
  hint: ReactNode;
  tone?: Tone;
  tag?: string;
  trend?: string;
  icon?: ReactNode;
  onClick?: () => void;
}): React.JSX.Element {
  return (
    <article
      className="metric-card"
      onClick={onClick}
      style={onClick ? { cursor: 'pointer' } : undefined}
    >
      <div className="metric-top"><span>{label}</span><span className={`metric-icon ${tone}`}>{icon ?? <Layers size={18} strokeWidth={1.85} />}</span></div>
      <div className="metric-value">{value}</div>
      <div className="metric-foot">
        <span className="muted">{hint}</span>
        {trend ? <span className="trend-placeholder">{trend}</span> : tag ? <span className="mini-tag">{tag}</span> : null}
      </div>
    </article>
  );
}

export function Panel({ title, subtitle, icon, action, children, className = '' }: {
  title: string;
  subtitle?: string;
  icon?: ReactNode;
  action?: ReactNode;
  children: ReactNode;
  className?: string;
}): React.JSX.Element {
  return (
    <article className={`panel ${className}`.trim()}>
      <div className="panel-heading">
        <div>
          <h2 className={icon ? 'pos-panel-title-wrap' : undefined}>
            {icon}
            <span>{title}</span>
          </h2>
          {subtitle ? <p>{subtitle}</p> : null}
        </div>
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
      <div className="empty-symbol"><Inbox size={24} strokeWidth={1.6} /></div>
      <strong>{title}</strong>
      <span>{message}</span>
      {action}
    </div>
  );
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }): React.JSX.Element {
  return (
    <div className="table-empty" role="alert">
      <div className="empty-symbol"><AlertCircle size={24} strokeWidth={1.75} /></div>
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
  ACTIVE: 'green-tag',
  PAID: 'green-tag',
  COMPLETED: 'green-tag',
  CONFIRMED: 'green-tag',
  CONNECTED: 'green-tag',
  HEALTHY: 'green-tag',
  OK: 'green-tag',
  TRIAL: 'blue-tag',
  PENDING_CLAIM: 'amber-tag',
  PENDING_BUSINESS: 'amber-tag',
  PENDING: 'amber-tag',
  EXPIRING: 'amber-tag',
  SUSPENDED: 'amber-tag',
  UNPAID: 'amber-tag',
  DEGRADED: 'amber-tag',
  WARN: 'amber-tag',
  ERROR: 'red-tag',
  FATAL: 'red-tag',
  DISCONNECTED: 'red-tag',
  BLOCKED: 'red-tag',
  BROKEN: 'red-tag',
  RESOLVED: 'green-tag',
  FROZEN: 'red-tag',
  DISABLED: 'red-tag',
  REVERSED: 'red-tag',
  FAILED: 'red-tag',
  EXPIRED: 'red-tag',
  ARCHIVED: 'grey-tag',
  CANCELLED: 'grey-tag',
  VOID: 'grey-tag',
  PRO: 'purple-tag',
  ENTERPRISE: 'purple-tag',
  UPI: 'purple-tag',
  CARD: 'purple-tag',
  CASH: 'purple-tag',
  BANK_TRANSFER: 'purple-tag',
  FREE: 'grey-tag',
};

export function Badge({ value, label }: { value: string; label?: string }): React.JSX.Element {
  return (
    <span className={`status-badge ${BADGE_TONES[value.toUpperCase()] ?? 'grey-tag'}`}>
      {label ?? (value || '—')}
    </span>
  );
}

export function SearchInput({ value, onChange, placeholder }: {
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
}): React.JSX.Element {
  return (
    <div className="search-box">
      <span style={{ display: 'inline-flex', alignItems: 'center' }}><Search size={15} strokeWidth={1.9} /></span>
      <input value={value} onChange={(event) => onChange(event.target.value)} placeholder={placeholder} aria-label={placeholder} />
    </div>
  );
}

export interface EnhancedPaginationProps {
  currentPage: number;
  totalPages: number;
  totalItems: number;
  itemsPerPage: number;
  onPageChange: (page: number) => void;
  showPageInput?: boolean;
}

export function EnhancedPagination({
  currentPage,
  totalPages,
  totalItems,
  itemsPerPage,
  onPageChange,
  showPageInput = true,
}: EnhancedPaginationProps): React.JSX.Element {
  const safeTotalPages = Math.max(1, totalPages);
  const hasItems = totalItems > 0;
  const startItem = hasItems ? (currentPage - 1) * itemsPerPage + 1 : 0;
  const endItem = hasItems ? Math.min(currentPage * itemsPerPage, totalItems) : 0;

  // Generate page numbers to show (max 7 pages visible)
  const getPageNumbers = (): (number | 'ellipsis')[] => {
    if (safeTotalPages <= 7) {
      return Array.from({ length: safeTotalPages }, (_, i) => i + 1);
    }

    const pages: (number | 'ellipsis')[] = [1];

    if (currentPage > 3) {
      pages.push('ellipsis');
    }

    const start = Math.max(2, currentPage - 1);
    const end = Math.min(safeTotalPages - 1, currentPage + 1);

    for (let i = start; i <= end; i++) {
      pages.push(i);
    }

    if (currentPage < safeTotalPages - 2) {
      pages.push('ellipsis');
    }

    pages.push(safeTotalPages);

    return pages;
  };

  const pageNumbers = getPageNumbers();

  return (
    <div className="table-footer enhanced-pagination">
      <span className="pagination-info">
        {hasItems ? (
          <>Showing <b>{startItem}–{endItem}</b> of <b>{totalItems}</b></>
        ) : (
          <>Showing <b>0</b> of <b>0</b></>
        )}
      </span>
      <div className="pagination-controls">
        <button
          className="pagination-btn"
          onClick={() => onPageChange(1)}
          disabled={!hasItems || currentPage === 1}
          aria-label="First page"
          title="First page"
        >
          ««
        </button>
        <button
          className="pagination-btn"
          onClick={() => onPageChange(currentPage - 1)}
          disabled={!hasItems || currentPage === 1}
          aria-label="Previous page"
          title="Previous page"
        >
          «
        </button>

        {pageNumbers.map((page, index) => (
          page === 'ellipsis' ? (
            <span key={`ellipsis-${index}`} className="pagination-ellipsis">…</span>
          ) : (
            <button
              key={page}
              className={`pagination-btn ${currentPage === page ? 'active' : ''}`}
              onClick={() => onPageChange(page)}
              disabled={!hasItems}
              aria-label={`Page ${page}`}
              aria-current={currentPage === page ? 'page' : undefined}
            >
              {page}
            </button>
          )
        ))}

        <button
          className="pagination-btn"
          onClick={() => onPageChange(currentPage + 1)}
          disabled={!hasItems || currentPage >= safeTotalPages}
          aria-label="Next page"
          title="Next page"
        >
          »
        </button>
        <button
          className="pagination-btn"
          onClick={() => onPageChange(totalPages)}
          disabled={currentPage === totalPages}
          aria-label="Last page"
          title="Last page"
        >
          »»
        </button>

        {showPageInput && totalPages > 1 && (
          <div className="pagination-jump">
            <label htmlFor="page-jump" className="sr-only">Jump to page</label>
            <input
              id="page-jump"
              type="number"
              min="1"
              max={totalPages}
              placeholder="Page"
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  const page = parseInt((e.target as HTMLInputElement).value);
                  if (!isNaN(page) && page >= 1 && page <= totalPages) {
                    onPageChange(page);
                  }
                  (e.target as HTMLInputElement).value = '';
                }
              }}
              onBlur={(e) => {
                const page = parseInt((e.target as HTMLInputElement).value);
                if (!isNaN(page) && page >= 1 && page <= totalPages) {
                  onPageChange(page);
                }
                (e.target as HTMLInputElement).value = '';
              }}
            />
          </div>
        )}
      </div>
    </div>
  );
}

// Backward compatible Pagination component
export function Pagination({ offset, limit, hasMore, onPrev, onNext }: {
  offset: number;
  limit: number;
  hasMore: boolean;
  onPrev: () => void;
  onNext: () => void;
}): React.JSX.Element {
  const currentPage = Math.floor(offset / limit) + 1;
  const totalPages = hasMore ? currentPage + 1 : currentPage; // Approximate

  return (
    <EnhancedPagination
      currentPage={currentPage}
      totalPages={totalPages}
      totalItems={offset + limit}
      itemsPerPage={limit}
      onPageChange={(page) => {
        if (page < currentPage) onPrev();
        else if (page > currentPage) onNext();
      }}
      showPageInput={false}
    />
  );
}

export interface Column<T = any> {
  key: string;
  label: string;
  render?: (row: T) => ReactNode;
  sortable?: boolean;
  align?: 'left' | 'center' | 'right';
}

export interface SortableTableProps<T = any> {
  columns: Column<T>[];
  data: T[];
  keyExtractor: (row: T) => string;
  onSort?: (column: string, direction: 'asc' | 'desc') => void;
  emptyMessage?: string;
  className?: string;
  // Selection support
  selection?: {
    selectedIds: string[];
    onToggleAll: () => void;
    onToggleItem: (id: string, checked: boolean) => void;
    isAllSelected: boolean;
    isSelected: (id: string) => boolean;
  };
}

export function SortableTable<T = any>({
  columns,
  data,
  keyExtractor,
  onSort,
  emptyMessage = 'No data',
  className = '',
  selection,
}: SortableTableProps<T>): React.JSX.Element {
  const [sortColumn, setSortColumn] = useState<string | null>(null);
  const [sortDirection, setSortDirection] = useState<'asc' | 'desc'>('asc');

  function handleSort(column: string) {
    if (!columns.find(c => c.key === column)?.sortable) return;
    const newDirection = sortColumn === column && sortDirection === 'asc' ? 'desc' : 'asc';
    setSortColumn(column);
    setSortDirection(newDirection);
    onSort?.(column, newDirection);
  }

  const sortedData = [...data].sort((a, b) => {
    if (!sortColumn) return 0;
    const aVal = a[sortColumn as keyof T];
    const bVal = b[sortColumn as keyof T];
    if (aVal === bVal) return 0;
    if (aVal === null || aVal === undefined) return 1;
    if (bVal === null || bVal === undefined) return -1;
    const comparison = aVal > bVal ? 1 : -1;
    return sortDirection === 'asc' ? comparison : -comparison;
  });

  const hasSelection = !!selection;

  return (
    <div className={`table-wrap ${className}`}>
      {data.length ? (
        <table>
          <thead>
            <tr>
              {hasSelection && (
                <th style={{ width: '48px' }}>
                  <input
                    type="checkbox"
                    checked={selection!.isAllSelected}
                    onChange={() => selection!.onToggleAll()}
                    aria-label="Select all"
                  />
                </th>
              )}
              {columns.map(col => (
                <th
                  key={col.key}
                  onClick={() => col.sortable && handleSort(col.key)}
                  className={`sortable-header ${col.sortable ? 'sortable' : ''} ${sortColumn === col.key ? `sorted-${sortDirection}` : ''} ${col.align ? `align-${col.align}` : ''}`}
                  style={{ cursor: col.sortable ? 'pointer' : 'default' }}
                  aria-sort={sortColumn === col.key ? (sortDirection === 'asc' ? 'ascending' : 'descending') : 'none'}
                >
                  <div className="th-content">
                    <span>{col.label}</span>
                    {col.sortable && sortColumn === col.key && (
                      <span className="sort-indicator" aria-hidden="true">
                        {sortDirection === 'asc' ? <ArrowUp size={13} strokeWidth={2.2} /> : <ArrowDown size={13} strokeWidth={2.2} />}
                      </span>
                    )}
                  </div>
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {sortedData.map(row => (
              <tr key={keyExtractor(row)}>
                {hasSelection && (
                  <td style={{ width: '48px' }}>
                    <input
                      type="checkbox"
                      checked={selection!.isSelected(keyExtractor(row))}
                      onChange={(e) => selection!.onToggleItem(keyExtractor(row), e.target.checked)}
                      aria-label={`Select ${keyExtractor(row)}`}
                    />
                  </td>
                )}
                {columns.map(col => (
                  <td key={col.key} className={col.align ? `align-${col.align}` : ''}>
                    {col.render ? col.render(row) : String(row[col.key as keyof T] ?? '—')}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      ) : (
        <div className="table-empty">
          <div className="empty-symbol"><Inbox size={24} strokeWidth={1.6} /></div>
          <strong>No data</strong>
          <span>{emptyMessage}</span>
        </div>
      )}
    </div>
  );
}

export function Modal({ title, subtitle, onClose, children, footer, wide }: {
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: ReactNode;
  footer: ReactNode;
  wide?: boolean;
}): React.JSX.Element {
  return (
    <div
      className="modal-backdrop open"
      aria-hidden="false"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div
        className="modal"
        role="dialog"
        aria-modal="true"
        aria-label={title}
        style={wide ? { maxWidth: '740px' } : undefined}
      >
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
  return <div className="notice"><span><Info size={13} strokeWidth={2.2} /></span><p>{children}</p></div>;
}
