import { describe, expect, it } from 'vitest';
import { getVerifiedPhone, requireAdmin } from '../src/lib/adminAuth';

interface FakeContext {
  auth?: { uid: string; token: Record<string, unknown> };
  data?: Record<string, unknown>;
}

describe('requireAdmin', () => {
  it('returns the uid when the admin custom claim is strictly true', () => {
    expect(requireAdmin({ auth: { uid: 'admin-1', token: { admin: true } } })).toBe('admin-1');
  });

  it.each([
    {},
    { data: { admin: true } },
    { auth: { uid: 'u', token: {} } },
    { auth: { uid: 'u', token: { admin: false } } },
    { auth: { uid: 'u', token: { admin: 'true' } } },
  ])('rejects %j with permission-denied', (context) => {
    try {
      requireAdmin(context as FakeContext);
      throw new Error('should have thrown');
    } catch (error) {
      expect((error as { code?: string }).code).toBe('permission-denied');
    }
  });
});

describe('getVerifiedPhone', () => {
  it('uses the verified token phone, not a phone supplied in the request body', () => {
    const context: FakeContext = {
      auth: { uid: 'customer-1', token: { phone_number: '+91 98765 43210' } },
      data: { phone: '+10000000000', phoneE164: '+10000000000' },
    };
    expect(getVerifiedPhone(context)).toBe('+919876543210');
  });

  it('returns null for missing, unverifiable or conflicting phone claims', () => {
    expect(getVerifiedPhone({ auth: { uid: 'u', token: {} } })).toBeNull();
    expect(getVerifiedPhone({})).toBeNull();
    expect(
      getVerifiedPhone(
        { auth: { uid: 'u', token: { phone_number: '+919876543210' } } },
        { phoneNumber: '+10000000000' },
      ),
    ).toBeNull();
    expect(
      getVerifiedPhone(
        { auth: { uid: 'u', token: { phone_number: '+919876543210' } } },
        { phoneNumber: '+919876543210' },
      ),
    ).toBe('+919876543210');
  });
});
