import { useState, useEffect } from 'react';
import { 
  Search, Plus, CheckCircle, XCircle, Clock, AlertTriangle, CreditCard
} from 'lucide-react';
import { 
  listSubscriptions, assignSubscription, suspendSubscription, resumeSubscription, renewSubscription,
  formatDate, getStatusColor
} from '../services/api';

interface Subscription {
  id: string;
  businessId: string;
  planId: string;
  planVersion: number;
  status: 'trial' | 'paid' | 'expiring' | 'frozen';
  startsAt: number;
  expiresAt: number;
  trialEndsAt?: number;
  paymentHistory: any[];
  createdAt: number;
  updatedAt: number;
  createdBy: string;
  computedStatus?: 'trial' | 'paid' | 'expiring' | 'frozen';
  effectiveExpiry?: string;
  billingCycleDays?: number;
}

export default function Subscriptions() {
  const [subscriptions, setSubscriptions] = useState<Subscription[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<'all' | 'trial' | 'paid' | 'expiring' | 'frozen'>('all');
  const [pagination, setPagination] = useState({ limit: 20, offset: 0, total: 0 });
  const [showAssignModal, setShowAssignModal] = useState(false);
  const [assignForm, setAssignForm] = useState({
    businessId: '',
    planId: '',
    planVersion: 1,
    trialDays: 0
  });
  const [plans, setPlans] = useState<any[]>([]);
  const [submitting, setSubmitting] = useState(false);

  const loadSubscriptions = async () => {
    try {
      setLoading(true);
      const status = statusFilter === 'all' ? undefined : statusFilter;
      const res = await listSubscriptions({ 
        limit: pagination.limit, 
        offset: pagination.offset, 
        status 
      });
      setSubscriptions(res.data);
      setPagination(prev => ({ ...prev, total: res.pagination.total }));
      setError('');
    } catch (err: any) {
      setError(err.message || 'Failed to load subscriptions');
    } finally {
      setLoading(false);
    }
  };

  const loadPlans = async () => {
    try {
      const { listPlans } = await import('../services/api');
      const data = await listPlans();
      setPlans(data);
    } catch (err) {
      console.error('Failed to load plans:', err);
    }
  };

  useEffect(() => {
    loadSubscriptions();
    loadPlans();
  }, [pagination.offset, statusFilter]);

  const filteredSubscriptions = subscriptions.filter(s => 
    s.businessId.toLowerCase().includes(search.toLowerCase()) ||
    s.planId.toLowerCase().includes(search.toLowerCase())
  );

  const handleAssign = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const now = new Date();
      const startsAt = new Date(now.getTime() + 60000).toISOString(); // 1 min from now
      await assignSubscription({
        ...assignForm,
        startsAt,
        planVersion: parseInt(assignForm.planVersion.toString())
      });
      setShowAssignModal(false);
      setAssignForm({ businessId: '', planId: '', planVersion: 1, trialDays: 0 });
      loadSubscriptions();
    } catch (err: any) {
      setError(err.message || 'Failed to assign subscription');
    } finally {
      setSubmitting(false);
    }
  };

  const handleSuspend = async (sub: Subscription) => {
    if (!confirm(`Suspend subscription for business ${sub.businessId}?`)) return;
    try {
      await suspendSubscription(sub.businessId, 'Suspended by admin');
      loadSubscriptions();
    } catch (err: any) {
      setError(err.message || 'Failed to suspend subscription');
    }
  };

  const handleResume = async (sub: Subscription) => {
    try {
      await resumeSubscription(sub.businessId);
      loadSubscriptions();
    } catch (err: any) {
      setError(err.message || 'Failed to resume subscription');
    }
  };

  const handleRenew = async (sub: Subscription) => {
    const days = prompt(`Renew for how many days? (Plan default: ${sub.billingCycleDays || 30})`, sub.billingCycleDays?.toString() || '30');
    if (!days) return;
    try {
      await renewSubscription(sub.businessId, { billingCycleDays: parseInt(days) });
      loadSubscriptions();
    } catch (err: any) {
      setError(err.message || 'Failed to renew subscription');
    }
  };

  const handlePageChange = (newOffset: number) => {
    setPagination(prev => ({ ...prev, offset: newOffset }));
  };

  const getStatusIcon = (status: string) => {
    switch (status) {
      case 'trial': return <Clock className="w-4 h-4" />;
      case 'paid': return <CheckCircle className="w-4 h-4" />;
      case 'expiring': return <AlertTriangle className="w-4 h-4" />;
      case 'frozen': return <XCircle className="w-4 h-4" />;
      default: return <CreditCard className="w-4 h-4" />;
    }
  };

  if (loading && subscriptions.length === 0) {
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
          <h1 className="text-2xl font-bold text-gray-900">Subscriptions</h1>
          <p className="text-gray-500">Manage subscription assignments and status</p>
        </div>
        <button
          onClick={() => setShowAssignModal(true)}
          className="px-4 py-2 text-sm font-medium text-white bg-primary-600 rounded-lg hover:bg-primary-700 flex items-center gap-2"
        >
          <Plus className="w-4 h-4" />
          Assign Subscription
        </button>
      </div>

      {/* Search and Filters */}
      <div className="bg-white shadow rounded-lg p-4">
        <div className="flex flex-col sm:flex-row gap-4">
          <div className="relative flex-1">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-gray-400" />
            <input
              type="text"
              placeholder="Search by business ID or plan..."
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              className="w-full pl-10 pr-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as any)}
            className="px-4 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
          >
            <option value="all">All Statuses</option>
            <option value="trial">Trial</option>
            <option value="paid">Active</option>
            <option value="expiring">Expiring</option>
            <option value="frozen">Frozen</option>
          </select>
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
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Business</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Plan</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Status</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Started</th>
                <th className="px-6 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Expires</th>
                <th className="px-6 py-3 text-right text-xs font-medium text-gray-500 uppercase tracking-wider">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {filteredSubscriptions.length === 0 ? (
                <tr>
                  <td colSpan={6} className="px-6 py-12 text-center text-gray-500">
                    {search ? 'No subscriptions match your search' : 'No subscriptions found'}
                  </td>
                </tr>
              ) : (
                filteredSubscriptions.map(sub => {
                  const displayStatus = sub.computedStatus || sub.status;
                  return (
                    <tr key={sub.id} className="hover:bg-gray-50">
                      <td className="px-6 py-4">
                        <div className="text-sm font-medium text-gray-900">{sub.businessId}</div>
                      </td>
                      <td className="px-6 py-4">
                        <div className="text-sm text-gray-900">{sub.planId}</div>
                        <div className="text-sm text-gray-500">v{sub.planVersion}</div>
                      </td>
                      <td className="px-6 py-4">
                        <div className="flex items-center gap-2">
                          <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${getStatusColor(displayStatus)}`}>
                            {getStatusIcon(displayStatus)}
                            {displayStatus.charAt(0).toUpperCase() + displayStatus.slice(1)}
                          </span>
                        </div>
                      </td>
                      <td className="px-6 py-4 text-sm text-gray-500">
                        {formatDate(sub.startsAt)}
                      </td>
                      <td className="px-6 py-4 text-sm text-gray-500">
                        {formatDate(sub.expiresAt)}
                        {sub.effectiveExpiry && (
                          <div className="text-xs text-primary-600">Effective: {formatDate(new Date(sub.effectiveExpiry).getTime())}</div>
                        )}
                      </td>
                      <td className="px-6 py-4 text-right">
                        <div className="flex items-center justify-end space-x-2">
                          {displayStatus === 'frozen' ? (
                            <button
                              onClick={() => handleResume(sub)}
                              className="px-3 py-1 text-xs font-medium text-green-700 bg-green-100 rounded-lg hover:bg-green-200"
                            >
                              Resume
                            </button>
                          ) : (
                            <button
                              onClick={() => handleSuspend(sub)}
                              className="px-3 py-1 text-xs font-medium text-red-700 bg-red-100 rounded-lg hover:bg-red-200"
                            >
                              Suspend
                            </button>
                          )}
                          <button
                            onClick={() => handleRenew(sub)}
                            className="px-3 py-1 text-xs font-medium text-primary-700 bg-primary-100 rounded-lg hover:bg-primary-200"
                          >
                            Renew
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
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
                Previous
              </button>
              <button
                onClick={() => handlePageChange(pagination.offset + pagination.limit)}
                disabled={pagination.offset + pagination.limit >= pagination.total}
                className="px-3 py-1 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50 disabled:opacity-50"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Assign Modal */}
      {showAssignModal && (
        <div className="fixed inset-0 z-50 overflow-y-auto">
          <div className="flex min-h-full items-center justify-center p-4">
            <div className="fixed inset-0 bg-gray-500 bg-opacity-75 transition-opacity" onClick={() => setShowAssignModal(false)} />
            <div className="relative w-full max-w-md bg-white rounded-lg shadow-xl p-6">
              <h3 className="text-lg font-medium text-gray-900 mb-4">Assign Subscription</h3>
              <form onSubmit={handleAssign} className="space-y-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Business ID</label>
                  <input
                    type="text"
                    required
                    value={assignForm.businessId}
                    onChange={(e) => setAssignForm(prev => ({ ...prev, businessId: e.target.value }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                    placeholder="Business ID"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Plan</label>
                  <select
                    required
                    value={assignForm.planId}
                    onChange={(e) => setAssignForm(prev => ({ ...prev, planId: e.target.value, planVersion: 1 }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                  >
                    <option value="">Select a plan</option>
                    {plans.map(plan => (
                      <option key={plan.id} value={plan.id}>{plan.name} ({plan.id})</option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Plan Version</label>
                  <select
                    value={assignForm.planVersion}
                    onChange={(e) => setAssignForm(prev => ({ ...prev, planVersion: parseInt(e.target.value) }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                  >
                    {plans.find(p => p.id === assignForm.planId)?.versions
                      .filter((v: any) => !v.deprecatedAt || v.deprecatedAt > Date.now())
                      .map((v: any) => (
                        <option key={v.version} value={v.version}>
                          v{v.version} - {v.priceMinor > 0 ? `${v.priceMinor/100} per ${v.billingCycleDays} days` : 'Free'}
                        </option>
                      )) || []}
                  </select>
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Trial Days (0 = no trial)</label>
                  <input
                    type="number"
                    min="0"
                    value={assignForm.trialDays}
                    onChange={(e) => setAssignForm(prev => ({ ...prev, trialDays: parseInt(e.target.value) || 0 }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                    placeholder="0"
                  />
                </div>
                <div className="flex justify-end space-x-3 pt-4">
                  <button
                    type="button"
                    onClick={() => setShowAssignModal(false)}
                    className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={submitting}
                    className="px-4 py-2 text-sm font-medium text-white bg-primary-600 rounded-lg hover:bg-primary-700 disabled:opacity-50"
                  >
                    {submitting ? 'Assigning...' : 'Assign Subscription'}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}