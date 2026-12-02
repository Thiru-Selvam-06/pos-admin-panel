/**
 * Firestore Client SDK Read-Only Operations
 * 
 * SECURITY MODEL:
 * - All functions verify admin custom claim via ensureAdmin()
 * - Only reads - NO writes
 * - NO phone hashing (server-side only)
 * - NO access to subscriptionPhoneIndex collection
 * - Query limits prevent loading entire collections
 * 
 * Cloud Functions handle ALL sensitive operations:
 * - createSubscription (phone hashing)
 * - claimSubscription (atomic transactions)
 * - recordSubscriptionPayment (ledger integrity)
 * - etc.
 */

import {
  collection,
  getDocs,
  limit as firestoreLimit,
  orderBy,
  query,
  where,
  type QueryConstraint,
  type Timestamp,
} from 'firebase/firestore';
import { auth, firestore } from './firebase';
import type { AdminRow, DashboardData, ListResult } from './types';

/** Maximum documents to query per request */
const MAX_QUERY_LIMIT = 500;
const DEFAULT_LIMIT = 100;

/**
 * Verifies the current user has admin custom claim.
 * CRITICAL: Must be called by every function in this file.
 * @throws Error if not admin or not signed in
 */
async function ensureAdmin(): Promise<void> {
  const user = auth.currentUser;
  if (!user) {
    throw new Error('Authentication required');
  }

  const tokenResult = await user.getIdTokenResult();
  if (!tokenResult.claims.admin) {
    throw new Error('Admin access required');
  }
}

/**
 * Converts Firestore document to AdminRow format
 */
function docToRow(doc: { id: string; data: () => Record<string, unknown> }): AdminRow {
  return {
    id: doc.id,
    ...doc.data(),
  };
}

/**
 * Extracts milliseconds from various timestamp formats
 */
function fieldValueMs(value: unknown): number {
  if (typeof value === 'number' && Number.isFinite(value)) {
    return value < 100_000_000_000 ? value * 1000 : value;
  }
  if (typeof value === 'string') {
    const parsed = Date.parse(value);
    return Number.isNaN(parsed) ? 0 : parsed;
  }
  if (value && typeof value === 'object' && 'toMillis' in value) {
    return (value as Timestamp).toMillis();
  }
  return 0;
}

/**
 * Safe text extraction with length limit
 */
function safeText(value: unknown): string {
  if (typeof value === 'string') {
    return value.slice(0, 500);
  }
  return '';
}

/**
 * Fetches all businesses and aggregates dashboard metrics
 * @param timeZone Timezone for date calculations (e.g., 'Asia/Kolkata')
 */
