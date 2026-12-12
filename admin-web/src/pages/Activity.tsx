import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  useAuditLogs,
  useBusinessErrors,
  useClearBusinessErrors,
  useDeleteBusinessError,
  useDeleteSingleAuditLog,
  useResolveBusinessError,
} from '../data/useAdminData';
import type { AuditLog } from '../types/api';
import { formatDate } from '../lib/format';
import { AUDIT_ACTION_OPTIONS, formatAuditAction } from '../lib/audit-labels';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, EnhancedPagination, ErrorState, LoadingRows, Modal, Notice, SortableTable, type Column } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { FilterPanel, useFilters, type Filter } from '../components/FilterPanel';
import { ErrorLogDetails, ErrorLogPager } from '../components/ErrorLogSupport';
import { useToast } from '../components/Toast';
import { useConfirm } from '../components/ConfirmDialog';

const PAGE_SIZE = 25;

export function Activity({
  initialView = 'table',
}: {
  initialView?: 'table' | 'timeline' | 'errors';
} = {}): React.JSX.Element {
  const navigate = useNavigate();
  const toast = useToast();
  const confirmAction = useConfirm();
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [viewMode, setViewMode] = useState<'table' | 'timeline' | 'errors'>(initialView);
  const [selectedLog, setSelectedLog] = useState<AuditLog | null>(null);
  const [deletingRowId, setDeletingRowId] = useState<string | null>(null);

  useEffect(() => {
    setViewMode(initialView);
  }, [initialView]);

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
    {
      key: 'actions',
      label: 'ACTIONS',
      sortable: false,
      render: (row) => (
        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          <button type="button" className="text-action" onClick={() => setSelectedLog(row)}>
            Details
          </button>
          <CapabilityGate capability="audit.delete">
            <button
              type="button"
              className="text-action text-danger"
              disabled={deletingRowId === row.id}
              onClick={() => void handleDeleteActivity(row)}
            >
              {deletingRowId === row.id ? 'Deleting…' : 'Delete'}
            </button>
          </CapabilityGate>
        </div>
      ),
    },
  ];

  const activity = useAuditLogs({
    limit: PAGE_SIZE,
    cursor: cursorStack[pageIndex],
    action: filterValues.action !== 'ALL' ? String(filterValues.action) : undefined,
  });
  const [errorSeverity, setErrorSeverity] = useState('');
  const [errorStatus, setErrorStatus] = useState('');
  const [errorPages, setErrorPages] = useState<string[]>([]);
  const businessErrors = useBusinessErrors({
    limit: 50, severity: errorSeverity, resolved: errorStatus, cursor: errorPages.at(-1),
  }, viewMode === 'errors');
  const resolveErr = useResolveBusinessError();
  const deleteErr = useDeleteBusinessError();
  const clearErrs = useClearBusinessErrors();
  const deleteSingleLog = useDeleteSingleAuditLog();

  const handleDeleteActivity = async (row: AuditLog) => {
    const ok = await confirmAction({
      title: 'Delete activity entry',
      message: `Delete activity entry "${formatAuditAction(row.action)}"?`,
      confirmLabel: 'Delete entry',
      danger: true,
    });
    if (!ok) return;
    setDeletingRowId(row.id);
    try {
      await deleteSingleLog.mutate(row.id);
      toast.success('Activity entry deleted');
      if (selectedLog?.id === row.id) {
        setSelectedLog(null);
      }
      activity.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to delete activity');
    } finally {
      setDeletingRowId(null);
    }
  };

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
          <div className="eyebrow">{viewMode === 'errors' ? 'DIAGNOSTICS & TELEMETRY' : 'ADMINISTRATION'}</div>
          <h1>{viewMode === 'errors' ? 'Error Logs' : 'Activity'}</h1>
          <p>
            {viewMode === 'errors'
              ? 'Inspect POS application, crash, and sync error telemetry reported by merchant devices.'
              : 'Review actions performed by administrators in table or timeline view.'}
          </p>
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
            <button
              type="button"
              className={`view-toggle-btn ${viewMode === 'errors' ? 'active' : ''}`}
              onClick={() => setViewMode('errors')}
              aria-label="Business errors view"
            >
              Business Errors
            </button>
          </div>
        </div>
      </div>

      <article className="panel list-panel activity-panel">
        {viewMode !== 'errors' ? (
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
        ) : null}

        {viewMode === 'errors' ? (
          <div>
            <div style={{ padding: 'var(--space-3) var(--space-5)', display: 'flex', justifyContent: 'space-between', alignItems: 'center', borderBottom: '1px solid var(--color-border)' }}>
              <strong>POS Business Error &amp; Crash Telemetry ({(businessErrors.data?.errors ?? []).length})</strong>
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button type="button" className="button button-secondary" onClick={() => businessErrors.reload()}>
                  Refresh
                </button>
                {(businessErrors.data?.errors ?? []).length > 0 ? (
                  <button
                    type="button"
                    className="button button-danger"
                    onClick={() => {
                      void confirmAction({
                        title: 'Clear business error logs',
                        message: 'Clear all reported business error logs?',
                        confirmLabel: 'Clear all',
                        danger: true,
                      }).then((ok) => {
                        if (!ok) return;
                        void clearErrs.mutate().then(() => {
                          toast.success('Cleared business error logs');
                          businessErrors.reload();
                        }).catch((e) => toast.error(e instanceof Error ? e.message : 'Failed to clear logs'));
                      });
                    }}
                  >
                    Clear all
                  </button>
                ) : null}
              </div>
            </div>
            <div className="pos-support-actions">
              <label htmlFor="error-severity-filter">Severity <select id="error-severity-filter" name="errorSeverity" value={errorSeverity} onChange={event => {
                setErrorSeverity(event.target.value); setErrorPages([]);
              }}>
                <option value="">All</option><option value="FATAL">Fatal</option>
                <option value="ERROR">Error</option><option value="WARN">Warning</option>
              </select></label>
              <label htmlFor="error-status-filter">Status <select id="error-status-filter" name="errorStatus" value={errorStatus} onChange={event => {
                setErrorStatus(event.target.value); setErrorPages([]);
              }}>
                <option value="">All</option><option value="false">Open</option><option value="true">Resolved</option>
              </select></label>
            </div>
            {businessErrors.loading ? (
              <LoadingRows count={5} />
            ) : businessErrors.error ? (
              <ErrorState message={businessErrors.error} onRetry={businessErrors.reload} />
            ) : (businessErrors.data?.errors ?? []).length === 0 ? (
              <EmptyState
                title="No business errors reported"
                message="App sync/crash errors submitted from merchant POS apps will appear here."
              />
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>BUSINESS</th>
                      <th>SEVERITY / STATUS</th>
                      <th>ERROR MESSAGE</th>
                      <th>DEVICE / VERSION</th>
                      <th>TIME</th>
                      <th>ACTIONS</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(businessErrors.data?.errors ?? []).map((errLog) => (
                      <tr key={errLog.id}>
                        <td>
                          <button
                            type="button"
                            className="text-action"
                            onClick={() => navigate(`/businesses/${errLog.businessId}`)}
                          >
                            {errLog.businessName || errLog.businessId}
                          </button>
                          <div><small className="muted">{errLog.businessId}</small></div>
                        </td>
                        <td>
                          <Badge value={errLog.severity} />
                          {errLog.resolved ? <div style={{ marginTop: '0.25rem' }}><Badge value="RESOLVED" /></div> : null}
                        </td>
                        <td>
                          <strong>{errLog.message}</strong>
                          {(errLog.code || errLog.screen) ? (
                            <div><small className="muted">{[errLog.code, errLog.screen].filter(Boolean).join(' · ')}</small></div>
                          ) : null}
                          <ErrorLogDetails error={errLog} onSaveNote={async note => {
                            await resolveErr.mutate(errLog.id, errLog.resolved, note);
                            businessErrors.reload();
                          }} />
                        </td>
                        <td>
                          <div>{errLog.model || errLog.deviceId || '—'}</div>
                          {errLog.appVersion ? <small className="muted">v{errLog.appVersion}{errLog.appVersionCode && ` · build ${errLog.appVersionCode}`}</small> : null}
                        </td>
                        <td>{formatDate(errLog.occurredAt || errLog.createdAt, reportingTimeZone)}</td>
                        <td>
                          <div style={{ display: 'flex', gap: '0.5rem' }}>
                            <button
                              type="button"
                              className="text-action"
                              onClick={() => {
                                void resolveErr.mutate(errLog.id, !errLog.resolved).then(() => {
                                  businessErrors.reload();
                                });
                              }}
                            >
                              {errLog.resolved ? 'Reopen' : 'Resolve'}
                            </button>
                            <button
                              type="button"
                              className="text-action text-danger"
                              onClick={() => {
                                void deleteErr.mutate(errLog.id).then(() => {
                                  businessErrors.reload();
                                });
                              }}
                            >
                              Delete
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <ErrorLogPager hasPrevious={errorPages.length > 0} hasNext={Boolean(businessErrors.data?.cursor)}
              busy={businessErrors.loading} onPrevious={() => setErrorPages(pages => pages.slice(0, -1))}
              onNext={() => { if (businessErrors.data?.cursor) setErrorPages([...errorPages, businessErrors.data.cursor]); }} />
          </div>
        ) : viewMode === 'table' ? (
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
                            <div className="timeline-item-target" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                              <span className="timeline-item-target-label">
                                {log.resourceType}: {log.resourceId}
                              </span>
                              <div style={{ display: 'flex', gap: '0.5rem' }}>
                                <button type="button" className="text-action" onClick={() => setSelectedLog(log)}>
                                  Details
                                </button>
                                <CapabilityGate capability="audit.delete">
                                  <button
                                    type="button"
                                    className="text-action text-danger"
                                    disabled={deletingRowId === log.id}
                                    onClick={() => void handleDeleteActivity(log)}
                                  >
                                    {deletingRowId === log.id ? 'Deleting…' : 'Delete'}
                                  </button>
                                </CapabilityGate>
                              </div>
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

        {viewMode !== 'errors' ? (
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
        ) : null}
      </article>

      <Notice>
        {viewMode === 'errors'
          ? 'Business error and crash telemetry is reported by POS devices via POST /client/errors. Resolve or delete entries above.'
          : 'Administrative actions are logged automatically by trusted backend functions; Super Admins can delete individual activity entries above.'}
      </Notice>

      {selectedLog ? (
        <Modal
          title={formatAuditAction(selectedLog.action)}
          subtitle={`${selectedLog.resourceType} · ${selectedLog.resourceId}`}
          onClose={() => setSelectedLog(null)}
          wide
          footer={
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              <CapabilityGate capability="audit.delete">
                <button
                  type="button"
                  className="button button-danger"
                  disabled={deletingRowId === selectedLog.id}
                  onClick={() => void handleDeleteActivity(selectedLog)}
                >
                  {deletingRowId === selectedLog.id ? 'Deleting…' : 'Delete activity'}
                </button>
              </CapabilityGate>
              <button type="button" className="button button-primary" onClick={() => setSelectedLog(null)}>
                Close
              </button>
            </div>
          }
        >
          <div className="form-grid">
            <div className="form-field">
              <label>Administrator</label>
              <strong>{selectedLog.adminEmail}</strong>
            </div>
            <div className="form-field">
              <label>Timestamp</label>
              <span>{formatDate(new Date(selectedLog.timestamp).getTime(), reportingTimeZone)}</span>
            </div>
            <div className="form-field full">
              <label>Payload / Details</label>
              <pre className="json-diff-block">
                {JSON.stringify(
                  { before: selectedLog.before, after: selectedLog.after, metadata: selectedLog.metadata },
                  null,
                  2,
                )}
              </pre>
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
