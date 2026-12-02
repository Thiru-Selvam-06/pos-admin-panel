import { describe, expect, it } from 'vitest';
import { hashPhoneE164, legacyHashPhoneE164, normalizePhoneE164, validatePhoneHashSecret, phoneIndexId, legacyPhoneIndexId, PHONE_HASH_ALGORITHM, PHONE_HASH_KEY_VERSION } from '../src/lib/phone';

const TEST_SECRET = 'a'.repeat(32); // 32-char test secret
const PHONE = '+919876543210';

describe('normalizePhoneE164 (authoritative backend normalization)', () => {
  it.each([
    ['+91 98765 43210', '+919876543210'],
    ['9876543210', '+919876543210'],
    ['919876543210', '+919876543210'],
    ['+1 (415) 555-2671', '+14155552671'],
  ])('normalizes %s to E.164', (input, expected) => {
    expect(normalizePhoneE164(input)).toBe(expected);
  });

  it.each(['', '   ', '+', '12345', 'abcdef', '0123456789', '1234567890', '+1234567890123456'])(
    'rejects invalid phone %s',
    (input) => {
      expect(normalizePhoneE164(input)).toBeNull();
    },
  );

  it('rejects non-string input instead of coercing it', () => {
    expect(normalizePhoneE164(9876543210)).toBeNull();
    expect(normalizePhoneE164(undefined)).toBeNull();
  });
});

describe('validatePhoneHashSecret', () => {
  it('accepts a valid 32-char secret', () => {
    expect(validatePhoneHashSecret(TEST_SECRET)).toBe(TEST_SECRET);
  });

  it('rejects non-string secret', () => {
    expect(() => validatePhoneHashSecret(123)).toThrow('Invalid PHONE_HASH_SECRET');
    expect(() => validatePhoneHashSecret(null)).toThrow('Invalid PHONE_HASH_SECRET');
    expect(() => validatePhoneHashSecret(undefined)).toThrow('Invalid PHONE_HASH_SECRET');
  });

  it('rejects secret shorter than 32 chars', () => {
    expect(() => validatePhoneHashSecret('a'.repeat(31))).toThrow('Invalid PHONE_HASH_SECRET');
    expect(() => validatePhoneHashSecret('')).toThrow('Invalid PHONE_HASH_SECRET');
  });
});

describe('hashPhoneE164 (HMAC-SHA256)', () => {
  it('produces consistent HMAC for same phone and secret', () => {
    const phone = PHONE;
    const hash1 = hashPhoneE164(phone, TEST_SECRET);
    const hash2 = hashPhoneE164(phone, TEST_SECRET);
    expect(hash1).toBe(hash2);
    expect(hash1).toHaveLength(64); // SHA-256 hex = 64 chars
  });

  it('produces different HMAC for same phone with different secret', () => {
    const phone = PHONE;
    const hash1 = hashPhoneE164(phone, TEST_SECRET);
    const hash2 = hashPhoneE164(phone, 'b'.repeat(32));
    expect(hash1).not.toBe(hash2);
  });

  it('produces different HMAC for different phones with same secret', () => {
    const hash1 = hashPhoneE164(PHONE, TEST_SECRET);
    const hash2 = hashPhoneE164('+919876543211', TEST_SECRET);
    expect(hash1).not.toBe(hash2);
  });

  it('rejects missing secret', () => {
    expect(() => hashPhoneE164(PHONE, '')).toThrow('Invalid PHONE_HASH_SECRET');
    expect(() => hashPhoneE164(PHONE, 'short')).toThrow('Invalid PHONE_HASH_SECRET');
  });

  it('hashes whatever string is passed (validation happens at normalizePhoneE164 layer)', () => {
    // hashPhoneE164 does not validate the phone - it just HMACs the input string
    // Validation is done by normalizePhoneE164 before calling hashPhoneE164
    const hash = hashPhoneE164('invalid-phone', TEST_SECRET);
    expect(hash).toHaveLength(64);
  });

  it('hashes normalized input only, so formatting never changes the lookup key', () => {
    const normalized = normalizePhoneE164('+91 98765 43210');
    expect(hashPhoneE164(normalized!, TEST_SECRET)).toBe(hashPhoneE164(PHONE, TEST_SECRET));
    // Unnormalized input will be rejected by normalizePhoneE164 before hashing
    // This test verifies the normalization behavior
  });
});

