import { createHmac, createHash } from 'node:crypto';
import { parsePhoneNumberFromString } from 'libphonenumber-js/max';

/** Current phone hash algorithm version. */
export const PHONE_HASH_ALGORITHM = 'HMAC-SHA256';
export const PHONE_HASH_KEY_VERSION = 1;

/** Minimum secret length in bytes. */
const SECRET_MIN_BYTES = 32;

/**
 * Validates the HMAC secret from the provided value.
 * Throws if the secret is missing or insufficiently long.
 */
export function validatePhoneHashSecret(secret: unknown): string {
  if (typeof secret !== 'string') {
    throw new Error('Invalid PHONE_HASH_SECRET');
  }
  if (Buffer.byteLength(secret, 'utf8') < SECRET_MIN_BYTES) {
    throw new Error('Invalid PHONE_HASH_SECRET');
  }
  return secret;
}

/**
 * Authoritative E.164 normalization using libphonenumber-js.
 * The admin web client has a display-only copy;
 * only this backend result is stored and used as an identity key.
 */
export function normalizePhoneE164(input: unknown): string | null {
  if (typeof input !== 'string' || !input.trim()) {
    return null;
  }

  const parsed = parsePhoneNumberFromString(input.trim(), 'IN');

  if (!parsed || !parsed.isValid()) {
    return null;
  }

  if (parsed.ext) {
    return null;
  }

  // Additional validation: Indian mobile numbers must start with 6-9
  // (libphonenumber-js accepts any 10-digit number for IN region)
  if (parsed.country === 'IN') {
    const nationalNumber = parsed.nationalNumber;
    if (nationalNumber && !/^[6-9]\d{9}$/.test(nationalNumber)) {
      return null;
    }
  }

  return parsed.number;
}

/**
 * One-way private lookup key using HMAC-SHA256 with a server-side secret.
 * Never accept a client-supplied hash as proof of identity.
 * The secret must be provided by the caller (from Firebase Secret Manager).
 */
export function hashPhoneE164(phoneE164: string, secret: string): string {
  const validatedSecret = validatePhoneHashSecret(secret);
  return createHmac('sha256', validatedSecret).update(phoneE164, 'utf8').digest('hex');
}

/**
 * Constructs the versioned phone index document ID.
 * Format: hmac_v1_<64-character-hex-digest>
 */
export function phoneIndexId(phoneE164: string, secret: string): string {
  const normalized = normalizePhoneE164(phoneE164);
  if (!normalized) {
    throw new Error('Invalid phone number for index ID');
  }
  const hash = hashPhoneE164(normalized, secret);
  return `hmac_v${PHONE_HASH_KEY_VERSION}_${hash}`;
}

/**
 * Legacy SHA-256 hash for migration - hashes the input directly without normalization.
 * This matches the original implementation behavior.
 */
export function legacyHashPhoneE164(phoneE164: string): string {
  return createHash('sha256').update(phoneE164, 'utf8').digest('hex');
}

/**
 * Constructs the legacy SHA-256 phone index document ID for migration.
 * Uses the NEW normalization (libphonenumber-js) to match what would be stored.
 * Format: sha256_<64-character-hex-digest>
 */
export function legacyPhoneIndexId(phoneE164: string): string {
  const normalized = normalizePhoneE164(phoneE164);
  if (!normalized) {
    throw new Error('Invalid phone number for legacy index ID');
  }
  const hash = createHash('sha256').update(normalized, 'utf8').digest('hex');
  return `sha256_${hash}`;
}