/**
 * Payment route atomicity tests
 *
 * Verifies that payment recording writes are atomic:
 * if any write in the Firestore transaction fails, all writes roll back
 * and no partial state is persisted.
 */

import { describe, it, expect, beforeEach, vi } from 'vitest';
import { Hono } from 'hono';
import { paymentRoutes } from './payments';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';

// In-memory mock store
const mockData = new Map<string, any>();
let commitShouldFail = false;
let rollbackCalls = 0;

// Mock auth middleware to inject a payment-recording admin context
vi.mock('../middleware/auth', () => ({
  authMiddleware: async (c: any, next: any) => {
    c.set('auth', {
      uid: 'admin-1',
      admin: {
        uid: 'admin-1',
        email: 'admin@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.PAYMENT_RECORD, CAPABILITIES.PAYMENT_READ],
        status: 'ACTIVE',
        version: 1,
      },
    } as AuthContext);
    await next();
  },
}));

// Mock require-capability to always pass
vi.mock('../middleware/require-capability', () => ({
  requireCapability: () => async (c: any, next: any) => {
    await next();
  },
}));

vi.mock('../services/firestore', () => ({
  getFirestoreDoc: vi.fn(async (_env: any, path: string) => mockData.get(path) || null),
  setFirestoreDoc: vi.fn(async (_env: any, path: string, data: any) => {
    mockData.set(path, data);
  }),
  patchFirestoreDoc: vi.fn(async () => {
    // subIndex patch happens outside the transaction
  }),
  beginTransaction: vi.fn(async () => 'tx-1'),
  commitTransaction: vi.fn(async (_env: any, _txId: string, writes: any[]) => {
    if (commitShouldFail) {
      throw new Error('commit failed');
    }
    for (const w of writes) {
      if (w.update) {
        const docPath = w.update.name.split('/documents/')[1];
        mockData.set(docPath, w.update.fields);
      }
    }
  }),
  rollbackTransaction: vi.fn(async () => {
    rollbackCalls++;
  }),
  toFirestoreFields: vi.fn((obj: any) => obj),
}));

import {
  commitTransaction,
  rollbackTransaction,
} from '../services/firestore';
import { authMiddleware } from '../middleware/auth';
import { errorHandler } from '../middleware/error-handler';

const env = { FIREBASE_PROJECT_ID: 'test-project', ENVIRONMENT: 'development' } as unknown as Env;

const app = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();
app.use('*', authMiddleware);
app.onError(errorHandler as any);
app.route('/payments', paymentRoutes);

async function POST(path: string, body: unknown) {
  const request = new Request(`http://localhost${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return app.fetch(request, env);
}

describe('Payment recording atomicity', () => {
  beforeEach(() => {
    mockData.clear();
    commitShouldFail = false;
    rollbackCalls = 0;
    vi.clearAllMocks();
  });

  it('should record payment, update subscription and revenue atomically on success', async () => {
    // Subscription exists
    mockData.set('subscriptions/biz-1', {
      businessId: 'biz-1',
      planId: 'premium',
      planVersion: 1,
      paidUntil: null,
      createdAt: new Date().toISOString(),
    });
    // Revenue stats exist
    mockData.set('stats/revenue', { USD: 100 });

    const res = await POST('/payments', {
      paymentId: 'pay-1',
      businessId: 'biz-1',
      amount: 50,
      currency: 'USD',
      days: 30,
      method: 'credit_card',
    });

    expect(res.status).toBe(201);

    const payment = mockData.get('payments/pay-1');
    const subscription = mockData.get('subscriptions/biz-1');
    const revenue = mockData.get('stats/revenue');

    expect(payment).toBeDefined();
    expect(payment.paymentId).toBe('pay-1');
    expect(payment.amount).toBe(50);
    expect(subscription.paidUntil).toBeTruthy();
    expect(revenue.USD).toBe(150);
    expect(rollbackTransaction).not.toHaveBeenCalled();
  });

  it('should rollback all writes if payment commit fails', async () => {
    commitShouldFail = true;
    mockData.set('subscriptions/biz-1', {
      businessId: 'biz-1',
      planId: 'premium',
      planVersion: 1,
      paidUntil: null,
      createdAt: new Date().toISOString(),
    });
    mockData.set('stats/revenue', { USD: 100 });

    const res = await POST('/payments', {
      paymentId: 'pay-1',
      businessId: 'biz-1',
      amount: 50,
      currency: 'USD',
      days: 30,
      method: 'credit_card',
    });

    expect(res.status).toBe(500);
    expect(rollbackTransaction).toHaveBeenCalled();

    // Payment must NOT exist
    expect(mockData.get('payments/pay-1')).toBeUndefined();
    // Subscription must NOT be updated
    const subscription = mockData.get('subscriptions/biz-1');
    expect(subscription.paidUntil).toBeNull();
    // Revenue must NOT be updated
    const revenue = mockData.get('stats/revenue');
    expect(revenue.USD).toBe(100);
  });

  it('should return existing payment with 200 when paymentId already exists (idempotent)', async () => {
    const existing = {
      paymentId: 'pay-1',
      businessId: 'biz-1',
      amount: 50,
      currency: 'USD',
      days: 30,
      method: 'credit_card',
      recordedBy: 'admin-1',
      createdAt: '2026-12-01T10:00:00Z',
    };
    mockData.set('payments/pay-1', existing);

    const res = await POST('/payments', {
      paymentId: 'pay-1',
      businessId: 'biz-1',
      amount: 50,
      currency: 'USD',
      days: 30,
      method: 'credit_card',
    });

    expect(res.status).toBe(200);
    const body = (await res.json()) as { paymentId: string };
    expect(body.paymentId).toBe('pay-1');
    // No new write should occur
    expect(commitTransaction).not.toHaveBeenCalled();
  });

  it('should return 201 for a new paymentId', async () => {
    mockData.set('subscriptions/biz-1', {
      businessId: 'biz-1',
      planId: 'premium',
      planVersion: 1,
      paidUntil: null,
      createdAt: new Date().toISOString(),
    });

    const res = await POST('/payments', {
      paymentId: 'pay-new',
      businessId: 'biz-1',
      amount: 75,
      currency: 'USD',
      days: 30,
      method: 'credit_card',
    });

    expect(res.status).toBe(201);
    expect(mockData.get('payments/pay-new')).toBeDefined();
  });

  it('should return 404 when subscription does not exist', async () => {
    const res = await POST('/payments', {
      paymentId: 'pay-1',
      businessId: 'missing-biz',
      amount: 50,
      currency: 'USD',
      days: 30,
      method: 'credit_card',
    });

    expect(res.status).toBe(404);
    expect(mockData.get('payments/pay-1')).toBeUndefined();
  });
});
