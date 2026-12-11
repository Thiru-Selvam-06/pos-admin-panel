import { ReportAccessEditor } from '../components/ReportAccessEditor';
import { useMemo, useState } from 'react';
import { Plus, SlidersHorizontal, Zap } from 'lucide-react';
import {
  useBusinesses,
  useCreatePlan,
  useCreatePlanVersion,
  useDeletePlan,
  useDeprecatePlanVersion,
  useEntitlementCatalog,
  usePlans,
  usePublishPlanVersion,
  useRolloutPlanVersion,
  useUpdateEntitlementCatalog,
  useUpdatePlan,
  useUpdatePlanVersion,
} from '../data/useAdminData';
import type { DynamicPlan, PlanVersion } from '../types/api';
import { formatBusinessContact, formatBusinessName, formatDate, toPlanCode } from '../lib/format';
import { reportingTimeZone } from '../lib/firebase';
import { Badge, EmptyState, ErrorState, LoadingRows, Modal, Notice, SearchInput } from '../components/ui';
import {
  defaultScheduleWindow,
  formatScheduleDuration,
  ScheduleTimePicker,
  toLocalDateTimeInput,
  validateScheduleWindow,
} from '../components/ScheduleTimePicker';
import { CapabilityGate } from '../components/CapabilityGate';
import { notifyNotificationsUpdated } from '../components/NotificationBell';
import { useToast } from '../components/Toast';
import { useConfirm } from '../components/ConfirmDialog';