describe('legacyHashPhoneE164 (plain SHA-256 for migration)', () => {
  it('produces known legacy hash for migration reference', () => {
    expect(legacyHashPhoneE164(PHONE)).toBe(
      'f3a47ce5ce3d4ca8ad15225a245b2759022f79489f5c62719b8c9490f7aab90e',
    );
  });

  it('produces different hash than HMAC version', () => {
    const legacy = legacyHashPhoneE164(PHONE);
    const hmac = hashPhoneE164(PHONE, TEST_SECRET);
    expect(legacy).not.toBe(hmac);
  });
});

describe('phoneIndexId (versioned HMAC index ID)', () => {
  it('produces versioned index ID with hmac_v1_ prefix', () => {
    const indexId = phoneIndexId(PHONE, TEST_SECRET);
    expect(indexId).toMatch(/^hmac_v1_[a-f0-9]{64}$/);
  });

  it('produces consistent index ID for same phone and secret', () => {
    const id1 = phoneIndexId(PHONE, TEST_SECRET);
    const id2 = phoneIndexId(PHONE, TEST_SECRET);
    expect(id1).toBe(id2);
  });

  it('produces different index ID for different secrets', () => {
    const id1 = phoneIndexId(PHONE, TEST_SECRET);
    const id2 = phoneIndexId(PHONE, 'b'.repeat(32));
    expect(id1).not.toBe(id2);
  });

  it('produces different index ID for different phones', () => {
    const id1 = phoneIndexId(PHONE, TEST_SECRET);
    const id2 = phoneIndexId('+919876543211', TEST_SECRET);
    expect(id1).not.toBe(id2);
  });

  it('rejects invalid phone', () => {
    expect(() => phoneIndexId('invalid-phone', TEST_SECRET)).toThrow('Invalid phone number for index ID');
    expect(() => phoneIndexId('', TEST_SECRET)).toThrow('Invalid phone number for index ID');
  });

  it('matches hashPhoneE164 output in the digest portion', () => {
    const indexId = phoneIndexId(PHONE, TEST_SECRET);
    const hash = hashPhoneE164(PHONE, TEST_SECRET);
    expect(indexId).toBe(`hmac_v${PHONE_HASH_KEY_VERSION}_${hash}`);
  });
});

describe('legacyPhoneIndexId (legacy SHA-256 index ID)', () => {
  it('produces legacy index ID with sha256_ prefix', () => {
    const indexId = legacyPhoneIndexId(PHONE);
    expect(indexId).toMatch(/^sha256_[a-f0-9]{64}$/);
  });

  it('produces consistent index ID for same phone', () => {
    const id1 = legacyPhoneIndexId(PHONE);
    const id2 = legacyPhoneIndexId(PHONE);
    expect(id1).toBe(id2);
  });

  it('produces different index ID for different phones', () => {
    const id1 = legacyPhoneIndexId(PHONE);
    const id2 = legacyPhoneIndexId('+919876543211');
    expect(id1).not.toBe(id2);
  });

  it('rejects invalid phone', () => {
    expect(() => legacyPhoneIndexId('invalid-phone')).toThrow('Invalid phone number for legacy index ID');
    expect(() => legacyPhoneIndexId('')).toThrow('Invalid phone number for legacy index ID');
  });

  it('matches legacyHashPhoneE164 output in the digest portion', () => {
    const indexId = legacyPhoneIndexId(PHONE);
    const hash = legacyHashPhoneE164(PHONE);
    expect(indexId).toBe(`sha256_${hash}`);
  });
});

describe('Algorithm version constants', () => {
  it('exports correct algorithm name', () => {
    expect(PHONE_HASH_ALGORITHM).toBe('HMAC-SHA256');
  });

  it('exports correct key version', () => {
    expect(PHONE_HASH_KEY_VERSION).toBe(1);
  });
});