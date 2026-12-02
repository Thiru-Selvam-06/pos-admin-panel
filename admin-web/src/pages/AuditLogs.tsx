import { useCallback, useState } from 'react';
import { useAuditLogs } from '../data/useAdminData';
import { apiClient } from '../lib/api-client';
import { formatDate } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, SearchInput, Modal } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import { CAPABILITIES } from '@pos-admin/shared';

export function AuditLogs(): React.JSX.Element {
  const [cursor, setCursor] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [search, setSearch] = useState('');
  const [actionFilter, setActionFilter] = useState<string>('');
  const [actorFilter, setActorFilter] = useState<string>('');
  const [deletingOld, setDeletingOld] = useState(false);
  const pageSize = 25;

  const logs = useAuditLogs({
    pageSize,
    cursor: cursor ?? undefined,
    action: actionFilter || undefined,
    actor: actorFilter || undefined,
  });

  const items = logs.data?.logs ?? [];
  const hasMore = logs.data?.nextCursor != null;

  let filteredItems = items;
  if (search) {
    const searchLower = search.toLowerCase();
    filteredItems = items.filter(l =>
      String(l.action || '').toLowerCase().includes(searchLower) ||
      String(l.actor || '').toLowerCase().includes(searchLower) ||
      String(l.target || '').toLowerCase().includes(searchLower)
    );
  }

  const handleSearch = useCallback((value: string) => {
    setSearch(value);
    setPage(0);
    setCursor(null);
  }, []);

  const handleDeleteOld = async (before: string, limit: number) => {
    try {
      const result = await apiClient.deleteAuditLogs(before, limit);
      setDeletingOld(false);
      logs.reload();
      alert(`Deleted ${result.deleted} audit logs${result.hasMore ? ' (more remain)' : ''}.`);
    } catch (error) {
      setDeletingOld(false);
      const err = error as Error;
      alert(err.message || 'Failed to delete audit logs');
    }
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">AUDIT</div>
          <h1>Audit Logs</h1>
          <p>Review and archive administrator audit log entries.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability={CAPABILITIES.AUDIT_DELETE}>
            <button className="button button-secondary" onClick={() => setDeletingOld(true)} disabled={deletingOld}>
              Archive old logs
            </button>
          </CapabilityGate>
        </div>
      </div>

      {logs.error ? <ErrorState message={logs.error} onRetry={logs.reload} /> : null}

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={search} onChange={handleSearch} placeholder="Search action, actor or target" />
          <div className="toolbar-actions">
            <div className="form-field inline">
              <label>Action</label>
              <input value={actionFilter} onChange={(e) => { setActionFilter(e.target.value); setPage(0); setCursor(null); }} placeholder="Filter by action" />
            </div>
            <div className="form-field inline">
              <label>Actor</label>
              <input value={actorFilter} onChange={(e) => { setActorFilter(e.target.value); setPage(0); setCursor(null); }} placeholder="Filter by actor" />
            </div>
          </div>
        </div>

        <div className="table-wrap">
          {logs.loading ? (
            <LoadingRows count={5} />
          ) : logs.error ? (
            <ErrorState message={logs.error} onRetry={logs.reload} />
          ) : filteredItems.length ? (
            <table>
              <thead>
                <tr><th>LOG ID</th><th>ACTOR</th><th>ACTION</th><th>TARGET</th><th>DATE & TIME</th><th>REQUEST ID</th></tr>
              </thead>
              <tbody>
                {filteredItems.map((row) => (
                  <tr key={row.logId}>
                    <td><code className="payment-id">{row.logId}</code></td>
                    <td>{row.actor}</td>
                    <td><Badge value={row.action} /></td>
                    <td>{row.target}</td>
                    <td>{formatDate(new Date(row.createdAt).getTime(), reportingTimeZone)}</td>
                    <td><code className="payment-id" style={{ fontSize: '0.85rem' }}>{row.requestId}</code></td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No audit logs found" message="Audit entries will appear here." />
          )}
        </div>

        <div className="table-footer">
          <span>Showing <b>{filteredItems.length}</b> of <b>{items.length}</b> audit logs</span>
          <div>
            <button onClick={() => setPage((current) => Math.max(0, current - 1))} disabled={page === 0 || !cursor} aria-label="Previous page">←</button>
            <button onClick={() => { setPage((current) => current + 1); setCursor(logs.data?.nextCursor ?? null); }} disabled={!hasMore} aria-label="Next page">→</button>
          </div>
        </div>
      </article>

      {deletingOld ? (
        <Modal title="Archive old audit logs" subtitle="Permanently delete audit logs before a cutoff date." onClose={() => setDeletingOld(false)}
          footer={<>
            <button className="button button-secondary" onClick={() => setDeletingOld(false)} disabled={deletingOld}>Cancel</button>
            <button className="button button-primary button-danger" onClick={() => {
              const before = (document.getElementById('archive-before') as HTMLInputElement).value;
              const limit = Number((document.getElementById('archive-limit') as HTMLInputElement).value);
              if (!before || !limit) { alert('Fill all fields'); return; }
              void handleDeleteOld(before, limit);
            }} disabled={deletingOld}>Delete</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Delete logs before <b>*</b></label><input type="datetime-local" id="archive-before" /></div>
            <div className="form-field"><label>Maximum to delete <b>*</b></label><input type="number" value={500} min="1" max="500" id="archive-limit" /></div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
