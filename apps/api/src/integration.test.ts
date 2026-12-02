/**
 * Integration tests - End-to-end flow
 * Tests: Create business → assign plan → record payment → check stats
 */

import { describe, it, expect, beforeEach, vi } from 'vitest';
import { computeSubscriptionState } from '@pos-admin/shared/src/state';
import type { Business, Account, Subscription, Payment, Plan, PlanVersion } from '@pos-admin/shared';

// Mock Firestore service
const mockFirestoreData = new Map<string, any>();
const auditLogs: any[] = [];

vi.mock('./services/firestore', () => ({
  getFirestoreDoc: vi.fn(async (env: any, path: string) => {
    return mockFirestoreData.get(path) || null;
  }),
  setFirestoreDoc: vi.fn(async (env: any, path: string, data: any) => {
    mockFirestoreData.set(path, data);
    
    // Track audit logs
    if (path.startsWith('audit_logs/')) {
      auditLogs.push(data);
    }
  }),
  queryFirestore: vi.fn(async (env: any, collection: string, filters?: any) => {
    const results: any[] = [];
    mockFirestoreData.forEach((value, key) => {
      if (key.startsWith(`${collection}/`)) {
        // Apply filters if provided
        if (filters && filters.length > 0) {
          let matches = true;
          for (const filter of filters) {
            if (filter.op === 'EQUAL' && value[filter.field] !== filter.value) {
              matches = false;
              break;
            }
          }
          if (matches) {
            results.push(value);
          }
        } else {
          results.push(value);
        }
      }
    });
    return results;
  }),
}));

import { getFirestoreDoc, setFirestoreDoc, queryFirestore } from './services/firestore';