export async function getAdminDashboard(timeZone: string): Promise<DashboardData> {
  await ensureAdmin();

  const nowMs = Date.now();
  const todayStart = new Date(nowMs);
  todayStart.setHours(0, 0, 0, 0);
  const todayStartMs = todayStart.getTime();
  const yesterdayStartMs = todayStartMs - 86400000;

  // Fetch all businesses
  const businessesRef = collection(firestore, 'businesses');
  const businessesQuery = query(
    businessesRef,
    orderBy('createdAtMs', 'desc'),
    firestoreLimit(MAX_QUERY_LIMIT)
  );
  const businessesSnapshot = await getDocs(businessesQuery);
  const businesses = businessesSnapshot.docs.map(docToRow);

  // Fetch all subscriptions
  const subscriptionsRef = collection(firestore, 'subscriptions');
  const subscriptionsQuery = query(
    subscriptionsRef,
    orderBy('createdAtMs', 'desc'),
    firestoreLimit(MAX_QUERY_LIMIT)
  );
  const subscriptionsSnapshot = await getDocs(subscriptionsQuery);
  const subscriptions = subscriptionsSnapshot.docs.map(docToRow);

  // Fetch all payments
  const paymentsRef = collection(firestore, 'subscriptionPayments');
  const paymentsQuery = query(
    paymentsRef,
    orderBy('receivedAtMs', 'desc'),
    firestoreLimit(MAX_QUERY_LIMIT)
  );
  const paymentsSnapshot = await getDocs(paymentsQuery);
  const payments = paymentsSnapshot.docs.map(docToRow);

  // Calculate business metrics
  const registeredBusinesses = businesses.length;
  const newBusinessesToday = businesses.filter(b => fieldValueMs(b.createdAtMs) >= todayStartMs).length;
  const newBusinessesYesterday = businesses.filter(
    b => fieldValueMs(b.createdAtMs) >= yesterdayStartMs && fieldValueMs(b.createdAtMs) < todayStartMs
  ).length;

  // Calculate subscription metrics
  const activeSubscriptions = subscriptions.filter(s => s.status === 'ACTIVE').length;
  const trialSubscriptions = subscriptions.filter(s => s.status === 'TRIAL').length;
  const freeBusinesses = businesses.filter(b => b.planTier === 'FREE').length;
  
  const expiringSoonMs = nowMs + 7 * 86400000; // 7 days from now
  const expiringSoon = subscriptions.filter(s => {
    const expires = fieldValueMs(s.expiresAtMs);
    return s.status === 'ACTIVE' && expires > nowMs && expires <= expiringSoonMs;
  }).length;

  const pendingClaim = subscriptions.filter(s => s.status === 'PENDING_CLAIM').length;
  const pendingBusiness = subscriptions.filter(s => s.status === 'PENDING_BUSINESS').length;
  const suspended = subscriptions.filter(s => s.status === 'SUSPENDED').length;

  // Calculate revenue
  const revenueByCurrency: Record<string, number> = {};
  for (const payment of payments) {
    if (payment.status === 'CONFIRMED') {
      const currency = safeText(payment.currencyCode) || 'INR';
      const amount = typeof payment.amountReceivedMinor === 'number' ? payment.amountReceivedMinor : 0;
      revenueByCurrency[currency] = (revenueByCurrency[currency] || 0) + amount;
    }
  }

  const revenueByCurrencyArray = Object.entries(revenueByCurrency).map(([currencyCode, minor]) => ({
    currencyCode,
    minor,
  }));

  const primaryCurrency = revenueByCurrencyArray[0]?.currencyCode || 'INR';
  const revenueMinor = revenueByCurrency[primaryCurrency] || 0;

  // Plan distribution
  const distribution: { label: string; count: number }[] = [
    { label: 'FREE', count: freeBusinesses },
    { label: 'PRO', count: businesses.filter(b => b.planTier === 'PRO').length },
    { label: 'ENTERPRISE', count: businesses.filter(b => b.planTier === 'ENTERPRISE').length },
  ];

  // Growth calculations (placeholder - would need historical data)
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
    revenueByCurrency: revenueByCurrencyArray,
    revenueChangePercent: null, // Would need historical comparison
    businessGrowthPercent,
    currencyCode: primaryCurrency,
    distribution,
    generatedAt: new Date(nowMs).toISOString(),
    timeZone,
    queryLimit: MAX_QUERY_LIMIT,
  };
}

/**
 * Lists businesses with optional filters
 */
export async function listBusinesses(
  limitCount: number = DEFAULT_LIMIT,
  filters?: Record<string, unknown>
): Promise<ListResult> {
  await ensureAdmin();

  const safeLimit = Math.min(Math.max(1, limitCount), MAX_QUERY_LIMIT);
  const constraints: QueryConstraint[] = [
    orderBy('createdAtMs', 'desc'),
    firestoreLimit(safeLimit),
  ];

  // Apply filters if provided
  if (filters?.status && typeof filters.status === 'string') {
    constraints.unshift(where('status', '==', filters.status));
  }
  if (filters?.planTier && typeof filters.planTier === 'string') {
    constraints.unshift(where('planTier', '==', filters.planTier));
  }

  const businessesRef = collection(firestore, 'businesses');
  const q = query(businessesRef, ...constraints);
  const snapshot = await getDocs(q);

  return {
    items: snapshot.docs.map(docToRow),
    hasMore: snapshot.docs.length === safeLimit,
    offset: 0,
    limit: safeLimit,
  };
}

/**
 * Lists subscriptions with optional filters
 */
