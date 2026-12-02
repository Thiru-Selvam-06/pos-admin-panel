/**
 * Tests for subscription state computation
 * Validates against all 13 test vectors from contract/vectors/subscription-state.json
 */

import { describe, it, expect } from 'vitest';
import { computeSubscriptionState } from '@pos-admin/shared/src/state';
import stateVectors from '../../../../contract/vectors/subscription-state.json';

describe('computeSubscriptionState', () => {
  describe('Test vectors from contract/vectors/subscription-state.json', () => {
    stateVectors.vectors.forEach((vector) => {
      it(vector.name, () => {
        const result = computeSubscriptionState(
          vector.now,
          vector.trialEndsAt,
          vector.paidUntil,
          vector.adminOverride as 'SUSPENDED' | null | undefined
        );
        
        expect(result).toBe(vector.expected);
      });
    });
  });

  describe('Edge cases', () => {
    it('should handle undefined values', () => {
      const now = '2026-12-01T10:00:00Z';
      const result = computeSubscriptionState(now, undefined, undefined, undefined);
      expect(result).toBe('FROZEN');
    });

    it('should handle null explicitly', () => {
      const now = '2026-12-01T10:00:00Z';
      const result = computeSubscriptionState(now, null, null, null);
      expect(result).toBe('FROZEN');
    });

    it('should handle Date objects', () => {
      const now = new Date('2026-12-01T10:00:00Z');
      const trialEndsAt = new Date('2026-12-08T10:00:00Z');
      const result = computeSubscriptionState(now, trialEndsAt, null, null);
      expect(result).toBe('TRIAL');
    });

    it('should respect adminOverride: SUSPENDED over all other states', () => {
      const now = '2026-12-01T10:00:00Z';
      const trialEndsAt = '2026-12-31T10:00:00Z'; // Active trial
      const paidUntil = '2027-01-31T10:00:00Z'; // Active payment
      const result = computeSubscriptionState(now, trialEndsAt, paidUntil, 'SUSPENDED');
      expect(result).toBe('FROZEN');
    });
  });

  describe('Boundary conditions', () => {
    it('should return FROZEN when now equals paidUntil (vector 10)', () => {
      const result = computeSubscriptionState(
        '2026-12-31T10:00:00Z',
        '2026-11-24T10:00:00Z',
        '2026-12-31T10:00:00Z',
        null
      );
      expect(result).toBe('FROZEN');
    });

    it('should return EXPIRING when now equals paidUntil minus 7 days (vector 4)', () => {
      const result = computeSubscriptionState(
        '2026-12-24T10:00:00Z',
        '2026-11-24T10:00:00Z',
        '2026-12-31T10:00:00Z',
        null
      );
      expect(result).toBe('EXPIRING');
    });

    it('should return EXPIRING one second before paidUntil (vector 11)', () => {
      const result = computeSubscriptionState(
        '2026-12-31T09:59:59Z',
        '2026-11-24T10:00:00Z',
        '2026-12-31T10:00:00Z',
        null
      );
      expect(result).toBe('EXPIRING');
    });

    it('should return FROZEN when now equals trialEndsAt', () => {
      const result = computeSubscriptionState(
        '2026-12-08T10:00:00Z',
        '2026-12-08T10:00:00Z',
        null,
        null
      );
      expect(result).toBe('FROZEN');
    });
  });

  describe('State priority', () => {
    it('should prioritize adminOverride over paid', () => {
      const result = computeSubscriptionState(
        '2026-12-01T10:00:00Z',
        null,
        '2027-01-01T10:00:00Z',
        'SUSPENDED'
      );
      expect(result).toBe('FROZEN');
    });

    it('should prioritize adminOverride over trial', () => {
      const result = computeSubscriptionState(
        '2026-12-01T10:00:00Z',
        '2026-12-31T10:00:00Z',
        null,
        'SUSPENDED'
      );
      expect(result).toBe('FROZEN');
    });

    it('should prioritize paid over trial', () => {
      const result = computeSubscriptionState(
        '2026-12-01T10:00:00Z',
        '2026-12-31T10:00:00Z',
        '2027-01-31T10:00:00Z',
        null
      );
      expect(result).toBe('PAID');
    });
  });

  describe('EXPIRING window calculation', () => {
    it('should use 7-day default expiring window', () => {
      // 6 days before expiry = EXPIRING
      const result1 = computeSubscriptionState(
        '2026-12-25T10:00:00Z',
        null,
        '2026-12-31T10:00:00Z',
        null
      );
      expect(result1).toBe('EXPIRING');

      // 8 days before expiry = PAID
      const result2 = computeSubscriptionState(
        '2026-12-23T10:00:00Z',
        null,
        '2026-12-31T10:00:00Z',
        null
      );
      expect(result2).toBe('PAID');
    });

    it('should respect custom EXPIRING_DAYS config', () => {
      // 3-day window
      const result = computeSubscriptionState(
        '2026-12-29T10:00:00Z',
        null,
        '2026-12-31T10:00:00Z',
        null,
        { EXPIRING_DAYS: 3 }
      );
      expect(result).toBe('EXPIRING');

      // 4 days before = PAID with 3-day window
      const result2 = computeSubscriptionState(
        '2026-12-27T10:00:00Z',
        null,
        '2026-12-31T10:00:00Z',
        null,
        { EXPIRING_DAYS: 3 }
      );
      expect(result2).toBe('PAID');
    });
  });
});
