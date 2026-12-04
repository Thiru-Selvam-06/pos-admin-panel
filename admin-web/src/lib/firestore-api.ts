/**
 * Firestore API Layer for Spark Plan
 * 
 * Replaces Cloud Functions with direct Firestore SDK calls + Security Rules.
 * 
 * IMPORTANT LIMITATIONS (Spark Plan):
 * - No phone number hashing (phone lookups require listing all subscriptions)
 * - Audit logs are client-written (not cryptographically trustworthy)
 * - Multi-document transactions have no server-side validation
 * - Payment corrections have no ledger integrity checks
 */

import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  query,
  where,
  orderBy,
  limit as firestoreLimit,
  runTransaction,
  setDoc,
  updateDoc,
  deleteDoc,
  type Firestore,
  type DocumentData,
  type QueryConstraint,
} from 'firebase/firestore';
import { auth } from './firebase';
import type { AdminRow, DashboardData, ListResult, ManageAction } from './types';

let db: Firestore | null = null;

function getDb(): Firestore {
  if (!db) {
    db = getFirestore();
  }
  return db;
}

async function ensureAdmin(): Promise<string> {
  const user = auth.currentUser;
  if (!user) throw new Error('Not authenticated');
  
  const token = await user.getIdTokenResult();
  if (!token.claims.admin) throw new Error('Admin access required');
  
  return user.uid;
}

function toAdminRow(id: string, data: DocumentData): AdminRow {
  return { id, ...data };
}

// ============================================================================
// DASHBOARD METRICS
// ============================================================================

export async function getAdminDashboard(timeZone: string): Promise<DashboardData> {
  await ensureAdmin();
  const db = getDb();

  // Fetch all data in parallel
  const [businessesSnap, subscriptionsSnap, paymentsSnap, correctionsSnap] = await Promise.all([
    getDocs(collection(db, 'businesses')),
    getDocs(collection(db, 'subscriptions')),
    getDocs(collection(db, 'subscriptionPayments')),
    getDocs(collection(db, 'subscriptionPaymentCorrections')),
  ]);

  const now = Date.now();
  const todayStart = new Date(new Date().toLocaleDateString('en-CA', { timeZone })).getTime();
  const yesterdayStart = todayStart - 86_400_000;

  // Calculate metrics
  const businesses = businessesSnap.docs.map(d => d.data());
  const subscriptions = subscriptionsSnap.docs.map(d => d.data());
  const payments = paymentsSnap.docs.map(d => d.data());
  const corrections = correctionsSnap.docs.map(d => d.data());

  const registeredBusinesses = businesses.length;
  const newBusinessesToday = businesses.filter(b => (b.createdAtMs || 0) >= todayStart).length;
  const newBusinessesYesterday = businesses.filter(b => {
    const created = b.createdAtMs || 0;
    return created >= yesterdayStart && created < todayStart;
  }).length;

  const activeSubscriptions = subscriptions.filter(s => s.status === 'ACTIVE').length;
  const trialSubscriptions = subscriptions.filter(s => s.status === 'TRIAL').length;
  const freeBusinesses = businesses.filter(b => b.planTier === 'FREE').length;
  
  const expiringSoon = subscriptions.filter(s => {
    const expiry = s.expiresAtMs || 0;
    const status = s.status || '';
    return expiry > now && expiry <= now + 7 * 86_400_000 && (status === 'ACTIVE' || status === 'TRIAL');
  }).length;

  const pendingClaim = subscriptions.filter(s => s.status === 'PENDING_CLAIM').length;
  const pendingBusiness = subscriptions.filter(s => s.status === 'PENDING_BUSINESS').length;
  const suspended = subscriptions.filter(s => s.status === 'SUSPENDED').length;

  // Calculate revenue
  const paymentAmounts = payments.map(p => p.amountReceivedMinor || 0);
  const correctionAmounts = corrections.map(c => c.amountDeltaMinor || 0);
  const revenueMinor = paymentAmounts.reduce((sum, amt) => sum + amt, 0) + 
                       correctionAmounts.reduce((sum, amt) => sum + amt, 0);

  // Distribution
  const planCounts = new Map<string, number>();
  subscriptions.forEach(s => {
    const plan = s.planTier || 'FREE';
    planCounts.set(plan, (planCounts.get(plan) || 0) + 1);
  });

  const distribution = Array.from(planCounts.entries()).map(([label, count]) => ({ label, count }));

  // Growth percentages
  const businessGrowthPercent = newBusinessesYesterday > 0 
    ? ((newBusinessesToday - newBusinessesYesterday) / newBusinessesYesterday) * 100
    : null;

  return {
    registeredBusinesses,
    newBusinessesToday,
    newBusinessesYesterday,
    activeSubscriptions,
    trialSubscriptions,
    freeBusinesses,
    expiringSoon,
    pendingClaim,
    pendingBusiness,
    suspended,
    revenueMinor,
    revenueByCurrency: [{ currencyCode: 'INR', minor: revenueMinor }],
    revenueChangePercent: null,
    businessGrowthPercent,
    currencyCode: 'INR',
    distribution,
    generatedAt: new Date().toISOString(),
    timeZone,
    queryLimit: 500,
  };
}

