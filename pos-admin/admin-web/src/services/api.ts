import { getAuth } from 'firebase/auth';

const API_BASE = '/api/v1';

async function getAuthHeaders(): Promise<HeadersInit> {
  const auth = getAuth();
  const user = auth.currentUser;
  
  if (!user) {
    throw new Error('Not authenticated');
  }
  
  const token = await user.getIdToken();
  return {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${token}`
  };
}

async function apiRequest<T>(endpoint: string, options: RequestInit = {}): Promise<T> {
  const headers = await getAuthHeaders();
  
  const response = await fetch(`${API_BASE}${endpoint}`, {
    ...options,
    headers: {
      ...headers,
      ...options.headers
    }
  });
  
  const data = await response.json();
  
  if (!response.ok) {
    throw new Error(data.error || `API error: ${response.status}`);
  }
  
  return data.data;
}

// ============================================================================
// Auth & Identity
// ============================================================================

export interface AdminUser {
  id: string;
  email: string;
  displayName: string;
  role: 'super' | 'sub' | 'worker';
  capabilities: string[];
  status: 'active' | 'disabled';
  createdAt: number;
  lastLoginAt?: number;
}

export async function getMe(): Promise<AdminUser> {
  return apiRequest<AdminUser>('/me');
}

// ============================================================================
// Admins
// ============================================================================

export interface AdminDoc extends AdminUser {
  createdAt: number;
  updatedAt: number;
  createdBy: string;
}

export async function listAdmins(): Promise<AdminDoc[]> {
  return apiRequest<AdminDoc[]>('/admins');
}

export interface CreateAdminData {
  email: string;
  displayName: string;
  role: 'super' | 'sub' | 'worker';
  capabilities?: string[];
}

export async function createAdmin(data: CreateAdminData): Promise<AdminDoc> {
  return apiRequest<AdminDoc>('/admins', {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export interface UpdateAdminData {
  displayName?: string;
  role?: 'super' | 'sub' | 'worker';
  capabilities?: string[];
  status?: 'active' | 'disabled';
}

export async function updateAdmin(id: string, data: UpdateAdminData): Promise<AdminDoc> {
  return apiRequest<AdminDoc>(`/admins/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(data)
  });
}

export async function deleteAdmin(id: string): Promise<AdminDoc> {
  return apiRequest<AdminDoc>(`/admins/${id}`, {
    method: 'DELETE'
  });
}

// ============================================================================
// Businesses
// ============================================================================

export interface BusinessDoc {
  id: string;
  name: string;
  ownerEmail: string;
  ownerUid?: string;
  accountId: string;
  subscriptionId?: string;
  status: 'active' | 'suspended' | 'transferred';
  createdAt: number;
  updatedAt: number;
  createdBy: string;
  account?: AccountDoc;
}

export interface AccountDoc {
  id: string;
  businessId: string;
  email: string;
  firebaseUid?: string;
  status: 'pending' | 'active' | 'disabled';
  createdAt: number;
  updatedAt: number;
  createdBy: string;
}

export interface ListBusinessesParams {
  limit?: number;
  offset?: number;
  status?: 'active' | 'suspended' | 'transferred';
}

export interface PaginatedResponse<T> {
  data: T[];
  pagination: {
    limit: number;
    offset: number;
    total: number;
  };
}

export async function listBusinesses(params: ListBusinessesParams = {}): Promise<PaginatedResponse<BusinessDoc>> {
  const searchParams = new URLSearchParams();
  if (params.limit) searchParams.set('limit', params.limit.toString());
  if (params.offset) searchParams.set('offset', params.offset.toString());
  if (params.status) searchParams.set('status', params.status);
  
  const query = searchParams.toString();
  return apiRequest<PaginatedResponse<BusinessDoc>>(`/businesses${query ? `?${query}` : ''}`);
}

export interface CreateBusinessData {
  name: string;
  ownerEmail: string;
  accountId?: string;
}

