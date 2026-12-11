import type { BusinessAccessOverrides } from '../types';

export function activeAccessOverrides(
  overrides: BusinessAccessOverrides | undefined,
  now = Date.now(),
): BusinessAccessOverrides | undefined {
  if (!overrides?.expiresAt) return overrides;
  return Date.parse(overrides.expiresAt) > now ? overrides : undefined;
}
