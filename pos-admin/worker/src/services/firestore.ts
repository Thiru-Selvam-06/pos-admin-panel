import { getFirestoreDb } from './firebase';
import { Timestamp, FieldValue, Query, DocumentSnapshot, QuerySnapshot } from 'firebase-admin/firestore';

// Types matching the blueprint
export interface AdminDoc {
  id: string;
  email: string;
  displayName: string;
  role: 'super' | 'sub' | 'worker';
  capabilities: string[];
  status: 'active' | 'disabled';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
  lastLoginAt?: Timestamp;
}

export interface BusinessDoc {
  id: string;
  name: string;
  ownerEmail: string;
  ownerUid?: string;
  accountId: string;
  subscriptionId?: string;
  status: 'active' | 'suspended' | 'transferred';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}

export interface AccountDoc {
  id: string;
  businessId: string;
  email: string;
  firebaseUid?: string;
  status: 'pending' | 'active' | 'disabled';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}

export interface PlanDoc {
  id: string;
  name: string;
  description: string;
  currency: string;
  versions: PlanVersion[];
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}

export interface PlanVersion {
  version: number;
  priceMinor: number;
  billingCycleDays: number;
  features: string[];
  effectiveFrom: Timestamp;
  deprecatedAt?: Timestamp;
  createdAt: Timestamp;
  createdBy: string;
}

export interface SubscriptionDoc {
  id: string;
  businessId: string;
  planId: string;
  planVersion: number;
  status: 'trial' | 'paid' | 'expiring' | 'frozen';
  startsAt: Timestamp;
  expiresAt: Timestamp;
  trialEndsAt?: Timestamp;
  paymentHistory: PaymentRef[];
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}

export interface PaymentRef {
  paymentId: string;
  amountMinor: number;
  currency: string;
  paidAt: Timestamp;
  recordedBy: string;
  reversalOf?: string;
}

export interface PaymentDoc {
  id: string;
  businessId: string;
  subscriptionId: string;
  amountMinor: number;
  currency: string;
  paidAt: Timestamp;
  recordedBy: string;
  note?: string;
  reversalOf?: string;
  isReversal: boolean;
  createdAt: Timestamp;
}

export interface AuditLogDoc {
  id: string;
  timestamp: Timestamp;
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: string;
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}

export interface TicketDoc {
  id: string;
  businessId: string;
  subscriptionId: string;
  planId: string;
  planVersion: number;
  features: string[];
  expiresAt: Timestamp;
  issuedAt: Timestamp;
  issuedBy: string;
  signature: string;
}

// Collection references
const COLLECTIONS = {
  admins: 'admins',
  businesses: 'businesses',
  accounts: 'accounts',
  plans: 'plans',
  subscriptions: 'subscriptions',
  payments: 'payments',
  auditLogs: 'audit_logs',
  tickets: 'tickets'
} as const;

function col(name: keyof typeof COLLECTIONS) {
  return getFirestoreDb().collection(COLLECTIONS[name]);
}

// ============================================================================
// Admin Operations
// ============================================================================

export async function createAdmin(data: Omit<AdminDoc, 'createdAt' | 'updatedAt'>): Promise<AdminDoc> {
  const now = Timestamp.now();
  const docRef = col('admins').doc(data.id);
  const adminDoc: AdminDoc = {
    ...data,
    createdAt: now,
    updatedAt: now
  };
  await docRef.set(adminDoc);
  return adminDoc;
}

export async function getAdmin(uid: string): Promise<AdminDoc | null> {
  const doc = await col('admins').doc(uid).get();
  if (!doc.exists) return null;
  return { id: doc.id, ...doc.data() } as AdminDoc;
}

export async function listAdmins(): Promise<AdminDoc[]> {
  const snapshot = await col('admins').orderBy('createdAt', 'desc').get();
  return snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() } as AdminDoc));
}

export async function updateAdmin(uid: string, data: Partial<AdminDoc>): Promise<AdminDoc> {
  const docRef = col('admins').doc(uid);
  await docRef.update({
    ...data,
    updatedAt: Timestamp.now()
  });
  const updated = await docRef.get();
  return { id: updated.id, ...updated.data() } as AdminDoc;
}

export async function countSuperAdmins(): Promise<number> {
  const snapshot = await col('admins').where('role', '==', 'super').where('status', '==', 'active').count().get();
  return snapshot.data().count;
}

// ============================================================================
// Business Operations
// ============================================================================

export async function createBusiness(data: Omit<BusinessDoc, 'id' | 'createdAt' | 'updatedAt'>): Promise<BusinessDoc> {
  const now = Timestamp.now();
  const docRef = col('businesses').doc();
  const businessDoc: BusinessDoc = {
    ...data,
    id: docRef.id,
    createdAt: now,
    updatedAt: now
  };
  await docRef.set(businessDoc);
  return businessDoc;
}

export async function getBusiness(id: string): Promise<BusinessDoc | null> {
  const doc = await col('businesses').doc(id).get();
  if (!doc.exists) return null;
  return { id: doc.id, ...doc.data() } as BusinessDoc;
}

