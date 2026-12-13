export type AdminRole = 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
export type AdminStatus = 'ACTIVE' | 'DISABLED';

export interface AdminProfile {
  id: string;
  email: string;
  role: AdminRole;
  capabilities: string[];
  status: AdminStatus;
  isDefaultSuperAdmin?: boolean;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  version: number;
}

export type BusinessStatus = 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';

export interface BusinessAccessOverrides {
  capabilities?: Record<string, boolean>;
  limits?: {
    businessLimit?: number;
    deviceLimit?: number;
    userLimit?: number;
  };
  note?: string;
  expiresAt?: string;
  updatedAt?: string;
  updatedBy?: string;
}

export interface UpdateBusinessAccessPayload {
  expiresAt?: string;
  capabilities?: Record<string, boolean>;
  limits?: {
    businessLimit?: number;
    deviceLimit?: number;
    userLimit?: number;
  };
  note?: string;
}

export interface Business {
  id: string;
  name: string;
  displayName?: string;
  legalName?: string;
  phone?: string;
  ownerPhoneE164?: string;
  ownerEmail: string;
  ownerUid?: string;
  ownerUserId?: string;
  accountId?: string;
  planTier?: string;
  accessOverrides?: BusinessAccessOverrides;
  lastClientSync?: {
    at: string;
    uid: string;
    email?: string;
    deviceId: string;
    appVersion: string;
    acknowledgedPlanId?: string | null;
    acknowledgedPolicyVersion?: string | null;
    acknowledgedPlanVersion?: number | null;
    acknowledgedState?: string | null;
    acknowledgedBusinessStatus?: string | null;
  };
  status: BusinessStatus;
  trash?: { movedAt: string; purgeAfter: string; previousStatus: BusinessStatus; purgingAt?: string };
  previousOwner?: { uid: string; email?: string; transferredAt: string };
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface CreateBusinessPayload {
  name: string;
  ownerEmail: string;
}

export interface UpdateBusinessPayload {
  name?: string;
  ownerEmail?: string;
  phone?: string;
  ownerPhoneE164?: string;
}

export interface TransferBusinessPayload {
  newOwnerEmail: string;
}

export type AccountStatus = 'PENDING' | 'ACTIVE' | 'DISABLED';

export interface Account {
  id: string;
  businessId: string;
  email: string;
  firebaseUid?: string;
  status: AccountStatus;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface CreateAccountPayload {
  email: string;
  password: string;
}

export interface UpdateAccountPayload {
  email: string;
}

export type SubscriptionStatus = 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN';
export type PlanType = 'MONTHLY' | 'QUARTERLY' | 'YEARLY';

export interface Subscription {
  id: string;
  businessId: string;
  planId: string;
  planName?: string;
  planVersion: number;
  startsAt: string;
  expiresAt: string;
  trialEndsAt?: string;
  isUnassignedTrial?: boolean;
  status: SubscriptionStatus;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface AssignSubscriptionPayload {
  businessId: string;
  planId: string;
  planVersion: number;
  startsAt?: string;
  expiresAt: string;
  trialEndsAt?: string;
}

export interface ChangeSubscriptionPlanPayload {
  planId: string;
  planVersion: number;
  startsAt?: string;
  expiresAt?: string;
  extensionDays?: number;
  note?: string;
}

export interface RenewSubscriptionPayload {
  extensionDays: number;
  note?: string;
}

export type PaymentMethod = 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'OTHER';

export interface Payment {
  id: string;
  businessId: string;
  subscriptionId: string;
  amountMinor: number;
  currency: string;
  paidAt: string;
  recordedBy: string;
  note?: string;
  reversalOf?: string;
  isReversal: boolean;
  createdAt: string;
}

export interface RecordPaymentPayload {
  businessId: string;
  amountMinor: number;
  currency: string;
  paidAt?: string;
  planId?: string;
  planVersion?: number;
  extensionDays?: number;
  note?: string;
}

export interface ReversePaymentPayload {
  reason: string;
}

export type AuditResourceType =
  | 'business'
  | 'account'
  | 'subscription'
  | 'payment'
  | 'admin'
  | 'plan';

export interface AuditLog {
  id: string;
  timestamp: string;
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: AuditResourceType;
  resourceId: string;
  before?: unknown;
  after?: unknown;
  metadata?: Record<string, unknown>;
}

export interface PaginatedResponse<T> {
  items: T[];
  hasMore: boolean;
  cursor?: string;
  total?: number;
}

export interface AuditLogsResponse {
  logs: AuditLog[];
  hasMore: boolean;
  cursor?: string;
}

export interface ExportResponse {
  exportedAt: string;
  exportedBy?: string;
  collections: Record<string, unknown[]>;
  metadata: {
    totalCollections: number;
    totalDocuments: number;
  };
}

export interface PlanVersion {
  version: number;
  capabilities: Record<string, boolean | number | string>;
  limits: {
    businessLimit: number;
    deviceLimit: number;
    userLimit: number;
  };
  priceMinor?: number;
  priceDisplay: string;
  billingCycleDays?: number;
  status?: 'DRAFT' | 'PUBLISHED' | 'DEPRECATED';
  createdAt: string;
  publishedAt?: string;
  deprecatedAt?: string | null;
}

export interface DynamicPlan {
  id: string;
  planId: string;
  name: string;
  description: string;
  currency: string;
  billingCycleDays: number;
  priceMinor: number;
  currentVersion: number;
  versions: PlanVersion[];
  features: string[];
  visibility: 'PUBLIC' | 'EXCLUSIVE';
  exclusiveBusinessIds: string[];
  scheduledStartAt?: string | null;
  scheduledEndAt?: string | null;
  durationMinutes?: number | null;
  status: 'ACTIVE' | 'DEPRECATED';
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  activeSubscriptionCount?: number;
}

export interface EntitlementCatalogItem {
  key: string;
  label: string;
  type: 'boolean' | 'number' | 'string';
  defaultValue: boolean | number | string;
}

export interface EntitlementCatalogGroup {
  id: string;
  label: string;
  capabilities: EntitlementCatalogItem[];
}

export interface EntitlementCatalog {
  version: string;
  groups: EntitlementCatalogGroup[];
}

export interface OfflineTicket {
  ticket: string;
  expiresAt: string;
  mustSyncBefore: string;
  businessId: string;
  planId: string;
  planVersion: number;
  state: SubscriptionStatus;
  capabilities: Record<string, boolean | number | string>;
  limits: Record<string, number>;
}

export interface HealthMetrics {
  status: string;
  runtime: string;
  region: string;
  firestoreLatencyMs: number;
  memoryMb: number;
  counts: {
    businesses: number;
    subscriptions: number;
    payments: number;
    admins: number;
  };
  timestamp: string;
}

export interface StatsResponse {
  subscriptionCounts: {
    TRIAL: number;
    PAID: number;
    EXPIRING: number;
    FROZEN: number;
    total: number;
  };
  revenue: Record<string, number>;
  computedAt: string;
}

export interface AdminNotification {
  id: string;
  type: 'PLAN_CREATED' | 'PLAN_ASSIGNED' | 'PLAN_CHANGED' | 'PLAN_PUBLISHED' | 'PLAN_DELETED' | 'SYSTEM';
  title: string;
  message: string;
  link?: string;
  read: boolean;
  actorEmail: string;
  createdAt: string;
  metadata?: Record<string, unknown>;
}

export type BroadcastPriority = 'INFO' | 'WARNING' | 'URGENT';
export type BroadcastAudience = 'ALL' | 'TRIAL' | 'PAID';
export type BroadcastSendMode = 'IMMEDIATE' | 'SCHEDULED';
export type BroadcastStatus = 'SENT' | 'SCHEDULED' | 'CANCELLED';

export interface BroadcastNotification {
  kind?: 'REMINDER' | 'ALERT';
  id: string;
  title: string;
  message: string;
  imageUrl?: string | null;
  priority: BroadcastPriority;
  targetAudience: BroadcastAudience;
  targetBusinessId?: string;
  targetBusinessName?: string;
  targetDeviceId?: string;
  targetDeviceName?: string;
  sendMode: BroadcastSendMode;
  scheduledFor: string;
  expiresAt?: string;
  displaySeconds?: number;
  showAsPopup: boolean;
  status: BroadcastStatus;
  createdAt: string;
  createdByUid: string;
  createdByEmail: string;
}

export interface CreateBroadcastPayload {
  kind?: 'REMINDER' | 'ALERT';
  title: string;
  message: string;
  imageUrl?: string;
  priority: BroadcastPriority;
  targetAudience: BroadcastAudience;
  targetBusinessId?: string;
  targetDeviceId?: string;
  sendMode: BroadcastSendMode;
  scheduledFor?: string;
  expiresAt?: string;
  displaySeconds?: number;
  showAsPopup?: boolean;
}

export interface PhoneSearchMatch {
  business: Business;
  subscription: Subscription;
}

export interface PhoneSearchResponse extends Subscription {
  business?: Business;
  subscription?: Subscription;
  matches?: PhoneSearchMatch[];
}

export interface BusinessErrorLog {
  id: string;
  businessId: string;
  businessName?: string;
  deviceId?: string;
  appVersion?: string;
  model?: string;
  androidVersion?: string;
  manufacturer?: string;
  androidSdkInt?: number;
  appVersionCode?: number;
  occurredAt?: string;
  occurredAtMs?: number;
  firstSeenAt?: string;
  occurrences?: number;
  uid?: string;
  userEmail?: string;
  severity: 'WARN' | 'ERROR' | 'FATAL';
  code?: string;
  screen?: string;
  module?: string;
  clientEventId?: string;
  diagnosticsJson?: string;
  databaseSchemaVersion?: number;
  screenshotAttached?: boolean;
  screenshotKey?: string;
  screenshotUrl?: string;
  screenshotFilename?: string;
  screenshotSizeBytes?: number;
  message: string;
  stackTrace?: string;
  metadata?: Record<string, unknown>;
  resolved: boolean;
  resolvedBy?: string;
  resolvedAt?: string;
  resolutionNote?: string;
  createdAt: string;
}

export interface BusinessErrorQuery {
  businessId?: string;
  severity?: string;
  resolved?: string;
  limit?: number;
  cursor?: string;
}

export interface BusinessErrorPage {
  errors: BusinessErrorLog[];
  cursor?: string;
}

export interface BusinessMember {
  uid: string;
  email: string;
  displayName?: string;
  phone?: string;
  role: string;
  status: 'ACTIVE' | 'REVOKED' | string;
  joinedAt?: string;
  updatedAt?: string;
}

export interface BusinessDevice {
  model?: string;
  androidVersion?: string;
  manufacturer?: string;
  androidSdkInt?: number;
  appVersionCode?: number;
  support?: DeviceSupportState;
  lastSeenAt?: string;
  endpointActivity?: Record<string, string>;
  assignedName?: string;
  assignedPhone?: string;
  acknowledgedPolicyVersion?: string;
  deviceId: string;
  uid: string;
  email: string;
  appVersion: string;
  status: 'ACTIVE' | 'REVOKED';
  lastSyncAt?: string;
  revokedAt?: string;
  revokedBy?: string;
  updatedAt?: string;
}

export type DeviceSupportAction = 'CHECK_CONNECTION' | 'REFRESH_ACCESS' | 'REGISTER_PUSH';

export interface DeviceDiagnosticReport {
  referenceId: string;
  occurredAt: string;
  receivedAt: string;
  checks: { id: string; status: 'PASSED' | 'FAILED' | 'SKIPPED'; detail?: string; httpStatus?: number }[];
}

export interface DeviceSupportState {
  command?: {
    id: string;
    action: DeviceSupportAction;
    status: 'PENDING' | 'APPLIED' | 'FAILED';
    requestedAt: string;
    expiresAt: string;
    completedAt?: string;
    detail?: string;
  };
  diagnostic?: DeviceDiagnosticReport;
  recentDiagnostics?: DeviceDiagnosticReport[];
}

export interface BusinessControlsResponse {
  members: BusinessMember[];
  devices: BusinessDevice[];
  forceReauthAt?: string | null;
  reportPolicyVersion?: string;
}

export type AppRolloutMode = 'SILENT_CONFIG' | 'OPTIONAL' | 'FORCE';

export type AppRolloutAudience =
  | 'ALL'
  | 'TRIAL'
  | 'PAID'
  | 'SPECIFIC_BUSINESS'
  | 'SPECIFIC_DEVICE';

export interface ClientAppPolicy {
  minSupportedAppVersion: string;
  minVersionCode?: number;
  latestAppVersion: string;
  forceUpdate: boolean;
  maintenanceMode: boolean;
  maintenanceMessage: string;
  updateMode?: AppRolloutMode;
  rolloutId?: string;
  downloadUrl?: string;
  updateUrl?: string;
  releaseNotes?: string;
  remoteFlags?: Record<string, boolean | string | number>;
  updatedAt?: string;
  updatedBy?: string;
}

export type ClientAppPolicyUpdate = Omit<ClientAppPolicy, 'minVersionCode'> & { minVersionCode?: number | null };

export interface AppRelease {
  id: string;
  versionName: string;
  versionCode?: number;
  releaseNotes?: string;
  downloadUrl?: string;
  remoteFlags?: Record<string, boolean | string | number>;
  status: 'ACTIVE' | 'ARCHIVED';
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface AppRolloutRule {
  id: string;
  releaseId: string;
  versionName: string;
  versionCode?: number;
  mode: AppRolloutMode;
  targetAudience: AppRolloutAudience;
  targetBusinessId?: string;
  targetDeviceId?: string;
  downloadUrl?: string;
  releaseNotes?: string;
  remoteFlags?: Record<string, boolean | string | number>;
  active: boolean;
  pushedCount?: number;
  triggeredAt: string;
  triggeredBy: string;
  deactivatedAt?: string;
  deactivatedBy?: string;
}

export type DiagnosticCheckStatus = 'OK' | 'WARN' | 'BROKEN';
export type DiagnosticPillarKey = 'ADMIN_BACKEND' | 'CLOUD' | 'OPERATIONS';

export interface DiagnosticCheckItem {
  id: string;
  pillar: DiagnosticPillarKey;
  label: string;
  status: DiagnosticCheckStatus;
  detail: string;
  actionHint?: string;
}

export interface BusinessDiagnosticsResponse {
  businessId: string;
  checkedAt: string;
  overallStatus: 'HEALTHY' | 'DEGRADED' | 'DISCONNECTED';
  score: {
    passed: number;
    warned: number;
    broken: number;
    total: number;
  };
  pillars: {
    adminBackend: {
      status: 'CONNECTED' | 'DEGRADED' | 'DISCONNECTED';
      summary: string;
      lastSyncAt?: string;
      syncAgeHours: number | null;
      activeDevices: number;
      revokedDevices: number;
      forceReauthPending: boolean;
    };
    cloud: {
      status: 'CONNECTED' | 'DEGRADED' | 'DISCONNECTED';
      summary: string;
      hasPosAccount: boolean;
      accountStatus?: string;
      authUserExists: boolean;
      authDisabled: boolean;
      activeMembersCount: number;
      revokedMembersCount: number;
      ownerMembershipIndexed: boolean;
      hasValidPhoneE164: boolean;
    };
    operations: {
      status: 'HEALTHY' | 'DEGRADED' | 'BLOCKED';
      summary: string;
      businessStatus: string;
      subscriptionStatus: string;
      planName: string;
      hasAssignedPlan: boolean;
      unresolvedErrorCount: number;
      unresolvedFatalCount: number;
      policyBlocked: boolean;
    };
  };
  checks: DiagnosticCheckItem[];
  brokenConnections: DiagnosticCheckItem[];
  missingItems: DiagnosticCheckItem[];
}
