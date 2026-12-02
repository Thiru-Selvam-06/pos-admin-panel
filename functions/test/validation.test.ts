import { describe, expect, it } from 'vitest';
import {
  parseCurrencyCode,
  parseDurationDays,
  parsePaidPlan,
  parsePlanTier,
  resolveTerm,
  validateMinorAmount,
} from '../src/lib/validation';

describe('parsePlanTier', () => {
  it.each([
    ['pro', 'PRO'],
    ['Enterprise', 'ENTERPRISE'],
    ['TRIAL', 'TRIAL'],
  ])('normalizes %s to %s', (input, expected) => {
    expect(parsePlanTier(input)).toBe(expected);
  });

  it('rejects unknown tiers', () => {
    expect(() => parsePlanTier('GOLD')).toThrow();
    expect(() => parsePlanTier('')).toThrow();
  });
});

describe('parsePaidPlan', () => {
  it('accepts PRO and ENTERPRISE', () => {
    expect(parsePaidPlan({ planTier: 'PRO' })).toBe('PRO');
    expect(parsePaidPlan({ planTier: 'enterprise' })).toBe('ENTERPRISE');
  });

  it('maps an explicit trial flag to TRIAL', () => {
    expect(parsePaidPlan({ isTrial: true })).toBe('TRIAL');
  });

  it('rejects FREE, conflicting trial input, and missing plan', () => {
    expect(() => parsePaidPlan({ planTier: 'FREE' })).toThrow();
    expect(() => parsePaidPlan({ planTier: 'PRO', isTrial: true })).toThrow();
    expect(() => parsePaidPlan({})).toThrow();
  });
});

describe('validateMinorAmount', () => {
  it('accepts zero and positive integer minor amounts', () => {
    expect(validateMinorAmount(0)).toBe(0);
    expect(validateMinorAmount(1234)).toBe(1234);
  });

  it.each([-1, 1.5, '100', NaN, Infinity, Number.MAX_SAFE_INTEGER + 1])(
    'rejects %s',
    (value) => {
      expect(() => validateMinorAmount(value)).toThrow();
    },
  );
});

describe('parseCurrencyCode', () => {
  it('uppercases a valid code and applies the configured default', () => {
    expect(parseCurrencyCode('inr', 'INR')).toBe('INR');
    expect(parseCurrencyCode(undefined, 'USD')).toBe('USD');
  });

  it.each(['US', 'US1', 'INRR', ''])('rejects %s', (value) => {
    expect(() => parseCurrencyCode(value, 'INR')).toThrow();
  });
});

describe('parseDurationDays', () => {
  it('accepts a positive whole number of days up to ten years', () => {
    expect(parseDurationDays(30)).toBe(30);
    expect(parseDurationDays(3650)).toBe(3650);
  });

  it.each([0, -1, 0.5, 3651, '30', undefined])('rejects %s', (value) => {
    expect(() => parseDurationDays(value)).toThrow();
  });
});

describe('resolveTerm', () => {
  const start = Date.parse('2026-01-01T00:00:00.000Z');

  it('derives expiry from the start date and duration', () => {
    const term = resolveTerm({ startsAt: new Date(start).toISOString(), durationDays: 30 }, start + 1000);
    expect(term.startsAtMs).toBe(start);
    expect(term.expiresAtMs).toBe(Date.parse('2026-01-31T00:00:00.000Z'));
  });

  it('accepts an explicit expiry date', () => {
    const expiry = '2026-02-15T00:00:00.000Z';
    const term = resolveTerm({ startsAt: start, expiresAt: expiry }, start + 1000);
    expect(term.expiresAtMs).toBe(Date.parse(expiry));
  });

  it('defaults the start date to server time', () => {
    const now = Date.parse('2026-06-01T12:00:00.000Z');
    const term = resolveTerm({ durationDays: 10 }, now);
    expect(term.startsAtMs).toBe(now);
    expect(term.expiresAtMs).toBe(now + 10 * 86_400_000);
  });

  it('rejects ambiguous, missing, invalid or non-increasing terms', () => {
    expect(() => resolveTerm({ startsAt: start, durationDays: 30, expiresAt: '2026-03-01T00:00:00.000Z' }, start)).toThrow();
    expect(() => resolveTerm({ startsAt: start }, start)).toThrow();
    expect(() => resolveTerm({ startsAt: 'not-a-date', durationDays: 1 }, start)).toThrow();
    expect(() => resolveTerm({ startsAt: start, expiresAt: start }, start)).toThrow();
  });
});