// ============================================================================
// LIST OPERATIONS
// ============================================================================

export async function listAdminData(
  kind: 'businesses' | 'subscriptions' | 'payments' | 'activity',
  limitCount = 50,
  filters?: Record<string, unknown>
): Promise<ListResult> {
  await ensureAdmin();
  const db = getDb();

  const collectionMap = {
    businesses: 'businesses',
    subscriptions: 'subscriptions',
    payments: 'subscriptionPayments',
    activity: 'adminAuditLogs',
  };

  const collectionName = collectionMap[kind];
  const constraints: QueryConstraint[] = [firestoreLimit(limitCount)];

  // Add ordering
  if (kind === 'businesses') {
    constraints.push(orderBy('createdAtMs', 'desc'));
  } else if (kind === 'subscriptions') {
    constraints.push(orderBy('createdAtMs', 'desc'));
  } else if (kind === 'payments') {
    constraints.push(orderBy('receivedAtMs', 'desc'));
  } else if (kind === 'activity') {
    constraints.push(orderBy('timestampMs', 'desc'));
  }

  // Add filters if provided
  if (filters) {
    for (const [field, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') {
        constraints.push(where(field, '==', value));
      }
    }
  }

  const q = query(collection(db, collectionName), ...constraints);
  const snapshot = await getDocs(q);

  const items = snapshot.docs.map(doc => toAdminRow(doc.id, doc.data()));

  return {
    items,
    hasMore: items.length >= limitCount,
    offset: 0,
    limit: limitCount,
  };
}

// ============================================================================
// SUBSCRIPTION OPERATIONS
// ============================================================================

export interface CreateSubscriptionPayload {
  phoneE164: string;
  planTier: 'FREE' | 'PRO' | 'ENTERPRISE' | 'TRIAL';
  durationDays: number;
  amountChargedMinor: number;
  currencyCode: string;
  paymentMethod: string | null;
  paymentReference: string | null;
  note: string | null;
}

export interface CreateSubscriptionResult {
  subscriptionId: string;
  paymentId: string | null;
}

export async function createSubscription(payload: CreateSubscriptionPayload): Promise<CreateSubscriptionResult> {
  const adminUid = await ensureAdmin();
  const db = getDb();

  const now = Date.now();
  const startsAtMs = now;
  const expiresAtMs = now + payload.durationDays * 86_400_000;

  // Note: Without Cloud Functions, we cannot hash phone numbers securely
  // The phoneHash field will be empty, and phone-based lookup will not work
  const subscriptionData = {
    phoneE164: payload.phoneE164,
    phoneHash: '', // Cannot generate securely client-side
    ownerUid: null,
    businessId: null,
    planTier: payload.planTier,
    status: 'PENDING_CLAIM',
    startsAtMs,
    expiresAtMs,
    startsAt: new Date(startsAtMs).toISOString(),
    expiresAt: new Date(expiresAtMs).toISOString(),
    amountChargedMinor: payload.amountChargedMinor,
    currencyCode: payload.currencyCode,
    paymentMethod: payload.paymentMethod,
    paymentReference: payload.paymentReference,
    note: payload.note,
    createdByAdminUid: adminUid,
    createdAtMs: now,
    updatedAtMs: now,
    history: [{
      action: 'CREATED',
      atMs: now,
      byAdminUid: adminUid,
    }],
  };

  // Use transaction for atomic writes
  const result = await runTransaction(db, async (transaction) => {
    // Create subscription
    const subscriptionRef = doc(collection(db, 'subscriptions'));
    transaction.set(subscriptionRef, { ...subscriptionData, id: subscriptionRef.id });

    let paymentId: string | null = null;

    // Create payment record if amount > 0
    if (payload.amountChargedMinor > 0) {
      const paymentRef = doc(collection(db, 'subscriptionPayments'));
      paymentId = paymentRef.id;
      
      transaction.set(paymentRef, {
        id: paymentId,
        subscriptionId: subscriptionRef.id,
        phoneHash: '', // Cannot generate securely client-side
        amountReceivedMinor: payload.amountChargedMinor,
        currencyCode: payload.currencyCode,
        paymentMethod: payload.paymentMethod,
        paymentReference: payload.paymentReference,
        receivedAtMs: now,
        recordedByAdminUid: adminUid,
        confirmed: true,
        status: 'CONFIRMED',
        createdAtMs: now,
      });
    }

    // Create audit log
    const auditRef = doc(collection(db, 'adminAuditLogs'));
    transaction.set(auditRef, {
      id: auditRef.id,
      action: 'SUBSCRIPTION_CREATED',
      actorUid: adminUid,
      actorAdminUid: adminUid,
      actorRole: 'ADMIN',
      summary: `Created ${payload.planTier} subscription for ${payload.phoneE164}`,
      targetSubscriptionId: subscriptionRef.id,
      targetBusinessId: null,
      targetPaymentId: paymentId,
      targetPhoneHash: null,
      changes: { planTier: payload.planTier, durationDays: payload.durationDays },
      timestampMs: now,
      timestamp: new Date(now).toISOString(),
    });

    return { subscriptionId: subscriptionRef.id, paymentId };
  });

  return result;
}