export async function createBusiness(data: CreateBusinessData): Promise<{ data: BusinessDoc; account: AccountDoc & { password: string } }> {
  return apiRequest(`/businesses`, {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export async function getBusiness(id: string): Promise<BusinessDoc> {
  return apiRequest<BusinessDoc>(`/businesses/${id}`);
}

export interface UpdateBusinessData {
  name?: string;
  ownerEmail?: string;
  status?: 'active' | 'suspended' | 'transferred';
}

export async function updateBusiness(id: string, data: UpdateBusinessData): Promise<BusinessDoc> {
  return apiRequest<BusinessDoc>(`/businesses/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(data)
  });
}

export async function transferBusiness(id: string, newOwnerEmail: string): Promise<BusinessDoc> {
  return apiRequest<BusinessDoc>(`/businesses/${id}/transfer`, {
    method: 'POST',
    body: JSON.stringify({ newOwnerEmail })
  });
}

export async function suspendBusiness(id: string, reason?: string): Promise<BusinessDoc> {
  return apiRequest<BusinessDoc>(`/businesses/${id}/suspend`, {
    method: 'POST',
    body: JSON.stringify({ reason })
  });
}

export async function resumeBusiness(id: string): Promise<BusinessDoc> {
  return apiRequest<BusinessDoc>(`/businesses/${id}/resume`, {
    method: 'POST'
  });
}

// ============================================================================
// Accounts
// ============================================================================

export async function getAccount(businessId: string): Promise<AccountDoc> {
  return apiRequest<AccountDoc>(`/businesses/${businessId}/account`);
}

export interface CreateAccountData {
  businessId: string;
  email: string;
  password: string;
}

export async function createAccount(data: CreateAccountData): Promise<AccountDoc & { password: string }> {
  return apiRequest(`/businesses/${data.businessId}/account`, {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export interface UpdateAccountData {
  email?: string;
  status?: 'pending' | 'active' | 'disabled';
}

export async function updateAccount(businessId: string, data: UpdateAccountData): Promise<AccountDoc> {
  return apiRequest<AccountDoc>(`/businesses/${businessId}/account`, {
    method: 'PATCH',
    body: JSON.stringify(data)
  });
}

export async function disableAccount(businessId: string): Promise<AccountDoc> {
  return apiRequest<AccountDoc>(`/businesses/${businessId}/account/disable`, {
    method: 'POST'
  });
}

// ============================================================================
// Plans
// ============================================================================

export interface PlanVersion {
  version: number;
  priceMinor: number;
  billingCycleDays: number;
  features: string[];
  effectiveFrom: number;
  deprecatedAt?: number;
  createdAt: number;
  createdBy: string;
}

export interface PlanDoc {
  id: string;
  name: string;
  description: string;
  currency: string;
  versions: PlanVersion[];
  createdAt: number;
  updatedAt: number;
  createdBy: string;
}

export async function listPlans(): Promise<PlanDoc[]> {
  return apiRequest<PlanDoc[]>('/plans');
}

export interface CreatePlanData {
  id: string;
  name: string;
  description?: string;
  currency?: string;
  versions: Omit<PlanVersion, 'createdAt' | 'createdBy'>[];
}

export async function createPlan(data: CreatePlanData): Promise<PlanDoc> {
  return apiRequest<PlanDoc>('/plans', {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export async function getPlan(id: string): Promise<PlanDoc> {
  return apiRequest<PlanDoc>(`/plans/${id}`);
}

export interface AddPlanVersionData {
  version: number;
  priceMinor: number;
  billingCycleDays: number;
  features: string[];
  effectiveFrom: string; // ISO 8601
  deprecatedAt?: string;
}

export async function addPlanVersion(planId: string, data: AddPlanVersionData): Promise<PlanDoc> {
  return apiRequest<PlanDoc>(`/plans/${planId}/versions`, {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export interface UpdatePlanVersionData {
  priceMinor?: number;
  billingCycleDays?: number;
  features?: string[];
  deprecatedAt?: string | null;
}

export async function updatePlanVersion(planId: string, version: number, data: UpdatePlanVersionData): Promise<PlanDoc> {
  return apiRequest<PlanDoc>(`/plans/${planId}/versions/${version}`, {
    method: 'PATCH',
    body: JSON.stringify(data)
  });
}

// ============================================================================
// Subscriptions
// ============================================================================

export interface PaymentRef {
  paymentId: string;
  amountMinor: number;
  currency: string;
  paidAt: number;
  recordedBy: string;
  reversalOf?: string;
}

export interface SubscriptionDoc {
  id: string;
  businessId: string;
  planId: string;
  planVersion: number;
  status: 'trial' | 'paid' | 'expiring' | 'frozen';
  startsAt: number;
  expiresAt: number;
  trialEndsAt?: number;
  paymentHistory: PaymentRef[];
  createdAt: number;
  updatedAt: number;
  createdBy: string;
  computedStatus?: 'trial' | 'paid' | 'expiring' | 'frozen';
  effectiveExpiry?: string;
  billingCycleDays?: number;
}

export interface ListSubscriptionsParams {
  limit?: number;
  offset?: number;
  status?: 'trial' | 'paid' | 'expiring' | 'frozen';
}

export async function listSubscriptions(params: ListSubscriptionsParams = {}): Promise<PaginatedResponse<SubscriptionDoc>> {
  const searchParams = new URLSearchParams();
  if (params.limit) searchParams.set('limit', params.limit.toString());
  if (params.offset) searchParams.set('offset', params.offset.toString());
  if (params.status) searchParams.set('status', params.status);
  
  const query = searchParams.toString();
  return apiRequest<PaginatedResponse<SubscriptionDoc>>(`/subscriptions${query ? `?${query}` : ''}`);
}

export async function getSubscription(businessId: string): Promise<SubscriptionDoc> {
  return apiRequest<SubscriptionDoc>(`/subscriptions/${businessId}`);
}

export interface AssignSubscriptionData {
  businessId: string;
  planId: string;
  planVersion: number;
  startsAt?: string;
  trialDays?: number;
}

export async function assignSubscription(data: AssignSubscriptionData): Promise<SubscriptionDoc> {
  return apiRequest<SubscriptionDoc>('/subscriptions', {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export async function suspendSubscription(businessId: string, reason?: string): Promise<SubscriptionDoc> {
  return apiRequest<SubscriptionDoc>(`/subscriptions/${businessId}/suspend`, {
    method: 'POST',
    body: JSON.stringify({ reason })
  });
}

export async function resumeSubscription(businessId: string): Promise<SubscriptionDoc> {
  return apiRequest<SubscriptionDoc>(`/subscriptions/${businessId}/resume`, {
    method: 'POST'
  });
}

export interface RenewSubscriptionData {
  billingCycleDays?: number;
}

export async function renewSubscription(businessId: string, data: RenewSubscriptionData): Promise<SubscriptionDoc> {
  return apiRequest<SubscriptionDoc>(`/subscriptions/${businessId}/renew`, {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

// ============================================================================
// Payments
// ============================================================================

export interface PaymentDoc {
  id: string;
  businessId: string;
  subscriptionId: string;
  amountMinor: number;
  currency: string;
  paidAt: number;
  recordedBy: string;
  note?: string;
  reversalOf?: string;
  isReversal: boolean;
  createdAt: number;
}

export interface ListPaymentsParams {
  limit?: number;
  offset?: number;
  businessId?: string;
}

export async function listPayments(params: ListPaymentsParams = {}): Promise<PaginatedResponse<PaymentDoc>> {
  const searchParams = new URLSearchParams();
  if (params.limit) searchParams.set('limit', params.limit.toString());
  if (params.offset) searchParams.set('offset', params.offset.toString());
  if (params.businessId) searchParams.set('businessId', params.businessId);
  
  const query = searchParams.toString();
  return apiRequest<PaginatedResponse<PaymentDoc>>(`/payments${query ? `?${query}` : ''}`);
}

export interface RecordPaymentData {
  businessId: string;
  amountMinor: number;
  currency?: string;
  paidAt?: string;
  note?: string;
}

export async function recordPayment(data: RecordPaymentData): Promise<PaymentDoc> {
  return apiRequest<PaymentDoc>('/payments', {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

export interface ReversePaymentData {
  reason?: string;
}

export async function reversePayment(paymentId: string, data: ReversePaymentData): Promise<PaymentDoc> {
  return apiRequest<PaymentDoc>(`/payments/${paymentId}/reverse`, {
    method: 'POST',
    body: JSON.stringify(data)
  });
}

// ============================================================================
// Audit
// ============================================================================

export interface AuditLogDoc {
  id: string;
  timestamp: number;
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: string;
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}

export interface ListAuditParams {
  limit?: number;
  offset?: number;
  adminUid?: string;
  resourceType?: string;
  resourceId?: string;
  action?: string;
}

export async function listAuditLogs(params: ListAuditParams = {}): Promise<PaginatedResponse<AuditLogDoc>> {
  const searchParams = new URLSearchParams();
  if (params.limit) searchParams.set('limit', params.limit.toString());
  if (params.offset) searchParams.set('offset', params.offset.toString());
  if (params.adminUid) searchParams.set('adminUid', params.adminUid);
  if (params.resourceType) searchParams.set('resourceType', params.resourceType);
  if (params.resourceId) searchParams.set('resourceId', params.resourceId);
  if (params.action) searchParams.set('action', params.action);
  
  const query = searchParams.toString();
  return apiRequest<PaginatedResponse<AuditLogDoc>>(`/audit${query ? `?${query}` : ''}`);
}

// ============================================================================
// POS Tickets
// ============================================================================

export interface TicketResponse {
  ticket: string;
  expiresAt: number;
  features?: string[];
  planId?: string;
  planVersion?: number;
}

export async function generatePosTicket(businessId: string, hours: number = 72): Promise<TicketResponse> {
  return apiRequest<TicketResponse>('/pos/ticket', {
    method: 'POST',
    body: JSON.stringify({ businessId, hours })
  });
}

export async function getPosTicket(businessId: string): Promise<TicketResponse> {
  return apiRequest<TicketResponse>(`/pos/ticket/${businessId}`);
}

export async function revokePosTicket(businessId: string): Promise<{ success: boolean }> {
  return apiRequest(`/pos/ticket/${businessId}`, {
    method: 'DELETE'
  });
}

// ============================================================================
// Export
// ============================================================================

export async function exportAllData(): Promise<Record<string, any[]>> {
  return apiRequest<Record<string, any[]>>('/export');
}

// ============================================================================
// Utility
// ============================================================================

export function formatCurrency(minor: number, currency: string = 'INR'): string {
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency,
    minimumFractionDigits: 2
  }).format(minor / 100);
}

export function formatDate(timestamp: number): string {
  return new Date(timestamp).toLocaleDateString('en-IN', {
    year: 'numeric',
    month: 'short',
    day: 'numeric'
  });
}

export function formatDateTime(timestamp: number): string {
  return new Date(timestamp).toLocaleString('en-IN', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  });
}

export function getStatusColor(status: string): string {
  const colors: Record<string, string> = {
    active: 'text-green-600 bg-green-100',
    suspended: 'text-red-600 bg-red-100',
    transferred: 'text-blue-600 bg-blue-100',
    pending: 'text-yellow-600 bg-yellow-100',
    disabled: 'text-gray-600 bg-gray-100',
    trial: 'text-blue-600 bg-blue-100',
    paid: 'text-green-600 bg-green-100',
    expiring: 'text-yellow-600 bg-yellow-100',
    frozen: 'text-red-600 bg-red-100',
    super: 'text-purple-600 bg-purple-100',
    sub: 'text-blue-600 bg-blue-100',
    worker: 'text-gray-600 bg-gray-100'
  };
  return colors[status] || 'text-gray-600 bg-gray-100';
}