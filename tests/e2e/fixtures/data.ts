/**
 * Test data fixtures for E2E tests
 */

export const TEST_BUSINESSES = {
  valid: {
    id: 'test-biz-123',
    name: 'Test Business',
    ownerEmail: 'owner@test.com',
    currency: 'INR',
    country: 'IN',
  },
  invalid: {
    id: '',
    name: '',
    ownerEmail: 'invalid-email',
  },
};

export const TEST_PLANS = {
  free: {
    id: 'free',
    name: 'Free Plan',
    price: 0,
    businessLimit: 1,
  },
  pro: {
    id: 'pro',
    name: 'Pro Plan',
    price: 2999,
    businessLimit: 5,
  },
};

export const TEST_ADMIN_USERS = {
  superAdmin: {
    email: 'superadmin@test.com',
    password: 'TestPassword123!',
    uid: 'test-super-admin-uid',
    role: 'SUPER_ADMIN',
    capabilities: [
      'business.read',
      'business.write',
      'business.transfer',
      'subscription.read',
      'subscription.assign',
      'plan.read',
      'plan.write',
      'payment.read',
      'payment.record',
      'admin.read',
      'admin.manage',
      'audit.read',
      'audit.delete',
      'export.run',
    ],
  },
  subAdmin: {
    email: 'subadmin@test.com',
    password: 'TestPassword123!',
    uid: 'test-sub-admin-uid',
    role: 'SUB_ADMIN',
    capabilities: [
      'business.read',
      'business.write',
      'subscription.read',
      'subscription.assign',
      'payment.read',
      'payment.record',
      'admin.read',
    ],
  },
  worker: {
    email: 'worker@test.com',
    password: 'TestPassword123!',
    uid: 'test-worker-uid',
    role: 'WORKER',
    capabilities: [
      'business.read',
      'payment.read',
    ],
  },
};

export const generateId = (prefix = 'test') => `${prefix}-${Date.now()}-${Math.random().toString(36).substr(2, 9)}`;
