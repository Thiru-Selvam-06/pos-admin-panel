import { useState, useEffect } from 'react';
import { 
  Search, Download, Eye, ChevronLeft, ChevronRight,
  User, Building2, CreditCard, DollarSign, FileText, Shield
} from 'lucide-react';
import { listAuditLogs, formatDateTime } from '../services/api';

interface AuditLog {
  id: string;
  timestamp: number;
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: string;
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}

export default function Audit() {
  const [logs, setLogs] = useState<AuditLog[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [actionFilter, setActionFilter] = useState('');
  const [resourceTypeFilter, setResourceTypeFilter] = useState('');
  const [adminFilter, setAdminFilter] = useState('');
  const [pagination, setPagination] = useState({ limit: 50, offset: 0, total: 0 });
  const [selectedLog, setSelectedLog] = useState<AuditLog | null>(null);

  const loadLogs = async () => {
    try {
      setLoading(true);
      const res = await listAuditLogs({ 
        limit: pagination.limit, 
        offset: pagination.offset,
        action: actionFilter || undefined,
        resourceType: resourceTypeFilter || undefined,
        adminUid: adminFilter || undefined
      });
      setLogs(res.data);
      setPagination(prev => ({ ...prev, total: res.pagination.total }));
      setError('');
    } catch (err: any) {
      setError(err.message || 'Failed to load audit logs');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadLogs();
  }, [pagination.offset, actionFilter, resourceTypeFilter, adminFilter]);

  const filteredLogs = logs.filter(log => {
    if (search) {
      const searchLower = search.toLowerCase();
      if (!log.action.toLowerCase().includes(searchLower) &&
          !log.resourceType.toLowerCase().includes(searchLower) &&
          !log.resourceId.toLowerCase().includes(searchLower) &&
          !log.adminEmail.toLowerCase().includes(searchLower)) {
        return false;
      }
    }
    return true;
  });

  const handlePageChange = (newOffset: number) => {
    setPagination(prev => ({ ...prev, offset: newOffset }));
  };

  const getActionIcon = (action: string) => {
    if (action.includes('admin')) return <Shield className="w-4 h-4" />;
    if (action.includes('biz') || action.includes('business')) return <Building2 className="w-4 h-4" />;
    if (action.includes('sub')) return <CreditCard className="w-4 h-4" />;
    if (action.includes('payment')) return <DollarSign className="w-4 h-4" />;
    if (action.includes('account')) return <User className="w-4 h-4" />;
    if (action.includes('plan')) return <FileText className="w-4 h-4" />;
    return <FileText className="w-4 h-4" />;
  };

  const getResourceTypeColor = (type: string) => {
    const colors: Record<string, string> = {
      admin: 'bg-purple-100 text-purple-700',
      business: 'bg-blue-100 text-blue-700',
      account: 'bg-green-100 text-green-700',
      plan: 'bg-amber-100 text-amber-700',
      subscription: 'bg-indigo-100 text-indigo-700',
      payment: 'bg-green-100 text-green-700',
      ticket: 'bg-pink-100 text-pink-700',
      export: 'bg-gray-100 text-gray-700'
    };
    return colors[type] || 'bg-gray-100 text-gray-700';
  };

  if (loading && logs.length === 0) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-primary-600"></div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Audit Log</h1>
          <p className="text-gray-500">View all administrative actions</p>
        </div>
        <div className="flex gap-2">
          <button className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50 flex items-center gap-2">
            <Download className="w-4 h-4" />
            Export
          </button>
        </div>
      </div>

      {/* Filters */}
      <div className="bg-white shadow rounded-lg p-4">
        <div className="flex flex-col sm:flex-row gap-4">
          <div className="relative flex-1">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-gray-400" />
            <input
              type="text"
              placeholder="Search actions, resources, admins..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full pl-10 pr-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
            />
          </div>
          <select
            value={resourceTypeFilter}
            onChange={(e) => setResourceTypeFilter(e.target.value)}
            className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500 w-full sm:w-48"
          >
            <option value="">All Resource Types</option>
            <option value="admin">Admin</option>
            <option value="business">Business</option>
            <option value="account">Account</option>
            <option value="plan">Plan</option>
            <option value="subscription">Subscription</option>
            <option value="payment">Payment</option>
            <option value="ticket">Ticket</option>
            <option value="export">Export</option>
          </select>
          <select
            value={actionFilter}
            onChange={(e) => setActionFilter(e.target.value)}
            className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500 w-full sm:w-48"
          >
            <option value="">All Actions</option>
            <option value="admin.create">Admin Create</option>
            <option value="admin.edit">Admin Edit</option>
            <option value="admin.delete">Admin Delete</option>
            <option value="biz.create">Business Create</option>
            <option value="biz.edit">Business Edit</option>
            <option value="biz.transfer">Business Transfer</option>
            <option value="biz.suspend">Business Suspend</option>
            <option value="biz.resume">Business Resume</option>
            <option value="account.create">Account Create</option>
            <option value="account.edit">Account Edit</option>
            <option value="account.disable">Account Disable</option>
            <option value="plan.create">Plan Create</option>
            <option value="plan.version">Plan Version</option>
            <option value="sub.assign">Subscription Assign</option>
            <option value="sub.suspend">Subscription Suspend</option>
            <option value="sub.resume">Subscription Resume</option>
            <option value="sub.renew">Subscription Renew</option>
            <option value="payment.record">Payment Record</option>
            <option value="payment.reverse">Payment Reverse</option>
            <option value="pos.ticket.issue">POS Ticket Issue</option>
            <option value="pos.ticket.revoke">POS Ticket Revoke</option>
            <option value="export.all">Export All</option>
          </select>
          <input
            type="text"
            placeholder="Admin UID"
            value={adminFilter}
            onChange={(e) => setAdminFilter(e.target.value)}
            className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500 w-full sm:w-48"
          />
        </div>
      </div>

      {/* Table */}
      <div className="bg-white shadow rounded-lg overflow-hidden">
        {error && (
          <div className="bg-red-50 border-b border-red-200 px-6 py-4 text-red-700 flex items-center justify-between">
            <span>{error}</span>
            <button onClick={() => setError('')} className="text-red-500 hover:text-red-700">✕</button>
          </div>
        )}
        
        <div className="overflow-x-auto">
          <table className="min-w-full divide-y divide-gray-200">
            <thead className="bg-gray-50">
              <tr>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Time</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Admin</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Action</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Resource</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {filteredLogs.length === 0 ? (
                <tr>
                  <td colSpan={5} className="px-6 py-12 text-center text-gray-500">
                    {search ? 'No audit logs match your search' : 'No audit logs found'}
                  </td>
                </tr>
              ) : (
                filteredLogs.map(log => (
                  <tr key={log.id} className="hover:bg-gray-50 cursor-pointer" onClick={() => setSelectedLog(log)}>
                    <td className="px-6 py-4 text-sm text-gray-500 whitespace-nowrap">
                      {formatDateTime(log.timestamp)}
                    </td>
                    <td className="px-6 py-4">
                      <div className="text-sm font-medium text-gray-900">{log.adminEmail}</div>
                      <div className="text-xs text-gray-500 font-mono">{log.adminUid.slice(0, 12)}...</div>
                    </td>
                    <td className="px-6 py-4">
                      <div className="flex items-center gap-2">
                        {getActionIcon(log.action)}
                        <span className="text-sm font-medium text-gray-900">{log.action.replace(/\./g, ' ')}</span>
                      </div>
                    </td>
                    <td className="px-6 py-4">
                      <div className="flex items-center gap-2">
                        <span className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${getResourceTypeColor(log.resourceType)}`}>
                          {log.resourceType}
                        </span>
                        <span className="text-sm text-gray-500 font-mono">{log.resourceId.slice(0, 20)}...</span>
                      </div>
                    </td>
                    <td className="px-6 py-4">
                      <button
                        onClick={(e) => {
                          e.stopPropagation();
                          setSelectedLog(log);
                        }}
                        className="text-primary-600 hover:text-primary-500 text-sm font-medium flex items-center gap-1"
                      >
                        <Eye className="w-4 h-4" />
                        View
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination */}
        {pagination.total > pagination.limit && (
          <div className="px-6 py-4 border-t border-gray-200 flex items-center justify-between">
            <div className="text-sm text-gray-700">
              Showing {pagination.offset + 1} to {Math.min(pagination.offset + pagination.limit, pagination.total)} of {pagination.total}
            </div>
            <div className="flex space-x-2">
              <button
                onClick={() => handlePageChange(Math.max(0, pagination.offset - pagination.limit))}
                disabled={pagination.offset === 0}
                className="px-3 py-1 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50 disabled:opacity-50"
              >
                <ChevronLeft className="w-4 h-4" />
              </button>
              <button
                onClick={() => handlePageChange(pagination.offset + pagination.limit)}
                disabled={pagination.offset + pagination.limit >= pagination.total}
                className="px-3 py-1 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50 disabled:opacity-50"
              >
                <ChevronRight className="w-4 h-4" />
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Detail Modal */}
      {selectedLog && (
        <div className="fixed inset-0 z-50 overflow-y-auto">
          <div className="flex min-h-full items-center justify-center p-4">
            <div className="fixed inset-0 bg-gray-500 bg-opacity-75 transition-opacity" onClick={() => setSelectedLog(null)} />
            <div className="relative w-full max-w-3xl bg-white rounded-lg shadow-xl p-6 max-h-[90vh] overflow-y-auto">
              <div className="flex items-center justify-between mb-6">
                <h3 className="text-lg font-medium text-gray-900">Audit Log Detail</h3>
                <button onClick={() => setSelectedLog(null)} className="text-gray-400 hover:text-gray-600">✕</button>
              </div>
              <div className="space-y-6">
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-medium text-gray-500">Timestamp</label>
                    <p className="text-sm font-medium text-gray-900">{formatDateTime(selectedLog.timestamp)}</p>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-500">Admin</label>
                    <p className="text-sm font-medium text-gray-900">{selectedLog.adminEmail}</p>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-500">Admin UID</label>
                    <p className="text-sm font-medium text-gray-900 font-mono">{selectedLog.adminUid}</p>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-500">Action</label>
                    <p className="text-sm font-medium text-gray-900">{selectedLog.action}</p>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-500">Resource Type</label>
                    <p className="text-sm font-medium text-gray-900">
                      <span className={`inline-flex items-center px-2 py-0.5 rounded text-xs font-medium ${getResourceTypeColor(selectedLog.resourceType)}`}>
                        {selectedLog.resourceType}
                      </span>
                    </p>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-gray-500">Resource ID</label>
                    <p className="text-sm font-medium text-gray-900 font-mono">{selectedLog.resourceId}</p>
                  </div>
                </div>
                
                {selectedLog.metadata && (
                  <div>
                    <label className="block text-xs font-medium text-gray-500 mb-2">Metadata</label>
                    <pre className="bg-gray-100 p-4 rounded-lg text-sm overflow-x-auto max-h-40">
                      {JSON.stringify(selectedLog.metadata, null, 2)}
                    </pre>
                  </div>
                )}

                {selectedLog.before && (
                  <div>
                    <label className="block text-xs font-medium text-gray-500 mb-2">Before State</label>
                    <pre className="bg-red-50 p-4 rounded-lg text-sm overflow-x-auto max-h-60 border border-red-200">
                      {JSON.stringify(selectedLog.before, null, 2)}
                    </pre>
                  </div>
                )}

                {selectedLog.after && (
                  <div>
                    <label className="block text-xs font-medium text-gray-500 mb-2">After State</label>
                    <pre className="bg-green-50 p-4 rounded-lg text-sm overflow-x-auto max-h-60 border border-green-200">
                      {JSON.stringify(selectedLog.after, null, 2)}
                    </pre>
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}