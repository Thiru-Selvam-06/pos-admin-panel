/**
 * Tests for audit logger service
 */

import { describe, it, expect } from 'vitest';
import {
  writeAuditLog,
  auditAdminOperation,
  auditBusinessOperation,
  auditSubscriptionOperation,
  auditPaymentOperation,
  auditPlanOperation,
  auditAuditOperation,
} from './audit-logger';

describe('audit-logger', () => {
  describe('writeAuditLog', () => {
    it('should create an audit log entry', () => {
      const result = writeAuditLog({
        actor: 'admin-123',
        action: 'admin.create',
        target: 'new-admin-456',
        before: null,
        after: { uid: 'new-admin-456', role: 'SUB_ADMIN' },
        ip: '192.168.1.1',
        requestId: 'req-123',
      });

      expect(result.collection).toBe('auditLogs');
      expect(result.documentId).toBeDefined();
      expect(result.documentId).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i);
      expect(result.data.logId).toBe(result.documentId);
      expect(result.data.actor).toBe('admin-123');
      expect(result.data.action).toBe('admin.create');
      expect(result.data.target).toBe('new-admin-456');
      expect(result.data.before).toBeNull();
      expect(result.data.after).toEqual({ uid: 'new-admin-456', role: 'SUB_ADMIN' });
      expect(result.data.ip).toBe('192.168.1.1');
      expect(result.data.requestId).toBe('req-123');
      expect(result.data.createdAt).toBeDefined();
      expect(new Date(result.data.createdAt).getTime()).toBeLessThanOrEqual(Date.now());
    });

    it('should handle undefined IP', () => {
      const result = writeAuditLog({
        actor: 'admin-123',
        action: 'admin.read',
        target: 'admin-456',
        requestId: 'req-123',
      });

      expect(result.data.ip).toBeUndefined();
    });

    it('should handle null before and after', () => {
      const result = writeAuditLog({
        actor: 'admin-123',
        action: 'admin.delete',
        target: 'admin-456',
        before: { uid: 'admin-456', role: 'WORKER' },
        after: null,
        requestId: 'req-123',
      });

      expect(result.data.before).toEqual({ uid: 'admin-456', role: 'WORKER' });
      expect(result.data.after).toBeNull();
    });
  });

  describe('auditAdminOperation', () => {
    it('should audit admin create', () => {
      const result = auditAdminOperation(
        'admin-123',
        'create',
        'new-admin-456',
        null,
        { uid: 'new-admin-456', role: 'SUB_ADMIN' },
        'req-123',
        '192.168.1.1'
      );

      expect(result.data.action).toBe('admin.create');
      expect(result.data.actor).toBe('admin-123');
      expect(result.data.target).toBe('new-admin-456');
    });

    it('should audit admin update', () => {
      const result = auditAdminOperation(
        'admin-123',
        'update',
        'admin-456',
        { role: 'WORKER' },
        { role: 'SUB_ADMIN' },
        'req-123'
      );

      expect(result.data.action).toBe('admin.update');
    });

    it('should audit admin delete', () => {
      const result = auditAdminOperation(
        'admin-123',
        'delete',
        'admin-456',
        { uid: 'admin-456', role: 'WORKER' },
        null,
        'req-123'
      );

      expect(result.data.action).toBe('admin.delete');
    });
  });

  describe('auditBusinessOperation', () => {
    it('should audit business create', () => {
      const result = auditBusinessOperation(
        'admin-123',
        'create',
        'biz-123',
        null,
        { businessId: 'biz-123', name: 'Test Business' },
        'req-123'
      );

      expect(result.data.action).toBe('business.create');
      expect(result.data.target).toBe('biz-123');
    });

    it('should audit business transfer', () => {
      const result = auditBusinessOperation(
        'admin-123',
        'transfer',
        'biz-123',
        { accountId: 'acc-1', ownerUid: 'owner-1' },
        { accountId: 'acc-2', ownerUid: 'owner-2' },
        'req-123'
      );

      expect(result.data.action).toBe('business.transfer');
    });

    it('should audit business suspend', () => {
      const result = auditBusinessOperation(
        'admin-123',
        'suspend',
        'biz-123',
        { status: 'ACTIVE' },
        { status: 'SUSPENDED' },
        'req-123'
      );

      expect(result.data.action).toBe('business.suspend');
    });
  });

  describe('auditSubscriptionOperation', () => {
    it('should audit subscription assign', () => {
      const result = auditSubscriptionOperation(
        'admin-123',
        'assign',
        'biz-123',
        { planId: 'free', planVersion: 1 },
        { planId: 'premium', planVersion: 1 },
        'req-123'
      );

      expect(result.data.action).toBe('subscription.assign');
      expect(result.data.target).toBe('biz-123');
    });

    it('should audit subscription suspend', () => {
      const result = auditSubscriptionOperation(
        'admin-123',
        'suspend',
        'biz-123',
        { adminOverride: null },
        { adminOverride: 'SUSPENDED' },
        'req-123'
      );

      expect(result.data.action).toBe('subscription.suspend');
    });
  });

  describe('auditPaymentOperation', () => {
    it('should audit payment record', () => {
      const result = auditPaymentOperation(
        'admin-123',
        'record',
        'pay-123',
        null,
        { paymentId: 'pay-123', amount: 1000, currency: 'INR' },
        'req-123'
      );

      expect(result.data.action).toBe('payment.record');
      expect(result.data.target).toBe('pay-123');
    });

    it('should audit payment reverse', () => {
      const result = auditPaymentOperation(
        'admin-123',
        'reverse',
        'pay-123',
        { reversedAt: null },
        { reversedAt: new Date().toISOString(), reversedBy: 'admin-123' },
        'req-123'
      );

      expect(result.data.action).toBe('payment.reverse');
    });
  });

  describe('auditPlanOperation', () => {
    it('should audit plan create', () => {
      const result = auditPlanOperation(
        'admin-123',
        'create',
        'premium',
        null,
        { planId: 'premium', name: 'Premium Plan' },
        'req-123'
      );

      expect(result.data.action).toBe('plan.create');
      expect(result.data.target).toBe('premium');
    });

    it('should audit plan version', () => {
      const result = auditPlanOperation(
        'admin-123',
        'version',
        'premium',
        { currentVersion: 1 },
        { currentVersion: 2 },
        'req-123'
      );

      expect(result.data.action).toBe('plan.version');
    });
  });

  describe('auditAuditOperation', () => {
    it('should audit audit delete', () => {
      const result = auditAuditOperation(
        'admin-123',
        'delete',
        'before:2024-01-01 limit:100',
        'req-123',
        '192.168.1.1'
      );

      expect(result.data.action).toBe('audit.delete');
      expect(result.data.target).toBe('before:2024-01-01 limit:100');
      expect(result.data.before).toBeNull();
      expect(result.data.after).toBeNull();
    });
  });
});
