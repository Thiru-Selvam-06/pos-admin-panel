import { useCallback, useEffect, useState } from 'react';
import { apiClient } from '../lib/api-client';
import type { Admin, Business, Subscription, Plan, Payment, Stats, AuditLog } from '@pos-admin/shared';

export interface ApiCallState<T> {
  data: T | null;
  loading: boolean;
  error: string | null;
  reload: () => void;
}

/**
 * Generic hook wrapper around any async fetch function.
 * Provides { data, loading, error, reload } with cancellation safety.
 */
function useApiCall<T>(fetchFn: () => Promise<T>, enabled = true): ApiCallState<T> {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(enabled);
  const [error, setError] = useState<string | null>(null);
  const [revision, setRevision] = useState(0);

  const reload = useCallback(() => setRevision((v) => v + 1), []);

  useEffect(() => {
    if (!enabled) {
      setLoading(false);
      return;
    }
    let active = true;
    setLoading(true);
    setError(null);

    const load = async (): Promise<void> => {
      try {
        const result = await fetchFn();
        if (active) setData(result);
      } catch (callError: unknown) {
        if (active) {
          setData(null);
          setError(callError instanceof Error ? callError.message : 'Unable to load data.');
        }
      } finally {
        if (active) setLoading(false);
      }
    };

    void load();
    return () => { active = false; };
  }, [fetchFn, enabled, revision]);

  return { data, loading, error, reload };
}

// ==================== Stats ====================

export function useStats(): ApiCallState<Stats> {
  return useApiCall(() => apiClient.getStats());
}

// ==================== Businesses ====================

export function useBusinesses(params?: {
  pageSize?: number;
  cursor?: string;
  status?: 'ACTIVE' | 'SUSPENDED';
}): ApiCallState<{ businesses: Business[]; nextCursor?: string }> {
  return useApiCall(() => apiClient.listBusinesses(params));
}

export function useBusiness(businessId: string | null | undefined): ApiCallState<Business> {
  return useApiCall(
    () => apiClient.getBusiness(businessId!),
    !!businessId,
  );
}

// ==================== Admins ====================

export function useAdmins(params?: {
  pageSize?: number;
  cursor?: string;
}): ApiCallState<{ admins: Admin[]; nextCursor?: string }> {
  return useApiCall(() => apiClient.listAdmins(params));
}

// ==================== Plans ====================

export function usePlans(): ApiCallState<{ plans: Plan[] }> {
  return useApiCall(() => apiClient.listPlans());
}

// ==================== Subscriptions ====================

export function useSubscription(businessId: string | null | undefined): ApiCallState<Subscription> {
  return useApiCall(
    () => apiClient.getSubscription(businessId!),
    !!businessId,
  );
}

// ==================== Payments ====================

export function usePayments(params?: {
  businessId?: string;
  pageSize?: number;
  cursor?: string;
}): ApiCallState<{ payments: Payment[]; nextCursor?: string }> {
  return useApiCall(() => apiClient.listPayments(params));
}

// ==================== Audit Logs ====================

export function useAuditLogs(params?: {
  pageSize?: number;
  cursor?: string;
  action?: string;
  actor?: string;
}): ApiCallState<{ logs: AuditLog[]; nextCursor?: string }> {
  return useApiCall(() => apiClient.listAuditLogs(params));
}
