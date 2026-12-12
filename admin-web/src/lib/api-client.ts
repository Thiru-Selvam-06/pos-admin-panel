import {
  apiDelete,
  apiGet,
  apiPatch,
  apiPost,
  apiPut,
  ApiHttpError,
  functionsApiClient,
  setUnauthorizedHandler,
} from './functions-api-client';
import type {
  Account,
  AdminNotification,
  AdminProfile,
  AppRelease,
  AppRolloutAudience,
  AppRolloutMode,
  AppRolloutRule,
  AssignSubscriptionPayload,
  AuditLog,
  AuditLogsResponse,
  BroadcastNotification,
  Business,
  BusinessAccessOverrides,
  BusinessControlsResponse,
  BusinessDevice,
  BusinessDiagnosticsResponse,
  BusinessErrorLog,
  BusinessErrorPage,
  BusinessErrorQuery,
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
  PaymentMethod,
  PhoneSearchMatch,
  PhoneSearchResponse,
  PlanVersion,
  RecordPaymentPayload,
  RenewSubscriptionPayload,
  StatsResponse,
  Subscription,
  TransferBusinessPayload,
  UpdateAccountPayload,
  UpdateBusinessAccessPayload,
  UpdateBusinessPayload,
} from '../types/api';

export {
  apiDelete,
  apiGet,
  apiPatch,
  apiPost,
  apiPut,
  ApiHttpError,
  functionsApiClient,
  setUnauthorizedHandler,
};

export type AdminDoc = AdminProfile;
export type Plan = DynamicPlan;
export type Stats = StatsResponse;

export type {
  Account,
  AdminNotification,
  AdminProfile,
  AppRelease,
  AppRolloutAudience,
  AppRolloutMode,
  AppRolloutRule,
  AssignSubscriptionPayload,
  AuditLog,
  AuditLogsResponse,
  BroadcastNotification,
  Business,
  BusinessAccessOverrides,
  BusinessControlsResponse,
  BusinessDevice,
  BusinessDiagnosticsResponse,
  BusinessErrorLog,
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
  PaymentMethod,
  PhoneSearchMatch,
  PhoneSearchResponse,
  PlanVersion,
  RecordPaymentPayload,
  RenewSubscriptionPayload,
  StatsResponse,
  Subscription,
  TransferBusinessPayload,
  UpdateAccountPayload,
  UpdateBusinessAccessPayload,
  UpdateBusinessPayload,
};

// ==================== Session & Health ====================

export function checkHealth(): Promise<{ status: string; timestamp: string }> {
  return functionsApiClient.checkHealth();
}

export function getHealthMetrics(): Promise<HealthMetrics> {
  return functionsApiClient.getHealthMetrics();
}

export function getStats(): Promise<StatsResponse> {
  return functionsApiClient.getStats();
}

export function getMe(): Promise<AdminProfile> {
  return functionsApiClient.getMe();
}

// ==================== Businesses ====================

export function listBusinesses(params?: {
  limit?: number;
  pageSize?: number;
  cursor?: string;
  status?: string;
}): Promise<PaginatedResponse<Business>> {
  return functionsApiClient.listBusinesses({
    limit: params?.limit ?? params?.pageSize,
    cursor: params?.cursor,
    status: params?.status,
  });
}

export function getBusiness(id: string): Promise<Business> {
  return functionsApiClient.getBusiness(id);
}

export function createBusiness(data: CreateBusinessPayload): Promise<Business> {
  return functionsApiClient.createBusiness(data);
}

export function updateBusiness(id: string, data: UpdateBusinessPayload): Promise<Business> {
  return functionsApiClient.updateBusiness(id, data);
}

export function suspendBusiness(id: string): Promise<Business> {
  return functionsApiClient.suspendBusiness(id);
}

export function resumeBusiness(id: string): Promise<Business> {
  return functionsApiClient.resumeBusiness(id);
}

export function transferBusiness(id: string, data: TransferBusinessPayload): Promise<Business> {
  return functionsApiClient.transferBusiness(id, data);
}

// ==================== Accounts ====================

export function getAccount(businessId: string): Promise<Account | null> {
  return functionsApiClient.getAccount(businessId);
}

export function createAccount(businessId: string, data: CreateAccountPayload): Promise<Account> {
  return functionsApiClient.createAccount(businessId, data);
}

export function updateAccount(businessId: string, data: UpdateAccountPayload): Promise<Account> {
  return functionsApiClient.updateAccount(businessId, data);
}

export function disableAccount(businessId: string): Promise<Account> {
  return functionsApiClient.disableAccount(businessId);
}

// ==================== Subscriptions ====================

