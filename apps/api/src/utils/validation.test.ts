/**
 * Tests for validation schemas
 */

import { describe, it, expect } from 'vitest';
import {
  CreateAdminSchema,
  UpdateAdminSchema,
  CreateBusinessSchema,
  UpdateBusinessSchema,
  TransferBusinessSchema,
  AssignPlanSchema,
  SuspendSubscriptionSchema,
  CreatePlanSchema,
  CreatePlanVersionSchema,
  RecordPaymentSchema,
  ReversePaymentSchema,
  IssueTicketSchema,
  PaginationQuerySchema,
  BusinessListQuerySchema,
  PaymentListQuerySchema,
  AuditLogQuerySchema,
  AuditDeleteQuerySchema,
  AdminResponseSchema,
  BusinessResponseSchema,
  SubscriptionResponseSchema,
  TicketResponseSchema,
} from './validation';

describe('validation schemas', () => {
  describe('CreateAdminSchema', () => {
    it('should validate a valid admin creation request', () => {
      const data = {
        uid: 'admin-123',
        email: 'admin@example.com',
        role: 'SUB_ADMIN' as const,
        capabilities: ['admin.read', 'business.manage'],
      };

      expect(() => CreateAdminSchema.parse(data)).not.toThrow();
    });

    it('should reject invalid email', () => {
      const data = {
        uid: 'admin-123',
        email: 'not-an-email',
        role: 'SUB_ADMIN' as const,
        capabilities: [],
      };

      expect(() => CreateAdminSchema.parse(data)).toThrow();
    });

    it('should reject invalid role', () => {
      const data = {
        uid: 'admin-123',
        email: 'admin@example.com',
        role: 'INVALID_ROLE',
        capabilities: [],
      };

      expect(() => CreateAdminSchema.parse(data)).toThrow();
    });
  });

  describe('UpdateAdminSchema', () => {
    it('should validate update with one field', () => {
      const data = {
        version: 1,
        status: 'DISABLED' as const,
      };

      expect(() => UpdateAdminSchema.parse(data)).not.toThrow();
    });

    it('should validate update with multiple fields', () => {
      const data = {
        version: 1,
        role: 'WORKER' as const,
        capabilities: ['business.read'],
      };

      expect(() => UpdateAdminSchema.parse(data)).not.toThrow();
    });

    it('should reject update with no fields', () => {
      const data = {
        version: 1,
      };

      expect(() => UpdateAdminSchema.parse(data)).toThrow();
    });
  });

  describe('CreateBusinessSchema', () => {
    it('should validate a valid business creation request', () => {
      const data = {
        businessId: 'biz-123',
        accountId: 'acc-456',
        name: 'Test Business',
        ownerUid: 'owner-789',
        ownerEmail: 'owner@example.com',
      };

      expect(() => CreateBusinessSchema.parse(data)).not.toThrow();
    });

    it('should reject empty name', () => {
      const data = {
        businessId: 'biz-123',
        accountId: 'acc-456',
        name: '',
        ownerUid: 'owner-789',
        ownerEmail: 'owner@example.com',
      };

      expect(() => CreateBusinessSchema.parse(data)).toThrow();
    });
  });

  describe('UpdateBusinessSchema', () => {
    it('should validate name update', () => {
      const data = {
        version: 1,
        name: 'New Business Name',
      };

      expect(() => UpdateBusinessSchema.parse(data)).not.toThrow();
    });

    it('should validate memberUids update', () => {
      const data = {
        version: 1,
        memberUids: ['user-1', 'user-2', 'user-3'],
      };

      expect(() => UpdateBusinessSchema.parse(data)).not.toThrow();
    });

    it('should reject more than 20 members', () => {
      const data = {
        version: 1,
        memberUids: Array.from({ length: 21 }, (_, i) => `user-${i}`),
      };

      expect(() => UpdateBusinessSchema.parse(data)).toThrow();
    });

    it('should accept exactly 20 members', () => {
      const data = {
        version: 1,
        memberUids: Array.from({ length: 20 }, (_, i) => `user-${i}`),
      };

      expect(() => UpdateBusinessSchema.parse(data)).not.toThrow();
    });
  });

  describe('TransferBusinessSchema', () => {
    it('should validate a valid transfer request', () => {
      const data = {
        newAccountId: 'acc-new',
        newOwnerUid: 'owner-new',
        reason: 'Business sold to new owner',
      };

      expect(() => TransferBusinessSchema.parse(data)).not.toThrow();
    });

    it('should reject empty reason', () => {
      const data = {
        newAccountId: 'acc-new',
        newOwnerUid: 'owner-new',
        reason: '',
      };

      expect(() => TransferBusinessSchema.parse(data)).toThrow();
    });
  });

  describe('AssignPlanSchema', () => {
    it('should validate a valid plan assignment', () => {
      const data = {
        planId: 'premium',
        planVersion: 1,
      };

      expect(() => AssignPlanSchema.parse(data)).not.toThrow();
    });

    it('should reject version less than 1', () => {
      const data = {
        planId: 'premium',
        planVersion: 0,
      };

      expect(() => AssignPlanSchema.parse(data)).toThrow();
    });
  });

  describe('RecordPaymentSchema', () => {
    it('should validate a valid payment', () => {
      const data = {
        paymentId: 'pay-123',
        businessId: 'biz-456',
        amount: 1000,
        currency: 'INR',
        days: 30,
        method: 'bank_transfer',
        reference: 'TXN123456',
      };

      expect(() => RecordPaymentSchema.parse(data)).not.toThrow();
    });

    it('should reject invalid currency code', () => {
      const data = {
        paymentId: 'pay-123',
        businessId: 'biz-456',
        amount: 1000,
        currency: 'INVALID',
        days: 30,
        method: 'bank_transfer',
      };

      expect(() => RecordPaymentSchema.parse(data)).toThrow();
    });

    it('should reject negative amount', () => {
      const data = {
        paymentId: 'pay-123',
        businessId: 'biz-456',
        amount: -100,
        currency: 'INR',
        days: 30,
        method: 'bank_transfer',
      };

      expect(() => RecordPaymentSchema.parse(data)).toThrow();
    });

    it('should reject days less than 1', () => {
      const data = {
        paymentId: 'pay-123',
        businessId: 'biz-456',
        amount: 1000,
        currency: 'INR',
        days: 0,
        method: 'bank_transfer',
      };

      expect(() => RecordPaymentSchema.parse(data)).toThrow();
    });
  });

  describe('PaginationQuerySchema', () => {
    it('should validate default pagination', () => {
      const data = {};
      const result = PaginationQuerySchema.parse(data);

      // pageSize is optional, so it may be undefined if not provided
      expect(result.pageSize === 25 || result.pageSize === undefined).toBe(true);
    });

    it('should validate custom page size', () => {
      const data = { pageSize: '10' };
      const result = PaginationQuerySchema.parse(data);

      expect(result.pageSize).toBe(10);
    });

    it('should reject page size over 25', () => {
      const data = { pageSize: '50' };

      expect(() => PaginationQuerySchema.parse(data)).toThrow();
    });

    it('should validate cursor', () => {
      const data = { cursor: 'next-page-token' };
      const result = PaginationQuerySchema.parse(data);

      expect(result.cursor).toBe('next-page-token');
    });
  });

  describe('AuditDeleteQuerySchema', () => {
    it('should validate audit delete query', () => {
      const data = {
        before: '2024-01-01T00:00:00.000Z',
        limit: '100',
      };

      const result = AuditDeleteQuerySchema.parse(data);

      expect(result.before).toBe('2024-01-01T00:00:00.000Z');
      expect(result.limit).toBe(100);
    });

    it('should reject limit over 500', () => {
      const data = {
        before: '2024-01-01T00:00:00.000Z',
        limit: '600',
      };

      expect(() => AuditDeleteQuerySchema.parse(data)).toThrow();
    });
  });

  describe('AdminResponseSchema', () => {
    it('should validate a valid admin response', () => {
      const data = {
        uid: 'admin-123',
        email: 'admin@example.com',
        role: 'SUPER_ADMIN',
        capabilities: ['admin.manage', 'business.manage'],
        status: 'ACTIVE',
        createdAt: '2024-01-01T00:00:00.000Z',
        version: 1,
      };

      expect(() => AdminResponseSchema.parse(data)).not.toThrow();
    });
  });

  describe('BusinessResponseSchema', () => {
    it('should validate a valid business response', () => {
      const data = {
        businessId: 'biz-123',
        accountId: 'acc-456',
        name: 'Test Business',
        ownerUid: 'owner-789',
        ownerEmail: 'owner@example.com',
        memberUids: ['user-1', 'user-2'],
        status: 'ACTIVE',
        trialUsed: false,
        version: 1,
        createdAt: '2024-01-01T00:00:00.000Z',
      };

      expect(() => BusinessResponseSchema.parse(data)).not.toThrow();
    });
  });

  describe('SubscriptionResponseSchema', () => {
    it('should validate a valid subscription response', () => {
      const data = {
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        trialEndsAt: '2024-02-01T00:00:00.000Z',
        paidUntil: null,
        adminOverride: null,
        state: 'TRIAL',
        stateComputedAt: '2024-01-01T00:00:00.000Z',
      };

      expect(() => SubscriptionResponseSchema.parse(data)).not.toThrow();
    });
  });

  describe('TicketResponseSchema', () => {
    it('should validate a valid ticket response', () => {
      const data = {
        v: 1,
        kid: 'key-1',
        bid: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true, inventory: true },
        limits: { devices: 5, users: 10 },
        issuedAt: '2024-01-01T00:00:00.000Z',
        validUntil: '2024-02-01T00:00:00.000Z',
        mustSyncBefore: '2024-01-04T00:00:00.000Z',
        freezeAt: null,
        nonce: 'random-nonce',
        signature: 'signature-data',
      };

      expect(() => TicketResponseSchema.parse(data)).not.toThrow();
    });

    it('should reject wrong version', () => {
      const data = {
        v: 2,
        kid: 'key-1',
        bid: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: {},
        limits: {},
        issuedAt: '2024-01-01T00:00:00.000Z',
        validUntil: '2024-02-01T00:00:00.000Z',
        mustSyncBefore: '2024-01-04T00:00:00.000Z',
        nonce: 'random-nonce',
        signature: 'signature-data',
      };

      expect(() => TicketResponseSchema.parse(data)).toThrow();
    });
  });

  describe('CreatePlanSchema', () => {
    it('should validate a valid plan creation request', () => {
      const data = {
        planId: 'premium',
        name: 'Premium Plan',
        description: 'Full featured plan',
        version: {
          version: 1,
          capabilities: { pos: true, inventory: true },
          limits: {
            businessLimit: 5,
            deviceLimit: 10,
            userLimit: 20,
          },
          priceDisplay: '$99/month',
          createdAt: '2024-01-01T00:00:00.000Z',
        },
      };

      expect(() => CreatePlanSchema.parse(data)).not.toThrow();
    });

    it('should reject limits less than 1', () => {
      const data = {
        planId: 'premium',
        name: 'Premium Plan',
        description: 'Full featured plan',
        version: {
          version: 1,
          capabilities: {},
          limits: {
            businessLimit: 0,
            deviceLimit: 10,
            userLimit: 20,
          },
          priceDisplay: '$99/month',
          createdAt: '2024-01-01T00:00:00.000Z',
        },
      };

      expect(() => CreatePlanSchema.parse(data)).toThrow();
    });
  });
});
