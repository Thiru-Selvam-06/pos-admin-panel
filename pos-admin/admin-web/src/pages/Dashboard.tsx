import { useState, useEffect } from 'react';
import { 
  Building2, CreditCard, DollarSign, TrendingUp, TrendingDown,
  AlertTriangle, Clock, CheckCircle, XCircle
} from 'lucide-react';
import { 
  listBusinesses, listSubscriptions, listPayments, 
  formatCurrency, formatDate, getStatusColor 
} from '../services/api';

interface StatCardProps {
  title: string;
  value: string | number;
  icon: React.ReactNode;
  trend?: { value: number; label: string };
  color: string;
}

function StatCard({ title, value, icon, trend, color }: StatCardProps) {
  return (
    <div className="bg-white overflow-hidden shadow rounded-lg">
      <div className="p-5">
        <div className="flex items-center">
          <div className={`flex-shrink-0 p-3 rounded-lg ${color}`}>
            {icon}
          </div>
          <div className="ml-5 w-0 flex-1">
            <dl>
              <dt className="text-sm font-medium text-gray-500 truncate">{title}</dt>
              <dd className="text-2xl font-semibold text-gray-900">{value}</dd>
            </dl>
          </div>
        </div>
        {trend && (
          <div className="mt-4 flex items-center">
            <span className={`text-sm font-medium ${trend.value >= 0 ? 'text-green-600' : 'text-red-600'}`}>
              {trend.value >= 0 ? <TrendingUp className="w-4 h-4 inline mr-1" /> : <TrendingDown className="w-4 h-4 inline mr-1" />}
              {Math.abs(trend.value)}% {trend.label}
            </span>
          </div>
        )}
      </div>
    </div>
  );
}

interface SubscriptionStatusCardProps {
  status: string;
  count: number;
  icon: React.ReactNode;
  color: string;
}

function SubscriptionStatusCard({ status, count, icon, color }: SubscriptionStatusCardProps) {
  const labels: Record<string, string> = {
    trial: 'Trial',
    paid: 'Active',
    expiring: 'Expiring Soon',
    frozen: 'Frozen'
  };

  return (
    <div className="bg-white overflow-hidden shadow rounded-lg p-5">
      <div className="flex items-center">
        <div className={`flex-shrink-0 p-3 rounded-lg ${color}`}>
          {icon}
        </div>
        <div className="ml-4">
          <p className="text-sm font-medium text-gray-500">{labels[status] || status}</p>
          <p className="text-2xl font-semibold text-gray-900">{count}</p>
        </div>
      </div>
    </div>
  );
}

