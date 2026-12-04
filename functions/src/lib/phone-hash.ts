import * as crypto from 'crypto';
import * as functions from 'firebase-functions';

function isCloudRuntime(): boolean {
  return Boolean(process.env.FUNCTION_TARGET || process.env.K_SERVICE);
}

/**
 * Get phone hash secret from environment or Firebase runtime config.
 */
function getPhoneSecret(): string {
  if (process.env.PHONE_HASH_SECRET) {
    return process.env.PHONE_HASH_SECRET;
  }

  try {
    const config = functions.config();
    if (config?.phone?.secret) {
      return String(config.phone.secret);
    }
  } catch {
    // functions.config() may not be available in unit test or Functions v2 environments
  }

  if (isCloudRuntime()) {
    throw new Error('PHONE_HASH_SECRET is not configured in Firebase Secrets');
  }

  return 'dev-secret-not-for-production';
}

/**
 * Hash phone number using HMAC-SHA-256 (Blueprint V3.2 specification).
 */
export function hashPhone(phoneE164: string): string {
  const secret = getPhoneSecret();
  return crypto.createHmac('sha256', secret).update(phoneE164).digest('hex');
}

/**
 * Legacy SHA-256(phone + secret) lookup helper for backward compatibility with older index records.
 */
export function hashPhoneLegacy(phoneE164: string): string {
  const secret = getPhoneSecret();
  return crypto.createHash('sha256').update(phoneE164 + secret).digest('hex');
}

/**
 * Validate E.164 phone format.
 */
export function isValidE164(phone: string): boolean {
  return /^\+[1-9][0-9]{7,14}$/.test(phone);
}
