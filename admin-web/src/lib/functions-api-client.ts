import { auth } from './firebase';
import type {
  Account,
  AdminNotification,
  AdminProfile,
  AppRelease,
  AppRolloutAudience,
  AppRolloutMode,
  AppRolloutRule,
  AssignSubscriptionPayload,
  AuditLogsResponse,
  BroadcastNotification,
  Business,
  BusinessControlsResponse,
  BusinessDevice,
  BusinessDiagnosticsResponse,
  BusinessErrorLog,
  BusinessErrorPage,
  BusinessErrorQuery,
  DeviceSupportAction,
  DeviceSupportState,
  BusinessMember,
  ChangeSubscriptionPlanPayload,
  ClientAppPolicy,
  CreateAccountPayload,
  CreateBroadcastPayload,
  CreateBusinessPayload,
  DynamicPlan,
  EntitlementCatalog,
  ExportResponse,
  HealthMetrics,
  OfflineTicket,
  PaginatedResponse,
  Payment,
  PhoneSearchResponse,
  PlanVersion,
  RecordPaymentPayload,
  RenewSubscriptionPayload,
  ReversePaymentPayload,
  StatsResponse,
  Subscription,
  TransferBusinessPayload,
  UpdateAccountPayload,
  UpdateBusinessAccessPayload,
  UpdateBusinessPayload,
} from '../types/api';

export const API_BASE_URL =
  import.meta.env.VITE_CF_API_URL ||
  'https://asia-south1-pos-development-7fa10.cloudfunctions.net/api';

export interface PosUserDirectoryEntry {
  uid: string;
  name?: string;
  email?: string;
  phone?: string;
  disabled: boolean;
  lastLogin?: string;
  activity: { action: string; at: string }[];
  businesses: {
    businessId: string; name: string; role: string; status: string;
    permissions: string[]; permissionsCustomized: boolean; assignedOutletIds: string[];
    outlets: { id: string; name: string }[];
    devices: { id: string; status: string; model?: string; lastSeenAt?: string; lastSyncAt?: string }[];
  }[];
}

export class ApiHttpError extends Error {
  constructor(
    public status: number,
    message: string,
    public rawError?: string,
  ) {
    super(message);
    this.name = 'ApiHttpError';
  }

  get isUnauthorized(): boolean {
    return this.status === 401;
  }

  get isForbidden(): boolean {
    return this.status === 403;
  }

  get isNotFound(): boolean {
    return this.status === 404;
  }

  get isServerError(): boolean {
    return this.status >= 500;
  }
}

type UnauthorizedHandler = () => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

async function getAuthToken(forceRefresh = false): Promise<string> {
  const user = auth.currentUser;
  if (!user) {
    throw new ApiHttpError(401, 'Not authenticated');
  }
  return user.getIdToken(forceRefresh);
}

function formatHttpError(status: number, serverMessage?: string): string {
  if (status === 401) {
    return serverMessage || 'Your session has expired. Please sign in again.';
  }
  if (status === 403) {
    return serverMessage ? `Permission denied: ${serverMessage}` : 'Permission denied.';
  }
  if (status === 404) {
    return serverMessage || 'Requested resource was not found.';
  }
  if (status >= 500) {
    return serverMessage ? `Server error: ${serverMessage}` : 'Server error. Please try again later.';
  }
  return serverMessage || `Request failed (HTTP ${status})`;
}

async function request<T>(
  endpoint: string,
  options: RequestInit & { skipAuth?: boolean } = {},
): Promise<T> {
  const { skipAuth = false, headers: customHeaders, ...fetchOptions } = options;

  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(customHeaders as Record<string, string> | undefined),
  };

  if (!skipAuth) {
    const token = await getAuthToken();
    headers.Authorization = `Bearer ${token}`;
  }

  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    ...fetchOptions,
    headers,
  });

  if (response.status === 204) {
    return undefined as T;
  }

  const payload = await response.json().catch(() => null) as {
    success?: boolean;
    data?: T;
    error?: string;
    message?: string;
  } | null;

  if (!response.ok) {
    const serverMessage = payload?.error || payload?.message;
    if (response.status === 401 && !skipAuth && unauthorizedHandler) {
      unauthorizedHandler();
    }
    throw new ApiHttpError(
      response.status,
      formatHttpError(response.status, serverMessage),
      serverMessage,
    );
  }

  if (payload && typeof payload === 'object' && 'data' in payload && payload.data !== undefined) {
    return payload.data;
  }

  return payload as T;
}