export default function Dashboard() {
  const [stats, setStats] = useState({
    totalBusinesses: 0,
    activeBusinesses: 0,
    totalSubscriptions: 0,
    totalRevenue: 0,
    revenueThisMonth: 0
  });
  const [subStatusCounts, setSubStatusCounts] = useState({
    trial: 0,
    paid: 0,
    expiring: 0,
    frozen: 0
  });
  const [recentBusinesses, setRecentBusinesses] = useState<any[]>([]);
  const [expiringSubscriptions, setExpiringSubscriptions] = useState<any[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    loadDashboardData();
  }, []);

  const loadDashboardData = async () => {
    try {
      setLoading(true);
      
      // Load businesses
      const businessesRes = await listBusinesses({ limit: 100 });
      const businesses = businessesRes.data;
      
      // Load subscriptions
      const subsRes = await listSubscriptions({ limit: 100 });
      const subscriptions = subsRes.data;
      
      // Load payments
      const paymentsRes = await listPayments({ limit: 100 });
      const payments = paymentsRes.data;
      
      // Compute stats
      const totalBusinesses = businessesRes.pagination.total;
      const activeBusinesses = businesses.filter(b => b.status === 'active').length;
      const totalSubscriptions = subsRes.pagination.total;
      
      // Revenue calculations
      const confirmedPayments = payments.filter(p => !p.isReversal);
      const totalRevenue = confirmedPayments.reduce((sum, p) => sum + p.amountMinor, 0);
      
      const now = new Date();
      const startOfMonth = new Date(now.getFullYear(), now.getMonth(), 1).getTime();
      const revenueThisMonth = confirmedPayments
        .filter(p => p.paidAt >= startOfMonth)
        .reduce((sum, p) => sum + p.amountMinor, 0);
      
      // Subscription status counts
      const statusCounts = { trial: 0, paid: 0, expiring: 0, frozen: 0 };
      subscriptions.forEach(sub => {
        const status = sub.computedStatus || sub.status;
        if (status in statusCounts) {
          statusCounts[status as keyof typeof statusCounts]++;
        }
      });
      
      // Recent businesses (last 5)
      const sortedBusinesses = [...businesses].sort((a, b) => b.createdAt - a.createdAt);
      const recent = sortedBusinesses.slice(0, 5);
      
      // Expiring subscriptions (within 7 days)
      const sevenDaysFromNow = Date.now() + 7 * 24 * 60 * 60 * 1000;
      const expiring = subscriptions
        .filter(sub => sub.computedStatus === 'expiring' || (sub.expiresAt <= sevenDaysFromNow && sub.computedStatus === 'paid'))
        .slice(0, 5);
      
      setStats({
        totalBusinesses,
        activeBusinesses,
        totalSubscriptions,
        totalRevenue,
        revenueThisMonth
      });
      setSubStatusCounts(statusCounts);
      setRecentBusinesses(recent);
      setExpiringSubscriptions(expiring);
      setError('');
    } catch (err: any) {
      setError(err.message || 'Failed to load dashboard data');
    } finally {
      setLoading(false);
    }
  };

  if (loading) {
    return (
      <div className="flex items-center justify-center h-64">
        <div className="animate-spin rounded-full h-12 w-12 border-b-2 border-primary-600"></div>
      </div>
    );
  }

  if (error) {
    return (
      <div className="text-center py-12">
        <AlertTriangle className="w-12 h-12 text-red-500 mx-auto mb-4" />
        <h3 className="text-lg font-medium text-gray-900 mb-2">Failed to load dashboard</h3>
        <p className="text-gray-500 mb-4">{error}</p>
        <button onClick={loadDashboardData} className="text-primary-600 hover:text-primary-500">
          Try again
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      {/* Page header */}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Dashboard</h1>
          <p className="text-gray-500">Overview of your POS platform</p>
        </div>
        <button onClick={loadDashboardData} className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50">
          Refresh
        </button>
      </div>

      {/* Stats grid */}
      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard
          title="Total Businesses"
          value={stats.totalBusinesses}
          icon={<Building2 className="w-6 h-6 text-white" />}
          color="bg-blue-500"
          trend={{ value: 12, label: 'vs last month' }}
        />
        <StatCard
          title="Active Businesses"
          value={stats.activeBusinesses}
          icon={<CheckCircle className="w-6 h-6 text-white" />}
          color="bg-green-500"
        />
        <StatCard
          title="Total Subscriptions"
          value={stats.totalSubscriptions}
          icon={<CreditCard className="w-6 h-6 text-white" />}
          color="bg-purple-500"
        />
        <StatCard
          title="Revenue This Month"
          value={formatCurrency(stats.revenueThisMonth)}
          icon={<DollarSign className="w-6 h-6 text-white" />}
          color="bg-amber-500"
        />
      </div>

      {/* Subscription status cards */}
      <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-4">
        <SubscriptionStatusCard
          status="trial"
          count={subStatusCounts.trial}
          icon={<Clock className="w-6 h-6 text-white" />}
          color="bg-blue-500"
        />
        <SubscriptionStatusCard
          status="paid"
          count={subStatusCounts.paid}
          icon={<CheckCircle className="w-6 h-6 text-white" />}
          color="bg-green-500"
        />
        <SubscriptionStatusCard
          status="expiring"
          count={subStatusCounts.expiring}
          icon={<AlertTriangle className="w-6 h-6 text-white" />}
          color="bg-yellow-500"
        />
        <SubscriptionStatusCard
          status="frozen"
          count={subStatusCounts.frozen}
          icon={<XCircle className="w-6 h-6 text-white" />}
          color="bg-red-500"
        />
      </div>

      {/* Recent businesses & Expiring subscriptions */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        {/* Recent Businesses */}
        <div className="bg-white shadow rounded-lg">
          <div className="px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-medium text-gray-900">Recent Businesses</h3>
          </div>
          <div className="divide-y divide-gray-200">
            {recentBusinesses.length === 0 ? (
              <div className="px-6 py-8 text-center text-gray-500">No businesses yet</div>
            ) : (
              recentBusinesses.map(business => (
                <div key={business.id} className="px-6 py-4 flex items-center justify-between">
                  <div>
                    <p className="text-sm font-medium text-gray-900">{business.name}</p>
                    <p className="text-sm text-gray-500">{business.ownerEmail}</p>
                  </div>
                  <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium ${getStatusColor(business.status)}`}>
                    {business.status}
                  </span>
                </div>
              ))
            )}
          </div>
          <div className="px-6 py-4 border-t border-gray-200">
            <a href="/businesses" className="text-sm text-primary-600 hover:text-primary-500 font-medium">
              View all businesses →
            </a>
          </div>
        </div>

        {/* Expiring Subscriptions */}
        <div className="bg-white shadow rounded-lg">
          <div className="px-6 py-4 border-b border-gray-200">
            <h3 className="text-lg font-medium text-gray-900">Expiring Soon</h3>
          </div>
          <div className="divide-y divide-gray-200">
            {expiringSubscriptions.length === 0 ? (
              <div className="px-6 py-8 text-center text-gray-500">No subscriptions expiring soon</div>
            ) : (
              expiringSubscriptions.map(sub => (
                <div key={sub.id} className="px-6 py-4 flex items-center justify-between">
                  <div>
                    <p className="text-sm font-medium text-gray-900">Business ID: {sub.businessId}</p>
                    <p className="text-sm text-gray-500">Plan: {sub.planId} v{sub.planVersion}</p>
                  </div>
                  <div className="text-right">
                    <p className="text-sm font-medium text-gray-900">{formatCurrency(sub.paymentHistory[0]?.amountMinor || 0)}</p>
                    <p className="text-xs text-gray-500">Expires: {formatDate(sub.expiresAt)}</p>
                  </div>
                </div>
              ))
            )}
          </div>
          <div className="px-6 py-4 border-t border-gray-200">
            <a href="/subscriptions" className="text-sm text-primary-600 hover:text-primary-500 font-medium">
              View all subscriptions →
            </a>
          </div>
        </div>
      </div>
    </div>
  );
}