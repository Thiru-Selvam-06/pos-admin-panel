/**
 * Firestore Security Rules & Cloud Functions Security Tests
 * 
 * Uses Firebase Emulator Suite to test:
 * 1. Firestore Security Rules (admin read-only permissions)
 * 2. Cloud Functions authentication and authorization
 * 3. Phone-based subscription claiming
 * 4. Atomic transaction behavior
 * 5. Audit log integrity
 * 
 * RUN: npm run test:security
 */

import { describe, it, expect, beforeAll, afterAll } from 'vitest';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
  type RulesTestEnvironment,
  type RulesTestContext,
} from '@firebase/rules-unit-testing';
import { setDoc, doc, getDoc, getDocs, collection, query, orderBy, limit } from 'firebase/firestore';

const PROJECT_ID = 'demo-mark-os-test';

let testEnv: RulesTestEnvironment;

beforeAll(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: await import('fs').then(fs => 
        fs.promises.readFile('../firestore.rules', 'utf8')
      ),
      host: 'localhost',
      port: 8080,
    },
  });
});

afterAll(async () => {
  await testEnv.cleanup();
});

describe('Firestore Security Rules - Admin Subscription Platform', () => {
  describe('Admin Read Permissions', () => {
    it('should allow admin to read subscriptions', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      // Seed a subscription
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'subscriptions/test-sub-1'), {
          id: 'test-sub-1',
          planTier: 'PRO',
          status: 'ACTIVE',
          phoneE164: '+919876543210',
          createdAtMs: Date.now(),
        });
      });

      // Admin should be able to read
      await assertSucceeds(
        getDoc(doc(adminContext.firestore(), 'subscriptions/test-sub-1'))
      );
    });

    it('should allow admin to list subscriptions', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      await assertSucceeds(
        getDocs(
          query(
            collection(adminContext.firestore(), 'subscriptions'),
            orderBy('createdAtMs', 'desc'),
            limit(10)
          )
        )
      );
    });

    it('should allow admin to read businesses', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      // Seed a business
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'businesses/test-biz-1'), {
          businessId: 'test-biz-1',
          ownerUserId: 'owner-123',
          displayName: 'Test Business',
          planTier: 'PRO',
          status: 'ACTIVE',
          currencyCode: 'INR',
          countryCode: 'IN',
          createdAtMs: Date.now(),
        });
      });

      await assertSucceeds(
        getDoc(doc(adminContext.firestore(), 'businesses/test-biz-1'))
      );
    });

    it('should allow admin to read subscription payments', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      // Seed a payment
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'subscriptionPayments/test-pay-1'), {
          id: 'test-pay-1',
          subscriptionId: 'test-sub-1',
          amountReceivedMinor: 50000,
          currencyCode: 'INR',
          status: 'CONFIRMED',
          receivedAtMs: Date.now(),
        });
      });

      await assertSucceeds(
        getDoc(doc(adminContext.firestore(), 'subscriptionPayments/test-pay-1'))
      );
    });

    it('should allow admin to read audit logs', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      // Seed an audit log
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'adminAuditLogs/test-log-1'), {
          id: 'test-log-1',
          action: 'SUBSCRIPTION_CREATED',
          actorUid: 'admin-user',
          timestampMs: Date.now(),
        });
      });

      await assertSucceeds(
        getDoc(doc(adminContext.firestore(), 'adminAuditLogs/test-log-1'))
      );
    });
  });

  describe('Normal User Restrictions', () => {
    it('should deny normal user from reading subscriptions', async () => {
      const userContext = testEnv.authenticatedContext('normal-user', {
        admin: false,
      });

      // Seed a subscription
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'subscriptions/test-sub-2'), {
          id: 'test-sub-2',
          planTier: 'PRO',
          status: 'ACTIVE',
          phoneE164: '+919876543211',
          createdAtMs: Date.now(),
        });
      });

      await assertFails(
        getDoc(doc(userContext.firestore(), 'subscriptions/test-sub-2'))
      );
    });

    it('should deny unauthenticated user from reading subscriptions', async () => {
      const unauthContext = testEnv.unauthenticatedContext();

      await assertFails(
        getDoc(doc(unauthContext.firestore(), 'subscriptions/test-sub-2'))
      );
    });

    it('should deny normal user from reading payments', async () => {
      const userContext = testEnv.authenticatedContext('normal-user', {
        admin: false,
      });

      await assertFails(
        getDoc(doc(userContext.firestore(), 'subscriptionPayments/test-pay-1'))
      );
    });

    it('should deny normal user from reading audit logs', async () => {
      const userContext = testEnv.authenticatedContext('normal-user', {
        admin: false,
      });

      await assertFails(
        getDoc(doc(userContext.firestore(), 'adminAuditLogs/test-log-1'))
      );
    });
  });

  describe('Write Restrictions (All Users)', () => {
    it('should deny admin from writing subscriptions directly', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      await assertFails(
        setDoc(doc(adminContext.firestore(), 'subscriptions/new-sub'), {
          id: 'new-sub',
          planTier: 'PRO',
          status: 'ACTIVE',
          phoneE164: '+919876543212',
          createdAtMs: Date.now(),
          createdByAdminUid: 'admin-user',
        })
      );
    });

    it('should deny admin from writing payments directly', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      await assertFails(
        setDoc(doc(adminContext.firestore(), 'subscriptionPayments/new-pay'), {
          id: 'new-pay',
          subscriptionId: 'test-sub-1',
          amountReceivedMinor: 50000,
          currencyCode: 'INR',
          status: 'CONFIRMED',
          receivedAtMs: Date.now(),
        })
      );
    });

    it('should deny admin from writing audit logs directly', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      await assertFails(
        setDoc(doc(adminContext.firestore(), 'adminAuditLogs/new-log'), {
          id: 'new-log',
          action: 'SUBSCRIPTION_CREATED',
          actorUid: 'admin-user',
          timestampMs: Date.now(),
        })
      );
    });

    it('should deny normal user from writing subscriptions', async () => {
      const userContext = testEnv.authenticatedContext('normal-user', {
        admin: false,
      });

      await assertFails(
        setDoc(doc(userContext.firestore(), 'subscriptions/user-sub'), {
          id: 'user-sub',
          planTier: 'FREE',
          status: 'ACTIVE',
        })
      );
    });
  });

  describe('subscriptionPhoneIndex - Server-Only Collection', () => {
    it('should deny admin from reading subscriptionPhoneIndex', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      // Seed a phone index (server-side only)
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'subscriptionPhoneIndex/abc123hash'), {
          phoneHash: 'abc123hash',
          subscriptionId: 'test-sub-1',
        });
      });

      await assertFails(
        getDoc(doc(adminContext.firestore(), 'subscriptionPhoneIndex/abc123hash'))
      );
    });

    it('should deny admin from writing subscriptionPhoneIndex', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      await assertFails(
        setDoc(doc(adminContext.firestore(), 'subscriptionPhoneIndex/newhash'), {
          phoneHash: 'newhash',
          subscriptionId: 'some-sub',
        })
      );
    });

    it('should deny normal user from accessing subscriptionPhoneIndex', async () => {
      const userContext = testEnv.authenticatedContext('normal-user', {
        admin: false,
      });

      await assertFails(
        getDoc(doc(userContext.firestore(), 'subscriptionPhoneIndex/abc123hash'))
      );
    });
  });

  describe('Android POS Rules Preservation', () => {
    it('should allow business owner to read their business', async () => {
      const ownerContext = testEnv.authenticatedContext('owner-123', {
        admin: false,
      });

      // Seed business and member
      await testEnv.withSecurityRulesDisabled(async (context) => {
        await setDoc(doc(context.firestore(), 'businesses/biz-1'), {
          businessId: 'biz-1',
          ownerUserId: 'owner-123',
          displayName: 'My Business',
          planTier: 'FREE',
          status: 'ACTIVE',
          currencyCode: 'INR',
          countryCode: 'IN',
          createdAt: new Date(),
          updatedAt: new Date(),
        });

        await setDoc(doc(context.firestore(), 'businesses/biz-1/members/owner-123'), {
          businessId: 'biz-1',
          userId: 'owner-123',
          role: 'OWNER',
          status: 'ACTIVE',
          outletScope: 'ALL_OUTLETS',
          assignedOutletIds: [],
          invitedByUserId: 'owner-123',
          createdAt: new Date(),
          updatedAt: new Date(),
        });
      });

      // Owner should be able to read their business
      await assertSucceeds(
        getDoc(doc(ownerContext.firestore(), 'businesses/biz-1'))
      );
    });

    it('should allow admin to read business (admin override)', async () => {
      const adminContext = testEnv.authenticatedContext('admin-user', {
        admin: true,
      });

      // Business already seeded in previous test
      await assertSucceeds(
        getDoc(doc(adminContext.firestore(), 'businesses/biz-1'))
      );
    });
  });
});

