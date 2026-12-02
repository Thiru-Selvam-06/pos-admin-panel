import { describe, expect, it } from 'vitest';
import { parseMinorInput, parseStartDate, resolveDurationDays, validateSubscriptionForm } from './form';

describe('parseMinorInput', () => {
  it('converts a rupee amount to integer minor units', () => {
    expect(parseMinorInput('1234.56')).toBe(123456);
    expect(parseMinorInput('')).toBeNull();
    expect(parseMinorInput('abc')).toBeNull();
  });
});

describe('parseStartDate', () => {
  it('accepts a real calendar date and rejects an impossible one', () => {
    expect(parseStartDate('2026-02-28')).not.toBeNull();
    expect(parseStartDate('2026-02-30')).toBeNull();
  });
});

describe('resolveDurationDays', () => {
  it('maps preset durations and custom expiry', () => {
    expect(resolveDurationDays('30')).toBe(30);
    expect(resolveDurationDays('custom')).toBeNull();
  });
});

describe('validateSubscriptionForm', () => {
  const base = { phone: '9876543210', plan: 'PRO', duration: '30', startDate: '2026-01-01' };

  it('reports missing required fields', () => {
    const result = validateSubscriptionForm({ ...base, phone: '', plan: '', duration: '', startDate: '' });
    expect(result.errors.phone).toBeTruthy();
    expect(result.errors.plan).toBeTruthy();
    expect(result.errors.duration).toBeTruthy();
    expect(result.errors.startDate).toBeTruthy();
  });

  it('accepts a valid form', () => {
    expect(validateSubscriptionForm(base).errors).toEqual({});
  });

  it('rejects a received amount greater than the charged amount', () => {
    const result = validateSubscriptionForm({ ...base, amountCharged: '100', amountReceived: '200' });
    expect(result.errors.amountReceived).toContain('cannot exceed');
  });

  it('supports an explicit custom expiry instead of a duration', () => {
    const result = validateSubscriptionForm({ ...base, duration: 'custom', customExpiry: '2026-03-01' });
    expect(result.errors).toEqual({});
    expect(result.payload?.['expiresAt']).toBe('2026-03-01T00:00:00.000Z');
    expect(result.payload?.['durationDays']).toBeUndefined();
  });
});