export async function listSubscriptions(
  limitCount: number = DEFAULT_LIMIT,
  filters?: Record<string, unknown>
): Promise<ListResult> {
  await ensureAdmin();

  const safeLimit = Math.min(Math.max(1, limitCount), MAX_QUERY_LIMIT);
  const constraints: QueryConstraint[] = [
    orderBy('createdAtMs', 'desc'),
    firestoreLimit(safeLimit),
  ];

  // Apply filters if provided
  if (filters?.status && typeof filters.status === 'string') {
    constraints.unshift(where('status', '==', filters.status));
  }
  if (filters?.planTier && typeof filters.planTier === 'string') {
    constraints.unshift(where('planTier', '==', filters.planTier));
  }

  const subscriptionsRef = collection(firestore, 'subscriptions');
  const q = query(subscriptionsRef, ...constraints);
  const snapshot = await getDocs(q);

  return {
    items: snapshot.docs.map(docToRow),
    hasMore: snapshot.docs.length === safeLimit,
    offset: 0,
    limit: safeLimit,
  };
}

/**
 * Lists subscription payments with optional filters
 */
export async function listPayments(
  limitCount: number = DEFAULT_LIMIT,
  filters?: Record<string, unknown>
): Promise<ListResult> {
  await ensureAdmin();

  const safeLimit = Math.min(Math.max(1, limitCount), MAX_QUERY_LIMIT);
  const constraints: QueryConstraint[] = [
    orderBy('receivedAtMs', 'desc'),
    firestoreLimit(safeLimit),
  ];

  // Apply filters if provided
  if (filters?.status && typeof filters.status === 'string') {
    constraints.unshift(where('status', '==', filters.status));
  }
  if (filters?.subscriptionId && typeof filters.subscriptionId === 'string') {
    constraints.unshift(where('subscriptionId', '==', filters.subscriptionId));
  }

  const paymentsRef = collection(firestore, 'subscriptionPayments');
  const q = query(paymentsRef, ...constraints);
  const snapshot = await getDocs(q);

  return {
    items: snapshot.docs.map(docToRow),
    hasMore: snapshot.docs.length === safeLimit,
    offset: 0,
    limit: safeLimit,
  };
}

/**
 * Lists admin audit logs
 */
export async function listActivity(limitCount: number = DEFAULT_LIMIT): Promise<ListResult> {
  await ensureAdmin();

  const safeLimit = Math.min(Math.max(1, limitCount), MAX_QUERY_LIMIT);

  const logsRef = collection(firestore, 'adminAuditLogs');
  const q = query(logsRef, orderBy('timestampMs', 'desc'), firestoreLimit(safeLimit));
  const snapshot = await getDocs(q);

  return {
    items: snapshot.docs.map(docToRow),
    hasMore: snapshot.docs.length === safeLimit,
    offset: 0,
    limit: safeLimit,
  };
}

/**
 * Searches subscriptions by phone number (E.164 format)
 * 
 * SECURITY NOTE: This searches by phoneE164 field (public within admin context),
 * NOT by phoneHash (which is server-only and stored in subscriptionPhoneIndex).
 * 
 * @param phoneE164 Phone number in E.164 format (e.g., '+919876543210')
 */
export async function searchSubscriptionsByPhone(phoneE164: string): Promise<ListResult> {
  await ensureAdmin();

  if (!phoneE164 || typeof phoneE164 !== 'string' || !phoneE164.startsWith('+')) {
    throw new Error('Phone number must be in E.164 format (e.g., +919876543210)');
  }

  const subscriptionsRef = collection(firestore, 'subscriptions');
  const q = query(
    subscriptionsRef,
    where('phoneE164', '==', phoneE164),
    orderBy('createdAtMs', 'desc'),
    firestoreLimit(50)
  );
  const snapshot = await getDocs(q);

  return {
    items: snapshot.docs.map(docToRow),
    hasMore: false,
    offset: 0,
    limit: 50,
  };
}

/**
 * Unified admin data listing by kind
 */
export async function listAdminData(
  kind: 'businesses' | 'subscriptions' | 'payments' | 'activity',
  limitCount?: number,
  filters?: Record<string, unknown>
): Promise<ListResult> {
  switch (kind) {
    case 'businesses':
      return listBusinesses(limitCount, filters);
    case 'subscriptions':
      return listSubscriptions(limitCount, filters);
    case 'payments':
      return listPayments(limitCount, filters);
    case 'activity':
      return listActivity(limitCount);
    default:
      throw new Error(`Unknown list kind: ${kind}`);
  }
}
