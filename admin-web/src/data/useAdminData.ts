import { useCallback, useEffect, useRef, useState, type DependencyList } from 'react';
import {
  archiveBusiness,
  recoverBusiness,
  assignSubscription,
  changeSubscriptionPlan,
  clearNotifications,
  clearBusinessErrors,
  createAccount,
  createAdmin,
  createAppRelease,
  createBroadcast,
  createBusiness,
  createPlan,
  createPlanVersion,
  deactivateAppRollout,
  deleteAdmin,
  deleteAppRelease,
  deleteAuditLogs,
  deleteBroadcast,
  deleteBusinessError,
  deleteNotification,
  deletePlan,
  deleteSingleAuditLog,
  deprecatePlanVersion,
  disableAccount,
  enableAccount,
  exportData,
  forceLogoutBusiness,
  getAccount,
  getBusiness,
  getBusinessControls,
  getBusinessDiagnostics,
  getClientAppPolicy,
  getEntitlementCatalog,
  getHealthMetrics,
  getStats,
  getSubscription,
  listAdmins,
  listAppReleases,
  listAppRollouts,
  listAuditLogs,
  listBroadcasts,
  listBusinesses,
  listBusinessErrors,
  listNotifications,
  listPayments,
  listPlans,
  listSubscriptions,
  markAllNotificationsRead,
  markNotificationRead,
  publishPlanVersion,
  recordPayment,
  renewSubscription,
  resetAccountPassword,
  resolveBusinessError,
  resumeBusiness,
  resumeSubscription,
  reversePayment,
  revokeBusinessDevice,
  rolloutPlanVersion,
  searchSubscriptionByPhone,
  suspendBusiness,
  suspendSubscription,
  terminateBusiness,
  transferBusiness,
  triggerAppRollout,
  updateAccount,
  updateAdmin,
  updateBusiness,
  updateBusinessAccess,
  updateBusinessMemberStatus,
  updateClientAppPolicy,
  updateEntitlementCatalog,
  updatePlan,
  updatePlanVersion,
  type Account,
  type AdminDoc,
  type AdminNotification,
  type AppRelease,
  type AppRolloutAudience,
  type AppRolloutMode,
  type AppRolloutRule,
  type AssignSubscriptionPayload,
  type AuditLogsResponse,
  type BroadcastNotification,
  type Business,
  type BusinessControlsResponse,
  type BusinessDiagnosticsResponse,
  type ChangeSubscriptionPlanPayload,
  type ClientAppPolicy,
  type CreateAccountPayload,
  type CreateBroadcastPayload,
  type CreateBusinessPayload,
  type DynamicPlan,
  type EntitlementCatalog,
  type ExportResponse,
  type HealthMetrics,
  type PaginatedResponse,
  type Payment,
  type PlanVersion,
  type RecordPaymentPayload,
  type RenewSubscriptionPayload,
  type Stats,
  type Subscription,
  type TransferBusinessPayload,
  type UpdateAccountPayload,
  type UpdateBusinessAccessPayload,
  type UpdateBusinessPayload,
} from '../lib/api-client';

export type { AdminDoc };

export interface ApiCallState<T> {
  data: T | null;
  loading: boolean;
  error: string | null;
  reload: () => void;
}

