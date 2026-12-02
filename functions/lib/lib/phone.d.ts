/** Current phone hash algorithm version. */
export declare const PHONE_HASH_ALGORITHM = "HMAC-SHA256";
export declare const PHONE_HASH_KEY_VERSION = 1;
/**
 * Validates the HMAC secret from the provided value.
 * Throws if the secret is missing or insufficiently long.
 */
export declare function validatePhoneHashSecret(secret: unknown): string;
/**
 * Authoritative E.164 normalization using libphonenumber-js.
 * The admin web client has a display-only copy;
 * only this backend result is stored and used as an identity key.
 */
export declare function normalizePhoneE164(input: unknown): string | null;
/**
 * One-way private lookup key using HMAC-SHA256 with a server-side secret.
 * Never accept a client-supplied hash as proof of identity.
 * The secret must be provided by the caller (from Firebase Secret Manager).
 */
export declare function hashPhoneE164(phoneE164: string, secret: string): string;
/**
 * Constructs the versioned phone index document ID.
 * Format: hmac_v1_<64-character-hex-digest>
 */
export declare function phoneIndexId(phoneE164: string, secret: string): string;
/**
 * Legacy SHA-256 hash for migration - hashes the input directly without normalization.
 * This matches the original implementation behavior.
 */
export declare function legacyHashPhoneE164(phoneE164: string): string;
/**
 * Constructs the legacy SHA-256 phone index document ID for migration.
 * Uses the NEW normalization (libphonenumber-js) to match what would be stored.
 * Format: sha256_<64-character-hex-digest>
 */
export declare function legacyPhoneIndexId(phoneE164: string): string;
