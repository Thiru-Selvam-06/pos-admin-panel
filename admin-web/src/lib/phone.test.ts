import { describe, expect, it } from 'vitest';
import { normalizePhoneE164 } from './phone';

describe('normalizePhoneE164', () => {
  it('normalizes a 10-digit Indian mobile to E.164', () => {
    expect(normalizePhoneE164('9876543210')).toBe('+919876543210');
  });

  it('strips spaces, dashes and brackets', () => {
    expect(normalizePhoneE164('+91 (98765) 432-10')).toBe('+919876543210');
  });

  it('accepts a leading country code without plus', () => {
    expect(normalizePhoneE164('919876543210')).toBe('+919876543210');
  });

  it('keeps a valid international number', () => {
    expect(normalizePhoneE164('+1 415 555 2671')).toBe('+14155552671');
  });

  it('rejects a number that is too short', () => {
    expect(normalizePhoneE164('12345')).toBeNull();
  });

  it('rejects non-digit input', () => {
    expect(normalizePhoneE164('call-me')).toBeNull();
  });

  it('rejects numbers that exceed E.164 maximum length', () => {
    expect(normalizePhoneE164('+1234567890123456')).toBeNull();
  });
});