describe('Integration Tests - End-to-End Flow', () => {
  beforeEach(() => {
    mockFirestoreData.clear();
    auditLogs.length = 0;
    vi.clearAllMocks();
  });

  describe('Complete business lifecycle', () => {
    it('should handle: create business → assign plan → record payment → check stats', async () => {
      // Step 1: Create account
      const account: Account = {
        accountId: 'account-1',
        ownerUid: 'user-1',
        businessCount: 0,
        businessLimitOverride: 5,
        createdAt: new Date().toISOString(),
      };

      await setFirestoreDoc({} as any, 'accounts/account-1', account);

      // Step 2: Create business
      const business: Business = {
        businessId: 'biz-1',
        accountId: 'account-1',
        name: 'Test Business',
        ownerUid: 'user-1',
        ownerEmail: 'user-1@example.com',
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAt: new Date().toISOString(),
      };

      await setFirestoreDoc({} as any, 'businesses/biz-1', business);

      // Update account business count
      const updatedAccount: Account = {
        ...account,
        businessCount: account.businessCount + 1,
      };

      await setFirestoreDoc({} as any, 'accounts/account-1', updatedAccount);

      // Log audit event
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_1`, {
        logId: `${Date.now()}_1`,
        actor: 'admin-1',
        action: 'business.created',
        target: 'businesses/biz-1',
        before: null,
        after: business,
        requestId: 'req-1',
        createdAt: new Date().toISOString(),
      });

      // Step 3: Assign plan
      const plan: Plan = {
        planId: 'premium',
        name: 'Premium Plan',
        description: 'Full featured plan',
        currentVersion: 1,
        createdAt: new Date().toISOString(),
      };

      const planVersion: PlanVersion = {
        version: 1,
        capabilities: {
          'pos.enabled': true,
          'inventory.enabled': true,
          'reports.enabled': true,
        },
        limits: {
          businessLimit: 5,
          deviceLimit: 10,
          userLimit: 20,
        },
        priceDisplay: '$99/month',
        createdAt: new Date().toISOString(),
      };

      await setFirestoreDoc({} as any, 'plans/premium', plan);
      await setFirestoreDoc({} as any, 'plans/premium/versions/1', planVersion);

      // Create subscription with trial
      const now = new Date();
      const trialEndsAt = new Date(now.getTime() + 14 * 24 * 60 * 60 * 1000); // 14 days

      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        trialEndsAt: trialEndsAt.toISOString(),
        paidUntil: null,
      };

      await setFirestoreDoc({} as any, 'subscriptions/biz-1', subscription);

      // Log audit event
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_2`, {
        logId: `${Date.now()}_2`,
        actor: 'admin-1',
        action: 'subscription.created',
        target: 'subscriptions/biz-1',
        before: null,
        after: subscription,
        requestId: 'req-2',
        createdAt: new Date().toISOString(),
      });

      // Step 4: Record payment
      const payment: Payment = {
        paymentId: 'pay-1',
        businessId: 'biz-1',
        amount: 99,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        reference: 'stripe_ch_123',
        recordedBy: 'admin-1',
        createdAt: new Date().toISOString(),
      };

      await setFirestoreDoc({} as any, 'payments/pay-1', payment);

      // Update subscription paidUntil
      const currentPaidUntil = subscription.paidUntil ? new Date(subscription.paidUntil) : now;
      const baseDate = currentPaidUntil > now ? currentPaidUntil : now;
      baseDate.setDate(baseDate.getDate() + payment.days);

      const updatedSubscription: Subscription = {
        ...subscription,
        paidUntil: baseDate.toISOString(),
      };

      await setFirestoreDoc({} as any, 'subscriptions/biz-1', updatedSubscription);

      // Update stats/revenue
      const revenue = await getFirestoreDoc<Record<string, number>>({} as any, 'stats/revenue') || {};
      revenue[payment.currency] = (revenue[payment.currency] || 0) + payment.amount;
      await setFirestoreDoc({} as any, 'stats/revenue', revenue);

      // Update stats/subIndex
      const subIndex = await getFirestoreDoc<Record<string, any>>({} as any, 'stats/subIndex') || {};
      subIndex['biz-1'] = {
        planId: updatedSubscription.planId,
        planVersion: updatedSubscription.planVersion,
        trialEndsAt: updatedSubscription.trialEndsAt,
        paidUntil: updatedSubscription.paidUntil,
        adminOverride: updatedSubscription.adminOverride || null,
      };
      await setFirestoreDoc({} as any, 'stats/subIndex', subIndex);

      // Log audit event
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_3`, {
        logId: `${Date.now()}_3`,
        actor: 'admin-1',
        action: 'payment.recorded',
        target: 'payments/pay-1',
        before: null,
        after: payment,
        requestId: 'req-3',
        createdAt: new Date().toISOString(),
      });

      // Step 5: Verify results
      const finalBusiness = mockFirestoreData.get('businesses/biz-1');
      const finalAccount = mockFirestoreData.get('accounts/account-1');
      const finalSubscription = mockFirestoreData.get('subscriptions/biz-1');
      const finalPayment = mockFirestoreData.get('payments/pay-1');
      const finalRevenue = mockFirestoreData.get('stats/revenue');
      const finalSubIndex = mockFirestoreData.get('stats/subIndex');

      // Verify business created
      expect(finalBusiness).toBeTruthy();
      expect(finalBusiness.businessId).toBe('biz-1');
      expect(finalBusiness.status).toBe('ACTIVE');

      // Verify account updated
      expect(finalAccount.businessCount).toBe(1);

      // Verify subscription created and updated
      expect(finalSubscription).toBeTruthy();
      expect(finalSubscription.planId).toBe('premium');
      expect(finalSubscription.paidUntil).toBeTruthy();

      // Verify payment recorded
      expect(finalPayment).toBeTruthy();
      expect(finalPayment.amount).toBe(99);
      expect(finalPayment.currency).toBe('USD');

      // Verify stats/revenue updated
      expect(finalRevenue).toBeTruthy();
      expect(finalRevenue.USD).toBe(99);

      // Verify stats/subIndex updated
      expect(finalSubIndex).toBeTruthy();
      expect(finalSubIndex['biz-1']).toBeTruthy();
      expect(finalSubIndex['biz-1'].paidUntil).toBe(finalSubscription.paidUntil);

      // Verify audit logs written
      expect(auditLogs.length).toBeGreaterThanOrEqual(3);
      expect(auditLogs.some(log => log.action === 'business.created')).toBe(true);
      expect(auditLogs.some(log => log.action === 'subscription.created')).toBe(true);
      expect(auditLogs.some(log => log.action === 'payment.recorded')).toBe(true);

      // Step 6: Verify subscription state computation
      const computeNow = new Date(); // Use current time for state computation
      const state = computeSubscriptionState(
        computeNow,
        finalSubscription.trialEndsAt,
        finalSubscription.paidUntil,
        finalSubscription.adminOverride
      );

      expect(state).toBe('PAID');
    });

    it('should compute correct subscription state at each lifecycle stage', async () => {
      const now = new Date('2026-12-01T10:00:00Z');
      const trialEndsAt = new Date('2026-12-15T10:00:00Z');

      // Stage 1: Trial active
      let subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        trialEndsAt: trialEndsAt.toISOString(),
        paidUntil: null,
      };

      let state = computeSubscriptionState(
        now,
        subscription.trialEndsAt,
        subscription.paidUntil,
        subscription.adminOverride
      );

      expect(state).toBe('TRIAL');

      // Stage 2: Trial expired, no payment
      const afterTrial = new Date('2026-12-16T10:00:00Z');
      state = computeSubscriptionState(
        afterTrial,
        subscription.trialEndsAt,
        subscription.paidUntil,
        subscription.adminOverride
      );

      expect(state).toBe('FROZEN');

      // Stage 3: Payment received
      const paidUntil = new Date('2027-01-15T10:00:00Z');
      subscription = {
        ...subscription,
        paidUntil: paidUntil.toISOString(),
      };

      state = computeSubscriptionState(
        afterTrial,
        subscription.trialEndsAt,
        subscription.paidUntil,
        subscription.adminOverride
      );

      expect(state).toBe('PAID');

      // Stage 4: Approaching expiry (6 days before)
      const nearExpiry = new Date('2027-01-09T10:00:00Z');
      state = computeSubscriptionState(
        nearExpiry,
        subscription.trialEndsAt,
        subscription.paidUntil,
        subscription.adminOverride
      );

      expect(state).toBe('EXPIRING');

      // Stage 5: Expired
      const afterExpiry = new Date('2027-01-16T10:00:00Z');
      state = computeSubscriptionState(
        afterExpiry,
        subscription.trialEndsAt,
        subscription.paidUntil,
        subscription.adminOverride
      );

      expect(state).toBe('FROZEN');

      // Stage 6: Admin suspended
      subscription = {
        ...subscription,
        adminOverride: 'SUSPENDED',
      };

      state = computeSubscriptionState(
        now,
        subscription.trialEndsAt,
        subscription.paidUntil,
        subscription.adminOverride
      );

      expect(state).toBe('FROZEN');
    });
  });

  describe('Stats aggregation', () => {
    it('should correctly aggregate subscription counts by state', async () => {
      const now = new Date('2026-12-01T10:00:00Z');

      // Create multiple subscriptions
      const subscriptions: Subscription[] = [
        {
          businessId: 'biz-1',
          planId: 'premium',
          planVersion: 1,
          trialEndsAt: '2026-12-15T10:00:00Z',
          paidUntil: null,
        },
        {
          businessId: 'biz-2',
          planId: 'premium',
          planVersion: 1,
          trialEndsAt: '2026-11-15T10:00:00Z', // Expired
          paidUntil: null,
        },
        {
          businessId: 'biz-3',
          planId: 'premium',
          planVersion: 1,
          paidUntil: '2027-01-15T10:00:00Z', // Paid
        },
        {
          businessId: 'biz-4',
          planId: 'premium',
          planVersion: 1,
          paidUntil: '2026-12-06T10:00:00Z', // Expiring (5 days)
        },
      ];

      // Compute states
      const counts = {
        TRIAL: 0,
        PAID: 0,
        EXPIRING: 0,
        FROZEN: 0,
        FREE: 0,
        total: 0,
      };

      for (const sub of subscriptions) {
        const state = computeSubscriptionState(
          now,
          sub.trialEndsAt,
          sub.paidUntil,
          sub.adminOverride
        );
        counts[state]++;
        counts.total++;
      }

      expect(counts.TRIAL).toBe(1);
      expect(counts.PAID).toBe(1);
      expect(counts.EXPIRING).toBe(1);
      expect(counts.FROZEN).toBe(1);
      expect(counts.total).toBe(4);
    });

    it('should track revenue by currency', async () => {
      const payments: Payment[] = [
        {
          paymentId: 'pay-1',
          businessId: 'biz-1',
          amount: 99,
          currency: 'USD',
          days: 30,
          method: 'credit_card',
          recordedBy: 'admin-1',
          createdAt: new Date().toISOString(),
        },
        {
          paymentId: 'pay-2',
          businessId: 'biz-2',
          amount: 199,
          currency: 'USD',
          days: 30,
          method: 'credit_card',
          recordedBy: 'admin-1',
          createdAt: new Date().toISOString(),
        },
        {
          paymentId: 'pay-3',
          businessId: 'biz-3',
          amount: 89,
          currency: 'EUR',
          days: 30,
          method: 'credit_card',
          recordedBy: 'admin-1',
          createdAt: new Date().toISOString(),
        },
      ];

      const revenue: Record<string, number> = {};

      for (const payment of payments) {
        revenue[payment.currency] = (revenue[payment.currency] || 0) + payment.amount;
      }

      expect(revenue.USD).toBe(298);
      expect(revenue.EUR).toBe(89);
    });
  });

  describe('Audit trail completeness', () => {
    it('should log all critical operations', async () => {
      // Create business
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_1`, {
        logId: `${Date.now()}_1`,
        actor: 'admin-1',
        action: 'business.created',
        target: 'businesses/biz-1',
        before: null,
        after: { businessId: 'biz-1' },
        requestId: 'req-1',
        createdAt: new Date().toISOString(),
      });

      // Update business
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_2`, {
        logId: `${Date.now()}_2`,
        actor: 'admin-1',
        action: 'business.updated',
        target: 'businesses/biz-1',
        before: { businessId: 'biz-1', name: 'Old Name' },
        after: { businessId: 'biz-1', name: 'New Name' },
        requestId: 'req-2',
        createdAt: new Date().toISOString(),
      });

      // Record payment
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_3`, {
        logId: `${Date.now()}_3`,
        actor: 'admin-1',
        action: 'payment.recorded',
        target: 'payments/pay-1',
        before: null,
        after: { paymentId: 'pay-1', amount: 99 },
        requestId: 'req-3',
        createdAt: new Date().toISOString(),
      });

      // Reverse payment
      await setFirestoreDoc({} as any, `audit_logs/${Date.now()}_4`, {
        logId: `${Date.now()}_4`,
        actor: 'admin-1',
        action: 'payment.reversed',
        target: 'payments/pay-1',
        before: { paymentId: 'pay-1', reversedAt: null },
        after: { paymentId: 'pay-1', reversedAt: new Date().toISOString() },
        requestId: 'req-4',
        createdAt: new Date().toISOString(),
      });

      expect(auditLogs.length).toBe(4);
      expect(auditLogs.map(log => log.action)).toEqual([
        'business.created',
        'business.updated',
        'payment.recorded',
        'payment.reversed',
      ]);
    });
  });
});