export function listSubscriptions(params?: {
  limit?: number;
  pageSize?: number;
  cursor?: string;
  status?: string;
}): Promise<PaginatedResponse<Subscription>> {
  return functionsApiClient.listSubscriptions({
    limit: params?.limit ?? params?.pageSize,
    cursor: params?.cursor,
    status: params?.status,
  });
}

export function getSubscription(businessId: string): Promise<Subscription | null> {
  return functionsApiClient.getSubscription(businessId);
}

export function assignSubscription(data: AssignSubscriptionPayload): Promise<Subscription> {
  return functionsApiClient.assignSubscription(data);
}

export function suspendSubscription(businessId: string): Promise<Subscription> {
  return functionsApiClient.suspendSubscription(businessId);
}

export function resumeSubscription(businessId: string, extensionDays = 30): Promise<Subscription> {
  return functionsApiClient.resumeSubscription(businessId, extensionDays);
}

export function renewSubscription(
  businessId: string,
  data: RenewSubscriptionPayload,
): Promise<Subscription> {
  return functionsApiClient.renewSubscription(businessId, data);
}

export function changeSubscriptionPlan(
  businessId: string,
  data: ChangeSubscriptionPlanPayload,
): Promise<Subscription> {
  return functionsApiClient.changeSubscriptionPlan(businessId, data);
}

export function searchSubscriptionByPhone(phoneE164: string): Promise<PhoneSearchResponse | null> {
  return functionsApiClient.searchSubscriptionByPhone(phoneE164);
}

// ==================== Payments ====================

export function listPayments(params?: {
  businessId?: string;
  currency?: string;
  isReversal?: boolean;
  limit?: number;
  pageSize?: number;
  cursor?: string;
}): Promise<PaginatedResponse<Payment>> {
  return functionsApiClient.listPayments({
    businessId: params?.businessId,
    currency: params?.currency,
    isReversal: params?.isReversal,
    limit: params?.limit ?? params?.pageSize,
    cursor: params?.cursor,
  });
}

export function recordPayment(data: RecordPaymentPayload): Promise<Payment> {
  return functionsApiClient.recordPayment(data);
}

export function reversePayment(paymentId: string, reason: string): Promise<Payment> {
  return functionsApiClient.reversePayment(paymentId, { reason });
}

// ==================== Audit ====================

export function listAuditLogs(params?: {
  limit?: number;
  pageSize?: number;
  cursor?: string;
  action?: string;
  actor?: string;
  resourceType?: string;
  resourceId?: string;
}): Promise<AuditLogsResponse> {
  return functionsApiClient.listAuditLogs({
    limit: params?.limit ?? params?.pageSize,
    cursor: params?.cursor,
    action: params?.action,
    actor: params?.actor,
    resourceType: params?.resourceType,
    resourceId: params?.resourceId,
  });
}

export function deleteAuditLogs(
  before: string,
  limit = 100,
): Promise<{ deleted: number; hasMore: boolean }> {
  return functionsApiClient.deleteAuditLogs(before, limit);
}

export function deleteSingleAuditLog(id: string): Promise<void> {
  return functionsApiClient.deleteSingleAuditLog(id);
}

// ==================== Export ====================

export function exportData(): Promise<ExportResponse> {
  return functionsApiClient.exportData();
}

// ==================== Admins ====================

export function listAdmins(): Promise<{ admins: AdminProfile[]; nextCursor?: string }> {
  return functionsApiClient.listAdmins();
}

export function createAdmin(data: {
  uid?: string;
  email: string;
  password?: string;
  role: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
  capabilities?: string[];
}): Promise<AdminProfile> {
  return functionsApiClient.createAdmin(data);
}

export function updateAdmin(
  uid: string,
  data: {
    version?: number;
    role?: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
    capabilities?: string[];
    status?: 'ACTIVE' | 'DISABLED';
  },
): Promise<AdminProfile> {
  return functionsApiClient.updateAdmin(uid, data);
}

export function deleteAdmin(uid: string): Promise<void> {
  return functionsApiClient.deleteAdmin(uid);
}

// ==================== Plans ====================

export function listPlans(): Promise<{ plans: DynamicPlan[] }> {
  return functionsApiClient.listPlans();
}

