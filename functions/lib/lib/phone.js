"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.PHONE_HASH_KEY_VERSION = exports.PHONE_HASH_ALGORITHM = void 0;
exports.validatePhoneHashSecret = validatePhoneHashSecret;
exports.normalizePhoneE164 = normalizePhoneE164;
exports.hashPhoneE164 = hashPhoneE164;
exports.phoneIndexId = phoneIndexId;
exports.legacyHashPhoneE164 = legacyHashPhoneE164;
exports.legacyPhoneIndexId = legacyPhoneIndexId;
const node_crypto_1 = require("node:crypto");
const max_1 = require("libphonenumber-js/max");
/** Current phone hash algorithm version. */
exports.PHONE_HASH_ALGORITHM = 'HMAC-SHA256';
exports.PHONE_HASH_KEY_VERSION = 1;
/** Minimum secret length in bytes. */
const SECRET_MIN_BYTES = 32;
/**
 * Validates the HMAC secret from the provided value.
 * Throws if the secret is missing or insufficiently long.
 */
function validatePhoneHashSecret(secret) {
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
function normalizePhoneE164(input) {
    if (typeof input !== 'string' || !input.trim()) {
        return null;
    }
    const parsed = (0, max_1.parsePhoneNumberFromString)(input.trim(), 'IN');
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
function hashPhoneE164(phoneE164, secret) {
    const validatedSecret = validatePhoneHashSecret(secret);
    return (0, node_crypto_1.createHmac)('sha256', validatedSecret).update(phoneE164, 'utf8').digest('hex');
}
/**
 * Constructs the versioned phone index document ID.
 * Format: hmac_v1_<64-character-hex-digest>
 */
function phoneIndexId(phoneE164, secret) {
    const normalized = normalizePhoneE164(phoneE164);
    if (!normalized) {
        throw new Error('Invalid phone number for index ID');
    }
    const hash = hashPhoneE164(normalized, secret);
    return `hmac_v${exports.PHONE_HASH_KEY_VERSION}_${hash}`;
}
/**
 * Legacy SHA-256 hash for migration - hashes the input directly without normalization.
 * This matches the original implementation behavior.
 */
function legacyHashPhoneE164(phoneE164) {
    return (0, node_crypto_1.createHash)('sha256').update(phoneE164, 'utf8').digest('hex');
}
/**
 * Constructs the legacy SHA-256 phone index document ID for migration.
 * Uses the NEW normalization (libphonenumber-js) to match what would be stored.
 * Format: sha256_<64-character-hex-digest>
 */
function legacyPhoneIndexId(phoneE164) {
    const normalized = normalizePhoneE164(phoneE164);
    if (!normalized) {
        throw new Error('Invalid phone number for legacy index ID');
    }
    const hash = (0, node_crypto_1.createHash)('sha256').update(normalized, 'utf8').digest('hex');
    return `sha256_${hash}`;
}
//# sourceMappingURL=phone.js.map