export interface ManageSubscriptionPayload {
  subscriptionId: string;
  action: ManageAction;
  extensionDays?: number;
  newPlanTier?: string;
  reason?: string;
}

export async function manageSubscription(payload: ManageSubscriptionPayload): Promise<void> {
  const adminUid = await ensureAdmin();
  const db = getDb();

  const subscriptionRef = doc(db, 'subscriptions', payload.subscriptionId);
  const subscriptionSnap = await getDoc(subscriptionRef);

  if (!subscriptionSnap.exists()) {
    throw new Error('Subscription not found');
  }

  const subscription = subscriptionSnap.data();
  const now = Date.now();
  let newStatus = subscription.status;
  let newExpiresAtMs = subscription.expiresAtMs;
  let newPlanTier = subscription.planTier;

  switch (payload.action) {
    case 'RENEW':
    case 'EXTEND':
      if (payload.extensionDays) {
        newExpiresAtMs = subscription.expiresAtMs + payload.extensionDays * 86_400_000;
        newStatus = 'ACTIVE';
      }
      break;
    case 'CHANGE_PLAN':
      if (payload.newPlanTier) {
        newPlanTier = payload.newPlanTier;
      }
      break;
    case 'SUSPEND':
      newStatus = 'SUSPENDED';
      break;
    case 'REACTIVATE':
      newStatus = 'ACTIVE';
      break;
    case 'CANCEL':
      newStatus = 'CANCELLED';
      break;
  }

  await runTransaction(db, async (transaction) => {
    const historyEntry = {
      action: payload.action,
      atMs: now,
      byAdminUid: adminUid,
      fromStatus: subscription.status,
      toStatus: newStatus,
    };

    transaction.update(subscriptionRef, {
      status: newStatus,
      expiresAtMs: newExpiresAtMs,
      expiresAt: new Date(newExpiresAtMs).toISOString(),
      planTier: newPlanTier,
      updatedAtMs: now,
      history: [...(subscription.history || []), historyEntry],
    });

    // Create audit log
    const auditRef = doc(collection(db, 'adminAuditLogs'));
    transaction.set(auditRef, {
      id: auditRef.id,
      action: `SUBSCRIPTION_${payload.action}`,
      actorUid: adminUid,
      actorAdminUid: adminUid,
      actorRole: 'ADMIN',
      summary: `${payload.action} subscription ${payload.subscriptionId}`,
      targetSubscriptionId: payload.subscriptionId,
      targetBusinessId: subscription.businessId,
      targetPaymentId: null,
      targetPhoneHash: null,
      changes: { action: payload.action, reason: payload.reason },
      timestampMs: now,
      timestamp: new Date(now).toISOString(),
    });
  });
}

export interface RecordPaymentPayload {
  subscriptionId: string;
  amountReceivedMinor: number;
  currencyCode: string;
  paymentMethod: string | null;
  paymentReference: string | null;
  receivedAtMs: number;
  note: string | null;
}

