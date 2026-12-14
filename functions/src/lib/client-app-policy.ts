import { compareSemver } from '../middleware/sanitize';
import type { ClientAppPolicyDoc } from '../types';

export function validVersionCode(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isSafeInteger(value) && value > 0 ? value : undefined;
}

export function appUpdateUrl(value: unknown): string | undefined {
  if (typeof value !== 'string') return undefined;
  const url = value.trim();
  if (!/^https:\/\/[^\s]+$/i.test(url) || url.length > 500) return undefined;
  try {
    const parsed = new URL(url);
    return parsed.hostname && !parsed.username && !parsed.password ? url : undefined;
  } catch {
    return undefined;
  }
}

export function isAppBelowMinimum(
  policy: Pick<ClientAppPolicyDoc, 'minSupportedAppVersion' | 'minVersionCode'>,
  versionName: string,
  versionCode?: number,
): boolean {
  const minimum = validVersionCode(policy.minVersionCode);
  const installed = validVersionCode(versionCode);
  return compareSemver(versionName || '0.0.0', policy.minSupportedAppVersion) < 0
    || (minimum !== undefined && (installed === undefined || installed < minimum));
}

export function appUpdateRequiredMessage(policy: ClientAppPolicyDoc): string {
  const minBuild = policy.minVersionCode ? `, build ${policy.minVersionCode} or later` : '';
  return `App update required (minimum v${policy.minSupportedAppVersion}${minBuild})`;
}
