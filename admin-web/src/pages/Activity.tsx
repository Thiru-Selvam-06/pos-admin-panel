import { useMemo, useState } from 'react';
import { useAuditLogs } from '../data/useAdminData';
import type { AuditLog } from '../types/api';
import { formatDate } from '../lib/format';
import { AUDIT_ACTION_OPTIONS, formatAuditAction } from '../lib/audit-labels';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EnhancedPagination, ErrorState, LoadingRows, Notice, SortableTable, type Column } from '../components/ui';
import { FilterPanel, useFilters, type Filter } from '../components/FilterPanel';

const PAGE_SIZE = 25;

export function Activity(): React.JSX.Element {
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [viewMode, setViewMode] = useState<'table' | 'timeline'>('table');

  const filterConfig: Filter[] = [
    { key: 'search', label: 'Search', type: 'text', placeholder: 'Action, admin, or resource ID' },
    {
      key: 'action',
      label: 'Action',
      type: 'select',
      options: [{ value: 'ALL', label: 'All actions' }, ...AUDIT_ACTION_OPTIONS],
    },
    { key: 'actor', label: 'Actor', type: 'text', placeholder: 'Filter by admin email' },
    { key: 'date', label: 'Date', type: 'daterange' },
  ];

  const { values: filterValues, setFilter, clearFilters } = useFilters({
    search: '',
    action: 'ALL',
    actor: '',
    date: { start: '', end: '' },
  });

  const columns: Column<AuditLog>[] = [
    {
      key: 'action',
      label: 'ACTION',
      sortable: true,
      render: (row) => <Badge value={row.action} label={formatAuditAction(row.action)} />,
    },
    {
      key: 'resourceId',
      label: 'TARGET',
      sortable: true,
      render: (row) => (
        <div>
          <strong>{row.resourceType}</strong>
          <div><small className="muted">{row.resourceId}</small></div>
        </div>
      ),
    },
    { key: 'adminEmail', label: 'ADMINISTRATOR', sortable: true },
    {
      key: 'timestamp',
      label: 'DATE & TIME',
      sortable: true,
      render: (row) => formatDate(new Date(row.timestamp).getTime(), reportingTimeZone),
    },
  ];

  const activity = useAuditLogs({
    limit: PAGE_SIZE,
    cursor: cursorStack[pageIndex],
    action: filterValues.action !== 'ALL' ? String(filterValues.action) : undefined,
  });

  const items = activity.data?.logs ?? [];

  const filteredItems = useMemo(() => {
    let result = items;

    if (filterValues.search) {
      const searchLower = String(filterValues.search).toLowerCase();
      result = result.filter(
        (item) =>
          item.action.toLowerCase().includes(searchLower) ||
          formatAuditAction(item.action).toLowerCase().includes(searchLower) ||
          item.adminEmail.toLowerCase().includes(searchLower) ||
          item.resourceId.toLowerCase().includes(searchLower),
      );
    }

    if (filterValues.actor) {
      const actorLower = String(filterValues.actor).toLowerCase();
      result = result.filter((item) => item.adminEmail.toLowerCase().includes(actorLower));
    }

    if (filterValues.date) {
      if (filterValues.date.start) {
        const start = new Date(filterValues.date.start).getTime();
        result = result.filter((item) => new Date(item.timestamp).getTime() >= start);
      }
      if (filterValues.date.end) {
        const end = new Date(filterValues.date.end).getTime() + 86_400_000;
        result = result.filter((item) => new Date(item.timestamp).getTime() <= end);
      }
    }

    return result;
  }, [items, filterValues]);

  const groupedLogs = useMemo(() => {
    const groups: Record<string, AuditLog[]> = {};
    for (const log of filteredItems) {
      const date = new Date(log.timestamp).toLocaleDateString(undefined, {
        weekday: 'long',
        year: 'numeric',
        month: 'long',
        day: 'numeric',
      });
      if (!groups[date]) groups[date] = [];
      groups[date].push(log);
    }
    return groups;
  }, [filteredItems]);

  const hasMore = Boolean(activity.data?.hasMore && activity.data?.cursor);
  const currentPage = pageIndex + 1;
  const totalPages = hasMore ? currentPage + 1 : currentPage;

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">ADMINISTRATION</div>
          <h1>Activity</h1>
          <p>Review actions performed by administrators in table or timeline view.</p>
        </div>
        <div className="heading-actions">
          <div className="view-toggle" role="group" aria-label="View mode">
            <button
              type="button"
              className={`view-toggle-btn ${viewMode === 'table' ? 'active' : ''}`}
              onClick={() => setViewMode('table')}
              aria-label="Table view"
            >
              Table
            </button>
            <button
              type="button"
              className={`view-toggle-btn ${viewMode === 'timeline' ? 'active' : ''}`}
              onClick={() => setViewMode('timeline')}
              aria-label="Timeline view"
            >
              Timeline
            </button>
          </div>
        </div>
      </div>

      <article className="panel list-panel activity-panel">
        <div className="activity-toolbar">
          <FilterPanel
            filters={filterConfig}
            values={filterValues}
            onChange={(key, val) => {
              setPageIndex(0);
              setCursorStack([undefined]);
              setFilter(key, val);
            }}
            onClear={() => {
              setPageIndex(0);
              setCursorStack([undefined]);
              clearFilters();
            }}
          />
        </div>

        {viewMode === 'table' ? (
          <div className="table-wrap">
            {activity.loading ? (
              <LoadingRows count={5} />
            ) : activity.error ? (
              <ErrorState message={activity.error} onRetry={activity.reload} />
            ) : (
              <SortableTable
                columns={columns}
                data={filteredItems}
                keyExtractor={(row) => row.id}
                emptyMessage="Administrative actions will appear here."
              />
            )}
          </div>
        ) : (
          <div className="timeline-view">
            {activity.loading ? (
              <LoadingRows count={5} />
            ) : activity.error ? (
              <ErrorState message={activity.error} onRetry={activity.reload} />
            ) : Object.keys(groupedLogs).length > 0 ? (
              Object.entries(groupedLogs).map(([date, logsForDay]) => (
                <div key={date} className="timeline-day">
                  <div className="timeline-day-header">
                    <span className="timeline-day-marker" />
                    <h3 className="timeline-day-title">{date}</h3>
                    <span className="timeline-day-count">
                      {logsForDay.length} action{logsForDay.length !== 1 ? 's' : ''}
                    </span>
                  </div>
                  <div className="timeline-items">
                    {logsForDay.map((log) => (
                      <div key={log.id} className="timeline-item">
                        <div className="timeline-item-time">
                          {formatDate(new Date(log.timestamp).getTime(), reportingTimeZone)}
                        </div>
                        <div className="timeline-item-content">
                          <div className="timeline-item-details">
                            <div className="timeline-item-action">
                              <strong>{formatAuditAction(log.action)}</strong>{' '}
                              <span className="timeline-item-actor">by {log.adminEmail}</span>
                            </div>
                            <div className="timeline-item-target">
                              <span className="timeline-item-target-label">
                                {log.resourceType}: {log.resourceId}
                              </span>
                            </div>
                          </div>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              ))
            ) : (
              <div className="table-empty">
                <strong>No activity recorded</strong>
                <span>Administrative actions will appear here.</span>
              </div>
            )}
          </div>
        )}

        <EnhancedPagination
          currentPage={currentPage}
          totalPages={totalPages}
          totalItems={pageIndex * PAGE_SIZE + filteredItems.length}
          itemsPerPage={PAGE_SIZE}
          showPageInput={false}
          onPageChange={(nextPage) => {
            const nextIdx = nextPage - 1;
            if (nextIdx < pageIndex && nextIdx >= 0) {
              setPageIndex(nextIdx);
            } else if (nextIdx > pageIndex && hasMore && activity.data?.cursor) {
              const nextStack = cursorStack.slice(0, pageIndex + 1);
              nextStack.push(activity.data.cursor);
              setCursorStack(nextStack);
              setPageIndex(nextIdx);
            }
          }}
        />
      </article>

      <Notice>
        Administrative actions are written by trusted backend functions and cannot be edited from the browser.
      </Notice>
    </section>
  );
}
