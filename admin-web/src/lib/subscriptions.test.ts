import { describe, expect, it } from 'vitest';
import {
  deriveDisplayStatus,
  extendExpiry,
  isEntitled,
  type SubscriptionLike,
} from './subscriptions';

const base: SubscriptionLike = {
  planTier: 'PRO',
  status: 'ACTIVE',
  startsAtMs: Date.parse('2026-01-01T00:00:00Z'),
  expiresAtMs: Date.parse('2026-02-01T00:00:00Z'),
};

describe('isEntitled', () => {
  it('grants access to a valid active subscription', () => {
    expect(isEntitled(base, Date.parse('2026-01-15T00:00:00Z'))).toBe(true);
  });

  it('denies access after expiry', () => {
    expect(isEntitled(base, base.expiresAtMs)).toBe(false);
  });

  it('denies access to suspended and cancelled subscriptions', () => {
    expect(isEntitled({ ...base, status: 'SUSPENDED' }, Date.parse('2026-01-15T00:00:00Z'))).toBe(false);
    expect(isEntitled({ ...base, status: 'CANCELLED' }, Date.parse('2026-01-15T00:00:00Z'))).toBe(false);
  });

  it('denies pending and expired states', () => {
    expect(isEntitled({ ...base, status: 'PENDING_CLAIM' }, Date.parse('2026-01-15T00:00:00Z'))).toBe(false);
    expect(isEntitled({ ...base, status: 'EXPIRED' }, Date.parse('2026-01-15T00:00:00Z'))).toBe(false);
  });
});

describe('deriveDisplayStatus', () => {
  it('shows EXPIRED for an elapsed active subscription', () => {
    expect(deriveDisplayStatus(base, base.expiresAtMs + 1)).toBe('EXPIRED');
  });

  it('preserves an explicit suspension', () => {
    expect(deriveDisplayStatus({ ...base, status: 'SUSPENDED' }, base.expiresAtMs + 1)).toBe('SUSPENDED');
  });
});

describe('extendExpiry', () => {
  it('renews from the later of now and current expiry so no paid time is lost', () => {
    const now = Date.parse('2026-01-20T00:00:00Z');
    const days = 30;
    const expected = base.expiresAtMs + days * 86_400_000;
    expect(extendExpiry(base.expiresAtMs, now, days)).toBe(expected);
  });
});
