/**
 * API Adapter - Pluggable backend for Admin Panel
 * 
 * Current: Firestore Direct (firestore-api.ts)
 * Future: Cloud Functions (when Agent 1 deploys)
 * 
 * Switch by changing: export { firestoreAdapter as apiAdapter } from './api-adapter';
 */

// ==================== Types (shared with @pos-admin/shared) ====================

export interface Business {
  businessId: string;
  accountId: string;
  name: string;
  ownerUid: string;
  ownerEmail: string;
  memberUids?: string[];
  status: BusinessStatus;
  trialUsed: boolean;
  ownerMismatch?: boolean;
  lastSeenAt?: string | null;
  version: number;
  createdAt: string;
}

export interface Subscription {
  businessId: string;
  planId: string;
  planVersion: number;
  trialEndsAt?: string | null;
  paidUntil?: string | null;
  adminOverride?: 'SUSPENDED' | null;
  state?: SubscriptionState;
  stateComputedAt?: string;
}

export interface Plan {
  planId: string;
  name: string;
  description: string;
  currentVersion: number;
  createdAt: string;
}

export interface PlanVersion {
  version: number;
  capabilities: Record<string, boolean | number | string>;
  limits: {
    businessLimit: number;
    deviceLimit: number;
    userLimit: number;
  };
  priceDisplay: string;
  createdAt: string;
  deprecatedAt?: string | null;
}

export interface Payment {
  paymentId: string;
  businessId: string;
  amount: number;
  currency: string;
  days: number;
  method: string;
  reference?: string;
  recordedBy: string;
  createdAt: string;
  reversedAt?: string | null;
  reversedBy?: string | null;
}

export interface AuditLog {
  logId: string;
  actor: string;
  action: string;
  target: string;
  before?: Record<string, unknown> | null;
  after?: Record<string, unknown> | null;
  ip?: string;
  requestId: string;
  createdAt: string;
}

export interface Stats {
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

export interface Account {
  accountId: string;
  ownerUid: string;
  email: string;
  status: 'ACTIVE' | 'DISABLED';
  createdAt: string;
}

export interface AdminDoc {
  id: string;
  email: string;
  role: AdminRole;
  capabilities: string[];
  status: AdminStatus;
  parentAdminId: string | null;
  createdAtMs: number;
  createdAt: string;
  version: number;
}

// ==================== API Adapter Interface ====================

export interface ApiAdapter {
  // Stats
  getStats(): Promise<Stats>;
  
  // Businesses
  listBusinesses(params?: { limit?: number; cursor?: string; status?: string }): Promise<{ businesses: Business[]; nextCursor?: string }>;
  getBusiness(id: string): Promise<Business>;
  createBusiness(data: { name: string; ownerEmail: string }): Promise<Business>;
  updateBusiness(id: string, data: { name: string; ownerEmail: string }): Promise<Business>;
  suspendBusiness(id: string): Promise<void>;
  resumeBusiness(id: string): Promise<void>;
  transferBusiness(id: string, data: { newOwnerEmail: string }): Promise<Business>;
  
  // Accounts
  getAccount(businessId: string): Promise<Account | null>;
  createAccount(businessId: string, data: { email: string; password: string }): Promise<Account>;
  updateAccount(accountId: string, data: { email?: string; password?: string }): Promise<Account>;
  disableAccount(accountId: string): Promise<void>;
  
  // Subscriptions
  listSubscriptions(params?: { pageSize?: number; cursor?: string; status?: string }): Promise<{ subscriptions: Subscription[]; nextCursor?: string }>;
  getSubscription(businessId: string): Promise<Subscription>;
  assignPlan(businessId: string, data: { planId: string; planVersion: number }): Promise<Subscription>;
  suspendSubscription(businessId: string): Promise<void>;
  resumeSubscription(businessId: string): Promise<void>;
  renewSubscription(businessId: string, data: { extensionDays: number; note?: string }): Promise<Subscription>;
  searchSubscriptionByPhone(phoneE164: string): Promise<Subscription | null>;
  
  // Plans
  listPlans(): Promise<{ plans: Plan[] }>;
  createPlan(data: { planId: string; name: string; description: string; version: PlanVersion }): Promise<Plan>;
  createPlanVersion(planId: string, version: PlanVersion): Promise<Plan>;
  deprecatePlanVersion(planId: string, version: number): Promise<void>;
  
