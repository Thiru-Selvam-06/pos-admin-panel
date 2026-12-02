/**
 * Business route atomicity tests
 *
 * Verifies that business creation and transfer writes are atomic:
 * if any write in the Firestore transaction fails, all writes roll back
 * and no partial state is persisted.
 */

import { describe, it, expect, beforeEach, vi } from 'vitest';
import { Hono } from 'hono';
import { businessRoutes } from './businesses';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';

// In-memory mock store
const mockData = new Map<string, any>();
let commitShouldFail = false;
let rollbackCalls = 0;

// Mock auth middleware to inject a super-admin context
vi.mock('../middleware/auth', () => ({
  authMiddleware: async (c: any, next: any) => {
    c.set('auth', {
      uid: 'admin-1',
      admin: {
        uid: 'admin-1',
        email: 'admin@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.BUSINESS_WRITE, CAPABILITIES.BUSINESS_TRANSFER],
        status: 'ACTIVE',
        version: 1,
      },
      authTime: Math.floor(Date.now() / 1000),
    } as AuthContext);
    await next();
  },
  requireRecentAuth: async (c: any, next: any) => {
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
  beginTransaction: vi.fn(async () => 'tx-1'),
  commitTransaction: vi.fn(async (_env: any, _txId: string, writes: any[]) => {
    if (commitShouldFail) {
      throw new Error('commit failed');
    }
    // Apply all writes atomically
    for (const w of writes) {
      if (w.update) {
        const docPath = w.update.name.split('/documents/')[1];
        mockData.set(docPath, w.update.fields);
      }
      if (w.delete) {
        const docPath = w.delete.name.split('/documents/')[1];
        mockData.delete(docPath);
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
app.route('/businesses', businessRoutes);

async function POST(path: string, body: unknown) {
  const request = new Request(`http://localhost${path}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return app.fetch(request, env);
}

function account(accountId: string, overrides: Partial<any> = {}) {
  return {
    accountId,
    ownerUid: 'user-1',
    businessCount: 0,
    businessLimitOverride: 5,
    createdAt: new Date().toISOString(),
    ...overrides,
  };
}

describe('Business creation atomicity', () => {
  beforeEach(() => {
    mockData.clear();
    commitShouldFail = false;
    rollbackCalls = 0;
    vi.clearAllMocks();
  });

  it('should create business and update account atomically on success', async () => {
    mockData.set('accounts/acc-1', account('acc-1', { businessCount: 0 }));

    const res = await POST('/businesses', {
      businessId: 'biz-1',
      accountId: 'acc-1',
      name: 'Test Business',
      ownerUid: 'user-1',
      ownerEmail: 'user-1@example.com',
    });

    expect(res.status).toBe(201);

    const business = mockData.get('businesses/biz-1');
    const updatedAccount = mockData.get('accounts/acc-1');

    expect(business).toBeDefined();
    expect(business.businessId).toBe('biz-1');
    expect(business.accountId).toBe('acc-1');
    expect(updatedAccount.businessCount).toBe(1);
    expect(rollbackTransaction).not.toHaveBeenCalled();
  });

  it('should not create business if account write fails (full rollback)', async () => {
    commitShouldFail = true;
    mockData.set('accounts/acc-1', account('acc-1', { businessCount: 0 }));

    const res = await POST('/businesses', {
      businessId: 'biz-1',
      accountId: 'acc-1',
      name: 'Test Business',
      ownerUid: 'user-1',
      ownerEmail: 'user-1@example.com',
    });

    expect(res.status).toBe(500);
    expect(rollbackTransaction).toHaveBeenCalled();

    // Business must NOT exist
    expect(mockData.get('businesses/biz-1')).toBeUndefined();
    // Account must NOT be updated
    expect(mockData.get('accounts/acc-1')!.businessCount).toBe(0);
  });

  it('should not create business when account does not exist', async () => {
    const res = await POST('/businesses', {
      businessId: 'biz-1',
      accountId: 'missing-acc',
      name: 'Test Business',
      ownerUid: 'user-1',
      ownerEmail: 'user-1@example.com',
    });

    expect(res.status).toBe(404);
    expect(mockData.get('businesses/biz-1')).toBeUndefined();
  });
});

describe('Business transfer atomicity', () => {
  beforeEach(() => {
    mockData.clear();
    commitShouldFail = false;
    rollbackCalls = 0;
    vi.clearAllMocks();
  });

  it('should transfer business and update both account counts atomically on success', async () => {
    mockData.set('accounts/acc-a', account('acc-a', { businessCount: 1 }));
    mockData.set('accounts/acc-b', account('acc-b', { businessCount: 0 }));
    mockData.set('businesses/biz-1', {
      businessId: 'biz-1',
      accountId: 'acc-a',
      name: 'Test Business',
      ownerUid: 'user-a',
      ownerEmail: 'user-a@example.com',
      status: 'ACTIVE',
      trialUsed: false,
      version: 1,
      createdAt: new Date().toISOString(),
    });

    const res = await POST('/businesses/biz-1/transfer', {
      newAccountId: 'acc-b',
      newOwnerUid: 'user-b',
      reason: 'Restructure',
    });

    expect(res.status).toBe(200);

    const biz = mockData.get('businesses/biz-1');
    const accA = mockData.get('accounts/acc-a');
    const accB = mockData.get('accounts/acc-b');

    expect(biz.accountId).toBe('acc-b');
    expect(biz.ownerUid).toBe('user-b');
    expect(accA.businessCount).toBe(0);
    expect(accB.businessCount).toBe(1);
    expect(rollbackTransaction).not.toHaveBeenCalled();
  });

  it('should rollback all 3 writes if transfer commit fails', async () => {
    commitShouldFail = true;
    mockData.set('accounts/acc-a', account('acc-a', { businessCount: 1 }));
    mockData.set('accounts/acc-b', account('acc-b', { businessCount: 0 }));
    mockData.set('businesses/biz-1', {
      businessId: 'biz-1',
      accountId: 'acc-a',
      name: 'Test Business',
      ownerUid: 'user-a',
      ownerEmail: 'user-a@example.com',
      status: 'ACTIVE',
      trialUsed: false,
      version: 1,
      createdAt: new Date().toISOString(),
    });

    const res = await POST('/businesses/biz-1/transfer', {
      newAccountId: 'acc-b',
      newOwnerUid: 'user-b',
      reason: 'Restructure',
    });

    expect(res.status).toBe(500);
    expect(rollbackTransaction).toHaveBeenCalled();

    // Business must NOT be transferred
    const biz = mockData.get('businesses/biz-1');
    expect(biz.accountId).toBe('acc-a');
    expect(biz.ownerUid).toBe('user-a');
    // Account counts must be unchanged
    expect(mockData.get('accounts/acc-a').businessCount).toBe(1);
    expect(mockData.get('accounts/acc-b').businessCount).toBe(0);
  });

  it('should not transfer when new account is at limit', async () => {
    mockData.set('accounts/acc-a', account('acc-a', { businessCount: 1 }));
    mockData.set('accounts/acc-b', account('acc-b', { businessCount: 2, businessLimitOverride: 2 }));
    mockData.set('businesses/biz-1', {
      businessId: 'biz-1',
      accountId: 'acc-a',
      name: 'Test Business',
      ownerUid: 'user-a',
      ownerEmail: 'user-a@example.com',
      status: 'ACTIVE',
      trialUsed: false,
      version: 1,
      createdAt: new Date().toISOString(),
    });

    const res = await POST('/businesses/biz-1/transfer', {
      newAccountId: 'acc-b',
      newOwnerUid: 'user-b',
      reason: 'Restructure',
    });

    expect(res.status).toBe(409);
    // No writes should have occurred
    expect(commitTransaction).not.toHaveBeenCalled();
    const biz = mockData.get('businesses/biz-1');
    expect(biz.accountId).toBe('acc-a');
  });
});
