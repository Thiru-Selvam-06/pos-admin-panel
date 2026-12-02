import { useState, useEffect } from 'react';
import { 
  Plus, ChevronDown, ChevronUp, 
  Tag
} from 'lucide-react';
import { 
  listPlans, createPlan, addPlanVersion, updatePlanVersion,
  formatCurrency, formatDate
} from '../services/api';

interface PlanVersion {
  version: number;
  priceMinor: number;
  billingCycleDays: number;
  features: string[];
  effectiveFrom: number;
  deprecatedAt?: number;
  createdAt: number;
  createdBy: string;
}

interface Plan {
  id: string;
  name: string;
  description: string;
  currency: string;
  versions: PlanVersion[];
  createdAt: number;
  updatedAt: number;
  createdBy: string;
}

// Form version uses string dates for date inputs
interface FormPlanVersion {
  version: number;
  priceMinor: number;
  billingCycleDays: number;
  features: string[];
  effectiveFrom: string; // YYYY-MM-DD
  deprecatedAt?: string; // YYYY-MM-DD
}

interface FormPlan {
  id: string;
  name: string;
  description: string;
  currency: string;
  versions: FormPlanVersion[];
}

export default function Plans() {
  const [plans, setPlans] = useState<Plan[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [expandedPlan, setExpandedPlan] = useState<string | null>(null);
  const [createForm, setCreateForm] = useState<FormPlan>({
    id: '',
    name: '',
    description: '',
    currency: 'INR',
    versions: [{ version: 1, priceMinor: 0, billingCycleDays: 30, features: [], effectiveFrom: new Date().toISOString().split('T')[0] }]
  });
  const [submitting, setSubmitting] = useState(false);

  const loadPlans = async () => {
    try {
      setLoading(true);
      const data = await listPlans();
      setPlans(data);
      setError('');
    } catch (err: any) {
      setError(err.message || 'Failed to load plans');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadPlans();
  }, []);

  const convertFormVersionToApi = (v: FormPlanVersion): Omit<PlanVersion, 'createdAt' | 'createdBy'> => ({
    version: v.version,
    priceMinor: v.priceMinor,
    billingCycleDays: v.billingCycleDays,
    features: v.features,
    effectiveFrom: new Date(v.effectiveFrom).getTime(),
    deprecatedAt: v.deprecatedAt ? new Date(v.deprecatedAt).getTime() : undefined
  });

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const versions = createForm.versions.map(convertFormVersionToApi);
      const formData = {
        id: createForm.id,
        name: createForm.name,
        description: createForm.description,
        currency: createForm.currency
      };
      await createPlan({
        ...formData,
        versions
      });
      setShowCreateModal(false);
      setCreateForm({ id: '', name: '', description: '', currency: 'INR', versions: [{ version: 1, priceMinor: 0, billingCycleDays: 30, features: [], effectiveFrom: new Date().toISOString().split('T')[0] }] });
      loadPlans();
    } catch (err: any) {
      setError(err.message || 'Failed to create plan');
    } finally {
      setSubmitting(false);
    }
  };

  const handleAddVersion = async (planId: string, versionData: Omit<FormPlanVersion, 'version'> & { version: number }) => {
    try {
      await addPlanVersion(planId, {
        version: versionData.version,
        priceMinor: versionData.priceMinor,
        billingCycleDays: versionData.billingCycleDays,
        features: versionData.features,
        effectiveFrom: new Date(versionData.effectiveFrom).toISOString(),
        deprecatedAt: versionData.deprecatedAt ? new Date(versionData.deprecatedAt).toISOString() : undefined
      });
      loadPlans();
    } catch (err: any) {
      setError(err.message || 'Failed to add version');
    }
  };

  const handleDeprecateVersion = async (planId: string, version: number, deprecated: boolean) => {
    try {
      await updatePlanVersion(planId, version, {
        deprecatedAt: deprecated ? new Date().toISOString() : null
      });
      loadPlans();
    } catch (err: any) {
      setError(err.message || 'Failed to update version');
    }
  };

  const addVersionField = () => {
    setCreateForm(prev => ({
      ...prev,
      versions: [...prev.versions, { 
        version: prev.versions.length + 1, 
        priceMinor: 0, 
        billingCycleDays: 30, 
        features: [], 
        effectiveFrom: new Date().toISOString().split('T')[0] 
      }]
    }));
  };

  const removeVersionField = (index: number) => {
    setCreateForm(prev => ({
      ...prev,
      versions: prev.versions.filter((_, i) => i !== index)
    }));
  };

  if (loading && plans.length === 0) {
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
          <h1 className="text-2xl font-bold text-gray-900">Plans</h1>
          <p className="text-gray-500">Manage subscription plans and pricing versions</p>
        </div>
        <button
          onClick={() => setShowCreateModal(true)}
          className="px-4 py-2 text-sm font-medium text-white bg-primary-600 rounded-lg hover:bg-primary-700 flex items-center gap-2"
        >
          <Plus className="w-4 h-4" />
          Create Plan
        </button>
      </div>

      {error && (
        <div className="bg-red-50 border border-red-200 rounded-lg p-4 flex items-center justify-between">
          <span className="text-red-700">{error}</span>
          <button onClick={() => setError('')} className="text-red-500 hover:text-red-700">✕</button>
        </div>
      )}

      {/* Plans List */}
      <div className="bg-white shadow rounded-lg divide-y divide-gray-200">
        {plans.length === 0 ? (
          <div className="p-12 text-center">
            <Tag className="w-12 h-12 text-gray-300 mx-auto mb-4" />
            <h3 className="text-lg font-medium text-gray-900 mb-2">No plans yet</h3>
            <p className="text-gray-500 mb-4">Create your first subscription plan</p>
            <button
              onClick={() => setShowCreateModal(true)}
              className="px-4 py-2 text-sm font-medium text-white bg-primary-600 rounded-lg hover:bg-primary-700"
            >
              Create Plan
            </button>
          </div>
        ) : (
          plans.map(plan => (
            <div key={plan.id} className="p-6">
              <div className="flex items-center justify-between">
                <div className="flex items-center">
                  <Tag className="w-8 h-8 text-primary-600 mr-3" />
                  <div>
                    <h3 className="text-lg font-semibold text-gray-900">{plan.name}</h3>
                    <p className="text-sm text-gray-500">{plan.description || 'No description'}</p>
                    <p className="text-xs text-gray-400">ID: {plan.id} • {plan.versions.length} version(s)</p>
                  </div>
                </div>
                <button
                  onClick={() => setExpandedPlan(expandedPlan === plan.id ? null : plan.id)}
                  className="p-2 text-gray-400 hover:text-gray-600 hover:bg-gray-100 rounded-lg"
                >
                  {expandedPlan === plan.id ? <ChevronUp className="w-5 h-5" /> : <ChevronDown className="w-5 h-5" />}
                </button>
              </div>

              {expandedPlan === plan.id && (
                <div className="mt-6 ml-11 border-l-2 border-gray-200 pl-6 space-y-4">
                  {plan.versions
                    .sort((a, b) => b.version - a.version)
                    .map(version => {
                      const isDeprecated = version.deprecatedAt && version.deprecatedAt < Date.now();
                      const isCurrent = !isDeprecated && version.effectiveFrom <= Date.now();
                      
                      return (
                        <div key={version.version} className="bg-gray-50 rounded-lg p-4">
                          <div className="flex items-center justify-between mb-3">
                            <div className="flex items-center gap-2">
                              <span className="px-2 py-1 text-xs font-medium bg-primary-100 text-primary-700 rounded">
                                v{version.version}
                              </span>
                              {isCurrent && (
                                <span className="px-2 py-1 text-xs font-medium bg-green-100 text-green-700 rounded">
                                  Current
                                </span>
                              )}
                              {isDeprecated && (
                                <span className="px-2 py-1 text-xs font-medium bg-gray-100 text-gray-700 rounded">
                                  Deprecated
                                </span>
                              )}
                            </div>
                            <button
                              onClick={() => handleDeprecateVersion(plan.id, version.version, !isDeprecated)}
                              className="text-sm text-primary-600 hover:text-primary-700"
                            >
                              {isDeprecated ? 'Undeprecate' : 'Deprecate'}
                            </button>
                          </div>
                          
                          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 text-sm">
                            <div>
                              <p className="text-gray-500">Price</p>
                              <p className="font-medium">{formatCurrency(version.priceMinor, plan.currency)}</p>
                            </div>
                            <div>
                              <p className="text-gray-500">Billing Cycle</p>
                              <p className="font-medium">{version.billingCycleDays} days</p>
                            </div>
                            <div>
                              <p className="text-gray-500">Effective From</p>
                              <p className="font-medium">{formatDate(version.effectiveFrom)}</p>
                            </div>
                          </div>
                          
                          {version.features.length > 0 && (
                            <div className="mt-3">
                              <p className="text-sm text-gray-500 mb-2">Features:</p>
                              <div className="flex flex-wrap gap-2">
                                {version.features.map((feature, i) => (
                                  <span key={i} className="px-2 py-1 text-xs bg-primary-50 text-primary-700 rounded">
                                    {feature}
                                  </span>
                                ))}
                              </div>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  
                  {/* Add Version Form */}
                  <div className="bg-gray-50 rounded-lg p-4">
                    <h4 className="font-medium text-gray-900 mb-3">Add New Version</h4>
                    <AddVersionForm planId={plan.id} onSubmit={handleAddVersion} />
                  </div>
                </div>
              )}
            </div>
          ))
        )}
      </div>

      {/* Create Plan Modal */}
      {showCreateModal && (
        <div className="fixed inset-0 z-50 overflow-y-auto">
          <div className="flex min-h-full items-center justify-center p-4">
            <div className="fixed inset-0 bg-gray-500 bg-opacity-75 transition-opacity" onClick={() => setShowCreateModal(false)} />
            <div className="relative w-full max-w-2xl bg-white rounded-lg shadow-xl p-6 max-h-[90vh] overflow-y-auto">
              <h3 className="text-lg font-medium text-gray-900 mb-4">Create Plan</h3>
              <form onSubmit={handleCreate} className="space-y-6">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Plan ID</label>
                  <input
                    type="text"
                    required
                    value={createForm.id}
                    onChange={(e) => setCreateForm(prev => ({ ...prev, id: e.target.value }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                    placeholder="basic, pro, enterprise"
                  />
                  <p className="mt-1 text-xs text-gray-500">Lowercase, alphanumeric, hyphens only</p>
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Plan Name</label>
                  <input
                    type="text"
                    required
                    value={createForm.name}
                    onChange={(e) => setCreateForm(prev => ({ ...prev, name: e.target.value }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                    placeholder="Basic Plan"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Description</label>
                  <textarea
                    value={createForm.description}
                    onChange={(e) => setCreateForm(prev => ({ ...prev, description: e.target.value }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                    rows={3}
                    placeholder="Plan description"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Currency</label>
                  <select
                    value={createForm.currency}
                    onChange={(e) => setCreateForm(prev => ({ ...prev, currency: e.target.value }))}
                    className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                  >
                    <option value="INR">INR (₹)</option>
                    <option value="USD">USD ($)</option>
                    <option value="EUR">EUR (€)</option>
                  </select>
                </div>

                <div className="border-t border-gray-200 pt-4">
                  <h4 className="font-medium text-gray-900 mb-4">Plan Versions</h4>
                  {createForm.versions.map((version, index) => (
                    <div key={index} className="bg-gray-50 rounded-lg p-4 mb-4">
                      <div className="flex items-center justify-between mb-3">
                        <h5 className="font-medium">Version {version.version}</h5>
                        {createForm.versions.length > 1 && (
                          <button
                            type="button"
                            onClick={() => removeVersionField(index)}
                            className="text-red-500 hover:text-red-700 text-sm"
                          >
                            Remove
                          </button>
                        )}
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
                        <div>
                          <label className="block text-sm font-medium text-gray-700 mb-1">Price</label>
                          <input
                            type="number"
                            min="0"
                            step="1"
                            value={version.priceMinor}
                            onChange={(e) => {
                              const newVersions = [...createForm.versions];
                              newVersions[index] = { ...newVersions[index], priceMinor: parseInt(e.target.value) || 0 };
                              setCreateForm(prev => ({ ...prev, versions: newVersions }));
                            }}
                            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                            placeholder="0"
                          />
                        </div>
                        <div>
                          <label className="block text-sm font-medium text-gray-700 mb-1">Billing Cycle (days)</label>
                          <input
                            type="number"
                            min="1"
                            value={version.billingCycleDays}
                            onChange={(e) => {
                              const newVersions = [...createForm.versions];
                              newVersions[index] = { ...newVersions[index], billingCycleDays: parseInt(e.target.value) || 30 };
                              setCreateForm(prev => ({ ...prev, versions: newVersions }));
                            }}
                            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                            placeholder="30"
                          />
                        </div>
                        <div>
                          <label className="block text-sm font-medium text-gray-700 mb-1">Effective From</label>
                          <input
                            type="date"
                            value={version.effectiveFrom}
                            onChange={(e) => {
                              const newVersions = [...createForm.versions];
                              newVersions[index] = { ...newVersions[index], effectiveFrom: e.target.value };
                              setCreateForm(prev => ({ ...prev, versions: newVersions }));
                            }}
                            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                          />
                        </div>
                        <div>
                          <label className="block text-sm font-medium text-gray-700 mb-1">Features (comma separated)</label>
                          <input
                            type="text"
                            value={version.features.join(', ')}
                            onChange={(e) => {
                              const newVersions = [...createForm.versions];
                              const features = e.target.value.split(',').map(f => f.trim()).filter((f: string) => f);
                              newVersions[index] = { ...newVersions[index], features };
                              setCreateForm(prev => ({ ...prev, versions: newVersions }));
                            }}
                            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
                            placeholder="feature1, feature2"
                          />
                        </div>
                      </div>
                    </div>
                  ))}
                  <button
                    type="button"
                    onClick={addVersionField}
                    className="px-4 py-2 text-sm font-medium text-primary-600 bg-primary-50 rounded-lg hover:bg-primary-100 flex items-center gap-2"
                  >
                    <Plus className="w-4 h-4" />
                    Add Version
                  </button>
                </div>

                <div className="flex justify-end space-x-3 pt-4 border-t border-gray-200">
                  <button
                    type="button"
                    onClick={() => setShowCreateModal(false)}
                    className="px-4 py-2 text-sm font-medium text-gray-700 bg-white border border-gray-300 rounded-lg hover:bg-gray-50"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={submitting}
                    className="px-4 py-2 text-sm font-medium text-white bg-primary-600 rounded-lg hover:bg-primary-700 disabled:opacity-50"
                  >
                    {submitting ? 'Creating...' : 'Create Plan'}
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

function AddVersionForm({ planId, onSubmit }: { planId: string; onSubmit: (planId: string, data: FormPlanVersion & { version: number }) => Promise<void> }) {
  const [version, setVersion] = useState<FormPlanVersion & { version: number }>({
    version: 1,
    priceMinor: 0,
    billingCycleDays: 30,
    features: [],
    effectiveFrom: new Date().toISOString().split('T')[0],
  });
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await onSubmit(planId, version);
      setVersion({ ...version, version: version.version + 1, priceMinor: 0, features: [], effectiveFrom: new Date().toISOString().split('T')[0] });
    } catch (err: any) {
      alert(err.message || 'Failed to add version');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Version</label>
          <input
            type="number"
            min="1"
            value={version.version}
            onChange={(e) => setVersion(prev => ({ ...prev, version: parseInt(e.target.value) || 1 }))}
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
          />
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Price (minor units)</label>
          <input
            type="number"
            min="0"
            value={version.priceMinor}
            onChange={(e) => setVersion(prev => ({ ...prev, priceMinor: parseInt(e.target.value) || 0 }))}
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
          />
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Billing Cycle (days)</label>
          <input
            type="number"
            min="1"
            value={version.billingCycleDays}
            onChange={(e) => setVersion(prev => ({ ...prev, billingCycleDays: parseInt(e.target.value) || 30 }))}
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
          />
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Effective From</label>
          <input
            type="date"
            value={version.effectiveFrom}
            onChange={(e) => setVersion(prev => ({ ...prev, effectiveFrom: e.target.value }))}
            className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
          />
        </div>
      </div>
      <div>
        <label className="block text-sm font-medium text-gray-700 mb-1">Features (comma separated)</label>
        <input
          type="text"
          value={version.features.join(', ')}
          onChange={(e) => {
            const features = e.target.value.split(',').map(f => f.trim()).filter((f: string) => f);
            setVersion(prev => ({ ...prev, features }));
          }}
          className="w-full px-3 py-2 border border-gray-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-primary-500"
          placeholder="pos, inventory, reports"
        />
      </div>
      <button
        type="submit"
        disabled={submitting}
        className="px-4 py-2 text-sm font-medium text-white bg-primary-600 rounded-lg hover:bg-primary-700 disabled:opacity-50"
      >
        {submitting ? 'Adding...' : 'Add Version'}
      </button>
    </form>
  );
}