export async function listBusinesses(filters?: { status?: string; limit?: number; offset?: number }): Promise<{ businesses: BusinessDoc[]; total: number }> {
  let query: Query = col('businesses').orderBy('createdAt', 'desc');
  
  if (filters?.status) {
    query = query.where('status', '==', filters.status);
  }
  
  const totalSnapshot = await query.count().get();
  const total = totalSnapshot.data().count;
  
  if (filters?.offset) {
    query = query.offset(filters.offset);
  }
  if (filters?.limit) {
    query = query.limit(filters.limit);
  }
  
  const snapshot = await query.get();
  const businesses = snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() } as BusinessDoc));
  
  return { businesses, total };
}

export async function updateBusiness(id: string, data: Partial<BusinessDoc>): Promise<BusinessDoc> {
  const docRef = col('businesses').doc(id);
  await docRef.update({
    ...data,
    updatedAt: Timestamp.now()
  });
  const updated = await docRef.get();
  return { id: updated.id, ...updated.data() } as BusinessDoc;
}

export async function getBusinessByOwnerEmail(email: string): Promise<BusinessDoc | null> {
  const snapshot = await col('businesses').where('ownerEmail', '==', email).limit(1).get();
  if (snapshot.empty) return null;
  const doc = snapshot.docs[0];
  return { id: doc.id, ...doc.data() } as BusinessDoc;
}

// ============================================================================
// Account Operations
// ============================================================================

export async function createAccount(data: Omit<AccountDoc, 'id' | 'createdAt' | 'updatedAt'>): Promise<AccountDoc> {
  const now = Timestamp.now();
  const docRef = col('accounts').doc();
  const accountDoc: AccountDoc = {
    ...data,
    id: docRef.id,
    createdAt: now,
    updatedAt: now
  };
  await docRef.set(accountDoc);
  return accountDoc;
}

export async function getAccountByBusinessId(businessId: string): Promise<AccountDoc | null> {
  const snapshot = await col('accounts').where('businessId', '==', businessId).limit(1).get();
  if (snapshot.empty) return null;
  const doc = snapshot.docs[0];
  return { id: doc.id, ...doc.data() } as AccountDoc;
}

export async function updateAccount(id: string, data: Partial<AccountDoc>): Promise<AccountDoc> {
  const docRef = col('accounts').doc(id);
  await docRef.update({
    ...data,
    updatedAt: Timestamp.now()
  });
  const updated = await docRef.get();
  return { id: updated.id, ...updated.data() } as AccountDoc;
}

// ============================================================================
// Plan Operations
// ============================================================================

export async function createPlan(data: Omit<PlanDoc, 'createdAt' | 'updatedAt'>): Promise<PlanDoc> {
  const now = Timestamp.now();
  const docRef = col('plans').doc(data.id);
  const planDoc: PlanDoc = {
    ...data,
    createdAt: now,
    updatedAt: now
  };
  await docRef.set(planDoc);
  return planDoc;
}

export async function getPlan(id: string): Promise<PlanDoc | null> {
  const doc = await col('plans').doc(id).get();
  if (!doc.exists) return null;
  return { id: doc.id, ...doc.data() } as PlanDoc;
}

export async function listPlans(): Promise<PlanDoc[]> {
  const snapshot = await col('plans').orderBy('createdAt', 'desc').get();
  return snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() } as PlanDoc));
}

export async function addPlanVersion(planId: string, version: PlanVersion): Promise<PlanDoc> {
  const docRef = col('plans').doc(planId);
  await docRef.update({
    versions: FieldValue.arrayUnion(version),
    updatedAt: Timestamp.now()
  });
  const updated = await docRef.get();
  return { id: updated.id, ...updated.data() } as PlanDoc;
}

export async function updatePlanVersion(planId: string, versionNumber: number, updates: Partial<PlanVersion>): Promise<PlanDoc> {
  const docRef = col('plans').doc(planId);
  const plan = await getPlan(planId);
  if (!plan) throw new Error('Plan not found');
  
  const versions = plan.versions.map(v => 
    v.version === versionNumber ? { ...v, ...updates } : v
  );
  
  await docRef.update({
    versions,
    updatedAt: Timestamp.now()
  });
  const updated = await docRef.get();
  return { id: updated.id, ...updated.data() } as PlanDoc;
}

// ============================================================================
// Subscription Operations
// ============================================================================

export async function createSubscription(data: Omit<SubscriptionDoc, 'createdAt' | 'updatedAt'>): Promise<SubscriptionDoc> {
  const now = Timestamp.now();
  const docRef = col('subscriptions').doc(data.id); // id = businessId
  const subDoc: SubscriptionDoc = {
    ...data,
    createdAt: now,
    updatedAt: now
  };
  await docRef.set(subDoc);
  return subDoc;
}

export async function getSubscription(businessId: string): Promise<SubscriptionDoc | null> {
  const doc = await col('subscriptions').doc(businessId).get();
  if (!doc.exists) return null;
  return { id: doc.id, ...doc.data() } as SubscriptionDoc;
}

