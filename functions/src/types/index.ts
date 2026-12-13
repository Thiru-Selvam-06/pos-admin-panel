import { Request } from 'express';

// ============================================================================
// Admin & Authentication
// ============================================================================

export interface AdminDoc {
  id: string;
  email: string;
  role: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
  capabilities: string[];
  status: 'ACTIVE' | 'DISABLED';
  isDefaultSuperAdmin?: boolean;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
  version: number;
}

export interface AuthenticatedRequest extends Request {
  admin?: AdminDoc;
  adminUid?: string;
}

// ============================================================================
// Business
// ============================================================================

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

export interface BroadcastNotificationDoc {
  kind?: 'REMINDER' | 'ALERT';
  id: string;
  title: string;
  message: string;
  imageUrl?: string | null;
  imageStoragePath?: string | null;
  priority: 'INFO' | 'WARNING' | 'URGENT';
  targetAudience: 'ALL' | 'TRIAL' | 'PAID';
  targetBusinessId?: string;
  targetBusinessName?: string;
  targetDeviceId?: string;
  targetDeviceName?: string;
  targetUid?: string;
  sendMode: 'IMMEDIATE' | 'SCHEDULED';
  scheduledFor: string;
  expiresAt?: string | null;
  displaySeconds?: number;
  showAsPopup: boolean;
  status: 'SENT' | 'SCHEDULED' | 'CANCELLED';
  createdAt: string;
  createdByUid: string;
  createdByEmail: string;
}