  // Payments
  listPayments(params?: { businessId?: string; limit?: number; cursor?: string }): Promise<{ payments: Payment[]; nextCursor?: string }>;
  recordPayment(data: { paymentId?: string; businessId: string; amount: number; currency: string; days: number; method: string; reference?: string }): Promise<Payment>;
  reversePayment(paymentId: string, reason: string): Promise<Payment>;
  
  // Audit
  listAuditLogs(params?: { limit?: number; cursor?: string; action?: string; actor?: string }): Promise<{ logs: AuditLog[]; nextCursor?: string }>;
  
  // Export
  exportData(): Promise<Record<string, unknown>>;
}

// ==================== Firestore Direct Adapter (Current) ====================

import {
  getAdminDashboard,
  listAdminData,
  manageSubscription as fsManageSubscription,
  recordSubscriptionPayment as fsRecordPayment,
  correctSubscriptionPayment as fsCorrectPayment,
  searchSubscriptionsByPhone,
  type RecordPaymentPayload,
  type CorrectPaymentPayload,
} from './firestore-api';
import { reportingTimeZone } from './firebase';
import type { SubscriptionState, BusinessStatus, AdminRole, AdminStatus } from '@pos-admin/shared';

// Helper: Convert Firestore AdminRow to Business
function toBusiness(item: any): Business {
  return {
    businessId: item.id,
    accountId: item.accountId || '',
    name: item.name || '',
    ownerUid: item.ownerUid || '',
    ownerEmail: item.ownerEmail || '',
    status: item.status || 'ACTIVE',
    trialUsed: false,
    version: 1,
    createdAt: item.createdAt || new Date().toISOString(),
  };
}

// Helper: Convert Firestore AdminRow to Subscription
function toSubscription(item: any): Subscription {
  return {
    businessId: item.businessId || '',
    planId: item.planTier || 'FREE',
    planVersion: 1,
    state: item.status as Subscription['state'],
  };
}

// Helper: Convert Firestore AdminRow to Payment
function toPayment(item: any): Payment {
  return {
    paymentId: item.id,
    businessId: item.businessId || '',
    amount: item.amountReceivedMinor || 0,
    currency: item.currencyCode || 'INR',
    days: 30,
    method: item.paymentMethod || 'UNKNOWN',
    reference: item.paymentReference,
    recordedBy: item.recordedByAdminUid || '',
    createdAt: item.createdAt || new Date().toISOString(),
  };
}

// Helper: Convert Firestore AdminRow to AuditLog
function toAuditLog(item: any): AuditLog {
  return {
    logId: item.id,
    actor: item.actorAdminUid || '',
    action: item.action || '',
    target: item.targetSubscriptionId || item.targetBusinessId || item.targetPaymentId || '',
    requestId: item.id,
    createdAt: item.timestamp || new Date().toISOString(),
  };
}

// Current Firestore Direct Implementation
export const firestoreAdapter: ApiAdapter = {
  // Stats
  async getStats() {
    const dashboard = await getAdminDashboard(reportingTimeZone);
    return {
      subscriptionCounts: {
        TRIAL: dashboard.trialSubscriptions,
        PAID: dashboard.activeSubscriptions,
        EXPIRING: dashboard.expiringSoon,
        FROZEN: dashboard.suspended,
        total: dashboard.trialSubscriptions + dashboard.activeSubscriptions + dashboard.expiringSoon + dashboard.suspended + dashboard.pendingClaim + dashboard.pendingBusiness,
      },
      revenue: Object.fromEntries(dashboard.revenueByCurrency.map(r => [r.currencyCode, r.minor])),
      computedAt: dashboard.generatedAt,
    };
  },

  // Businesses
  async listBusinesses(params = {}) {
    const result = await listAdminData('businesses', params.limit ?? 50);
    return {
      businesses: result.items.map(toBusiness),
      nextCursor: result.hasMore ? 'more' : undefined,
    };
  },

  async getBusiness(id: string) {
    const result = await listAdminData('businesses', 100);
    const item = result.items.find(i => i.id === id);
    if (!item) throw new Error('Business not found');
    return toBusiness(item);
  },

  async createBusiness(data) {
    // Note: Creates business via subscription creation flow or direct write
    // For now, use a simple approach - this will need proper implementation
    const { runTransaction, collection, doc, getFirestore } = await import('firebase/firestore');
    const { auth } = await import('./firebase');
    const db = getFirestore();
    
    const adminUid = auth.currentUser?.uid;
    if (!adminUid) throw new Error('Not authenticated');
    
    const now = Date.now();
    const businessId = `biz_${now}_${Math.random().toString(36).substr(2, 9)}`;
    
    await runTransaction(db, async (tx) => {
      const bizRef = doc(db, 'businesses', businessId);
      tx.set(bizRef, {
        id: businessId,
        accountId: '',
        name: data.name,
        ownerUid: adminUid,
        ownerEmail: data.ownerEmail,
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAtMs: now,
        createdAt: new Date(now).toISOString(),
      });
      
      // Audit log
      const auditRef = doc(collection(db, 'adminAuditLogs'));
      tx.set(auditRef, {
        id: auditRef.id,
        action: 'BUSINESS_CREATED',
        actorUid: adminUid,
        actorAdminUid: adminUid,
        actorRole: 'ADMIN',
        summary: `Created business ${data.name}`,
        targetBusinessId: businessId,
        timestampMs: now,
        timestamp: new Date(now).toISOString(),
      });
    });
    
    return toBusiness({ id: businessId, name: data.name, ownerEmail: data.ownerEmail, ownerUid: adminUid, status: 'ACTIVE', createdAt: new Date(now).toISOString() });
  },

  async updateBusiness(id: string, data) {
    const { runTransaction, doc, getFirestore, collection } = await import('firebase/firestore');
    const { auth } = await import('./firebase');
    const db = getFirestore();
    const adminUid = auth.currentUser?.uid;
    if (!adminUid) throw new Error('Not authenticated');
    
    const now = Date.now();
    const bizRef = doc(db, 'businesses', id);
    
    await runTransaction(db, async (tx) => {
      tx.update(bizRef, {
        name: data.name,
        ownerEmail: data.ownerEmail,
        updatedAtMs: now,
      });
      
      // Audit log
      const auditRef = doc(collection(db, 'adminAuditLogs'));
      tx.set(auditRef, {
        id: auditRef.id,
        action: 'BUSINESS_UPDATED',
        actorUid: adminUid,
        actorAdminUid: adminUid,
        actorRole: 'ADMIN',
        summary: `Updated business ${id}`,
        targetBusinessId: id,
        timestampMs: now,
        timestamp: new Date(now).toISOString(),
      });
    });
    
    return this.getBusiness(id);
  },

  async suspendBusiness(id: string) {
    const { runTransaction, doc, getFirestore, collection } = await import('firebase/firestore');
    const { auth } = await import('./firebase');
    const db = getFirestore();
    const adminUid = auth.currentUser?.uid;
    if (!adminUid) throw new Error('Not authenticated');
    
    const now = Date.now();
    const bizRef = doc(db, 'businesses', id);
    
    await runTransaction(db, async (tx) => {
      tx.update(bizRef, { status: 'SUSPENDED', updatedAtMs: now });
      
      // Audit log
      const auditRef = doc(collection(db, 'adminAuditLogs'));
      tx.set(auditRef, {
        id: auditRef.id,
        action: 'BUSINESS_SUSPENDED',
        actorUid: adminUid,
        actorAdminUid: adminUid,
        actorRole: 'ADMIN',
        summary: `Suspended business ${id}`,
        targetBusinessId: id,
        timestampMs: now,
        timestamp: new Date(now).toISOString(),
      });
    });
  },

  async resumeBusiness(id: string) {
    const { runTransaction, doc, getFirestore, collection } = await import('firebase/firestore');
    const { auth } = await import('./firebase');
    const db = getFirestore();
    const adminUid = auth.currentUser?.uid;
    if (!adminUid) throw new Error('Not authenticated');
    
    const now = Date.now();
    const bizRef = doc(db, 'businesses', id);
    
    await runTransaction(db, async (tx) => {
      tx.update(bizRef, { status: 'ACTIVE', updatedAtMs: now });
      
      // Audit log
      const auditRef = doc(collection(db, 'adminAuditLogs'));
      tx.set(auditRef, {
        id: auditRef.id,
        action: 'BUSINESS_RESUMED',
        actorUid: adminUid,
        actorAdminUid: adminUid,
        actorRole: 'ADMIN',
        summary: `Resumed business ${id}`,
        targetBusinessId: id,
        timestampMs: now,
        timestamp: new Date(now).toISOString(),
      });
    });
  },

  async transferBusiness(id: string, data) {
    const { runTransaction, doc, getFirestore, collection } = await import('firebase/firestore');
    const { auth } = await import('./firebase');
    const db = getFirestore();
    const adminUid = auth.currentUser?.uid;
    if (!adminUid) throw new Error('Not authenticated');
    
    const now = Date.now();
    const bizRef = doc(db, 'businesses', id);
    
    await runTransaction(db, async (tx) => {
      tx.update(bizRef, { ownerEmail: data.newOwnerEmail, updatedAtMs: now });
      
      // Audit log
      const auditRef = doc(collection(db, 'adminAuditLogs'));
      tx.set(auditRef, {
        id: auditRef.id,
        action: 'BUSINESS_TRANSFERRED',
        actorUid: adminUid,
        actorAdminUid: adminUid,
        actorRole: 'ADMIN',
        summary: `Transferred business ${id} to ${data.newOwnerEmail}`,
        targetBusinessId: id,
        timestampMs: now,
        timestamp: new Date(now).toISOString(),
      });
    });
    
    return this.getBusiness(id);
  },

  // Accounts
  async getAccount(_businessId: string) {
    // Not implemented in Firestore direct yet
    return null;
  },

  async createAccount(_businessId: string, _data: any) {
    // Creates Firebase Auth user + account doc - needs Cloud Functions for Auth
    throw new Error('Account creation requires Cloud Functions (Agent 1)');
  },

  async updateAccount(_accountId: string, _data: any) {
    throw new Error('Account update requires Cloud Functions (Agent 1)');
  },

  async disableAccount(_accountId: string) {
    throw new Error('Account disable requires Cloud Functions (Agent 1)');
  },

  // Subscriptions
  async listSubscriptions(params = {}) {
    const result = await listAdminData('subscriptions', params.pageSize ?? 50);
    return {
      subscriptions: result.items.map(toSubscription),
      nextCursor: result.hasMore ? 'more' : undefined,
    };
  },

  async getSubscription(businessId: string) {
    const result = await listAdminData('subscriptions', 100);
    const item = result.items.find(i => i.businessId === businessId);
    if (!item) throw new Error('Subscription not found');
    return toSubscription(item);
  },

  async assignPlan(_businessId: string, _data: any) {
    // Uses existing createSubscription flow
    throw new Error('Use create subscription flow instead');
  },

  async suspendSubscription(businessId: string) {
    const sub = await this.getSubscription(businessId);
    await fsManageSubscription({
      subscriptionId: sub.businessId, // Note: subscription doc ID might differ
      action: 'SUSPEND',
    });
  },

  async resumeSubscription(businessId: string) {
    const sub = await this.getSubscription(businessId);
    await fsManageSubscription({
      subscriptionId: sub.businessId,
      action: 'REACTIVATE',
    });
  },

  async renewSubscription(businessId: string, data) {
    const sub = await this.getSubscription(businessId);
    await fsManageSubscription({
      subscriptionId: sub.businessId,
      action: 'EXTEND',
      extensionDays: data.extensionDays,
      reason: data.note,
    });
    return this.getSubscription(businessId);
  },

  async searchSubscriptionByPhone(phoneE164: string) {
    const results = await searchSubscriptionsByPhone(phoneE164);
    if (results.length === 0) return null;
    return toSubscription(results[0]);
  },

  // Plans
  async listPlans() {
    // Not in Firestore yet
    return { plans: [] };
  },

  async createPlan(_data: any) {
    throw new Error('Plan creation requires Cloud Functions (Agent 1)');
  },

  async createPlanVersion(_planId: string, _version: any) {
    throw new Error('Plan version creation requires Cloud Functions (Agent 1)');
  },

  async deprecatePlanVersion(_planId: string, _version: number) {
    throw new Error('Plan deprecation requires Cloud Functions (Agent 1)');
  },

  // Payments
  async listPayments(params = {}) {
    const result = await listAdminData('payments', params.limit ?? 50);
    return {
      payments: result.items.map(toPayment),
      nextCursor: result.hasMore ? 'more' : undefined,
    };
  },

  async recordPayment(data: { paymentId?: string; businessId: string; amount: number; currency: string; days: number; method: string; reference?: string }) {
    const payload: RecordPaymentPayload = {
      subscriptionId: data.businessId, // Note: needs subscription ID mapping
      amountReceivedMinor: data.amount,
      currencyCode: data.currency,
      paymentMethod: data.method,
      paymentReference: data.reference || null,
      receivedAtMs: Date.now(),
      note: null,
    };
    const paymentId = await fsRecordPayment(payload);
    return { ...data, paymentId: data.paymentId || paymentId, recordedBy: 'current-user', createdAt: new Date().toISOString() } as Payment;
  },

  async reversePayment(paymentId: string, reason: string) {
    const payload: CorrectPaymentPayload = {
      paymentId,
      subscriptionId: '', // Need to fetch
      type: 'VOID',
      amountDeltaMinor: 0, // Need to fetch original amount
      reason,
    };
    await fsCorrectPayment(payload);
    return { paymentId, reversedAt: new Date().toISOString() } as Payment;
  },

  // Audit
  async listAuditLogs(params = {}) {
    const result = await listAdminData('activity', params.limit ?? 50);
    return {
      logs: result.items.map(toAuditLog),
      nextCursor: result.hasMore ? 'more' : undefined,
    };
  },

  // Export
  async exportData() {
    const [businesses, subscriptions, payments, auditLogs] = await Promise.all([
      this.listBusinesses({ limit: 1000 }),
      listAdminData('subscriptions', 1000),
      listAdminData('payments', 1000),
      listAdminData('activity', 1000),
    ]);
    
    return {
      businesses: businesses.businesses,
      subscriptions: subscriptions.items,
      payments: payments.items,
      auditLogs: auditLogs.items,
      exportedAt: new Date().toISOString(),
    };
  },
};

// ==================== Cloud Functions Adapter ====================

const CF_BASE = 'https://asia-south1-pos-development-7fa10.cloudfunctions.net/api';

async function cfFetch(endpoint: string, options?: RequestInit) {
  const { auth } = await import('./firebase');
  const token = await auth.currentUser?.getIdToken();
  if (!token) throw new Error('Not authenticated');
  
  const response = await fetch(`${CF_BASE}${endpoint}`, {
    ...options,
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
      ...options?.headers,
    },
  });
  
