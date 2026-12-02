import { useCallback, useEffect, useState } from 'react';
import { callAdmin, type AdminCallable } from '../lib/api';

export interface AdminCallState<T> {
  data: T | null;
  loading: boolean;
  error: string | null;
  reload: () => void;
}

/**
 * The single hook for admin reads. Every request is an awaited callable, and a
 * failed request is surfaced as an error rather than rendered as an empty/zero dataset.
 */
export function useAdminCall<T>(
  name: AdminCallable,
  payload: object,
  enabled = true,
): AdminCallState<T> {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(enabled);
  const [error, setError] = useState<string | null>(null);
  const [revision, setRevision] = useState(0);
  const serialized = JSON.stringify(payload);

  const reload = useCallback(() => setRevision((value) => value + 1), []);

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
        const result = await callAdmin<object, T>(name, JSON.parse(serialized) as object);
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
  }, [name, serialized, enabled, revision]);

  return { data, loading, error, reload };
}