export interface BusinessDoc {
  id: string;
  name: string;
  displayName?: string;
  legalName?: string;
  phone?: string;
  ownerEmail: string;
  ownerUid?: string;
  accountId?: string;
  planTier?: string;
  accessOverrides?: BusinessAccessOverrides;
  lastClientSync?: {
    at: string;
    uid: string;
    email?: string;
    deviceId: string;
    appVersion: string;
    appVersionCode?: number;
    acknowledgedPlanId?: string | null;
    acknowledgedPolicyVersion?: string | null;
    acknowledgedPlanVersion?: number | null;
    acknowledgedState?: string | null;
    acknowledgedBusinessStatus?: string | null;
  };
  status: 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';
  trash?: { movedAt: string; purgeAfter: string; previousStatus: BusinessDoc['status']; purgingAt?: string };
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

// ============================================================================
// Account
// ============================================================================

export interface AccountDoc {
  id: string;
  businessId: string;
  email: string;
  firebaseUid?: string;
  status: 'PENDING' | 'ACTIVE' | 'DISABLED';
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface CreateAccountPayload {
  email: string;
  password: string;
}

export interface UpdateAccountPayload {
  email?: string;
}

// ============================================================================
// Subscription
// ============================================================================

export type SubscriptionStatus = 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN';

export interface SubscriptionDoc {
  id: string; // = businessId
  businessId: string;
  planId: string;
  planName?: string;
  planVersion: number;
  startsAt: string;
  expiresAt: string;
  trialEndsAt?: string;
  isUnassignedTrial?: boolean;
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

// ============================================================================
// Payment
// ============================================================================

export interface PaymentDoc {
  id: string;
  businessId: string;
  subscriptionId: string;
  amountMinor: number;
  currency: string;
  paidAt: string;
  recordedBy: string;
  planId?: string;
  planVersion?: number;
  extensionDays?: number;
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

// ============================================================================
// Plan
// ============================================================================

export interface PlanVersionDoc {
  version: number;
  capabilities: Record<string, boolean | number | string>;
  limits: {
    businessLimit: number;
    deviceLimit: number;
    userLimit: number;
  };
  priceMinor: number;
  priceDisplay: string;
  billingCycleDays: number;
  status: 'DRAFT' | 'PUBLISHED' | 'DEPRECATED';
  createdAt: string;
  publishedAt?: string;
  deprecatedAt?: string | null;
}

export interface PlanDoc {
  id: string;
  planId: string;
  name: string;
  description: string;
  currency: string;
  billingCycleDays: number;
  priceMinor: number;
  currentVersion: number;
  versions: PlanVersionDoc[];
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

// ============================================================================
// Offline Entitlement Ticket
// ============================================================================

export interface OfflineTicketPayload {
  businessId?: string;
  iss?: string;
  aud?: string;
  sub?: string;
  deviceId?: string;
  iat?: number;
  exp?: number;
  v: 1;
  kid: string;
  bid: string;
  planId: string;
  planVersion: number;
  state: SubscriptionStatus;
  capabilities: Record<string, boolean | number | string>;
  limits: Record<string, number>;
  issuedAt: string;
  validUntil: string;
  mustSyncBefore: string;
  freezeAt?: string | null;
  nonce: string;
}

export interface OfflineTicketResponse {
  policyVersion?: string;
  requiresReportPolicy?: boolean;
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

// ============================================================================
// Migration
// ============================================================================

export interface MigrationDoc {
  id: string;
  type: 'OWNER_TRANSFER';
  sourceBusinessId: string;
  targetOwnerEmail: string;
  reason: string;
  status: 'PENDING' | 'IN_PROGRESS' | 'COMPLETED' | 'FAILED';
  processedCount: number;
  totalCount: number;
  lastCheckpoint?: string;
  error?: string;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

// ============================================================================
// Audit Log
// ============================================================================

export interface AuditLogDoc {
  id: string;
  timestamp: string;
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType:
    | 'business'
    | 'account'
    | 'subscription'
    | 'payment'
    | 'admin'
    | 'plan'
    | 'ticket'
    | 'migration'
    | 'config';
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}

export interface BusinessErrorLogDoc {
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
  metadata?: Record<string, any>;
  resolved: boolean;
  resolvedBy?: string;
  resolvedAt?: string;
  resolutionNote?: string;
  createdAt: string;
}

export type AppRolloutMode = 'SILENT_CONFIG' | 'OPTIONAL' | 'FORCE';

export type AppRolloutAudience =
  | 'ALL'
  | 'TRIAL'
  | 'PAID'
  | 'SPECIFIC_BUSINESS'
  | 'SPECIFIC_DEVICE';

export interface ClientAppPolicyDoc {
  minSupportedAppVersion: string;
  minVersionCode?: number;
  latestAppVersion: string;
  forceUpdate: boolean;
  updateRequired?: boolean;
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

export interface AppReleaseDoc {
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

export interface AppRolloutRuleDoc {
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

export interface BusinessDeviceDoc {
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
  email?: string;
  appVersion?: string;
  lastSyncAt: string;
  status: 'ACTIVE' | 'REVOKED';
  revokedAt?: string;
  revokedBy?: string;
}

export type DeviceSupportAction = 'CHECK_CONNECTION' | 'REFRESH_ACCESS' | 'REGISTER_PUSH';
export type DeviceCheckStatus = 'PASSED' | 'FAILED' | 'SKIPPED';

export interface DeviceDiagnosticReport {
  referenceId: string;
  occurredAt: string;
  receivedAt: string;
  checks: { id: string; status: DeviceCheckStatus; detail?: string; httpStatus?: number }[];
}

export interface DeviceSupportCommand {
  id: string;
  action: DeviceSupportAction;
  status: 'PENDING' | 'APPLIED' | 'FAILED';
  requestedAt: string;
  expiresAt: string;
  completedAt?: string;
  detail?: string;
}

export interface DeviceSupportState {
  command?: DeviceSupportCommand;
  diagnostic?: DeviceDiagnosticReport;
  recentDiagnostics?: DeviceDiagnosticReport[];
}

export interface BusinessMemberDoc {
  uid: string;
  email?: string;
  phone?: string;
  displayName?: string;
  role: string;
  status: 'ACTIVE' | 'REVOKED';
  joinedAt?: string;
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

export interface BusinessDiagnosticsResult {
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

// ============================================================================
// API Responses
// ============================================================================

export interface ApiResponse<T = any> {
  success: boolean;
  data?: T;
  error?: string;
}

export interface ListResponse<T> {
  items: T[];
  hasMore: boolean;
  cursor?: string;
  total?: number;
}

export interface PaginationParams {
  limit?: number;
  cursor?: string;
}

export interface FilterParams {
  status?: string;
  [key: string]: any;
}