export async function listSubscriptions(filters?: { status?: string; limit?: number; offset?: number }): Promise<{ subscriptions: SubscriptionDoc[]; total: number }> {
  let query: Query = col('subscriptions').orderBy('createdAt', 'desc');
  
  if (filters?.status) {
    query = query.where('status', '==', filters.status);
  }
  
  const totalSnapshot = await query.count().get();
  const total = totalSnapshot.data().count;
  
  if (filters?.offset) {
    query = query.offset(filters.offset);
  }
  if (filters?.limit) {
    query = query.limit(filters.limit);
  }
  
  const snapshot = await query.get();
  const subscriptions = snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() } as SubscriptionDoc));
  
  return { subscriptions, total };
}

export async function updateSubscription(businessId: string, data: Partial<SubscriptionDoc>): Promise<SubscriptionDoc> {
  const docRef = col('subscriptions').doc(businessId);
  await docRef.update({
    ...data,
    updatedAt: Timestamp.now()
  });
  const updated = await docRef.get();
  return { id: updated.id, ...updated.data() } as SubscriptionDoc;
}

// ============================================================================
// Payment Operations
// ============================================================================

export async function createPayment(data: Omit<PaymentDoc, 'id' | 'createdAt'>): Promise<PaymentDoc> {
  const now = Timestamp.now();
  const docRef = col('payments').doc();
  const paymentDoc: PaymentDoc = {
    ...data,
    id: docRef.id,
    createdAt: now
  };
  await docRef.set(paymentDoc);
  return paymentDoc;
}

export async function listPayments(filters?: { businessId?: string; limit?: number; offset?: number }): Promise<{ payments: PaymentDoc[]; total: number }> {
  let query: Query = col('payments').orderBy('paidAt', 'desc');
  
  if (filters?.businessId) {
    query = query.where('businessId', '==', filters.businessId);
  }
  
  const totalSnapshot = await query.count().get();
  const total = totalSnapshot.data().count;
  
  if (filters?.offset) {
    query = query.offset(filters.offset);
  }
  if (filters?.limit) {
    query = query.limit(filters.limit);
  }
  
  const snapshot = await query.get();
  const payments = snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() } as PaymentDoc));
  
  return { payments, total };
}

// ============================================================================
// Audit Log Operations
// ============================================================================

export async function createAuditLog(data: Omit<AuditLogDoc, 'id' | 'timestamp'>): Promise<AuditLogDoc> {
  const now = Timestamp.now();
  const docRef = col('auditLogs').doc();
  const auditDoc: AuditLogDoc = {
    ...data,
    id: docRef.id,
    timestamp: now
  };
  await docRef.set(auditDoc);
  return auditDoc;
}

export async function listAuditLogs(filters?: { 
  adminUid?: string; 
  resourceType?: string; 
  resourceId?: string;
  action?: string;
  limit?: number; 
  offset?: number 
}): Promise<{ logs: AuditLogDoc[]; total: number }> {
  let query: Query = col('auditLogs').orderBy('timestamp', 'desc');
  
  if (filters?.adminUid) {
    query = query.where('adminUid', '==', filters.adminUid);
  }
  if (filters?.resourceType) {
    query = query.where('resourceType', '==', filters.resourceType);
  }
  if (filters?.resourceId) {
    query = query.where('resourceId', '==', filters.resourceId);
  }
  if (filters?.action) {
    query = query.where('action', '==', filters.action);
  }
  
  const totalSnapshot = await query.count().get();
  const total = totalSnapshot.data().count;
  
  if (filters?.offset) {
    query = query.offset(filters.offset);
  }
  if (filters?.limit) {
    query = query.limit(filters.limit);
  }
  
  const snapshot = await query.get();
  const logs = snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() } as AuditLogDoc));
  
  return { logs, total };
}

// ============================================================================
// Ticket Operations
// ============================================================================

export async function createTicket(data: Omit<TicketDoc, 'issuedAt'>): Promise<TicketDoc> {
  const now = Timestamp.now();
  const docRef = col('tickets').doc(data.id); // id = businessId
  const ticketDoc: TicketDoc = {
    ...data,
    issuedAt: now
  };
  await docRef.set(ticketDoc);
  return ticketDoc;
}

export async function getTicket(businessId: string): Promise<TicketDoc | null> {
  const doc = await col('tickets').doc(businessId).get();
  if (!doc.exists) return null;
  return { id: doc.id, ...doc.data() } as TicketDoc;
}

export async function deleteTicket(businessId: string): Promise<void> {
  await col('tickets').doc(businessId).delete();
}

// ============================================================================
// Export Operations
// ============================================================================

export async function exportAllData(): Promise<Record<string, any[]>> {
  const collections = [
    'admins', 'businesses', 'accounts', 'plans', 
    'subscriptions', 'payments', 'auditLogs', 'tickets'
  ] as const;
  
  const result: Record<string, any[]> = {};
  
  for (const name of collections) {
    const snapshot = await col(name as keyof typeof COLLECTIONS).get();
    result[name] = snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() }));
  }
  
  return result;
}