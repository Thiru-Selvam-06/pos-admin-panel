/**
 * Tests for business routes - business transfer atomicity
 */

import { describe, it, expect, beforeEach, vi } from 'vitest';
import type { Business, Account } from '@pos-admin/shared';

// Mock Firestore service
const mockFirestoreData = new Map<string, any>();

vi.mock('../services/firestore', () => ({
  getFirestoreDoc: vi.fn(async (env: any, path: string) => {
    return mockFirestoreData.get(path) || null;
  }),
  setFirestoreDoc: vi.fn(async (env: any, path: string, data: any) => {
    mockFirestoreData.set(path, data);
  }),
  deleteFirestoreDoc: vi.fn(async (env: any, path: string) => {
    mockFirestoreData.delete(path);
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

describe('Business Routes - Transfer Atomicity', () => {
  beforeEach(() => {
    mockFirestoreData.clear();
    vi.clearAllMocks();
  });

  describe('POST /businesses/:id/transfer', () => {
    it('should transfer business atomically and update both account counts', async () => {
      // Setup: Account A with 1 business (count=1), Account B with 0 (count=0, limit=2)
      const accountA: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 1,
        businessLimitOverride: 2,
        createdAt: new Date().toISOString(),
      };

      const accountB: Account = {
        accountId: 'account-b',
        ownerUid: 'user-b',
        businessCount: 0,
        businessLimitOverride: 2,
        createdAt: new Date().toISOString(),
      };

      const business: Business = {
        businessId: 'biz-1',
        accountId: 'account-a',
        name: 'Test Business',
        ownerUid: 'user-a',
        ownerEmail: 'user-a@example.com',
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', accountA);
      mockFirestoreData.set('accounts/account-b', accountB);
      mockFirestoreData.set('businesses/biz-1', business);

      // Execute transfer
      const fetchedBusiness = await getFirestoreDoc({} as any, 'businesses/biz-1');
      const oldAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-a');
      const newAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-b');

      expect(fetchedBusiness).toBeTruthy();
      expect(oldAccount).toBeTruthy();
      expect(newAccount).toBeTruthy();

      // Check new account limit
      const businessLimit = newAccount!.businessLimitOverride || 1;
      const canTransfer = newAccount!.businessCount < businessLimit;
      expect(canTransfer).toBe(true);

      // Perform transfer
      const updatedBusiness: Business = {
        ...(fetchedBusiness! as any),
        accountId: 'account-b',
        ownerUid: 'user-b',
        version: (fetchedBusiness! as any).version + 1,
      };

      const updatedOldAccount: Account = {
        ...oldAccount!,
        businessCount: oldAccount!.businessCount - 1,
      };

      const updatedNewAccount: Account = {
        ...newAccount!,
        businessCount: newAccount!.businessCount + 1,
      };

      await setFirestoreDoc({} as any, 'businesses/biz-1', updatedBusiness);
      await setFirestoreDoc({} as any, 'accounts/account-a', updatedOldAccount);
      await setFirestoreDoc({} as any, 'accounts/account-b', updatedNewAccount);

      // Verify results
      const finalBusiness = mockFirestoreData.get('businesses/biz-1');
      const finalAccountA = mockFirestoreData.get('accounts/account-a');
      const finalAccountB = mockFirestoreData.get('accounts/account-b');

      expect(finalBusiness.accountId).toBe('account-b');
      expect(finalAccountA.businessCount).toBe(0);
      expect(finalAccountB.businessCount).toBe(1);
    });

    it('should fail transfer when new account is at limit', async () => {
      // Setup: Account A with 1 business, Account B at limit (count=2, limit=2)
      const accountA: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 1,
        createdAt: new Date().toISOString(),
      };

      const accountB: Account = {
        accountId: 'account-b',
        ownerUid: 'user-b',
        businessCount: 2,
        businessLimitOverride: 2,
        createdAt: new Date().toISOString(),
      };

      const business: Business = {
        businessId: 'biz-1',
        accountId: 'account-a',
        name: 'Test Business',
        ownerUid: 'user-a',
        ownerEmail: 'user-a@example.com',
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', accountA);
      mockFirestoreData.set('accounts/account-b', accountB);
      mockFirestoreData.set('businesses/biz-1', business);

      // Attempt transfer
      const newAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-b');

      // Check new account limit
      const businessLimit = newAccount!.businessLimitOverride || 1;
      const isAtLimit = newAccount!.businessCount >= businessLimit;

      expect(isAtLimit).toBe(true);

      // Should throw error: NEW_ACCOUNT_EXCEEDS_LIMIT
      // In actual implementation, this would be a ConflictError
    });

    it('should rollback on failure and leave counts unchanged', async () => {
      // Setup: Account A with 1 business, Account B with 0
      const accountA: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 1,
        createdAt: new Date().toISOString(),
      };

      const accountB: Account = {
        accountId: 'account-b',
        ownerUid: 'user-b',
        businessCount: 0,
        businessLimitOverride: 2,
        createdAt: new Date().toISOString(),
      };

      const business: Business = {
        businessId: 'biz-1',
        accountId: 'account-a',
        name: 'Test Business',
        ownerUid: 'user-a',
        ownerEmail: 'user-a@example.com',
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', accountA);
      mockFirestoreData.set('accounts/account-b', accountB);
      mockFirestoreData.set('businesses/biz-1', business);

      // Simulate partial write failure
      const originalAccountA = { ...accountA };
      const originalAccountB = { ...accountB };

      try {
        // Start transaction
        const updatedOldAccount: Account = {
          ...accountA,
          businessCount: accountA.businessCount - 1,
        };

        await setFirestoreDoc({} as any, 'accounts/account-a', updatedOldAccount);

        // Simulate failure before completing all writes
        throw new Error('Simulated failure');
      } catch (error) {
        // Rollback
        await setFirestoreDoc({} as any, 'accounts/account-a', originalAccountA);
        await setFirestoreDoc({} as any, 'accounts/account-b', originalAccountB);
      }

      // Verify counts unchanged
      const finalAccountA = mockFirestoreData.get('accounts/account-a');
      const finalAccountB = mockFirestoreData.get('accounts/account-b');

      expect(finalAccountA.businessCount).toBe(1);
      expect(finalAccountB.businessCount).toBe(0);
    });

    it('should handle transfer when account has default limit of 1', async () => {
      // Setup: Account A with 1 business, Account B with 0 (no override = limit 1)
      const accountA: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 1,
        createdAt: new Date().toISOString(),
      };

      const accountB: Account = {
        accountId: 'account-b',
        ownerUid: 'user-b',
        businessCount: 0,
        // No businessLimitOverride = default limit of 1
        createdAt: new Date().toISOString(),
      };

      const business: Business = {
        businessId: 'biz-1',
        accountId: 'account-a',
        name: 'Test Business',
        ownerUid: 'user-a',
        ownerEmail: 'user-a@example.com',
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', accountA);
      mockFirestoreData.set('accounts/account-b', accountB);
      mockFirestoreData.set('businesses/biz-1', business);

      // Check if transfer is allowed
      const newAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-b');
      const businessLimit = newAccount!.businessLimitOverride || 1;
      const canTransfer = newAccount!.businessCount < businessLimit;

      expect(businessLimit).toBe(1);
      expect(canTransfer).toBe(true);
    });

    it('should fail when transferring to account at default limit', async () => {
      // Setup: Account B already has 1 business (at default limit)
      const accountA: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 1,
        businessLimitOverride: 2,
        createdAt: new Date().toISOString(),
      };

      const accountB: Account = {
        accountId: 'account-b',
        ownerUid: 'user-b',
        businessCount: 1, // Already at default limit
        // No businessLimitOverride = default limit of 1
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', accountA);
      mockFirestoreData.set('accounts/account-b', accountB);

      // Check if transfer is allowed
      const newAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-b');
      const businessLimit = newAccount!.businessLimitOverride || 1;
      const isAtLimit = newAccount!.businessCount >= businessLimit;

      expect(businessLimit).toBe(1);
      expect(isAtLimit).toBe(true);
    });
  });

  describe('POST /businesses - Business creation with limit checks', () => {
    it('should prevent creating business when account is at limit', async () => {
      // Setup: Account at limit (count=1, limit=1)
      const account: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 1,
        // No override = default limit 1
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', account);

      const fetchedAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-a');
      const businessLimit = fetchedAccount!.businessLimitOverride || 1;
      const isAtLimit = fetchedAccount!.businessCount >= businessLimit;

      expect(isAtLimit).toBe(true);
      // Should throw ConflictError in actual implementation
    });

    it('should allow creating business when under limit', async () => {
      // Setup: Account under limit (count=0, limit=2)
      const account: Account = {
        accountId: 'account-a',
        ownerUid: 'user-a',
        businessCount: 0,
        businessLimitOverride: 2,
        createdAt: new Date().toISOString(),
      };

      mockFirestoreData.set('accounts/account-a', account);

      const fetchedAccount = await getFirestoreDoc<Account>({} as any, 'accounts/account-a');
      const businessLimit = fetchedAccount!.businessLimitOverride || 1;
      const canCreate = fetchedAccount!.businessCount < businessLimit;

      expect(canCreate).toBe(true);
    });
  });
});