export async function recordSubscriptionPayment(payload: RecordPaymentPayload): Promise<string> {
  const adminUid = await ensureAdmin();
  const db = getDb();

  const now = Date.now();
  
  const result = await runTransaction(db, async (transaction) => {
    // Create payment record
    const paymentRef = doc(collection(db, 'subscriptionPayments'));
    
    transaction.set(paymentRef, {
      id: paymentRef.id,
      subscriptionId: payload.subscriptionId,
      phoneHash: '', // Cannot generate securely client-side
      amountReceivedMinor: payload.amountReceivedMinor,
      currencyCode: payload.currencyCode,
      paymentMethod: payload.paymentMethod,
      paymentReference: payload.paymentReference,
      receivedAtMs: payload.receivedAtMs,
      recordedByAdminUid: adminUid,
      confirmed: true,
      status: 'CONFIRMED',
      createdAtMs: now,
    });

    // Create audit log
    const auditRef = doc(collection(db, 'adminAuditLogs'));
    transaction.set(auditRef, {
      id: auditRef.id,
      action: 'PAYMENT_RECORDED',
      actorUid: adminUid,
      actorAdminUid: adminUid,
      actorRole: 'ADMIN',
      summary: `Recorded payment of ${payload.amountReceivedMinor} ${payload.currencyCode}`,
      targetSubscriptionId: payload.subscriptionId,
      targetBusinessId: null,
      targetPaymentId: paymentRef.id,
      targetPhoneHash: null,
      changes: { amount: payload.amountReceivedMinor, currency: payload.currencyCode },
      timestampMs: now,
      timestamp: new Date(now).toISOString(),
    });

    return paymentRef.id;
  });

  return result;
}

export interface CorrectPaymentPayload {
  paymentId: string;
  subscriptionId: string;
  type: 'VOID' | 'ADJUSTMENT';
  amountDeltaMinor: number;
  reason: string | null;
}

export async function correctSubscriptionPayment(payload: CorrectPaymentPayload): Promise<string> {
  const adminUid = await ensureAdmin();
  const db = getDb();

  const now = Date.now();

  // WARNING: Without Cloud Functions, we cannot validate that correction doesn't exceed original payment
  // This is a security limitation of Spark plan
  
  const result = await runTransaction(db, async (transaction) => {
    // Create correction record
    const correctionRef = doc(collection(db, 'subscriptionPaymentCorrections'));
    
    transaction.set(correctionRef, {
      id: correctionRef.id,
      paymentId: payload.paymentId,
      subscriptionId: payload.subscriptionId,
      type: payload.type,
      amountDeltaMinor: payload.amountDeltaMinor,
      reason: payload.reason,
      recordedByAdminUid: adminUid,
      createdAtMs: now,
    });

    // Create audit log
    const auditRef = doc(collection(db, 'adminAuditLogs'));
    transaction.set(auditRef, {
      id: auditRef.id,
      action: 'PAYMENT_CORRECTED',
      actorUid: adminUid,
      actorAdminUid: adminUid,
      actorRole: 'ADMIN',
      summary: `${payload.type} correction of ${payload.amountDeltaMinor}`,
      targetSubscriptionId: payload.subscriptionId,
      targetBusinessId: null,
      targetPaymentId: payload.paymentId,
      targetPhoneHash: null,
      changes: { type: payload.type, delta: payload.amountDeltaMinor, reason: payload.reason },
      timestampMs: now,
      timestamp: new Date(now).toISOString(),
    });

    return correctionRef.id;
  });

  return result;
}

// ============================================================================
// SUBSCRIPTION SEARCH/LOOKUP
// ============================================================================

/**
 * Search subscriptions by phone number.
 * 
 * LIMITATION: Without Cloud Functions, we cannot hash phone numbers securely.
 * This searches by plaintext phoneE164 field, which is less efficient.
 */
export async function searchSubscriptionsByPhone(phoneE164: string): Promise<AdminRow[]> {
  await ensureAdmin();
  const db = getDb();

  const q = query(
    collection(db, 'subscriptions'),
    where('phoneE164', '==', phoneE164),
    orderBy('createdAtMs', 'desc')
  );

  const snapshot = await getDocs(q);
  return snapshot.docs.map(doc => toAdminRow(doc.id, doc.data()));
}

export async function getSubscriptionById(subscriptionId: string): Promise<AdminRow | null> {
  await ensureAdmin();
  const db = getDb();

  const docRef = doc(db, 'subscriptions', subscriptionId);
  const docSnap = await getDoc(docRef);

  if (!docSnap.exists()) {
    return null;
  }

  return toAdminRow(docSnap.id, docSnap.data());
}

