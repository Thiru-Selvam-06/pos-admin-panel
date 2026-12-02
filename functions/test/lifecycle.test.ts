import { describe, expect, it } from 'vitest';
import {
  applyLifecycleAction,
  deriveDisplayStatus,
  extendExpiry,
  isEntitled,
  type SubscriptionForLifecycle,
} from '../src/lib/lifecycle';

const DAY = 86_400_000;
const NOW = Date.parse('2026-06-15T12:00:00.000Z');

function activeSubscription(overrides: Partial<SubscriptionForLifecycle> = {}): SubscriptionForLifecycle {
  return {
    id: 'sub-1',
    planTier: 'PRO',
    status: 'ACTIVE',
    startsAtMs: NOW - 10 * DAY,
    expiresAtMs: NOW + 20 * DAY,
    ...overrides,
  };
}

function expectErrorCode(fn: () => unknown, code: string): void {
  try {
    fn();
    throw new Error('should have thrown');
  } catch (error) {
    expect((error as { code?: string }).code).toBe(code);
  }
}

describe('isEntitled', () => {
  it('requires an entitled status and a live server-time window', () => {
    expect(isEntitled(activeSubscription(), NOW)).toBe(true);
    expect(isEntitled(activeSubscription({ status: 'TRIAL' }), NOW)).toBe(true);
    expect(isEntitled(activeSubscription(), activeSubscription().startsAtMs - 1)).toBe(false);
    expect(isEntitled(activeSubscription(), NOW + 21 * DAY)).toBe(false);
  });

  it.each(['PENDING_CLAIM', 'PENDING_BUSINESS', 'EXPIRED', 'SUSPENDED', 'CANCELLED'])(
    'denies %s even inside the validity window',
    (status) => {
      expect(isEntitled(activeSubscription({ status }), NOW)).toBe(false);
    },
  );
});

describe('deriveDisplayStatus', () => {
  it('reports ACTIVE/TRIAL as EXPIRED after the expiry instant', () => {
    expect(deriveDisplayStatus(activeSubscription(), NOW + 30 * DAY)).toBe('EXPIRED');
    expect(deriveDisplayStatus(activeSubscription({ status: 'TRIAL' }), NOW + 30 * DAY)).toBe('EXPIRED');
  });

  it('does not convert SUSPENDED or CANCELLED into EXPIRED', () => {
    expect(deriveDisplayStatus(activeSubscription({ status: 'SUSPENDED' }), NOW + 30 * DAY)).toBe('SUSPENDED');
    expect(deriveDisplayStatus(activeSubscription({ status: 'CANCELLED' }), NOW + 30 * DAY)).toBe('CANCELLED');
  });
});

describe('extendExpiry', () => {
  it('extends from the later of now and the current expiry so paid time is never lost', () => {
    expect(extendExpiry(NOW - 5 * DAY, NOW, 30)).toBe(NOW + 30 * DAY);
    expect(extendExpiry(NOW + 10 * DAY, NOW, 30)).toBe(NOW + 40 * DAY);
  });
});

describe('applyLifecycleAction', () => {
  it('renews from the later of now and expiry and records an audit-ready history entry', () => {
    const result = applyLifecycleAction(activeSubscription({ expiresAtMs: NOW - DAY }), { action: 'RENEW', durationDays: 30, note: 'paid renewal' }, NOW);
    expect(result.expiresAtMs).toBe(NOW + 30 * DAY);
    expect(result.status).toBe('ACTIVE');
    expect(result.planTier).toBe('PRO');
    expect(result.historyEntry).toMatchObject({
      action: 'RENEW',
      fromStatus: 'EXPIRED',
      toStatus: 'ACTIVE',
      note: 'paid renewal',
      atMs: NOW,
    });
  });

  it('changes the plan without shortening the paid term', () => {
    const sub = activeSubscription();
    const result = applyLifecycleAction(sub, { action: 'CHANGE_PLAN', planTier: 'enterprise' }, NOW);
    expect(result.planTier).toBe('ENTERPRISE');
    expect(result.startsAtMs).toBe(sub.startsAtMs);
    expect(result.expiresAtMs).toBe(sub.expiresAtMs);
    expect(result.status).toBe('ACTIVE');
  });

  it('suspends and preserves the original expiry', () => {
    const sub = activeSubscription();
    const result = applyLifecycleAction(sub, { action: 'SUSPEND', note: 'dispute' }, NOW);
    expect(result.status).toBe('SUSPENDED');
    expect(result.expiresAtMs).toBe(sub.expiresAtMs);
  });

  it('reactivates a suspended live subscription to its plan-derived status', () => {
    expect(
      applyLifecycleAction(activeSubscription({ status: 'SUSPENDED', planTier: 'TRIAL' }), { action: 'REACTIVATE' }, NOW).status,
    ).toBe('TRIAL');
    expect(
      applyLifecycleAction(activeSubscription({ status: 'SUSPENDED' }), { action: 'REACTIVATE' }, NOW).status,
    ).toBe('ACTIVE');
  });

  it('refuses to reactivate an expired subscription without a renewal', () => {
    expectErrorCode(
      () => applyLifecycleAction(activeSubscription({ status: 'SUSPENDED', expiresAtMs: NOW - DAY }), { action: 'REACTIVATE' }, NOW),
      'failed-precondition',
    );
  });

  it('cancels without erasing the term or requiring expiry', () => {
    const sub = activeSubscription();
    const result = applyLifecycleAction(sub, { action: 'CANCEL', note: 'refunded' }, NOW);
    expect(result.status).toBe('CANCELLED');
    expect(result.expiresAtMs).toBe(sub.expiresAtMs);
  });

  it('rejects invalid transitions and plans', () => {
    expectErrorCode(() => applyLifecycleAction(activeSubscription({ status: 'CANCELLED' }), { action: 'RENEW', durationDays: 1 }, NOW), 'failed-precondition');
    expectErrorCode(() => applyLifecycleAction(activeSubscription(), { action: 'REACTIVATE' }, NOW), 'failed-precondition');
    expectErrorCode(() => applyLifecycleAction(activeSubscription(), { action: 'CHANGE_PLAN', planTier: 'FREE' }, NOW), 'invalid-argument');
    expectErrorCode(() => applyLifecycleAction(activeSubscription(), { action: 'DELETE' }, NOW), 'invalid-argument');
    expectErrorCode(() => applyLifecycleAction(activeSubscription(), { action: 'RENEW' }, NOW), 'invalid-argument');
  });
});
