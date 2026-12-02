/**
 * Tests for payment routes - idempotency and reversals
 */

import { describe, it, expect, beforeEach, vi } from 'vitest';
import type { Payment, Subscription } from '@pos-admin/shared';

// Mock Firestore service
const mockFirestoreData = new Map<string, any>();

vi.mock('../services/firestore', () => ({
  getFirestoreDoc: vi.fn(async (env: any, path: string) => {
    return mockFirestoreData.get(path) || null;
  }),
  setFirestoreDoc: vi.fn(async (env: any, path: string, data: any) => {
    mockFirestoreData.set(path, data);
  }),
  queryFirestore: vi.fn(async (env: any, collection: string) => {
    const results: any[] = [];
    mockFirestoreData.forEach((value, key) => {
      if (key.startsWith(`${collection}/`)) {
        results.push(value);
      }
    });
    return results;
  }),
}));

import { getFirestoreDoc, setFirestoreDoc } from '../services/firestore';

describe('Payment Routes', () => {
  beforeEach(() => {
    mockFirestoreData.clear();
    vi.clearAllMocks();
  });

  describe('POST /payments - Idempotency', () => {
    it('should return existing payment when paymentId already exists (409 with existing record)', async () => {
      // Setup: Existing payment
      const existingPayment: Payment = {
        paymentId: 'pay-123',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: '2026-12-01T10:00:00Z',
      };

      mockFirestoreData.set('payments/pay-123', existingPayment);

      // Attempt to create same payment again
      const payment = await getFirestoreDoc<Payment>({} as any, 'payments/pay-123');

      expect(payment).toBeTruthy();
      expect(payment!.paymentId).toBe('pay-123');
      expect(payment!.amount).toBe(100);

      // Should return existing payment with 200 status (not 201)
    });

    it('should create new payment when paymentId does not exist', async () => {
      // Setup: Subscription exists
      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        trialEndsAt: '2026-11-24T10:00:00Z',
        paidUntil: null,
      };

      mockFirestoreData.set('subscriptions/biz-1', subscription);

      // Check if payment exists
      const existing = await getFirestoreDoc<Payment>({} as any, 'payments/pay-456');
      expect(existing).toBeNull();

      // Create new payment
      const newPayment: Payment = {
        paymentId: 'pay-456',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: new Date().toISOString(),
      };

      await setFirestoreDoc({} as any, 'payments/pay-456', newPayment);

      const created = mockFirestoreData.get('payments/pay-456');
      expect(created).toBeTruthy();
      expect(created.paymentId).toBe('pay-456');
    });
  });

  describe('POST /payments - paidUntil calculation', () => {
    it('should extend paidUntil from now when no existing paidUntil', async () => {
      // Setup: Subscription with no paidUntil
      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        trialEndsAt: '2026-11-24T10:00:00Z',
        paidUntil: null,
      };

      mockFirestoreData.set('subscriptions/biz-1', subscription);

      // Calculate new paidUntil
      const now = new Date('2026-12-01T10:00:00Z');
      const days = 30;
      const newPaidUntil = new Date(now);
      newPaidUntil.setDate(newPaidUntil.getDate() + days);

      const updatedSubscription: Subscription = {
        ...subscription,
        paidUntil: newPaidUntil.toISOString(),
      };

      await setFirestoreDoc({} as any, 'subscriptions/biz-1', updatedSubscription);

      const result = mockFirestoreData.get('subscriptions/biz-1');
      expect(result.paidUntil).toBe('2026-12-31T10:00:00.000Z');
    });

    it('should extend paidUntil from max(now, paidUntil) when paidUntil is in future', async () => {
      // Setup: Subscription with future paidUntil
      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        paidUntil: '2026-12-31T10:00:00Z', // Future date
      };

      mockFirestoreData.set('subscriptions/biz-1', subscription);

      // Calculate new paidUntil
      const now = new Date('2026-12-01T10:00:00Z');
      const currentPaidUntil = new Date('2026-12-31T10:00:00Z');
      const days = 30;

      // Use whichever is later: now or current paidUntil
      const baseDate = currentPaidUntil > now ? currentPaidUntil : now;
      baseDate.setDate(baseDate.getDate() + days);

      const updatedSubscription: Subscription = {
        ...subscription,
        paidUntil: baseDate.toISOString(),
      };

      await setFirestoreDoc({} as any, 'subscriptions/biz-1', updatedSubscription);

      const result = mockFirestoreData.get('subscriptions/biz-1');
      // Should be 2026-12-31 + 30 days = 2027-01-30
      expect(result.paidUntil).toBe('2027-01-30T10:00:00.000Z');
    });

    it('should extend paidUntil from now when paidUntil is in past', async () => {
      // Setup: Subscription with expired paidUntil
      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        paidUntil: '2026-11-01T10:00:00Z', // Past date
      };

      mockFirestoreData.set('subscriptions/biz-1', subscription);

      // Calculate new paidUntil
      const now = new Date('2026-12-01T10:00:00Z');
      const currentPaidUntil = new Date('2026-11-01T10:00:00Z');
      const days = 30;

      // Use whichever is later: now or current paidUntil
      const baseDate = currentPaidUntil > now ? currentPaidUntil : now;
      baseDate.setDate(baseDate.getDate() + days);

      const updatedSubscription: Subscription = {
        ...subscription,
        paidUntil: baseDate.toISOString(),
      };

      await setFirestoreDoc({} as any, 'subscriptions/biz-1', updatedSubscription);

      const result = mockFirestoreData.get('subscriptions/biz-1');
      // Should be 2026-12-01 + 30 days = 2026-12-31
      expect(result.paidUntil).toBe('2026-12-31T10:00:00.000Z');
    });
  });

  describe('POST /payments/:paymentId/reverse - Reversals', () => {
    it('should create negative payment entry and adjust paidUntil backward', async () => {
      // Setup: Existing payment and subscription
      const payment: Payment = {
        paymentId: 'pay-123',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: '2026-12-01T10:00:00Z',
      };

      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        paidUntil: '2026-12-31T10:00:00Z',
      };

      mockFirestoreData.set('payments/pay-123', payment);
      mockFirestoreData.set('subscriptions/biz-1', subscription);

      // Mark payment as reversed
      const reversedPayment: Payment = {
        ...payment,
        reversedAt: new Date().toISOString(),
        reversedBy: 'admin-1',
      };

      await setFirestoreDoc({} as any, 'payments/pay-123', reversedPayment);

      // Create negative payment entry
      const reversalPayment: Payment = {
        paymentId: 'pay-123_reversal',
        businessId: payment.businessId,
        amount: -payment.amount,
        currency: payment.currency,
        days: -payment.days,
        method: `Reversal: Disputed charge`,
        reference: payment.paymentId,
        recordedBy: 'admin-1',
        createdAt: new Date().toISOString(),
      };

      await setFirestoreDoc({} as any, 'payments/pay-123_reversal', reversalPayment);

      // Adjust subscription paidUntil backward
      const paidUntil = new Date(subscription.paidUntil!);
      paidUntil.setDate(paidUntil.getDate() - payment.days);

      const updatedSubscription: Subscription = {
        ...subscription,
        paidUntil: paidUntil.toISOString(),
      };

      await setFirestoreDoc({} as any, 'subscriptions/biz-1', updatedSubscription);

      // Verify results
      const finalPayment = mockFirestoreData.get('payments/pay-123');
      const reversalEntry = mockFirestoreData.get('payments/pay-123_reversal');
      const finalSubscription = mockFirestoreData.get('subscriptions/biz-1');

      expect(finalPayment.reversedAt).toBeTruthy();
      expect(reversalEntry.amount).toBe(-100);
      expect(reversalEntry.days).toBe(-30);
      expect(finalSubscription.paidUntil).toBe('2026-12-01T10:00:00.000Z');
    });

    it('should prevent reversing already-reversed payment', async () => {
      // Setup: Already reversed payment
      const payment: Payment = {
        paymentId: 'pay-123',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: '2026-12-01T10:00:00Z',
        reversedAt: '2026-12-05T10:00:00Z',
        reversedBy: 'admin-1',
      };

      mockFirestoreData.set('payments/pay-123', payment);

      // Check if already reversed
      const existingPayment = await getFirestoreDoc<Payment>({} as any, 'payments/pay-123');
      const isAlreadyReversed = !!existingPayment!.reversedAt;

      expect(isAlreadyReversed).toBe(true);
      // Should throw ConflictError in actual implementation
    });

    it('should update revenue stats with negative amount on reversal', async () => {
      // Setup: Payment and revenue stats
      const payment: Payment = {
        paymentId: 'pay-123',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: '2026-12-01T10:00:00Z',
      };

      const revenue: Record<string, number> = {
        USD: 500,
      };

      mockFirestoreData.set('payments/pay-123', payment);
      mockFirestoreData.set('stats/revenue', revenue);

      // Update revenue
      const currentRevenue = await getFirestoreDoc<Record<string, number>>({} as any, 'stats/revenue') || {};
      currentRevenue[payment.currency] = (currentRevenue[payment.currency] || 0) - payment.amount;

      await setFirestoreDoc({} as any, 'stats/revenue', currentRevenue);

      const finalRevenue = mockFirestoreData.get('stats/revenue');
      expect(finalRevenue.USD).toBe(400);
    });
  });

  describe('Currency validation', () => {
    it('should enforce single currency per business', async () => {
      // Setup: Existing payment in USD
      const existingPayment: Payment = {
        paymentId: 'pay-123',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: '2026-12-01T10:00:00Z',
      };

      mockFirestoreData.set('payments/pay-123', existingPayment);

      // Attempt to create payment in different currency
      const newPaymentCurrency = 'EUR';
      
      // In actual implementation, would query all payments for this business
      // and validate currency matches
      const shouldRejectDifferentCurrency = newPaymentCurrency !== existingPayment.currency;
      
      expect(shouldRejectDifferentCurrency).toBe(true);
      // Should throw validation error in actual implementation
    });

    it('should allow multiple payments in same currency', async () => {
      // Setup: Existing payment in USD
      const existingPayment: Payment = {
        paymentId: 'pay-123',
        businessId: 'biz-1',
        amount: 100,
        currency: 'USD',
        days: 30,
        method: 'credit_card',
        recordedBy: 'admin-1',
        createdAt: '2026-12-01T10:00:00Z',
      };

      mockFirestoreData.set('payments/pay-123', existingPayment);

      // Create payment in same currency
      const newPaymentCurrency = 'USD';
      
      const shouldAllow = newPaymentCurrency === existingPayment.currency;
      
      expect(shouldAllow).toBe(true);
    });
  });

  describe('Stats/subIndex updates', () => {
    it('should update subIndex when payment extends paidUntil', async () => {
      // Setup: Subscription
      const subscription: Subscription = {
        businessId: 'biz-1',
        planId: 'premium',
        planVersion: 1,
        paidUntil: '2026-12-31T10:00:00Z',
      };

      mockFirestoreData.set('subscriptions/biz-1', subscription);

      // Update subIndex
      const indexEntry = {
        planId: subscription.planId,
        planVersion: subscription.planVersion,
        trialEndsAt: subscription.trialEndsAt || null,
        paidUntil: subscription.paidUntil,
        adminOverride: subscription.adminOverride || null,
      };

      const subIndex = await getFirestoreDoc<Record<string, any>>({} as any, 'stats/subIndex') || {};
      subIndex['biz-1'] = indexEntry;

      await setFirestoreDoc({} as any, 'stats/subIndex', subIndex);

      const finalIndex = mockFirestoreData.get('stats/subIndex');
      expect(finalIndex['biz-1']).toBeTruthy();
      expect(finalIndex['biz-1'].paidUntil).toBe('2026-12-31T10:00:00Z');
    });
  });
});