describe('Cloud Functions Security (Integration Tests)', () => {
  // These tests require Cloud Functions emulator running
  // and would use Firebase Admin SDK or HTTP callable functions
  
  it.skip('should allow admin to create subscription via Cloud Function', async () => {
    // Test would call createSubscription Cloud Function
    // Verify phone hashing happens server-side
    // Verify subscription is created with correct fields
  });

  it.skip('should allow user with verified phone to claim subscription', async () => {
    // Test would call claimSubscription Cloud Function
    // Verify phone verification token is validated
    // Verify subscription is atomically updated
    // Verify business link is created
  });

  it.skip('should reject claim from user with wrong phone', async () => {
    // Test would call claimSubscription with mismatched phone
    // Verify claim is rejected
  });

  it.skip('should prevent double-claim via transaction', async () => {
    // Test would attempt concurrent claims
    // Verify only one succeeds
  });

  it.skip('should allow admin to record payment via Cloud Function', async () => {
    // Test would call recordSubscriptionPayment
    // Verify payment is created with correct fields
    // Verify audit log is generated
  });

  it.skip('should generate audit log for all admin operations', async () => {
    // Test would call various admin Cloud Functions
    // Verify audit logs are created server-side
    // Verify audit logs cannot be modified by clients
  });
});

/**
 * TO RUN THESE TESTS:
 * 
 * 1. Install dependencies:
 *    npm install --save-dev @firebase/rules-unit-testing vitest
 * 
 * 2. Start Firebase Emulators:
 *    firebase emulators:start --only firestore
 * 
 * 3. Run tests:
 *    npm run test:security
 * 
 * 4. For Cloud Functions tests, also start:
 *    firebase emulators:start --only functions,firestore,auth
 */
