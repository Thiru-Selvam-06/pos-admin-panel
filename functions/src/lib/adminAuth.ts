import { HttpsError } from 'firebase-functions/v2/https';
import { normalizePhoneE164 } from './phone';

export interface AuthContextLike {
  auth?: { uid: string; token: Record<string, unknown> } | null;
  data?: unknown;
}

/** Firebase only sets `phone_number` in the ID token after phone verification/linking. */
export function getVerifiedPhone(
  context: AuthContextLike,
  userRecord?: { phoneNumber?: string | null } | null,
): string | null {
  const tokenPhone = context.auth?.token?.['phone_number'];
  if (typeof tokenPhone !== 'string') return null;
  const normalized = normalizePhoneE164(tokenPhone);
  if (!normalized) return null;
  if (userRecord && userRecord.phoneNumber && normalizePhoneE164(userRecord.phoneNumber) !== normalized) {
    return null;
  }
  return normalized;
}

/**
 * Every privileged callable calls this first. A browser route guard is not an authorization boundary.
 * Strict boolean check prevents a spoofed string claim from being accepted.
 */
export function requireAdmin(context: AuthContextLike): string {
  const auth = context.auth;
  if (!auth || !auth.uid || auth.token?.['admin'] !== true) {
    throw new HttpsError('permission-denied', 'Administrator access required');
  }
  return auth.uid;
}