export function createPlan(data: {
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
  return functionsApiClient.createPlan(data);
}

export function updatePlan(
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
): Promise<DynamicPlan> {
  return functionsApiClient.updatePlan(planId, data);
}

export function createPlanVersion(planId: string, data: PlanVersion): Promise<DynamicPlan> {
  return functionsApiClient.createPlanVersion(planId, data);
}

export function updatePlanVersion(
  planId: string,
  version: number,
  data: Partial<PlanVersion>,
): Promise<DynamicPlan> {
  return functionsApiClient.updatePlanVersion(planId, version, data);
}

export function publishPlanVersion(planId: string, version: number): Promise<DynamicPlan> {
  return functionsApiClient.publishPlanVersion(planId, version);
}

export function rolloutPlanVersion(
  planId: string,
  version: number,
): Promise<{ updatedCount: number }> {
  return functionsApiClient.rolloutPlanVersion(planId, version);
}

export function deprecatePlanVersion(planId: string, version: number): Promise<DynamicPlan> {
  return functionsApiClient.deprecatePlanVersion(planId, version);
}

export function getEntitlementCatalog(): Promise<EntitlementCatalog> {
  return functionsApiClient.getEntitlementCatalog();
}

export function updateEntitlementCatalog(catalog: EntitlementCatalog): Promise<EntitlementCatalog> {
  return functionsApiClient.updateEntitlementCatalog(catalog);
}

export function deletePlan(planId: string, reassignToPlanId?: string): Promise<void> {
  return functionsApiClient.deletePlan(planId, reassignToPlanId);
}

// ==================== Offline POS Tickets ====================

export function issueTicket(businessId: string): Promise<OfflineTicket> {
  return functionsApiClient.issueTicket(businessId);
}

export function listNotifications(
  limit = 30,
): Promise<{ notifications: AdminNotification[]; unreadCount: number }> {
  return functionsApiClient.listNotifications(limit);
}

export function markNotificationRead(id: string): Promise<{ id: string; read: boolean }> {
  return functionsApiClient.markNotificationRead(id);
}

export function markAllNotificationsRead(): Promise<{ updated: number }> {
  return functionsApiClient.markAllNotificationsRead();
}

export function deleteNotification(id: string): Promise<void> {
  return functionsApiClient.deleteNotification(id);
}

export function clearNotifications(readOnly = false): Promise<{ deleted: number }> {
  return functionsApiClient.clearNotifications(readOnly);
}

export function updateBusinessAccess(
  id: string,
  data: UpdateBusinessAccessPayload,
): Promise<Business> {
  return functionsApiClient.updateBusinessAccess(id, data);
}

export function downloadBusinessReport(
  businessId: string,
  type: 'full' | 'sales30d' = 'full',
  format: 'csv' | 'json' = 'csv',
): Promise<{ filename: string; contentType: string; blob: Blob }> {
  return functionsApiClient.downloadBusinessReport(businessId, type, format);
}

export function listBroadcasts(
  limit = 50,
): Promise<{ broadcasts: BroadcastNotification[] }> {
  return functionsApiClient.listBroadcasts(limit);
}

export function createBroadcast(data: CreateBroadcastPayload): Promise<BroadcastNotification> {
  return functionsApiClient.createBroadcast(data);
}

export function deleteBroadcast(id: string): Promise<void> {
  return functionsApiClient.deleteBroadcast(id);
}

export function listBusinessErrors(params?: BusinessErrorQuery): Promise<BusinessErrorPage> {
  return functionsApiClient.listBusinessErrors(params);
}

export function resolveBusinessError(id: string, resolved = true, note?: string): Promise<BusinessErrorLog> {
  return functionsApiClient.resolveBusinessError(id, resolved, note);
}

export function deleteBusinessError(id: string): Promise<void> {
  return functionsApiClient.deleteBusinessError(id);
}

export function clearBusinessErrors(businessId?: string): Promise<{ deleted: number }> {
  return functionsApiClient.clearBusinessErrors(businessId);
}

export function enableAccount(businessId: string): Promise<Account> {
  return functionsApiClient.enableAccount(businessId);
}

export function resetAccountPassword(
  businessId: string,
): Promise<{ email: string; resetLink: string }> {
  return functionsApiClient.resetAccountPassword(businessId);
}

export function archiveBusiness(businessId: string): Promise<Business> {
  return functionsApiClient.archiveBusiness(businessId);
}

export function recoverBusiness(
  businessId: string,
  action: 'trash' | 'restore' | 'unarchive' | 'restore-previous-owner',
): Promise<Business> {
  return functionsApiClient.recoverBusiness(businessId, action);
}

export function terminateBusiness(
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
  return functionsApiClient.terminateBusiness(businessId, options);
}

export function getBusinessControls(businessId: string): Promise<BusinessControlsResponse> {
  return functionsApiClient.getBusinessControls(businessId);
}

export function getBusinessDiagnostics(
  businessId: string,
): Promise<BusinessDiagnosticsResponse> {
  return functionsApiClient.getBusinessDiagnostics(businessId);
}

export function repairBusinessLinks(businessId: string) {
  return functionsApiClient.repairBusinessLinks(businessId);
}

export function sendBusinessSyncPush(businessId: string) {
  return functionsApiClient.sendBusinessSyncPush(businessId);
}

export function updateBusinessMemberStatus(
  businessId: string,
  uid: string,
  status: 'ACTIVE' | 'REVOKED',
): Promise<BusinessMember> {
  return functionsApiClient.updateBusinessMemberStatus(businessId, uid, status);
}

export function revokeBusinessDevice(businessId: string, deviceId: string): Promise<BusinessDevice> {
  return functionsApiClient.revokeBusinessDevice(businessId, deviceId);
}

export function forceLogoutBusiness(
  businessId: string,
): Promise<{ revokedUidsCount: number; forceReauthAt: string }> {
  return functionsApiClient.forceLogoutBusiness(businessId);
}

export function getClientAppPolicy(): Promise<ClientAppPolicy> {
  return functionsApiClient.getClientAppPolicy();
}

export function updateClientAppPolicy(payload: ClientAppPolicy): Promise<ClientAppPolicy> {
  return functionsApiClient.updateClientAppPolicy(payload);
}

export function listAppReleases(): Promise<{ releases: AppRelease[] }> {
  return functionsApiClient.listAppReleases();
}

export function createAppRelease(payload: {
  versionName: string;
  versionCode?: number;
  releaseNotes?: string;
  downloadUrl?: string;
  remoteFlags?: Record<string, boolean | string | number>;
}): Promise<AppRelease> {
  return functionsApiClient.createAppRelease(payload);
}

export function deleteAppRelease(id: string): Promise<void> {
  return functionsApiClient.deleteAppRelease(id);
}

export function listAppRollouts(): Promise<{ rollouts: AppRolloutRule[] }> {
  return functionsApiClient.listAppRollouts();
}

export function triggerAppRollout(payload: {
  releaseId: string;
  mode: AppRolloutMode;
  targetAudience: AppRolloutAudience;
  targetBusinessId?: string;
  targetDeviceId?: string;
}): Promise<AppRolloutRule> {
  return functionsApiClient.triggerAppRollout(payload);
}

export function deactivateAppRollout(id: string): Promise<AppRolloutRule> {
  return functionsApiClient.deactivateAppRollout(id);
}

export class ApiClientError extends Error {
  constructor(
    public code: string,
    message: string,
    public statusCode: number,
    public details?: Record<string, unknown>,
  ) {
    super(message);
    this.name = 'ApiClientError';
  }
}

export const apiClient = {
  checkHealth,
  getHealthMetrics,
  getStats,
  getMe,
  listBusinesses,
  getBusiness,
  createBusiness,
  updateBusiness,
  suspendBusiness,
  resumeBusiness,
  transferBusiness,
  getAccount,
  createAccount,
  updateAccount,
  disableAccount,
  listSubscriptions,
  getSubscription,
  assignSubscription,
  suspendSubscription,
  resumeSubscription,
  renewSubscription,
  changeSubscriptionPlan,
  searchSubscriptionByPhone,
  listPayments,
  recordPayment,
  reversePayment,
  listAuditLogs,
  deleteAuditLogs,
  deleteSingleAuditLog,
  exportData,
  listAdmins,
  createAdmin,
  updateAdmin,
  deleteAdmin,
  listPlans,
  createPlan,
  updatePlan,
  deletePlan,
  createPlanVersion,
  updatePlanVersion,
  publishPlanVersion,
  rolloutPlanVersion,
  deprecatePlanVersion,
  getEntitlementCatalog,
  updateEntitlementCatalog,
  issueTicket,
  listNotifications,
  markNotificationRead,
  markAllNotificationsRead,
  deleteNotification,
  clearNotifications,
  updateBusinessAccess,
  downloadBusinessReport,
  listBroadcasts,
  createBroadcast,
  deleteBroadcast,
  listBusinessErrors,
  resolveBusinessError,
  deleteBusinessError,
  clearBusinessErrors,
  enableAccount,
  resetAccountPassword,
  archiveBusiness,
  recoverBusiness,
  terminateBusiness,
  getBusinessControls,
  getBusinessDiagnostics,
  repairBusinessLinks,
  sendBusinessSyncPush,
  updateBusinessMemberStatus,
  revokeBusinessDevice,
  forceLogoutBusiness,
  getClientAppPolicy,
  updateClientAppPolicy,
  listAppReleases,
  createAppRelease,
  deleteAppRelease,
  listAppRollouts,
  triggerAppRollout,
  deactivateAppRollout,
};
