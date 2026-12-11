export type PageId =
  | 'dashboard'
  | 'users'
  | 'businesses'
  | 'operations'
  | 'subscriptions'
  | 'phone-search'
  | 'payments'
  | 'activity'
  | 'admin-management'
  | 'plan-editor'
  | 'audit-logs'
  | 'notifications'
  | 'errors';

/** A row returned by an admin callable. Field names come from Firestore, so reads stay defensive. */
export interface AdminRow {
  id: string;
  [key: string]: unknown;
}

export interface ListResult {
  items: AdminRow[];
  hasMore: boolean;
  offset: number;
  limit: number;
}

export interface DashboardData {
  registeredBusinesses: number;
  newBusinessesToday: number;
  newBusinessesYesterday: number;
  activeSubscriptions: number;
  trialSubscriptions: number;
  freeBusinesses: number;
  expiringSoon: number;
  pendingClaim: number;
  pendingBusiness: number;
  suspended: number;
  revenueMinor: number;
  revenueByCurrency: { currencyCode: string; minor: number }[];
  revenueChangePercent: number | null;
  businessGrowthPercent: number | null;
  currencyCode: string;
  distribution: { label: string; count: number }[];
  generatedAt: string;
  timeZone: string;
  queryLimit: number;
}

export interface BusinessSummary {
  total: number;
  active: number;
  freePlan: number;
  paidPlans: number;
}

export interface PaymentSummary {
  collectedThisMonth: number;
  collectedThisWeek: number;
  outstanding: number;
  paymentRecords: number;
}

export type ManageAction = 'RENEW' | 'EXTEND' | 'CHANGE_PLAN' | 'SUSPEND' | 'REACTIVATE' | 'CANCEL';