export function apiGet<T>(endpoint: string, skipAuth = false): Promise<T> {
  return request<T>(endpoint, { method: 'GET', skipAuth });
}

export function apiPost<T>(endpoint: string, body?: unknown): Promise<T> {
  return request<T>(endpoint, {
    method: 'POST',
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
}

export function apiPatch<T>(endpoint: string, body: unknown): Promise<T> {
  return request<T>(endpoint, {
    method: 'PATCH',
    body: JSON.stringify(body),
  });
}

export function apiPut<T>(endpoint: string, body: unknown): Promise<T> {
  return request<T>(endpoint, {
    method: 'PUT',
    body: JSON.stringify(body),
  });
}

export function apiDelete<T>(endpoint: string, body?: unknown): Promise<T> {
  return request<T>(endpoint, {
    method: 'DELETE',
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
}

function buildQuery(params: Record<string, string | number | boolean | undefined>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') {
      search.set(key, String(value));
    }
  }
  const qs = search.toString();
  return qs ? `?${qs}` : '';
}

export const functionsApiClient = {
  // Public & Health Metrics
  checkHealth(): Promise<{ status: string; timestamp: string }> {
    return apiGet('/health', true);
  },

  getHealthMetrics(): Promise<HealthMetrics> {
    return apiGet<HealthMetrics>('/health/metrics');
  },

  getStats(): Promise<StatsResponse> {
    return apiGet<StatsResponse>('/stats');
  },

  // Admin Profile
  getMe(): Promise<AdminProfile> {
    return apiGet<AdminProfile>('/me');
  },

  // Businesses
  listBusinesses(params?: {
    limit?: number;
    cursor?: string;
    status?: string;
  }): Promise<PaginatedResponse<Business>> {
    const qs = buildQuery({
      limit: params?.limit,
      cursor: params?.cursor,
      status: params?.status,
    });
    return apiGet<PaginatedResponse<Business>>(`/businesses${qs}`);
  },

  getBusiness(id: string): Promise<Business> {
    return apiGet<Business>(`/businesses/${encodeURIComponent(id)}`);
  },

  createBusiness(payload: CreateBusinessPayload): Promise<Business> {
    return apiPost<Business>('/businesses', payload);
  },

  updateBusiness(id: string, payload: UpdateBusinessPayload): Promise<Business> {
    return apiPatch<Business>(`/businesses/${encodeURIComponent(id)}`, payload);
  },

  suspendBusiness(id: string): Promise<Business> {
    return apiPost<Business>(`/businesses/${encodeURIComponent(id)}/suspend`, {});
  },

  resumeBusiness(id: string): Promise<Business> {
    return apiPost<Business>(`/businesses/${encodeURIComponent(id)}/resume`, {});
  },

  transferBusiness(id: string, payload: TransferBusinessPayload): Promise<Business> {
    return apiPost<Business>(`/businesses/${encodeURIComponent(id)}/transfer`, payload);
  },

  // Accounts
  async getAccount(businessId: string): Promise<Account | null> {
    try {
      return await apiGet<Account>(`/businesses/${encodeURIComponent(businessId)}/account`);
    } catch (err) {
      if (err instanceof ApiHttpError && err.isNotFound) {
        return null;
      }
      throw err;
    }
  },

  createAccount(businessId: string, payload: CreateAccountPayload): Promise<Account> {
    return apiPost<Account>(`/businesses/${encodeURIComponent(businessId)}/account`, payload);
  },

  updateAccount(businessId: string, payload: UpdateAccountPayload): Promise<Account> {
    return apiPatch<Account>(`/businesses/${encodeURIComponent(businessId)}/account`, payload);
  },

  disableAccount(businessId: string): Promise<Account> {
    return apiPost<Account>(`/businesses/${encodeURIComponent(businessId)}/account/disable`, {});
  },

  // Subscriptions
  listSubscriptions(params?: {
    limit?: number;
    cursor?: string;
    status?: string;
  }): Promise<PaginatedResponse<Subscription>> {
    const qs = buildQuery({
      limit: params?.limit,
      cursor: params?.cursor,
      status: params?.status,
    });
    return apiGet<PaginatedResponse<Subscription>>(`/subscriptions${qs}`);
  },

  async getSubscription(businessId: string): Promise<Subscription | null> {
    try {
      return await apiGet<Subscription>(`/subscriptions/${encodeURIComponent(businessId)}`);
    } catch (err) {
      if (err instanceof ApiHttpError && err.isNotFound) {
        return null;
      }
      throw err;
    }
  },

  assignSubscription(payload: AssignSubscriptionPayload): Promise<Subscription> {
    return apiPost<Subscription>('/subscriptions', payload);
  },

  suspendSubscription(businessId: string): Promise<Subscription> {
    return apiPost<Subscription>(`/subscriptions/${encodeURIComponent(businessId)}/suspend`, {});
  },

  resumeSubscription(businessId: string, extensionDays = 30): Promise<Subscription> {
    return apiPost<Subscription>(`/subscriptions/${encodeURIComponent(businessId)}/resume`, {
      extensionDays,
    });
  },

  renewSubscription(businessId: string, payload: RenewSubscriptionPayload): Promise<Subscription> {
    return apiPost<Subscription>(`/subscriptions/${encodeURIComponent(businessId)}/renew`, payload);
  },

  changeSubscriptionPlan(
    businessId: string,
    payload: ChangeSubscriptionPlanPayload,
  ): Promise<Subscription> {
    return apiPost<Subscription>(
      `/subscriptions/${encodeURIComponent(businessId)}/change-plan`,
      payload,
    );
  },

  async searchSubscriptionByPhone(phoneE164: string): Promise<PhoneSearchResponse | null> {
    try {
      return await apiGet<PhoneSearchResponse>(
        `/subscriptions/search/phone${buildQuery({ phoneE164 })}`,
      );
    } catch (err) {
      if (err instanceof ApiHttpError && err.isNotFound) {
        return null;
      }
      throw err;
    }
  },

  // Payments
  listPayments(params?: {
    limit?: number;
    cursor?: string;
    businessId?: string;
    currency?: string;
    isReversal?: boolean;
  }): Promise<PaginatedResponse<Payment>> {
    const qs = buildQuery({
      limit: params?.limit,
      cursor: params?.cursor,
      businessId: params?.businessId,
      currency: params?.currency,
      isReversal: params?.isReversal,
    });
    return apiGet<PaginatedResponse<Payment>>(`/payments${qs}`);
  },

  recordPayment(payload: RecordPaymentPayload): Promise<Payment> {
    return apiPost<Payment>('/payments', payload);
  },

  reversePayment(paymentId: string, payload: ReversePaymentPayload): Promise<Payment> {
    return apiPost<Payment>(`/payments/${encodeURIComponent(paymentId)}/reverse`, payload);
  },

  // Audit
  listAuditLogs(params?: {
    action?: string;
    actor?: string;
    resourceType?: string;
    resourceId?: string;
    limit?: number;
    cursor?: string;
  }): Promise<AuditLogsResponse> {
    const qs = buildQuery({
      action: params?.action,
      actor: params?.actor,
      resourceType: params?.resourceType,
      resourceId: params?.resourceId,
      limit: params?.limit,
      cursor: params?.cursor,
    });
    return apiGet<AuditLogsResponse>(`/audit${qs}`);
  },

  // Export
  exportData(): Promise<ExportResponse> {
    return apiGet<ExportResponse>('/export');
  },

  // Audit deletion (Super Admin only)
  deleteAuditLogs(before: string, limit = 100): Promise<{ deleted: number; hasMore: boolean }> {
    return apiDelete<{ deleted: number; hasMore: boolean }>('/audit', { before, limit });
  },

  deleteSingleAuditLog(id: string): Promise<void> {
    return apiDelete<void>(`/audit/${encodeURIComponent(id)}`);
  },

  // Admins
  listAdmins(): Promise<{ admins: AdminProfile[] }> {
    return apiGet<{ admins: AdminProfile[] }>('/admins');
  },

  createAdmin(payload: {
    uid?: string;
    email: string;
    password?: string;
    role: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
    capabilities?: string[];
  }): Promise<AdminProfile> {
    return apiPost<AdminProfile>('/admins', payload);
  },

  updateAdmin(
    uid: string,
    payload: {
      version?: number;
      role?: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
      capabilities?: string[];
      status?: 'ACTIVE' | 'DISABLED';
    },
  ): Promise<AdminProfile> {
    return apiPatch<AdminProfile>(`/admins/${encodeURIComponent(uid)}`, payload);
  },

  deleteAdmin(uid: string): Promise<void> {
    return apiDelete<void>(`/admins/${encodeURIComponent(uid)}`);
  },

  // Plans & Catalog
  listPlans(): Promise<{ plans: DynamicPlan[] }> {
    return apiGet<{ plans: DynamicPlan[] }>('/plans');
  },

  createPlan(payload: {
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
  }): Promise<DynamicPlan> {
    return apiPost<DynamicPlan>('/plans', payload);
  },

  updatePlan(
    planId: string,
    payload: {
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
  ): Promise<DynamicPlan> {
    return apiPatch<DynamicPlan>(`/plans/${encodeURIComponent(planId)}`, payload);
  },

  createPlanVersion(planId: string, version: PlanVersion): Promise<DynamicPlan> {
    return apiPost<DynamicPlan>(`/plans/${encodeURIComponent(planId)}/versions`, version);
  },

  updatePlanVersion(
    planId: string,
    versionNumber: number,
    payload: Partial<PlanVersion>,
  ): Promise<DynamicPlan> {
    return apiPut<DynamicPlan>(
      `/plans/${encodeURIComponent(planId)}/versions/${versionNumber}`,
      payload,
    );
  },

  publishPlanVersion(planId: string, version: number): Promise<DynamicPlan> {
    return apiPost<DynamicPlan>(
      `/plans/${encodeURIComponent(planId)}/versions/${version}/publish`,
      {},
    );
  },

  rolloutPlanVersion(planId: string, version: number): Promise<{ updatedCount: number }> {
    return apiPost<{ updatedCount: number }>(
      `/plans/${encodeURIComponent(planId)}/versions/${version}/rollout`,
      {},
    );
  },

  deprecatePlanVersion(planId: string, version: number): Promise<DynamicPlan> {
    return apiPatch<DynamicPlan>(`/plans/${encodeURIComponent(planId)}/versions/${version}`, {});
  },

  getEntitlementCatalog(): Promise<EntitlementCatalog> {
    return apiGet<EntitlementCatalog>('/config/catalog');
  },

  updateEntitlementCatalog(catalog: EntitlementCatalog): Promise<EntitlementCatalog> {
    return apiPut<EntitlementCatalog>('/config/catalog', catalog);
  },

  // Plan deletion
  deletePlan(planId: string, reassignToPlanId?: string): Promise<void> {
    const qs = reassignToPlanId ? buildQuery({ reassignToPlanId }) : '';
    return apiDelete<void>(`/plans/${encodeURIComponent(planId)}${qs}`);
  },

  // Offline POS Tickets
  issueTicket(businessId: string): Promise<OfflineTicket> {
    return apiPost<OfflineTicket>('/pos/ticket', { businessId });
  },

  // Admin Notifications
  listNotifications(limit = 30): Promise<{ notifications: AdminNotification[]; unreadCount: number }> {
    return apiGet<{ notifications: AdminNotification[]; unreadCount: number }>(
      `/notifications${buildQuery({ limit })}`,
    );
  },

  markNotificationRead(id: string): Promise<{ id: string; read: boolean }> {
    return apiPost<{ id: string; read: boolean }>(
      `/notifications/${encodeURIComponent(id)}/read`,
      {},
    );
  },

  markAllNotificationsRead(): Promise<{ updated: number }> {
    return apiPost<{ updated: number }>('/notifications/read-all', {});
  },

  deleteNotification(id: string): Promise<void> {
    return apiDelete<void>(`/notifications/${encodeURIComponent(id)}`);
  },

  clearNotifications(readOnly = false): Promise<{ deleted: number }> {
    return apiDelete<{ deleted: number }>(`/notifications${buildQuery({ readOnly })}`);
  },

  // Business Access Overrides
  updateBusinessAccess(id: string, data: UpdateBusinessAccessPayload): Promise<Business> {
    return apiPatch<Business>(`/businesses/${encodeURIComponent(id)}/access`, data);
  },

  // On-Demand Ephemeral Business Reports
  async downloadBusinessReport(
    businessId: string,
    type: 'full' | 'sales30d' = 'full',
    format: 'csv' | 'json' = 'csv',
  ): Promise<{ filename: string; contentType: string; blob: Blob }> {
    const token = await getAuthToken();
    const qs = buildQuery({ type, format });
    const response = await fetch(
      `${API_BASE_URL}/businesses/${encodeURIComponent(businessId)}/report${qs}`,
      {
        method: 'GET',
        headers: {
          Authorization: `Bearer ${token}`,
        },
      },
    );

    if (!response.ok) {
      const payload = await response.json().catch(() => null) as {
        error?: string;
        message?: string;
      } | null;
      const serverMessage = payload?.error || payload?.message;
      if (response.status === 401 && unauthorizedHandler) {
        unauthorizedHandler();
      }
      throw new ApiHttpError(
        response.status,
        formatHttpError(response.status, serverMessage),
        serverMessage,
      );
    }

    const disposition = response.headers.get('content-disposition') ?? '';
    const match = /filename="?([^"]+)"?/i.exec(disposition);
    const filename =
      match?.[1] || `report-${businessId}-${type}.${format}`;
    const contentType = response.headers.get('content-type') || 'application/octet-stream';
    const blob = await response.blob();
    return { filename, contentType, blob };
  },

  // User-Wide Broadcast Notifications
  listBroadcasts(limit = 50): Promise<{ broadcasts: BroadcastNotification[] }> {
    return apiGet<{ broadcasts: BroadcastNotification[] }>(
      `/broadcasts${buildQuery({ limit })}`,
    );
  },

  createBroadcast(data: CreateBroadcastPayload): Promise<BroadcastNotification> {
    return apiPost<BroadcastNotification>('/broadcasts', data);
  },

  deleteBroadcast(id: string): Promise<void> {
    return apiDelete<void>(`/broadcasts/${encodeURIComponent(id)}`);
  },

  // Business Error & Crash Telemetry
  listBusinessErrors(params?: BusinessErrorQuery): Promise<BusinessErrorPage> {
    return apiGet<BusinessErrorPage>(`/errors${buildQuery({ ...params })}`);
  },

  resolveBusinessError(id: string, resolved = true, resolutionNote?: string): Promise<BusinessErrorLog> {
    return apiPatch<BusinessErrorLog>(`/errors/${encodeURIComponent(id)}`, { resolved, resolutionNote });
  },

  deleteBusinessError(id: string): Promise<void> {
    return apiDelete<void>(`/errors/${encodeURIComponent(id)}`);
  },

  clearBusinessErrors(businessId?: string): Promise<{ deleted: number }> {
    return apiDelete<{ deleted: number }>(`/errors${buildQuery({ businessId })}`);
  },

  // Account Recovery & Business Security Controls
  enableAccount(businessId: string): Promise<Account> {
    return apiPost<Account>(`/businesses/${encodeURIComponent(businessId)}/account/enable`);
  },

  resetAccountPassword(businessId: string): Promise<{ email: string; resetLink: string }> {
    return apiPost<{ email: string; resetLink: string }>(
      `/businesses/${encodeURIComponent(businessId)}/account/reset-password`,
    );
  },

  archiveBusiness(businessId: string): Promise<Business> {
    return apiPost<Business>(`/businesses/${encodeURIComponent(businessId)}/archive`);
  },

  recoverBusiness(businessId: string, action: 'trash' | 'restore' | 'unarchive' | 'restore-previous-owner'): Promise<Business> {
    return apiPost<Business>(`/businesses/${encodeURIComponent(businessId)}/${action}`);
  },

  terminateBusiness(
    businessId: string,
    options?: { force?: boolean },
  ): Promise<{
    businessId: string;
    deletedMembers: number;
    deletedDevices: number;
    deletedPayments: number;
    deletedErrors: number;
    deletedAccount: boolean;
  }> {
    const query = options?.force ? '?force=true' : '';
    return apiDelete(`/businesses/${encodeURIComponent(businessId)}/purge${query}`);
  },

  getBusinessControls(businessId: string): Promise<BusinessControlsResponse> {
    return apiGet<BusinessControlsResponse>(`/businesses/${encodeURIComponent(businessId)}/controls`);
  },

  requestDeviceSupport(businessId: string, deviceId: string, action: DeviceSupportAction): Promise<DeviceSupportState['command']> {
    return apiPost(`/businesses/${encodeURIComponent(businessId)}/devices/${encodeURIComponent(deviceId)}/support`, { action });
  },

  getBusinessDiagnostics(businessId: string): Promise<BusinessDiagnosticsResponse> {
    return apiGet<BusinessDiagnosticsResponse>(
      `/businesses/${encodeURIComponent(businessId)}/diagnostics`,
    );
  },

  repairBusinessLinks(businessId: string): Promise<{
    businessId: string;
    ownerUid: string | null;
    syncedMembers: number;
    demotedExtraOwners: number;
    createdMainOutlet: boolean;
    linkedAccountCreated: boolean;
    diagnostics?: BusinessDiagnosticsResponse | null;
  }> {
    return apiPost(`/businesses/${encodeURIComponent(businessId)}/repair-links`, {});
  },

  sendBusinessSyncPush(businessId: string): Promise<{ businessId: string; pushedAt: string }> {
    return apiPost(`/businesses/${encodeURIComponent(businessId)}/sync-push`, {});
  },

  updateBusinessMemberStatus(
    businessId: string,
    uid: string,
    status: 'ACTIVE' | 'REVOKED',
  ): Promise<BusinessMember> {
    return apiPatch<BusinessMember>(
      `/businesses/${encodeURIComponent(businessId)}/members/${encodeURIComponent(uid)}`,
      { status },
    );
  },

  findPosUser(query: string): Promise<PosUserDirectoryEntry | null> {
    return apiGet('/users?q=' + encodeURIComponent(query));
  },

  updatePosUser(uid: string, action: 'block' | 'unblock' | 'logout') {
    return apiPatch('/users/' + encodeURIComponent(uid), { action });
  },

  savePosStaff(payload: {
    businessId: string;
    uid?: string;
    phone?: string;
    existingLookup?: string;
    role: string;
    assignedOutletIds: string[];
    permissionKeys?: string[];
  }) {
    return apiPost('/users/staff', payload);
  },

  getStaffOutlets(businessId: string) {
    return apiGet<{ name: string; outlets: { id: string; name: string }[] }>(`/users/staff/outlets/${encodeURIComponent(businessId)}`);
  },

  restorePosDevice(businessId: string, deviceId: string) {
    return apiPatch('/businesses/' + encodeURIComponent(businessId) + '/devices/' + encodeURIComponent(deviceId), {});
  },

  revokeBusinessDevice(businessId: string, deviceId: string): Promise<BusinessDevice> {
    return apiDelete<BusinessDevice>(
      `/businesses/${encodeURIComponent(businessId)}/devices/${encodeURIComponent(deviceId)}`,
    );
  },

  forceLogoutBusiness(
    businessId: string,
  ): Promise<{ revokedUidsCount: number; forceReauthAt: string }> {
    return apiPost<{ revokedUidsCount: number; forceReauthAt: string }>(
      `/businesses/${encodeURIComponent(businessId)}/force-logout`,
    );
  },

  getClientAppPolicy(): Promise<ClientAppPolicy> {
    return apiGet<ClientAppPolicy>('/config/app-policy');
  },

  updateClientAppPolicy(payload: ClientAppPolicy): Promise<ClientAppPolicy> {
    return apiPut<ClientAppPolicy>('/config/app-policy', payload);
  },

  listAppReleases(): Promise<{ releases: AppRelease[] }> {
    return apiGet<{ releases: AppRelease[] }>('/config/releases');
  },

  createAppRelease(payload: {
    versionName: string;
    versionCode?: number;
    releaseNotes?: string;
    downloadUrl?: string;
    remoteFlags?: Record<string, boolean | string | number>;
  }): Promise<AppRelease> {
    return apiPost<AppRelease>('/config/releases', payload);
  },

  deleteAppRelease(id: string): Promise<void> {
    return apiDelete<void>(`/config/releases/${encodeURIComponent(id)}`);
  },

  listAppRollouts(): Promise<{ rollouts: AppRolloutRule[] }> {
    return apiGet<{ rollouts: AppRolloutRule[] }>('/config/rollouts');
  },

  triggerAppRollout(payload: {
    releaseId: string;
    mode: AppRolloutMode;
    targetAudience: AppRolloutAudience;
    targetBusinessId?: string;
    targetDeviceId?: string;
  }): Promise<AppRolloutRule> {
    return apiPost<AppRolloutRule>('/config/rollouts/trigger', payload);
  },

  deactivateAppRollout(id: string): Promise<AppRolloutRule> {
    return apiPost<AppRolloutRule>(`/config/rollouts/${encodeURIComponent(id)}/deactivate`, {});
  },
};