// ============================================================================
// ADMIN MANAGEMENT (Firestore direct)
// ============================================================================

export interface AdminDoc {
  id: string;
  email: string;
  role: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
  capabilities: string[];
  status: 'ACTIVE' | 'DISABLED';
  parentAdminId: string | null;
  createdAtMs: number;
  createdAt: string;
  version: number;
}

export async function listAdmins(): Promise<AdminDoc[]> {
  await ensureAdmin();
  const db = getDb();

  const q = query(collection(db, 'admins'), orderBy('createdAtMs', 'desc'));
  const snapshot = await getDocs(q);
  return snapshot.docs.map(doc => ({ id: doc.id, ...doc.data() })) as AdminDoc[];
}

export async function createAdmin(data: {
  uid: string;
  email: string;
  role: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
  capabilities: string[];
}): Promise<AdminDoc> {
  const adminUid = await ensureAdmin();
  const db = getDb();
  const now = Date.now();

  const adminRef = doc(db, 'admins', data.uid);
  await setDoc(adminRef, {
    email: data.email,
    role: data.role,
    capabilities: data.capabilities,
    status: 'ACTIVE',
    parentAdminId: adminUid,
    createdAtMs: now,
    createdAt: new Date(now).toISOString(),
    version: 1,
  });

  // Audit log
  const auditRef = doc(collection(db, 'adminAuditLogs'));
  await setDoc(auditRef, {
    id: auditRef.id,
    action: 'ADMIN_CREATED',
    actorUid: adminUid,
    actorAdminUid: adminUid,
    actorRole: 'ADMIN',
    summary: `Created ${data.role} admin ${data.email}`,
    targetSubscriptionId: null,
    targetBusinessId: null,
    targetPaymentId: null,
    targetPhoneHash: null,
    changes: { role: data.role, capabilities: data.capabilities },
    timestampMs: now,
    timestamp: new Date(now).toISOString(),
  });

  return { id: data.uid, ...data, parentAdminId: adminUid, createdAtMs: now, createdAt: new Date(now).toISOString(), version: 1, status: 'ACTIVE' };
}

export async function updateAdmin(uid: string, data: {
  version: number;
  role?: 'SUPER_ADMIN' | 'SUB_ADMIN' | 'WORKER';
  capabilities?: string[];
  status?: 'ACTIVE' | 'DISABLED';
}): Promise<void> {
  const adminUid = await ensureAdmin();
  const db = getDb();
  const now = Date.now();

  const adminRef = doc(db, 'admins', uid);
  const adminSnap = await getDoc(adminRef);

  if (!adminSnap.exists()) {
    throw new Error('Admin not found');
  }

  const current = adminSnap.data();
  const newVersion = current.version + 1;

  const updates: Record<string, unknown> = { version: newVersion, updatedAtMs: now };
  if (data.role) updates.role = data.role;
  if (data.capabilities) updates.capabilities = data.capabilities;
  if (data.status) updates.status = data.status;

  await updateDoc(adminRef, updates);

  // Audit log
  const auditRef = doc(collection(db, 'adminAuditLogs'));
  await setDoc(auditRef, {
    id: auditRef.id,
    action: 'ADMIN_UPDATED',
    actorUid: adminUid,
    actorAdminUid: adminUid,
    actorRole: 'ADMIN',
    summary: `Updated admin ${uid}`,
    targetSubscriptionId: null,
    targetBusinessId: null,
    targetPaymentId: null,
    targetPhoneHash: null,
    changes: { ...data, previousVersion: current.version },
    timestampMs: now,
    timestamp: new Date(now).toISOString(),
  });
}

export async function deleteAdmin(uid: string): Promise<void> {
  const adminUid = await ensureAdmin();
  const db = getDb();

  const adminRef = doc(db, 'admins', uid);
  await deleteDoc(adminRef);

  // Audit log
  const auditRef = doc(collection(db, 'adminAuditLogs'));
  await setDoc(auditRef, {
    id: auditRef.id,
    action: 'ADMIN_DELETED',
    actorUid: adminUid,
    actorAdminUid: adminUid,
    actorRole: 'ADMIN',
    summary: `Deleted admin ${uid}`,
    targetSubscriptionId: null,
    targetBusinessId: null,
    targetPaymentId: null,
    targetPhoneHash: null,
    changes: {},
    timestampMs: Date.now(),
    timestamp: new Date().toISOString(),
  });
}