function useApiCall<T>(
  fetchFn: () => Promise<T>,
  enabled = true,
  deps: DependencyList = [],
): ApiCallState<T> {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(enabled);
  const [error, setError] = useState<string | null>(null);
  const [revision, setRevision] = useState(0);
  const fetchFnRef = useRef(fetchFn);
  fetchFnRef.current = fetchFn;

  const reload = useCallback(() => setRevision((v) => v + 1), []);

  useEffect(() => {
    if (!enabled) {
      setLoading(false);
      return;
    }
    let active = true;
    setLoading(true);
    setError(null);

    const load = async (): Promise<void> => {
      try {
        const result = await fetchFnRef.current();
        if (active) setData(result);
      } catch (callError: unknown) {
        if (active) {
          setData(null);
          setError(callError instanceof Error ? callError.message : 'Unable to load data.');
        }
      } finally {
        if (active) setLoading(false);
      }
    };

    void load();
    return () => {
      active = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [enabled, revision, ...deps]);

  return { data, loading, error, reload };
}

// ==================== Stats & Health Metrics ====================

export function useStats(): ApiCallState<Stats> {
  return useApiCall(() => getStats());
}

export function useHealthMetrics(): ApiCallState<HealthMetrics> {
  return useApiCall(() => getHealthMetrics());
}

// ==================== Businesses ====================

export function useBusinesses(params?: {
  limit?: number;
  pageSize?: number;
  cursor?: string;
  status?: string;
}): ApiCallState<PaginatedResponse<Business>> {
  const limit = params?.limit ?? params?.pageSize ?? 50;
  const cursor = params?.cursor;
  const status = params?.status;
  return useApiCall(
    () => listBusinesses({ limit, cursor, status }),
    true,
    [limit, cursor, status],
  );
}

export function useBusiness(businessId: string | null | undefined): ApiCallState<Business> {
  return useApiCall(
    async () => {
      if (!businessId) throw new Error('No businessId');
      return getBusiness(businessId);
    },
    !!businessId,
    [businessId],
  );
}

export function useCreateBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (data: CreateBusinessPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await createBusiness(data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to create business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useUpdateBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (id: string, data: UpdateBusinessPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await updateBusiness(id, data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to update business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useSuspendBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    setError(null);
    try {
      return await suspendBusiness(id);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to suspend business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useResumeBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    setError(null);
    try {
      return await resumeBusiness(id);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to resume business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useTransferBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (id: string, data: TransferBusinessPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await transferBusiness(id, data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to transfer business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

// ==================== Accounts ====================

export function useAccount(businessId: string | null | undefined): ApiCallState<Account | null> {
  return useApiCall(
    async () => {
      if (!businessId) return null;
      return getAccount(businessId);
    },
    !!businessId,
    [businessId],
  );
}

export function useCreateAccount() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, data: CreateAccountPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await createAccount(businessId, data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to create account';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useUpdateAccount() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, data: UpdateAccountPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await updateAccount(businessId, data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to update account';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useDisableAccount() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string) => {
    setLoading(true);
    setError(null);
    try {
      return await disableAccount(businessId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to disable account';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

// ==================== Subscriptions ====================

export function useSubscriptions(params?: {
  limit?: number;
  pageSize?: number;
  cursor?: string;
  status?: string;
}): ApiCallState<PaginatedResponse<Subscription>> {
  const limit = params?.limit ?? params?.pageSize ?? 50;
  const cursor = params?.cursor;
  const status = params?.status;
  return useApiCall(
    () => listSubscriptions({ limit, cursor, status }),
    true,
    [limit, cursor, status],
  );
}

export function useSubscription(
  businessId: string | null | undefined,
): ApiCallState<Subscription | null> {
  return useApiCall(
    async () => {
      if (!businessId) return null;
      return getSubscription(businessId);
    },
    !!businessId,
    [businessId],
  );
}

export function useAssignSubscription() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (data: AssignSubscriptionPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await assignSubscription(data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to assign subscription';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useSuspendSubscription() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string) => {
    setLoading(true);
    setError(null);
    try {
      return await suspendSubscription(businessId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to suspend subscription';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useResumeSubscription() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, extensionDays = 30) => {
    setLoading(true);
    setError(null);
    try {
      return await resumeSubscription(businessId, extensionDays);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to resume subscription';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useRenewSubscription() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, data: RenewSubscriptionPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await renewSubscription(businessId, data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to renew subscription';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useChangeSubscriptionPlan() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, data: ChangeSubscriptionPlanPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await changeSubscriptionPlan(businessId, data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to change subscription plan';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useSearchSubscriptionByPhone() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<Subscription | null>(null);

  const mutate = useCallback(async (phoneE164: string) => {
    setLoading(true);
    setError(null);
    try {
      const sub = await searchSubscriptionByPhone(phoneE164);
      setResult(sub);
      return sub;
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to search subscription';
      setError(msg);
      setResult(null);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error, result, setResult };
}

// ==================== Payments ====================

export function usePayments(params?: {
  businessId?: string;
  currency?: string;
  isReversal?: boolean;
  limit?: number;
  pageSize?: number;
  cursor?: string;
}): ApiCallState<PaginatedResponse<Payment>> {
  const limit = params?.limit ?? params?.pageSize ?? 50;
  const cursor = params?.cursor;
  const businessId = params?.businessId;
  const currency = params?.currency;
  const isReversal = params?.isReversal;
  return useApiCall(
    () => listPayments({ limit, cursor, businessId, currency, isReversal }),
    true,
    [limit, cursor, businessId, currency, isReversal],
  );
}

export function useRecordPayment() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (data: RecordPaymentPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await recordPayment(data);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to record payment';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useReversePayment() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (paymentId: string, reason: string) => {
    setLoading(true);
    setError(null);
    try {
      return await reversePayment(paymentId, reason);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to reverse payment';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

// ==================== Audit Logs ====================

export function useAuditLogs(params?: {
  limit?: number;
  pageSize?: number;
  cursor?: string;
  action?: string;
  actor?: string;
  resourceType?: string;
  resourceId?: string;
}): ApiCallState<AuditLogsResponse> {
  const limit = params?.limit ?? params?.pageSize ?? 50;
  const cursor = params?.cursor;
  const action = params?.action;
  const actor = params?.actor;
  const resourceType = params?.resourceType;
  const resourceId = params?.resourceId;
  return useApiCall(
    () => listAuditLogs({ limit, cursor, action, actor, resourceType, resourceId }),
    true,
    [limit, cursor, action, actor, resourceType, resourceId],
  );
}

// ==================== Export ====================

export function useExportData() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (): Promise<ExportResponse> => {
    setLoading(true);
    setError(null);
    try {
      return await exportData();
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to export data';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

// ==================== Admins & Plans (Legacy) ====================

export function useAdmins(): ApiCallState<{ admins: AdminDoc[]; nextCursor?: string }> {
  return useApiCall(() => listAdmins());
}

export function useCreateAdmin() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(
    async (data: {
      uid?: string;
      email: string;
      password?: string;
      role: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
      capabilities?: string[];
    }) => {
      setLoading(true);
      setError(null);
      try {
        return await createAdmin(data);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Failed to create admin';
        setError(msg);
        throw err;
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  return { mutate, loading, error };
}

export function useUpdateAdmin() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(
    async (
      uid: string,
      data: {
        version: number;
        role?: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
        capabilities?: string[];
        status?: 'ACTIVE' | 'DISABLED';
      },
    ) => {
      setLoading(true);
      setError(null);
      try {
        await updateAdmin(uid, data);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Failed to update admin';
        setError(msg);
        throw err;
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  return { mutate, loading, error };
}

export function useDeleteAdmin() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (uid: string) => {
    setLoading(true);
    setError(null);
    try {
      await deleteAdmin(uid);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to delete admin';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function usePlans(): ApiCallState<{ plans: DynamicPlan[] }> {
  return useApiCall(() => listPlans());
}

export function useCreatePlan() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(
    async (data: {
      planId: string;
      name: string;
      description: string;
      currency?: string;
      billingCycleDays?: number;
      priceMinor?: number;
      visibility?: 'PUBLIC' | 'EXCLUSIVE';
      exclusiveBusinessIds?: string[];
      scheduledStartAt?: string | null;
      scheduledEndAt?: string | null;
      durationMinutes?: number | null;
      version: PlanVersion;
    }) => {
      setLoading(true);
      setError(null);
      try {
        return await createPlan(data);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Failed to create plan';
        setError(msg);
        throw err;
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  return { mutate, loading, error };
}

export function useUpdatePlan() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(
    async (
      planId: string,
      data: {
        name?: string;
        description?: string;
        currency?: string;
        billingCycleDays?: number;
        priceMinor?: number;
        visibility?: 'PUBLIC' | 'EXCLUSIVE';
        exclusiveBusinessIds?: string[];
        scheduledStartAt?: string | null;
        scheduledEndAt?: string | null;
        durationMinutes?: number | null;
        status?: 'ACTIVE' | 'DEPRECATED';
      },
    ) => {
      setLoading(true);
      setError(null);
      try {
        return await updatePlan(planId, data);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Failed to update plan';
        setError(msg);
        throw err;
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  return { mutate, loading, error };
}

export function useCreatePlanVersion() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (planId: string, version: PlanVersion) => {
    setLoading(true);
    setError(null);
    try {
      return await createPlanVersion(planId, version);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to create plan version';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useUpdatePlanVersion() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(
    async (planId: string, version: number, data: Partial<PlanVersion>) => {
      setLoading(true);
      setError(null);
      try {
        return await updatePlanVersion(planId, version, data);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Failed to update plan version';
        setError(msg);
        throw err;
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  return { mutate, loading, error };
}

export function usePublishPlanVersion() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (planId: string, version: number) => {
    setLoading(true);
    setError(null);
    try {
      return await publishPlanVersion(planId, version);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to publish plan version';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useRolloutPlanVersion() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (planId: string, version: number) => {
    setLoading(true);
    setError(null);
    try {
      return await rolloutPlanVersion(planId, version);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to roll out plan version';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useDeprecatePlanVersion() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (planId: string, version: number) => {
    setLoading(true);
    setError(null);
    try {
      return await deprecatePlanVersion(planId, version);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to deprecate plan version';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useEntitlementCatalog(): ApiCallState<EntitlementCatalog> {
  return useApiCall(() => getEntitlementCatalog());
}

export function useUpdateEntitlementCatalog() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (catalog: EntitlementCatalog) => {
    setLoading(true);
    setError(null);
    try {
      return await updateEntitlementCatalog(catalog);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to update entitlement catalog';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useDeletePlan() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (planId: string, reassignToPlanId?: string) => {
    setLoading(true);
    setError(null);
    try {
      await deletePlan(planId, reassignToPlanId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to delete plan';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useDeleteAuditLogs() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (before: string, limit = 100) => {
    setLoading(true);
    setError(null);
    try {
      return await deleteAuditLogs(before, limit);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to delete audit logs';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useDeleteSingleAuditLog() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    try {
      await deleteSingleAuditLog(id);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}


// ==================== Business Access Overrides & Broadcasts ====================

export function useUpdateBusinessAccess() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, payload: UpdateBusinessAccessPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await updateBusinessAccess(businessId, payload);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to update business access overrides';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useBroadcasts(limit = 50, enabled = true): ApiCallState<{ broadcasts: BroadcastNotification[] }> {
  return useApiCall(() => listBroadcasts(limit), enabled, [limit]);
}

export function useCreateBroadcast() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (payload: CreateBroadcastPayload) => {
    setLoading(true);
    setError(null);
    try {
      return await createBroadcast(payload);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to create notification';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useDeleteBroadcast() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    setError(null);
    try {
      await deleteBroadcast(id);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to delete notification';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}


export function useAdminNotifications(
  limit = 100,
  enabled = true,
): ApiCallState<{ notifications: AdminNotification[]; unreadCount: number }> {
  return useApiCall(() => listNotifications(limit), enabled, [limit]);
}

export function useMarkAdminNotificationRead() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    try {
      return await markNotificationRead(id);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useMarkAllAdminNotificationsRead() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async () => {
    setLoading(true);
    try {
      return await markAllNotificationsRead();
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useDeleteAdminNotification() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    try {
      await deleteNotification(id);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useClearAdminNotifications() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (readOnly = false) => {
    setLoading(true);
    try {
      return await clearNotifications(readOnly);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}


export function useBusinessErrors(
  params?: import('../types/api').BusinessErrorQuery,
  enabled = true,
): ApiCallState<import('../types/api').BusinessErrorPage> {
  return useApiCall(
    () => listBusinessErrors(params),
    enabled,
    [params?.businessId, params?.severity, params?.resolved, params?.limit, params?.cursor],
  );
}

export function useResolveBusinessError() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string, resolved = true, note?: string) => {
    setLoading(true);
    try {
      return await resolveBusinessError(id, resolved, note);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useDeleteBusinessError() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    try {
      await deleteBusinessError(id);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useClearBusinessErrors() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (businessId?: string) => {
    setLoading(true);
    try {
      return await clearBusinessErrors(businessId);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

// ==================== Account Recovery & Security Controls ====================

export function useEnableAccount() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string) => {
    setLoading(true);
    setError(null);
    try {
      return await enableAccount(businessId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to re-enable account';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useResetAccountPassword() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string) => {
    setLoading(true);
    setError(null);
    try {
      return await resetAccountPassword(businessId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to generate password reset link';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useArchiveBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string) => {
    setLoading(true);
    setError(null);
    try {
      return await archiveBusiness(businessId);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to archive business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useRecoverBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(
    async (
      businessId: string,
      action: 'trash' | 'restore' | 'unarchive' | 'restore-previous-owner',
    ) => {
      setLoading(true);
      setError(null);
      try {
        return await recoverBusiness(businessId, action);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Business recovery action failed';
        setError(msg);
        throw err;
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  return { mutate, loading, error };
}

export function useTerminateBusiness() {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const mutate = useCallback(async (businessId: string, options?: { force?: boolean }) => {
    setLoading(true);
    setError(null);
    try {
      return await terminateBusiness(businessId, options);
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Failed to remove & terminate business';
      setError(msg);
      throw err;
    } finally {
      setLoading(false);
    }
  }, []);

  return { mutate, loading, error };
}

export function useBusinessControls(
  businessId: string | null | undefined,
): ApiCallState<BusinessControlsResponse> {
  return useApiCall(
    async () => {
      if (!businessId) return { members: [], devices: [], forceReauthAt: null };
      return getBusinessControls(businessId);
    },
    Boolean(businessId),
    [businessId],
  );
}

export function useBusinessDiagnostics(
  businessId: string | null | undefined,
): ApiCallState<BusinessDiagnosticsResponse> {
  return useApiCall(
    async () => {
      if (!businessId) {
        throw new Error('Missing business ID');
      }
      return getBusinessDiagnostics(businessId);
    },
    Boolean(businessId),
    [businessId],
  );
}

export function useUpdateBusinessMemberStatus() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(
    async (businessId: string, uid: string, status: 'ACTIVE' | 'REVOKED') => {
      setLoading(true);
      try {
        return await updateBusinessMemberStatus(businessId, uid, status);
      } finally {
        setLoading(false);
      }
    },
    [],
  );
  return { mutate, loading };
}

export function useRevokeBusinessDevice() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (businessId: string, deviceId: string) => {
    setLoading(true);
    try {
      return await revokeBusinessDevice(businessId, deviceId);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useForceLogoutBusiness() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (businessId: string) => {
    setLoading(true);
    try {
      return await forceLogoutBusiness(businessId);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useClientAppPolicy(enabled = true): ApiCallState<ClientAppPolicy> {
  return useApiCall(() => getClientAppPolicy(), enabled, []);
}

export function useUpdateClientAppPolicy() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (payload: ClientAppPolicy) => {
    setLoading(true);
    try {
      return await updateClientAppPolicy(payload);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useAppReleases(enabled = true): ApiCallState<{ releases: AppRelease[] }> {
  return useApiCall(() => listAppReleases(), enabled, []);
}

export function useCreateAppRelease() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(
    async (payload: {
      versionName: string;
      versionCode?: number;
      releaseNotes?: string;
      downloadUrl?: string;
      remoteFlags?: Record<string, boolean | string | number>;
    }) => {
      setLoading(true);
      try {
        return await createAppRelease(payload);
      } finally {
        setLoading(false);
      }
    },
    [],
  );
  return { mutate, loading };
}

export function useDeleteAppRelease() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    try {
      return await deleteAppRelease(id);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}

export function useAppRollouts(enabled = true): ApiCallState<{ rollouts: AppRolloutRule[] }> {
  return useApiCall(() => listAppRollouts(), enabled, []);
}

export function useTriggerAppRollout() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(
    async (payload: {
      releaseId: string;
      mode: AppRolloutMode;
      targetAudience: AppRolloutAudience;
      targetBusinessId?: string;
      targetDeviceId?: string;
    }) => {
      setLoading(true);
      try {
        return await triggerAppRollout(payload);
      } finally {
        setLoading(false);
      }
    },
    [],
  );
  return { mutate, loading };
}

export function useDeactivateAppRollout() {
  const [loading, setLoading] = useState(false);
  const mutate = useCallback(async (id: string) => {
    setLoading(true);
    try {
      return await deactivateAppRollout(id);
    } finally {
      setLoading(false);
    }
  }, []);
  return { mutate, loading };
}