  if (!response.ok) {
    const error = await response.json().catch(() => ({ error: `HTTP ${response.status}` }));
    throw new Error(error.error || error.message || `HTTP ${response.status}`);
  }
  
  const json = await response.json();
  return json.data || json;
}

export const cloudFunctionsAdapter: ApiAdapter = {
  async getStats() { 
    // Not available in backend, compute from list calls
    const [, subscriptions] = await Promise.all([
      cfFetch('/businesses?limit=1000'),
      cfFetch('/subscriptions?limit=1000'),
    ]);
    
    const subCounts = {
      TRIAL: 0,
      PAID: 0,
      EXPIRING: 0,
      FROZEN: 0,
      total: 0,
    };
    
    subscriptions.forEach((sub: any) => {
      subCounts.total++;
      if (sub.status === 'TRIAL') subCounts.TRIAL++;
      else if (sub.status === 'PAID') subCounts.PAID++;
      else if (sub.status === 'EXPIRING') subCounts.EXPIRING++;
      else if (sub.status === 'FROZEN') subCounts.FROZEN++;
    });
    
    return {
      subscriptionCounts: subCounts,
      revenue: {},
      computedAt: new Date().toISOString(),
    };
  },
  
  async listBusinesses(params) { 
    const queryParams = new URLSearchParams();
    if (params?.limit) queryParams.set('limit', params.limit.toString());
    if (params?.cursor) queryParams.set('cursor', params.cursor);
    if (params?.status) queryParams.set('status', params.status);
    const qs = queryParams.toString();
    const data = await cfFetch(`/businesses${qs ? `?${qs}` : ''}`);
    return { businesses: Array.isArray(data) ? data : data.businesses || [], nextCursor: data.nextCursor };
  },
  
  async getBusiness(id) { return cfFetch(`/businesses/${id}`); },
  async createBusiness(data) { return cfFetch('/businesses', { method: 'POST', body: JSON.stringify(data) }); },
  async updateBusiness(id, data) { return cfFetch(`/businesses/${id}`, { method: 'PATCH', body: JSON.stringify(data) }); },
  async suspendBusiness(id) { return cfFetch(`/businesses/${id}/suspend`, { method: 'POST' }); },
  async resumeBusiness(id) { return cfFetch(`/businesses/${id}/resume`, { method: 'POST' }); },
  async transferBusiness(id, data) { return cfFetch(`/businesses/${id}/transfer`, { method: 'POST', body: JSON.stringify(data) }); },
  
  async getAccount(businessId) { return cfFetch(`/businesses/${businessId}/account`); },
  async createAccount(businessId, data) { return cfFetch(`/businesses/${businessId}/account`, { method: 'POST', body: JSON.stringify(data) }); },
  async updateAccount(accountId, data) { return cfFetch(`/accounts/${accountId}`, { method: 'PATCH', body: JSON.stringify(data) }); },
  async disableAccount(accountId) { return cfFetch(`/accounts/${accountId}/disable`, { method: 'POST' }); },
  
  async listSubscriptions(params) { 
    const queryParams = new URLSearchParams();
    if (params?.pageSize) queryParams.set('limit', params.pageSize.toString());
    if (params?.cursor) queryParams.set('cursor', params.cursor);
    if (params?.status) queryParams.set('status', params.status);
    const qs = queryParams.toString();
    const data = await cfFetch(`/subscriptions${qs ? `?${qs}` : ''}`);
    return { subscriptions: Array.isArray(data) ? data : data.subscriptions || [], nextCursor: data.nextCursor };
  },
  
  async getSubscription(businessId) { return cfFetch(`/subscriptions/${businessId}`); },
  async assignPlan(businessId, data) { return cfFetch('/subscriptions', { method: 'POST', body: JSON.stringify({ businessId, ...data }) }); },
  async suspendSubscription(businessId) { return cfFetch(`/subscriptions/${businessId}/suspend`, { method: 'POST' }); },
  async resumeSubscription(businessId) { return cfFetch(`/subscriptions/${businessId}/resume`, { method: 'POST' }); },
  async renewSubscription(businessId, data) { return cfFetch(`/subscriptions/${businessId}/renew`, { method: 'POST', body: JSON.stringify(data) }); },
  async searchSubscriptionByPhone(phoneE164) { 
    const data = await cfFetch(`/subscriptions/search/phone?phoneE164=${encodeURIComponent(phoneE164)}`);
    return data || null;
  },
  
  async listPlans() { 
    // Not in backend yet, return empty
    return { plans: [] };
  },
  async createPlan(data) { return cfFetch('/plans', { method: 'POST', body: JSON.stringify(data) }); },
  async createPlanVersion(planId, version) { return cfFetch(`/plans/${planId}/versions`, { method: 'POST', body: JSON.stringify(version) }); },
  async deprecatePlanVersion(planId, version) { return cfFetch(`/plans/${planId}/versions/${version}`, { method: 'PATCH', body: JSON.stringify({ deprecatedAt: new Date().toISOString() }) }); },
  
  async listPayments(params) { 
    const queryParams = new URLSearchParams();
    if (params?.businessId) queryParams.set('businessId', params.businessId);
    if (params?.limit) queryParams.set('limit', params.limit.toString());
    if (params?.cursor) queryParams.set('cursor', params.cursor);
    const qs = queryParams.toString();
    const data = await cfFetch(`/payments${qs ? `?${qs}` : ''}`);
    return { payments: Array.isArray(data) ? data : data.payments || [], nextCursor: data.nextCursor };
  },
  
  async recordPayment(data) { return cfFetch('/payments', { method: 'POST', body: JSON.stringify(data) }); },
  async reversePayment(paymentId, reason) { return cfFetch(`/payments/${paymentId}/reverse`, { method: 'POST', body: JSON.stringify({ reason }) }); },
  
  async listAuditLogs(params) { 
    const queryParams = new URLSearchParams();
    if (params?.limit) queryParams.set('limit', params.limit.toString());
    if (params?.cursor) queryParams.set('cursor', params.cursor);
    if (params?.action) queryParams.set('action', params.action);
    if (params?.actor) queryParams.set('actor', params.actor);
    const qs = queryParams.toString();
    const data = await cfFetch(`/audit${qs ? `?${qs}` : ''}`);
    return { logs: Array.isArray(data) ? data : data.logs || data.auditLogs || [], nextCursor: data.nextCursor };
  },
  
  async exportData() { return cfFetch('/export'); },
};

// ==================== Active Adapter Export ====================

// Use Cloud Functions (Backend is deployed)
export const apiAdapter = cloudFunctionsAdapter;