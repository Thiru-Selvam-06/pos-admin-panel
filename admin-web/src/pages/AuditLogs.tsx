import { useMemo, useState } from 'react';
import { useAuditLogs, useDeleteAuditLogs, useDeleteSingleAuditLog } from '../data/useAdminData';
import type { AuditLog } from '../types/api';
import { formatDate } from '../lib/format';
import { AUDIT_ACTION_OPTIONS, formatAuditAction } from '../lib/audit-labels';
import { reportingTimeZone } from '../lib/firebase';
import {
  Badge,
  EmptyState,
  EnhancedPagination,
  ErrorState,
  LoadingRows,
  Modal,
  Notice,
} from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { useToast } from '../components/Toast';
import { useConfirm } from '../components/ConfirmDialog';

const PAGE_SIZE = 50;

const RESOURCE_TYPES = [
  'ALL',
  'business',
  'account',
  'subscription',
  'payment',
  'admin',
  'plan',
  'config',
  'ticket',
  'migration',
  'audit_log',
] as const;

export function AuditLogs(): React.JSX.Element {
  const [cursorStack, setCursorStack] = useState<(string | undefined)[]>([undefined]);
  const [pageIndex, setPageIndex] = useState(0);
  const [actionFilter, setActionFilter] = useState('ALL');
  const [actorFilter, setActorFilter] = useState('');
  const [resourceTypeFilter, setResourceTypeFilter] = useState('ALL');
  const [resourceIdFilter, setResourceIdFilter] = useState('');
  const [selectedLog, setSelectedLog] = useState<AuditLog | null>(null);
  const [archiving, setArchiving] = useState(false);
  const [archiveBefore, setArchiveBefore] = useState('');
  const [archiveLimit, setArchiveLimit] = useState('100');

  const deleteAuditLogs = useDeleteAuditLogs();
  const deleteSingleLog = useDeleteSingleAuditLog();
  const [deletingRowId, setDeletingRowId] = useState<string | null>(null);
  const toast = useToast();
  const confirmAction = useConfirm();

  const trimmedActor = actorFilter.trim();
  const actorQueryParam = trimmedActor && !trimmedActor.includes('@') ? trimmedActor : undefined;

  const logs = useAuditLogs({
    limit: PAGE_SIZE,
    cursor: cursorStack[pageIndex],
    action: actionFilter !== 'ALL' ? actionFilter : undefined,
    actor: actorQueryParam,
    resourceType: resourceTypeFilter !== 'ALL' ? resourceTypeFilter : undefined,
    resourceId: resourceIdFilter.trim() || undefined,
  });

  const items = logs.data?.logs ?? [];
  const hasMore = Boolean(logs.data?.hasMore && logs.data?.cursor);

  const filteredItems = useMemo(() => {
    if (!trimmedActor) return items;
    const lower = trimmedActor.toLowerCase();
    return items.filter(
      (log) =>
        log.adminEmail.toLowerCase().includes(lower) ||
        log.adminUid.toLowerCase().includes(lower),
    );
  }, [items, trimmedActor]);

  const resetPaging = () => {
    setPageIndex(0);
    setCursorStack([undefined]);
  };

  const clearAllFilters = () => {
    setActionFilter('ALL');
    setActorFilter('');
    setResourceTypeFilter('ALL');
    setResourceIdFilter('');
    resetPaging();
  };

  const handleArchiveSubmit = async () => {
    if (!archiveBefore) {
      toast.warning('Select a cutoff date and time');
      return;
    }
    const limit = Number(archiveLimit) || 100;
    try {
      const result = await deleteAuditLogs.mutate(new Date(archiveBefore).toISOString(), limit);
      toast.success(`Deleted ${result.deleted} audit logs${result.hasMore ? ' (more remain)' : ''}`);
      setArchiving(false);
      logs.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to archive audit logs');
    }
  };

  const handleDeleteRow = async (row: AuditLog) => {
    const ok = await confirmAction({
      title: 'Delete audit log entry',
      message: `Delete audit log entry "${formatAuditAction(row.action)}" (${row.id})?`,
      confirmLabel: 'Delete log',
      danger: true,
    });
    if (!ok) return;
    setDeletingRowId(row.id);
    try {
      await deleteSingleLog.mutate(row.id);
      toast.success('Audit log deleted');
      if (selectedLog?.id === row.id) {
        setSelectedLog(null);
      }
      logs.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to delete audit log');
    } finally {
      setDeletingRowId(null);
    }
  };

  const currentPage = pageIndex + 1;
  const totalPages = hasMore ? currentPage + 1 : currentPage;

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">AUDIT</div>
          <h1>Audit Logs</h1>
          <p>Inspect immutable administrator actions with before/after state snapshots.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability="audit.delete">
            <button className="button button-secondary" onClick={() => setArchiving(true)}>
              Archive old logs
            </button>
          </CapabilityGate>
        </div>
      </div>

      {logs.error ? <ErrorState message={logs.error} onRetry={logs.reload} /> : null}

      <article className="panel list-panel">
        <div className="audit-filter-bar" role="search" aria-label="Filter audit logs">
          <div className="form-field">
            <label htmlFor="audit-action-filter">Action</label>
            <select
              id="audit-action-filter"
              value={actionFilter}
              onChange={(e) => {
                setActionFilter(e.target.value);
                resetPaging();
              }}
            >
              <option value="ALL">All actions</option>
              {AUDIT_ACTION_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          <div className="form-field">
            <label htmlFor="audit-actor-filter">Actor (Email or UID)</label>
            <input
              id="audit-actor-filter"
              value={actorFilter}
              onChange={(e) => {
                setActorFilter(e.target.value);
                resetPaging();
              }}
              placeholder="admin@example.com"
            />
          </div>

          <div className="form-field">
            <label htmlFor="audit-resource-type-filter">Resource Type</label>
            <select
              id="audit-resource-type-filter"
              value={resourceTypeFilter}
              onChange={(e) => {
                setResourceTypeFilter(e.target.value);
                resetPaging();
              }}
            >
              {RESOURCE_TYPES.map((type) => (
                <option key={type} value={type}>
                  {type === 'ALL' ? 'All types' : type}
                </option>
              ))}
            </select>
          </div>

          <div className="form-field">
            <label htmlFor="audit-resource-id-filter">Resource ID</label>
            <input
              id="audit-resource-id-filter"
              value={resourceIdFilter}
              onChange={(e) => {
                setResourceIdFilter(e.target.value);
                resetPaging();
              }}
              placeholder="Exact resource ID"
            />
          </div>

          <button type="button" className="button button-secondary audit-filter-clear" onClick={clearAllFilters}>
            Clear filters
          </button>
        </div>

        <div className="table-wrap">
          {logs.loading ? (
            <LoadingRows count={5} />
          ) : logs.error ? (
            <ErrorState message={logs.error} onRetry={logs.reload} />
          ) : filteredItems.length > 0 ? (
            <table>
              <thead>
                <tr>
                  <th>TIMESTAMP</th>
                  <th>ADMIN EMAIL</th>
                  <th>ACTION</th>
                  <th>RESOURCE TYPE</th>
                  <th>RESOURCE ID</th>
                  <th>DETAILS</th>
                </tr>
              </thead>
              <tbody>
                {filteredItems.map((row) => (
                  <tr key={row.id}>
                    <td>{formatDate(new Date(row.timestamp).getTime(), reportingTimeZone)}</td>
                    <td>
                      <div>{row.adminEmail}</div>
                      <small className="muted">{row.adminUid}</small>
                    </td>
                    <td><Badge value={row.action} label={formatAuditAction(row.action)} /></td>
                    <td><Badge value={row.resourceType} /></td>
                    <td><code className="payment-id">{row.resourceId}</code></td>
                    <td>
                      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                        <button className="text-action" onClick={() => setSelectedLog(row)}>
                          View diff
                        </button>
                        <CapabilityGate capability="audit.delete">
                          <button
                            type="button"
                            className="text-action text-danger"
                            disabled={deletingRowId === row.id}
                            onClick={() => void handleDeleteRow(row)}
                          >
                            {deletingRowId === row.id ? 'Deleting…' : 'Delete'}
                          </button>
                        </CapabilityGate>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState
              title="No audit logs found"
              message="Try adjusting your filters or perform an administrative action."
            />
          )}
        </div>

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
            } else if (nextIdx > pageIndex && hasMore && logs.data?.cursor) {
              const nextStack = cursorStack.slice(0, pageIndex + 1);
              nextStack.push(logs.data.cursor);
              setCursorStack(nextStack);
              setPageIndex(nextIdx);
            }
          }}
        />
      </article>

      <Notice>
        Audit logs are recorded automatically by backend functions. Super Admins can delete individual log entries or archive entries older than a chosen date.
      </Notice>

      {selectedLog ? (
        <Modal
          title="Audit log details"
          subtitle={`${selectedLog.action} · ${selectedLog.resourceType}:${selectedLog.resourceId}`}
          onClose={() => setSelectedLog(null)}
          footer={
            <div style={{ display: 'flex', gap: '0.5rem' }}>
              <CapabilityGate capability="audit.delete">
                <button
                  type="button"
                  className="button button-danger"
                  disabled={deletingRowId === selectedLog.id}
                  onClick={() => void handleDeleteRow(selectedLog)}
                >
                  {deletingRowId === selectedLog.id ? 'Deleting…' : 'Delete log'}
                </button>
              </CapabilityGate>
              <button className="button button-primary" onClick={() => setSelectedLog(null)}>
                Close
              </button>
            </div>
          }
        >
          <div className="form-grid">
            <div className="form-field">
              <label>Log ID</label>
              <code className="payment-id">{selectedLog.id}</code>
            </div>
            <div className="form-field">
              <label>Timestamp</label>
              <span>{formatDate(new Date(selectedLog.timestamp).getTime(), reportingTimeZone)}</span>
            </div>
            <div className="form-field">
              <label>Admin Email</label>
              <strong>{selectedLog.adminEmail}</strong>
            </div>
            <div className="form-field">
              <label>Admin UID</label>
              <code>{selectedLog.adminUid}</code>
            </div>
            <div className="form-field">
              <label>Action</label>
              <span><Badge value={selectedLog.action} label={formatAuditAction(selectedLog.action)} /></span>
            </div>
            <div className="form-field">
              <label>Resource</label>
              <span>{selectedLog.resourceType} / <code>{selectedLog.resourceId}</code></span>
            </div>

            {selectedLog.metadata ? (
              <div className="form-field full">
                <label>Metadata</label>
                <pre className="json-diff-block">
                  {JSON.stringify(selectedLog.metadata, null, 2)}
                </pre>
              </div>
            ) : null}

            <div className="form-field">
              <label>Before</label>
              <pre className="json-diff-block">
                {selectedLog.before !== undefined
                  ? JSON.stringify(selectedLog.before, null, 2)
                  : '— (none)'}
              </pre>
            </div>

            <div className="form-field">
              <label>After</label>
              <pre className="json-diff-block">
                {selectedLog.after !== undefined
                  ? JSON.stringify(selectedLog.after, null, 2)
                  : '— (none)'}
              </pre>
            </div>
          </div>
        </Modal>
      ) : null}

      {archiving ? (
        <Modal
          title="Archive old audit logs"
          subtitle="Super Admin only — deletion itself is recorded in the audit log."
          onClose={() => setArchiving(false)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setArchiving(false)}>
                Cancel
              </button>
              <button
                className="button button-danger"
                onClick={() => void handleArchiveSubmit()}
                disabled={deleteAuditLogs.loading}
              >
                {deleteAuditLogs.loading ? 'Deleting…' : 'Delete logs'}
              </button>
            </>
          }
        >
          <div className="form-grid">
            <div className="form-field full">
              <label htmlFor="archive-before">Delete logs before <b>*</b></label>
              <input
                id="archive-before"
                type="datetime-local"
                value={archiveBefore}
                onChange={(e) => setArchiveBefore(e.target.value)}
                required
              />
            </div>
            <div className="form-field full">
              <label htmlFor="archive-limit">Batch limit (1–500) <b>*</b></label>
              <input
                id="archive-limit"
                type="number"
                min="1"
                max="500"
                value={archiveLimit}
                onChange={(e) => setArchiveLimit(e.target.value)}
              />
            </div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
