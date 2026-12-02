import { useState } from 'react';
import { usePlans } from '../data/useAdminData';
import { apiClient } from '../lib/api-client';
import { Badge, EmptyState, ErrorState, LoadingRows, SearchInput, Modal } from '../components/ui';
import { CapabilityGate } from '../components/CapabilityGate';
import type { PlanVersion } from '@pos-admin/shared';
import { CAPABILITIES } from '@pos-admin/shared';

export function PlanEditor(): React.JSX.Element {
  const [creating, setCreating] = useState(false);
  const [versioning, setVersioning] = useState<string | null>(null);
  const [search, setSearch] = useState('');

  const plans = usePlans();

  const items = plans.data?.plans ?? [];
  let filteredItems = items;
  if (search) {
    const searchLower = search.toLowerCase();
    filteredItems = items.filter(p =>
      p.planId.toLowerCase().includes(searchLower) ||
      p.name.toLowerCase().includes(searchLower) ||
      p.description.toLowerCase().includes(searchLower)
    );
  }

  const handleCreatePlan = async (data: {
    planId: string;
    name: string;
    description: string;
    version: PlanVersion;
  }) => {
    try {
      await apiClient.createPlan(data);
      setCreating(false);
      plans.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to create plan');
    }
  };

  const handleCreateVersion = async (planId: string, data: PlanVersion) => {
    try {
      await apiClient.createPlanVersion(planId, data);
      setVersioning(null);
      plans.reload();
    } catch (error) {
      const err = error as Error;
      alert(err.message || 'Failed to create plan version');
    }
  };

  const defaultVersion: PlanVersion = {
    version: 1,
    capabilities: {},
    limits: { businessLimit: 1, deviceLimit: 1, userLimit: 1 },
    priceDisplay: '₹0',
    createdAt: new Date().toISOString(),
  };

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CATALOG</div>
          <h1>Plan Editor</h1>
          <p>Create subscription plans and manage their versions.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability={CAPABILITIES.PLAN_WRITE}>
            <button className="button button-primary" onClick={() => setCreating(true)}>
              ＋ Create plan
            </button>
          </CapabilityGate>
        </div>
      </div>

      {plans.error ? <ErrorState message={plans.error} onRetry={plans.reload} /> : null}

      <article className="panel list-panel">
        <div className="list-toolbar">
          <SearchInput value={search} onChange={setSearch} placeholder="Search plans by ID or name" />
        </div>

        <div className="table-wrap">
          {plans.loading ? (
            <LoadingRows count={5} />
          ) : plans.error ? (
            <ErrorState message={plans.error} onRetry={plans.reload} />
          ) : filteredItems.length ? (
            <table>
              <thead>
                <tr><th>PLAN ID</th><th>NAME</th><th>DESCRIPTION</th><th>CURRENT VERSION</th><th>CREATED</th><th>ACTIONS</th></tr>
              </thead>
              <tbody>
                {filteredItems.map((plan) => (
                  <tr key={plan.planId}>
                    <td><strong>{plan.planId}</strong></td>
                    <td>{plan.name}</td>
                    <td>{plan.description}</td>
                    <td><Badge value={String(plan.currentVersion)} /></td>
                    <td>{plan.createdAt}</td>
                    <td>
                      <CapabilityGate capability={CAPABILITIES.PLAN_WRITE}>
                        <button className="text-action" onClick={() => setVersioning(plan.planId)}>New version</button>
                      </CapabilityGate>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No plans found" message="Create a plan to get started." />
          )}
        </div>
      </article>

      {creating ? (
        <Modal title="Create plan" subtitle="Define a new subscription plan." onClose={() => setCreating(false)}
          footer={<>
            <button className="button button-secondary" onClick={() => setCreating(false)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const planId = (document.getElementById('create-plan-id') as HTMLInputElement).value;
              const name = (document.getElementById('create-plan-name') as HTMLInputElement).value;
              const description = (document.getElementById('create-plan-description') as HTMLInputElement).value;
              const versionNum = Number((document.getElementById('create-plan-version') as HTMLInputElement).value);
              const priceDisplay = (document.getElementById('create-plan-price') as HTMLInputElement).value;
              const businessLimit = Number((document.getElementById('create-plan-business-limit') as HTMLInputElement).value);
              const deviceLimit = Number((document.getElementById('create-plan-device-limit') as HTMLInputElement).value);
              const userLimit = Number((document.getElementById('create-plan-user-limit') as HTMLInputElement).value);
              if (!planId || !name || !description || !versionNum) { alert('Fill all required fields'); return; }
              void handleCreatePlan({
                planId,
                name,
                description,
                version: {
                  version: versionNum,
                  capabilities: {},
                  limits: { businessLimit, deviceLimit, userLimit },
                  priceDisplay,
                  createdAt: new Date().toISOString(),
                },
              });
            }}>Create</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Plan ID <b>*</b></label><input id="create-plan-id" /></div>
            <div className="form-field"><label>Name <b>*</b></label><input id="create-plan-name" /></div>
            <div className="form-field"><label>Description <b>*</b></label><input id="create-plan-description" /></div>
            <div className="form-field"><label>Version <b>*</b></label><input type="number" value={1} id="create-plan-version" /></div>
            <div className="form-field"><label>Price display</label><input value="₹0" id="create-plan-price" /></div>
            <div className="form-field"><label>Business limit</label><input type="number" value={1} id="create-plan-business-limit" /></div>
            <div className="form-field"><label>Device limit</label><input type="number" value={1} id="create-plan-device-limit" /></div>
            <div className="form-field"><label>User limit</label><input type="number" value={1} id="create-plan-user-limit" /></div>
          </div>
        </Modal>
      ) : null}

      {versioning ? (
        <Modal title="Create plan version" subtitle={`Adding a new version to ${versioning}`} onClose={() => setVersioning(null)}
          footer={<>
            <button className="button button-secondary" onClick={() => setVersioning(null)}>Cancel</button>
            <button className="button button-primary" onClick={() => {
              const versionNum = Number((document.getElementById(`version-number-${versioning}`) as HTMLInputElement).value);
              const priceDisplay = (document.getElementById(`version-price-${versioning}`) as HTMLInputElement).value;
              const businessLimit = Number((document.getElementById(`version-business-limit-${versioning}`) as HTMLInputElement).value);
              const deviceLimit = Number((document.getElementById(`version-device-limit-${versioning}`) as HTMLInputElement).value);
              const userLimit = Number((document.getElementById(`version-user-limit-${versioning}`) as HTMLInputElement).value);
              if (!versionNum) { alert('Enter version number'); return; }
              void handleCreateVersion(versioning, {
                version: versionNum,
                capabilities: {},
                limits: { businessLimit, deviceLimit, userLimit },
                priceDisplay,
                createdAt: new Date().toISOString(),
              });
            }}>Create version</button>
          </>}>
          <div className="form-grid">
            <div className="form-field"><label>Version number <b>*</b></label><input type="number" value={defaultVersion.version + 1} id={`version-number-${versioning}`} /></div>
            <div className="form-field"><label>Price display</label><input value="₹0" id={`version-price-${versioning}`} /></div>
            <div className="form-field"><label>Business limit</label><input type="number" value={1} id={`version-business-limit-${versioning}`} /></div>
            <div className="form-field"><label>Device limit</label><input type="number" value={1} id={`version-device-limit-${versioning}`} /></div>
            <div className="form-field"><label>User limit</label><input type="number" value={1} id={`version-user-limit-${versioning}`} /></div>
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