export function PlanEditor(): React.JSX.Element {
  const [search, setSearch] = useState('');
  const [creating, setCreating] = useState(false);
  const [editingPlan, setEditingPlan] = useState<DynamicPlan | null>(null);
  const [managingVersions, setManagingVersions] = useState<DynamicPlan | null>(null);
  const [editingVersion, setEditingVersion] = useState<{ plan: DynamicPlan; version: PlanVersion } | null>(null);
  const [creatingVersionFor, setCreatingVersionFor] = useState<DynamicPlan | null>(null);
  const [editingCatalog, setEditingCatalog] = useState(false);
  const [seedingDefaults, setSeedingDefaults] = useState(false);
  const [deletingPlan, setDeletingPlan] = useState<DynamicPlan | null>(null);
  const [reassignTarget, setReassignTarget] = useState<string>('FREE_TRIAL');

  // Create/Edit plan state
  const [planId, setPlanId] = useState('');
  const [planCodeEdited, setPlanCodeEdited] = useState(false);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [currency, setCurrency] = useState('INR');
  const [priceDisplay, setPriceDisplay] = useState('₹999');
  const [priceMinor, setPriceMinor] = useState('99900');
  const [billingCycleDays, setBillingCycleDays] = useState('30');
  const [businessLimit, setBusinessLimit] = useState('1');
  const [deviceLimit, setDeviceLimit] = useState('2');
  const [userLimit, setUserLimit] = useState('5');
  const [visibility, setVisibility] = useState<'PUBLIC' | 'EXCLUSIVE'>('PUBLIC');
  const [exclusiveBizIds, setExclusiveBizIds] = useState<string[]>([]);
  const [planStatus, setPlanStatus] = useState<'ACTIVE' | 'DEPRECATED'>('ACTIVE');
  const [useScheduleTime, setUseScheduleTime] = useState(false);
  const [scheduledStartLocal, setScheduledStartLocal] = useState('');
  const [scheduledEndLocal, setScheduledEndLocal] = useState('');
  const [selectedCaps, setSelectedCaps] = useState<Record<string, boolean | number | string>>({
    'pos.billing': true,
    'pos.offline': true,
  });

  // Version form state
  const [versionNum, setVersionNum] = useState('1');
  const [vPriceDisplay, setVPriceDisplay] = useState('₹999');
  const [vPriceMinor, setVPriceMinor] = useState('99900');
  const [vDays, setVDays] = useState('30');
  const [vBizLimit, setVBizLimit] = useState('1');
  const [vDeviceLimit, setVDeviceLimit] = useState('2');
  const [vUserLimit, setVUserLimit] = useState('5');
  const [vCaps, setVCaps] = useState<Record<string, boolean | number | string>>({});

  // Catalog add-capability state
  const [newCapKey, setNewCapKey] = useState('');
  const [newCapLabel, setNewCapLabel] = useState('');
  const [newCapGroup, setNewCapGroup] = useState('core');

  const plans = usePlans();
  const businesses = useBusinesses({ limit: 100 });
  const catalog = useEntitlementCatalog();

  const createPlan = useCreatePlan();
  const updatePlan = useUpdatePlan();
  const deletePlan = useDeletePlan();
  const createPlanVersion = useCreatePlanVersion();
  const updatePlanVersion = useUpdatePlanVersion();
  const publishPlanVersion = usePublishPlanVersion();
  const rolloutPlanVersion = useRolloutPlanVersion();
  const deprecatePlanVersion = useDeprecatePlanVersion();
  const updateCatalog = useUpdateEntitlementCatalog();
  const toast = useToast();
  const confirmAction = useConfirm();

  const bizItems = businesses.data?.items ?? [];
  const items = plans.data?.plans ?? [];
  const catalogGroups = Array.isArray(catalog.data?.groups) ? catalog.data.groups : [];

  const filteredItems = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return items;
    return items.filter(
      (p) =>
        (p.planId || '').toLowerCase().includes(q) ||
        (p.name || '').toLowerCase().includes(q) ||
        (p.description || '').toLowerCase().includes(q),
    );
  }, [items, search]);

  const buildDefaultCapsFromCatalog = (): Record<string, boolean | number | string> => {
    const caps: Record<string, boolean | number | string> = {};
    for (const g of catalogGroups) {
      for (const c of g.capabilities) {
        caps[c.key] = c.defaultValue;
      }
    }
    if (Object.keys(caps).length === 0) {
      caps['pos.billing'] = true;
      caps['pos.offline'] = true;
    }
    return caps;
  };

  const openCreateModal = () => {
    setPlanId('');
    setPlanCodeEdited(false);
    setName('');
    setDescription('');
    setCurrency('INR');
    setPriceDisplay('₹999');
    setPriceMinor('99900');
    setBillingCycleDays('30');
    setBusinessLimit('1');
    setDeviceLimit('2');
    setUserLimit('5');
    setVisibility('PUBLIC');
    setExclusiveBizIds([]);
    const defaults = defaultScheduleWindow(2);
    setUseScheduleTime(false);
    setScheduledStartLocal(defaults.startLocal);
    setScheduledEndLocal(defaults.endLocal);
    setSelectedCaps(buildDefaultCapsFromCatalog());
    setCreating(true);
  };

  const openEditPlanModal = (plan: DynamicPlan) => {
    setName(plan.name);
    setDescription(plan.description || '');
    setCurrency(plan.currency || 'INR');
    setPriceMinor(String(plan.priceMinor ?? 0));
    setBillingCycleDays(String(plan.billingCycleDays ?? 30));
    setVisibility(plan.visibility === 'EXCLUSIVE' ? 'EXCLUSIVE' : 'PUBLIC');
    setExclusiveBizIds(plan.exclusiveBusinessIds ?? []);
    setPlanStatus(plan.status);
    if (plan.scheduledStartAt && plan.scheduledEndAt) {
      setUseScheduleTime(true);
      setScheduledStartLocal(toLocalDateTimeInput(plan.scheduledStartAt));
      setScheduledEndLocal(toLocalDateTimeInput(plan.scheduledEndAt));
    } else {
      const defaults = defaultScheduleWindow(plan.durationMinutes || 2);
      setUseScheduleTime(false);
      setScheduledStartLocal(defaults.startLocal);
      setScheduledEndLocal(defaults.endLocal);
    }
    setEditingPlan(plan);
  };

  const openNewVersionModal = (plan: DynamicPlan) => {
    const cur = plan.versions?.find((v) => v.version === plan.currentVersion) || plan.versions?.[0];
    setVersionNum(String((plan.currentVersion || 1) + 1));
    setVPriceDisplay(cur?.priceDisplay || '₹999');
    setVPriceMinor(String(cur?.priceMinor ?? plan.priceMinor ?? 0));
    setVDays(String(cur?.billingCycleDays ?? plan.billingCycleDays ?? 30));
    setVBizLimit(String(cur?.limits?.businessLimit ?? 1));
    setVDeviceLimit(String(cur?.limits?.deviceLimit ?? 2));
    setVUserLimit(String(cur?.limits?.userLimit ?? 5));
    setVCaps({ ...buildDefaultCapsFromCatalog(), ...(cur?.capabilities || {}) });
    setCreatingVersionFor(plan);
  };

  const openEditVersionModal = (plan: DynamicPlan, version: PlanVersion) => {
    setVPriceDisplay(version.priceDisplay || '₹999');
    setVPriceMinor(String(version.priceMinor ?? plan.priceMinor ?? 0));
    setVDays(String(version.billingCycleDays ?? plan.billingCycleDays ?? 30));
    setVBizLimit(String(version.limits?.businessLimit ?? 1));
    setVDeviceLimit(String(version.limits?.deviceLimit ?? 2));
    setVUserLimit(String(version.limits?.userLimit ?? 5));
    setVCaps({ ...buildDefaultCapsFromCatalog(), ...(version.capabilities || {}) });
    setEditingVersion({ plan, version });
  };

  const toggleExclusiveBusiness = (id: string) => {
    setExclusiveBizIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id],
    );
  };

  const handleCreatePlan = async (e?: React.FormEvent) => {
    e?.preventDefault();
    const normalizedId = planId
      .trim()
      .toUpperCase()
      .replace(/[^A-Z0-9_-]+/g, '_')
      .replace(/^_+|_+$/g, '');
    if (normalizedId.length < 2 || !name.trim()) {
      toast.warning('Plan ID (at least 2 letters/numbers) and Name are required');
      return;
    }
    if (visibility === 'EXCLUSIVE' && exclusiveBizIds.length === 0) {
      toast.warning('Select at least one business for an Exclusive plan');
      return;
    }
    const scheduleCheck = validateScheduleWindow(useScheduleTime, scheduledStartLocal, scheduledEndLocal);
    if (!scheduleCheck.valid) {
      toast.warning(scheduleCheck.error || 'Invalid schedule start/end time');
      return;
    }
    try {
      await createPlan.mutate({
        planId: normalizedId,
        name: name.trim(),
        description: description.trim(),
        currency: currency.trim().toUpperCase() || 'INR',
        billingCycleDays: Number(billingCycleDays) || 30,
        priceMinor: Number(priceMinor) || 0,
        visibility,
        exclusiveBusinessIds: visibility === 'EXCLUSIVE' ? exclusiveBizIds : [],
        ...(scheduleCheck.startIso && scheduleCheck.endIso
          ? {
              scheduledStartAt: scheduleCheck.startIso,
              scheduledEndAt: scheduleCheck.endIso,
              durationMinutes: scheduleCheck.durationMinutes,
            }
          : {}),
        version: {
          version: 1,
          capabilities: selectedCaps,
          limits: {
            businessLimit: Number(businessLimit) || 1,
            deviceLimit: Number(deviceLimit) || 1,
            userLimit: Number(userLimit) || 1,
          },
          priceMinor: Number(priceMinor) || 0,
          priceDisplay: priceDisplay.trim() || '₹0',
          billingCycleDays: Number(billingCycleDays) || 30,
          createdAt: new Date().toISOString(),
        },
      });
      toast.success(`New plan "${name.trim()}" created and ready to assign!`);
      notifyNotificationsUpdated();
      setCreating(false);
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to create plan');
    }
  };

  const handleSavePlanEdit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!editingPlan) return;
    if (visibility === 'EXCLUSIVE' && exclusiveBizIds.length === 0) {
      toast.warning('Select at least one business for an Exclusive plan');
      return;
    }
    const scheduleCheck = validateScheduleWindow(useScheduleTime, scheduledStartLocal, scheduledEndLocal);
    if (!scheduleCheck.valid) {
      toast.warning(scheduleCheck.error || 'Invalid schedule start/end time');
      return;
    }
    try {
      await updatePlan.mutate(editingPlan.planId, {
        name: name.trim(),
        description: description.trim(),
        currency: currency.trim().toUpperCase() || 'INR',
        billingCycleDays: Number(billingCycleDays) || 30,
        priceMinor: Number(priceMinor) || 0,
        visibility,
        exclusiveBusinessIds: visibility === 'EXCLUSIVE' ? exclusiveBizIds : [],
        scheduledStartAt: useScheduleTime ? (scheduleCheck.startIso ?? null) : null,
        scheduledEndAt: useScheduleTime ? (scheduleCheck.endIso ?? null) : null,
        durationMinutes: useScheduleTime ? (scheduleCheck.durationMinutes ?? null) : null,
        status: planStatus,
      });
      toast.success('Plan updated');
      setEditingPlan(null);
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to update plan');
    }
  };

  const handleCreateVersion = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!creatingVersionFor) return;
    const num = Number(versionNum);
    if (!Number.isFinite(num) || num < 1) {
      toast.warning('Enter a valid version number');
      return;
    }
    try {
      const updated = await createPlanVersion.mutate(creatingVersionFor.planId, {
        version: num,
        capabilities: vCaps,
        limits: {
          businessLimit: Number(vBizLimit) || 1,
          deviceLimit: Number(vDeviceLimit) || 1,
          userLimit: Number(vUserLimit) || 1,
        },
        priceMinor: Number(vPriceMinor) || 0,
        priceDisplay: vPriceDisplay.trim() || '₹0',
        billingCycleDays: Number(vDays) || 30,
        createdAt: new Date().toISOString(),
      });
      toast.success(`Version v${num} created`);
      setCreatingVersionFor(null);
      if (managingVersions?.planId === updated.planId) {
        setManagingVersions(updated);
      }
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to create plan version');
    }
  };

  const handleSaveVersionEdit = async (e?: React.FormEvent) => {
    e?.preventDefault();
    if (!editingVersion) return;
    try {
      const updated = await updatePlanVersion.mutate(
        editingVersion.plan.planId,
        editingVersion.version.version,
        {
          capabilities: vCaps,
          limits: {
            businessLimit: Number(vBizLimit) || 1,
            deviceLimit: Number(vDeviceLimit) || 1,
            userLimit: Number(vUserLimit) || 1,
          },
          priceMinor: Number(vPriceMinor) || 0,
          priceDisplay: vPriceDisplay.trim() || '₹0',
          billingCycleDays: Number(vDays) || 30,
        },
      );
      toast.success(`Version v${editingVersion.version.version} updated`);
      setEditingVersion(null);
      if (managingVersions?.planId === updated.planId) {
        setManagingVersions(updated);
      }
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to update plan version');
    }
  };

  const handlePublish = async (id: string, version: number) => {
    try {
      const updated = await publishPlanVersion.mutate(id, version);
      toast.success(`Published ${id} v${version}`);
      notifyNotificationsUpdated();
      if (managingVersions?.planId === id) setManagingVersions(updated);
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to publish version');
    }
  };

  const handleSeedDefaultPlans = async () => {
    const presets = [
      {
        planId: 'MONTHLY',
        name: 'Monthly Plan',
        description: 'Standard 30-day POS subscription',
        billingCycleDays: 30,
        priceMinor: 99900,
        priceDisplay: '₹999',
        limits: { businessLimit: 1, deviceLimit: 2, userLimit: 5 },
      },
      {
        planId: 'QUARTERLY',
        name: 'Quarterly Plan',
        description: '90-day POS subscription with reporting',
        billingCycleDays: 90,
        priceMinor: 269900,
        priceDisplay: '₹2,699',
        limits: { businessLimit: 2, deviceLimit: 4, userLimit: 10 },
      },
      {
        planId: 'YEARLY',
        name: 'Yearly Plan',
        description: '365-day annual POS subscription',
        billingCycleDays: 365,
        priceMinor: 999900,
        priceDisplay: '₹9,999',
        limits: { businessLimit: 5, deviceLimit: 10, userLimit: 25 },
      },
    ];

    const missing = presets.filter((p) => !items.some((existing) => existing.planId === p.planId));
    if (missing.length === 0) {
      toast.info('Default plans (MONTHLY, QUARTERLY, YEARLY) are already set up.');
      return;
    }

    setSeedingDefaults(true);
    try {
      for (const preset of missing) {
        await createPlan.mutate({
          planId: preset.planId,
          name: preset.name,
          description: preset.description,
          currency: 'INR',
          billingCycleDays: preset.billingCycleDays,
          priceMinor: preset.priceMinor,
          visibility: 'PUBLIC',
          exclusiveBusinessIds: [],
          version: {
            version: 1,
            capabilities: { 'pos.billing': true, 'pos.offline': true, 'pos.reports': preset.planId !== 'MONTHLY' },
            limits: preset.limits,
            priceMinor: preset.priceMinor,
            priceDisplay: preset.priceDisplay,
            billingCycleDays: preset.billingCycleDays,
            createdAt: new Date().toISOString(),
          },
        });
      }
      toast.success(`Created ${missing.length} default plan(s) ready for assignment!`);
      notifyNotificationsUpdated();
      plans.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to create default plans');
    } finally {
      setSeedingDefaults(false);
    }
  };

  const handleRollout = async (id: string, version: number) => {
    const ok = await confirmAction({
      title: 'Roll out plan version',
      message: `Roll out ${id} v${version} to all existing businesses on ${id}?`,
      confirmLabel: 'Roll out',
    });
    if (!ok) return;
    try {
      const res = await rolloutPlanVersion.mutate(id, version);
      toast.success(`Rolled out v${version} to ${res.updatedCount} subscription(s)`);
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to roll out version');
    }
  };

  const handleDeprecate = async (id: string, version: number) => {
    const ok = await confirmAction({
      title: 'Deprecate plan version',
      message: `Deprecate ${id} v${version}? Existing businesses keep running until changed, but no new assignments will use this version.`,
      confirmLabel: 'Deprecate version',
      danger: true,
    });
    if (!ok) return;
    try {
      const updated = await deprecatePlanVersion.mutate(id, version);
      toast.success(`Deprecated ${id} v${version}`);
      if (managingVersions?.planId === id) setManagingVersions(updated);
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to deprecate version');
    }
  };

  const openDeletePlanModal = (plan: DynamicPlan) => {
    setReassignTarget('FREE_TRIAL');
    setDeletingPlan(plan);
  };

  const handleConfirmDeletePlan = async () => {
    if (!deletingPlan) return;
    const activeCount = deletingPlan.activeSubscriptionCount ?? 0;
    try {
      await deletePlan.mutate(
        deletingPlan.id || deletingPlan.planId,
        activeCount > 0 ? reassignTarget : undefined,
      );
      toast.success(`Plan "${deletingPlan.name}" deleted`);
      setDeletingPlan(null);
      notifyNotificationsUpdated();
      plans.reload();
    } catch (error) {
      toast.error(error instanceof Error ? error.message : 'Failed to delete plan');
    }
  };

  const handleAddCatalogCapability = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!catalog.data || !newCapKey.trim() || !newCapLabel.trim()) {
      toast.warning('Capability key and label are required');
      return;
    }
    const groups = catalog.data.groups.map((g) => {
      if (g.id !== newCapGroup) return g;
      if (g.capabilities.some((c) => c.key === newCapKey.trim())) return g;
      return {
        ...g,
        capabilities: [
          ...g.capabilities,
          {
            key: newCapKey.trim(),
            label: newCapLabel.trim(),
            type: 'boolean' as const,
            defaultValue: false,
          },
        ],
      };
    });
    try {
      await updateCatalog.mutate({
        version: catalog.data.version,
        groups,
      });
      toast.success('Entitlement catalog updated');
      setNewCapKey('');
      setNewCapLabel('');
      catalog.reload();
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'Failed to update catalog');
    }
  };

  const renderCapabilitySelector = (
    caps: Record<string, boolean | number | string>,
    setCaps: (next: Record<string, boolean | number | string>) => void,
  ) => (
    <div className="form-field full">
      <ReportAccessEditor plan={{}} values={caps} onChange={setCaps} />
      <label>Plan Capabilities (from Entitlement Catalog)</label>
      <div style={{ display: 'grid', gap: '0.75rem' }}>
        {catalogGroups.map((group) => (
          <div key={group.id} style={{ border: '1px solid var(--color-border)', borderRadius: '8px', padding: '0.75rem' }}>
            <strong style={{ fontSize: '0.8rem', display: 'block', marginBottom: '0.5rem' }}>{group.label}</strong>
            <div className="capability-grid">
              {group.capabilities.filter(cap => cap.key !== 'pos.reports' && !cap.key.startsWith('pos.reports.')).map((cap) => (
                <label key={cap.key} className="cap-label">
                  <input
                    type="checkbox"
                    checked={Boolean(caps[cap.key])}
                    onChange={(e) => setCaps({ ...caps, [cap.key]: e.target.checked })}
                  />
                  {cap.label} <small className="muted">({cap.key})</small>
                </label>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );

  const renderExclusiveBusinessPicker = () => (
    <>
      <div className="form-field full">
        <label htmlFor="plan-visibility">Plan Visibility</label>
        <select
          id="plan-visibility"
          value={visibility}
          onChange={(e) => setVisibility(e.target.value as 'PUBLIC' | 'EXCLUSIVE')}
        >
          <option value="PUBLIC">PUBLIC (Available to all businesses)</option>
          <option value="EXCLUSIVE">EXCLUSIVE (Restricted to selected businesses)</option>
        </select>
      </div>
      {visibility === 'EXCLUSIVE' ? (
        <div className="form-field full">
          <label>Eligible Businesses <b>*</b></label>
          <div style={{ maxHeight: '160px', overflowY: 'auto', border: '1px solid var(--color-border)', borderRadius: '8px', padding: '0.5rem', display: 'grid', gap: '0.35rem' }}>
            {bizItems.length > 0 ? (
              bizItems.map((b) => (
                <label key={b.id} className="cap-label">
                  <input
                    type="checkbox"
                    checked={exclusiveBizIds.includes(b.id)}
                    onChange={() => toggleExclusiveBusiness(b.id)}
                  />
                  <span>
                    {formatBusinessName(b)}
                    {formatBusinessContact(b) ? (
                      <>
                        {' '}
                        <small className="muted">({formatBusinessContact(b)})</small>
                      </>
                    ) : null}
                  </span>
                </label>
              ))
            ) : (
              <span className="muted">No businesses available yet.</span>
            )}
          </div>
        </div>
      ) : null}
    </>
  );

  return (
    <section className="page active">
      <div className="page-heading">
        <div>
          <div className="eyebrow">CATALOG</div>
          <h1>Plan Editor</h1>
          <p>Create, edit, publish, restrict (exclusive), and roll out dynamic subscription plans.</p>
        </div>
        <div className="heading-actions">
          <CapabilityGate capability="plan.write">
            <button
              className="button button-secondary"
              onClick={() => void handleSeedDefaultPlans()}
              disabled={seedingDefaults}
            >
              {seedingDefaults ? 'Setting up…' : <><Zap size={14} strokeWidth={2} /> Setup default plans</>}
            </button>
            <button className="button button-secondary" onClick={() => setEditingCatalog(true)}>
              <SlidersHorizontal size={14} strokeWidth={2} /> Capability catalog
            </button>
            <button className="button button-primary" onClick={openCreateModal}>
              <Plus size={14} strokeWidth={2.2} /> Create plan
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
                <tr>
                  <th>PLAN ID</th>
                  <th>NAME</th>
                  <th>VISIBILITY</th>
                  <th>CYCLE</th>
                  <th>VERSION</th>
                  <th>STATUS</th>
                  <th>CREATED</th>
                  <th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {filteredItems.map((plan) => (
                  <tr key={plan.planId}>
                    <td><strong>{plan.planId}</strong></td>
                    <td>
                      <div>{plan.name}</div>
                      {plan.description ? <small className="muted">{plan.description}</small> : null}
                    </td>
                    <td>
                      <Badge value={plan.visibility === 'EXCLUSIVE' ? 'EXCLUSIVE' : 'PUBLIC'} />
                      {plan.visibility === 'EXCLUSIVE' ? (
                        <div><small className="muted">{(plan.exclusiveBusinessIds || []).length} business(es)</small></div>
                      ) : null}
                    </td>
                    <td>
                      {plan.scheduledStartAt && plan.scheduledEndAt ? (
                        <div>
                          <strong>{formatScheduleDuration(plan.scheduledStartAt, plan.scheduledEndAt) || `${plan.billingCycleDays}d`}</strong>
                          <div>
                            <small className="muted">
                              {formatDate(new Date(plan.scheduledStartAt).getTime(), reportingTimeZone)} →{' '}
                              {formatDate(new Date(plan.scheduledEndAt).getTime(), reportingTimeZone)}
                            </small>
                          </div>
                        </div>
                      ) : plan.durationMinutes ? (
                        <strong>{plan.durationMinutes} min(s)</strong>
                      ) : (
                        `${plan.billingCycleDays}d`
                      )}
                    </td>
                    <td><Badge value={`v${plan.currentVersion}`} /></td>
                    <td><Badge value={plan.status || 'ACTIVE'} /></td>
                    <td>{formatDate(plan.createdAt ? new Date(plan.createdAt).getTime() : 0, reportingTimeZone)}</td>
                    <td>
                      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                        <CapabilityGate capability="plan.write">
                          <button className="text-action" onClick={() => openEditPlanModal(plan)}>
                            Edit plan
                          </button>
                          <button className="text-action" onClick={() => setManagingVersions(plan)}>
                            Versions ({plan.versions?.length ?? 0})
                          </button>
                          <button className="text-action" onClick={() => openNewVersionModal(plan)}>
                            <Plus size={12} strokeWidth={2.2} /> Version
                          </button>
                          <button
                            type="button"
                            className="text-action text-danger"
                            onClick={() => openDeletePlanModal(plan)}
                            disabled={deletePlan.loading}
                            title={
                              (plan.activeSubscriptionCount ?? 0) > 0
                                ? `Delete plan (${plan.activeSubscriptionCount} active business(es) will be reassigned)`
                                : 'Delete this plan'
                            }
                          >
                            Delete
                          </button>
                        </CapabilityGate>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <EmptyState title="No plans found" message="Create a dynamic plan to get started." />
          )}
        </div>
      </article>

      {creating ? (
        <Modal
          title="Create plan"
          subtitle="Define a dynamic or exclusive subscription plan."
          onClose={() => setCreating(false)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setCreating(false)}>Cancel</button>
              <button className="button button-primary" onClick={() => void handleCreatePlan()} disabled={createPlan.loading}>
                {createPlan.loading ? 'Creating…' : 'Create plan'}
              </button>
            </>
          }
        >
          <form onSubmit={(e) => void handleCreatePlan(e)} className="form-grid">
            <div className="form-field">
              <label htmlFor="plan-name">Plan Name <b>*</b></label>
              <input
                id="plan-name"
                value={name}
                onChange={(e) => {
                  const next = e.target.value;
                  setName(next);
                  if (!planCodeEdited) {
                    setPlanId(toPlanCode(next));
                  }
                }}
                placeholder="Enterprise VIP"
                required
              />
            </div>
            <div className="form-field">
              <label htmlFor="plan-id">Plan Code <b>*</b></label>
              <input
                id="plan-id"
                value={planId}
                onChange={(e) => {
                  setPlanCodeEdited(true);
                  setPlanId(e.target.value);
                }}
                placeholder="ENTERPRISE_VIP"
                required
              />
              <small className="muted">Auto-generated from Plan Name (letters, numbers, _)</small>
            </div>
            <div className="form-field full"><label htmlFor="plan-description">Description</label><input id="plan-description" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Custom multi-outlet tier" /></div>
            <div className="form-field"><label htmlFor="plan-currency">Currency</label><input id="plan-currency" value={currency} onChange={(e) => setCurrency(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="plan-price-display">Price display</label><input id="plan-price-display" value={priceDisplay} onChange={(e) => setPriceDisplay(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="plan-price-minor">Price (minor units)</label><input id="plan-price-minor" type="number" min="0" value={priceMinor} onChange={(e) => setPriceMinor(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="plan-cycle">Billing cycle (days)</label><input id="plan-cycle" type="number" min="1" value={billingCycleDays} onChange={(e) => setBillingCycleDays(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="plan-biz-limit">Business limit</label><input id="plan-biz-limit" type="number" min="1" value={businessLimit} onChange={(e) => setBusinessLimit(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="plan-device-limit">Device limit</label><input id="plan-device-limit" type="number" min="1" value={deviceLimit} onChange={(e) => setDeviceLimit(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="plan-user-limit">User limit</label><input id="plan-user-limit" type="number" min="1" value={userLimit} onChange={(e) => setUserLimit(e.target.value)} /></div>
            <ScheduleTimePicker
              enabled={useScheduleTime}
              startLocal={scheduledStartLocal}
              endLocal={scheduledEndLocal}
              onToggle={(next) => {
                if (next && (!scheduledStartLocal || !scheduledEndLocal)) {
                  const win = defaultScheduleWindow(2);
                  setScheduledStartLocal(win.startLocal);
                  setScheduledEndLocal(win.endLocal);
                }
                setUseScheduleTime(next);
              }}
              onChangeStart={setScheduledStartLocal}
              onChangeEnd={setScheduledEndLocal}
            />
            {renderExclusiveBusinessPicker()}
            {renderCapabilitySelector(selectedCaps, setSelectedCaps)}
          </form>
        </Modal>
      ) : null}

      {editingPlan ? (
        <Modal
          title={`Edit plan: ${editingPlan.planId}`}
          subtitle="Update plan metadata, status, or exclusivity"
          onClose={() => setEditingPlan(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setEditingPlan(null)}>Cancel</button>
              <button className="button button-primary" onClick={() => void handleSavePlanEdit()} disabled={updatePlan.loading}>
                {updatePlan.loading ? 'Saving…' : 'Save changes'}
              </button>
            </>
          }
        >
          <form onSubmit={(e) => void handleSavePlanEdit(e)} className="form-grid">
            <div className="form-field"><label htmlFor="edit-plan-name">Name <b>*</b></label><input id="edit-plan-name" value={name} onChange={(e) => setName(e.target.value)} required /></div>
            <div className="form-field"><label htmlFor="edit-plan-status">Status</label><select id="edit-plan-status" value={planStatus} onChange={(e) => setPlanStatus(e.target.value as 'ACTIVE' | 'DEPRECATED')}><option value="ACTIVE">ACTIVE</option><option value="DEPRECATED">DEPRECATED</option></select></div>
            <div className="form-field full"><label htmlFor="edit-plan-desc">Description</label><input id="edit-plan-desc" value={description} onChange={(e) => setDescription(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="edit-plan-cycle">Billing cycle (days)</label><input id="edit-plan-cycle" type="number" min="1" value={billingCycleDays} onChange={(e) => setBillingCycleDays(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="edit-plan-minor">Price (minor units)</label><input id="edit-plan-minor" type="number" min="0" value={priceMinor} onChange={(e) => setPriceMinor(e.target.value)} /></div>
            <ScheduleTimePicker
              enabled={useScheduleTime}
              startLocal={scheduledStartLocal}
              endLocal={scheduledEndLocal}
              onToggle={(next) => {
                if (next && (!scheduledStartLocal || !scheduledEndLocal)) {
                  const win = defaultScheduleWindow(2);
                  setScheduledStartLocal(win.startLocal);
                  setScheduledEndLocal(win.endLocal);
                }
                setUseScheduleTime(next);
              }}
              onChangeStart={setScheduledStartLocal}
              onChangeEnd={setScheduledEndLocal}
            />
            {renderExclusiveBusinessPicker()}
          </form>
        </Modal>
      ) : null}

      {managingVersions ? (
        <Modal
          title={`Versions: ${managingVersions.name}`}
          subtitle={managingVersions.planId}
          onClose={() => setManagingVersions(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => openNewVersionModal(managingVersions)}>
                <Plus size={14} strokeWidth={2.2} /> New version
              </button>
              <button className="button button-primary" onClick={() => setManagingVersions(null)}>Done</button>
            </>
          }
        >
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>VERSION</th>
                  <th>PRICE</th>
                  <th>LIMITS (B/D/U)</th>
                  <th>STATUS</th>
                  <th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {(managingVersions.versions || []).map((v) => (
                  <tr key={v.version}>
                    <td><strong>v{v.version}</strong> {v.version === managingVersions.currentVersion ? <Badge value="ACTIVE" /> : null}</td>
                    <td>{v.priceDisplay || '—'}</td>
                    <td>{v.limits?.businessLimit ?? 1} / {v.limits?.deviceLimit ?? 1} / {v.limits?.userLimit ?? 1}</td>
                    <td><Badge value={v.status || 'PUBLISHED'} /></td>
                    <td>
                      <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                        <button className="text-action" onClick={() => openEditVersionModal(managingVersions, v)}>Edit</button>
                        {v.status !== 'PUBLISHED' ? (
                          <button className="text-action text-success" onClick={() => void handlePublish(managingVersions.planId, v.version)}>Publish</button>
                        ) : null}
                        {v.status !== 'DEPRECATED' ? (
                          <>
                            <button className="text-action" onClick={() => void handleRollout(managingVersions.planId, v.version)}>Rollout</button>
                            <button className="text-action text-danger" onClick={() => void handleDeprecate(managingVersions.planId, v.version)}>Deprecate</button>
                          </>
                        ) : null}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Notice>
            <strong>Rollout</strong> updates all existing subscriptions on this plan to the selected version.
          </Notice>
        </Modal>
      ) : null}

      {creatingVersionFor ? (
        <Modal
          title="Create plan version"
          subtitle={`Adding new version to ${creatingVersionFor.planId}`}
          onClose={() => setCreatingVersionFor(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setCreatingVersionFor(null)}>Cancel</button>
              <button className="button button-primary" onClick={() => void handleCreateVersion()} disabled={createPlanVersion.loading}>
                {createPlanVersion.loading ? 'Creating…' : 'Create version'}
              </button>
            </>
          }
        >
          <form onSubmit={(e) => void handleCreateVersion(e)} className="form-grid">
            <div className="form-field"><label htmlFor="v-num">Version number <b>*</b></label><input id="v-num" type="number" min="1" value={versionNum} onChange={(e) => setVersionNum(e.target.value)} required /></div>
            <div className="form-field"><label htmlFor="v-price">Price display</label><input id="v-price" value={vPriceDisplay} onChange={(e) => setVPriceDisplay(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="v-minor">Price (minor units)</label><input id="v-minor" type="number" min="0" value={vPriceMinor} onChange={(e) => setVPriceMinor(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="v-days">Billing cycle (days)</label><input id="v-days" type="number" min="1" value={vDays} onChange={(e) => setVDays(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="v-biz">Business limit</label><input id="v-biz" type="number" min="1" value={vBizLimit} onChange={(e) => setVBizLimit(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="v-device">Device limit</label><input id="v-device" type="number" min="1" value={vDeviceLimit} onChange={(e) => setVDeviceLimit(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="v-user">User limit</label><input id="v-user" type="number" min="1" value={vUserLimit} onChange={(e) => setVUserLimit(e.target.value)} /></div>
            {renderCapabilitySelector(vCaps, setVCaps)}
          </form>
        </Modal>
      ) : null}

      {editingVersion ? (
        <Modal
          title={`Edit ${editingVersion.plan.planId} v${editingVersion.version.version}`}
          subtitle="Modify limits, pricing, and capabilities"
          onClose={() => setEditingVersion(null)}
          footer={
            <>
              <button className="button button-secondary" onClick={() => setEditingVersion(null)}>Cancel</button>
              <button className="button button-primary" onClick={() => void handleSaveVersionEdit()} disabled={updatePlanVersion.loading}>
                {updatePlanVersion.loading ? 'Saving…' : 'Save version'}
              </button>
            </>
          }
        >
          <form onSubmit={(e) => void handleSaveVersionEdit(e)} className="form-grid">
            <div className="form-field"><label htmlFor="ev-price">Price display</label><input id="ev-price" value={vPriceDisplay} onChange={(e) => setVPriceDisplay(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="ev-minor">Price (minor units)</label><input id="ev-minor" type="number" min="0" value={vPriceMinor} onChange={(e) => setVPriceMinor(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="ev-days">Billing cycle (days)</label><input id="ev-days" type="number" min="1" value={vDays} onChange={(e) => setVDays(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="ev-biz">Business limit</label><input id="ev-biz" type="number" min="1" value={vBizLimit} onChange={(e) => setVBizLimit(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="ev-device">Device limit</label><input id="ev-device" type="number" min="1" value={vDeviceLimit} onChange={(e) => setVDeviceLimit(e.target.value)} /></div>
            <div className="form-field"><label htmlFor="ev-user">User limit</label><input id="ev-user" type="number" min="1" value={vUserLimit} onChange={(e) => setVUserLimit(e.target.value)} /></div>
            {renderCapabilitySelector(vCaps, setVCaps)}
          </form>
        </Modal>
      ) : null}

      {editingCatalog ? (
        <Modal
          title="Entitlement Capability Catalog"
          subtitle="Catalog-driven capabilities available across plans"
          onClose={() => setEditingCatalog(false)}
          footer={<button className="button button-primary" onClick={() => setEditingCatalog(false)}>Close</button>}
        >
          <div style={{ display: 'grid', gap: '0.75rem', marginBottom: '1rem' }}>
            {catalogGroups.map((g) => (
              <div key={g.id} style={{ border: '1px solid var(--color-border)', borderRadius: '8px', padding: '0.75rem' }}>
                <strong>{g.label}</strong>
                <ul style={{ margin: '0.5rem 0 0 1.25rem' }}>
                  {g.capabilities.map((c) => (
                    <li key={c.key}>{c.label} (<code>{c.key}</code>)</li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
          <form onSubmit={(e) => void handleAddCatalogCapability(e)} className="form-grid">
            <div className="form-field">
              <label htmlFor="cat-key">New Capability Key</label>
              <input id="cat-key" value={newCapKey} onChange={(e) => setNewCapKey(e.target.value)} placeholder="pos.gstExport" />
            </div>
            <div className="form-field">
              <label htmlFor="cat-label">Label</label>
              <input id="cat-label" value={newCapLabel} onChange={(e) => setNewCapLabel(e.target.value)} placeholder="GST Export" />
            </div>
            <div className="form-field">
              <label htmlFor="cat-group">Group</label>
              <select id="cat-group" value={newCapGroup} onChange={(e) => setNewCapGroup(e.target.value)}>
                {catalogGroups.map((g) => <option key={g.id} value={g.id}>{g.label}</option>)}
              </select>
            </div>
            <div className="form-field" style={{ alignSelf: 'end' }}>
              <button type="submit" className="button button-secondary" disabled={updateCatalog.loading}>
                {updateCatalog.loading ? 'Adding…' : <><Plus size={14} strokeWidth={2.2} /> Add capability</>}
              </button>
            </div>
          </form>
        </Modal>
      ) : null}

      {deletingPlan ? (
        <Modal
          title="Delete plan"
          subtitle={`Confirm permanent removal of "${deletingPlan.name}" (${deletingPlan.planId})`}
          onClose={() => setDeletingPlan(null)}
          footer={
            <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => setDeletingPlan(null)}
                disabled={deletePlan.loading}
              >
                Cancel
              </button>
              <button
                type="button"
                className="button button-danger"
                onClick={() => void handleConfirmDeletePlan()}
                disabled={deletePlan.loading}
              >
                {deletePlan.loading
                  ? 'Deleting…'
                  : (deletingPlan.activeSubscriptionCount ?? 0) > 0
                  ? 'Reassign & delete plan'
                  : 'Confirm delete plan'}
              </button>
            </div>
          }
        >
          <div style={{ display: 'grid', gap: '1rem' }}>
            {(deletingPlan.activeSubscriptionCount ?? 0) > 0 ? (
              <>
                <Notice>
                  <strong>{deletingPlan.activeSubscriptionCount}</strong> business subscription(s) currently use{' '}
                  <strong>{deletingPlan.planId}</strong>. Choose where to move those businesses before deleting this plan.
                </Notice>
                <div className="form-field">
                  <label htmlFor="delete-plan-reassign">Move active subscriptions to</label>
                  <select
                    id="delete-plan-reassign"
                    value={reassignTarget}
                    onChange={(e) => setReassignTarget(e.target.value)}
                  >
                    <option value="FREE_TRIAL">Free Trial (unassign plan)</option>
                    {items
                      .filter((p) => p.planId !== deletingPlan.planId && p.status !== 'DEPRECATED')
                      .map((p) => (
                        <option key={p.planId} value={p.planId}>
                          {p.name} ({p.planId})
                        </option>
                      ))}
                  </select>
                </div>
              </>
            ) : (
              <p>
                Are you sure you want to permanently delete <strong>{deletingPlan.name}</strong> (
                <code>{deletingPlan.planId}</code>)? This cannot be undone.
              </p>
            )}
          </div>
        </Modal>
      ) : null}
    </section>
  );
}
