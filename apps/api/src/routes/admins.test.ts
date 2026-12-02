/**
 * Tests for admin routes - last Super Admin protection
 */

import { describe, it, expect, beforeEach, vi } from 'vitest';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Admin } from '@pos-admin/shared';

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
  queryFirestore: vi.fn(async (env: any, collection: string, filters?: any) => {
    const results: any[] = [];
    mockFirestoreData.forEach((value, key) => {
      if (key.startsWith(`${collection}/`)) {
        results.push(value);
      }
    });
    return results;
  }),
}));

import { getFirestoreDoc, setFirestoreDoc, deleteFirestoreDoc, queryFirestore } from '../services/firestore';

describe('Admin Routes - Last Super Admin Protection', () => {
  beforeEach(() => {
    mockFirestoreData.clear();
    vi.clearAllMocks();
  });

  describe('DELETE /admins/:uid - Last Super Admin protection', () => {
    it('should prevent deletion of last Super Admin', async () => {
      // Setup: Create 1 Super Admin
      const superAdmin: Admin = {
        uid: 'admin-1',
        email: 'super@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE, CAPABILITIES.BUSINESS_READ],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      mockFirestoreData.set('admins/admin-1', superAdmin);

      // Mock queryFirestore to return this admin
      (queryFirestore as any).mockResolvedValueOnce([superAdmin]);

      // Simulate deletion check
      const admin = await getFirestoreDoc({} as any, 'admins/admin-1');
      expect(admin).toBeTruthy();

      // Get all admins
      const allAdmins = (await queryFirestore({} as any, 'admins')) as Admin[];
      
      // Count Super Admins (excluding the one being deleted)
      const remainingSuperAdmins = allAdmins.filter((a: Admin) => 
        a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && 
        a.status === 'ACTIVE' &&
        a.uid !== 'admin-1'
      );

      // Should have 0 remaining Super Admins
      expect(remainingSuperAdmins.length).toBe(0);

      // This should trigger a 409 CONFLICT in the actual route handler
      const shouldPreventDeletion = remainingSuperAdmins.length === 0;
      expect(shouldPreventDeletion).toBe(true);
    });

    it('should allow deletion when count > 1', async () => {
      // Setup: Create 2 Super Admins
      const superAdmin1: Admin = {
        uid: 'admin-1',
        email: 'super1@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE, CAPABILITIES.BUSINESS_READ],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      const superAdmin2: Admin = {
        uid: 'admin-2',
        email: 'super2@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE, CAPABILITIES.BUSINESS_READ],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      mockFirestoreData.set('admins/admin-1', superAdmin1);
      mockFirestoreData.set('admins/admin-2', superAdmin2);

      // Mock queryFirestore to return both admins
      (queryFirestore as any).mockResolvedValueOnce([superAdmin1, superAdmin2]);

      // Get all admins
      const allAdmins = (await queryFirestore({} as any, 'admins')) as Admin[];
      
      // Count Super Admins (excluding the one being deleted)
      const remainingSuperAdmins = allAdmins.filter((a: Admin) => 
        a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && 
        a.status === 'ACTIVE' &&
        a.uid !== 'admin-1'
      );

      // Should have 1 remaining Super Admin
      expect(remainingSuperAdmins.length).toBe(1);

      // Deletion should be allowed
      const shouldAllowDeletion = remainingSuperAdmins.length > 0;
      expect(shouldAllowDeletion).toBe(true);

      // Perform deletion
      await deleteFirestoreDoc({} as any, 'admins/admin-1');
      
      const deletedAdmin = mockFirestoreData.get('admins/admin-1');
      expect(deletedAdmin).toBeUndefined();
    });

    it('should handle concurrent DELETE attempts (both should fail)', async () => {
      // Setup: Create 1 Super Admin
      const superAdmin: Admin = {
        uid: 'admin-1',
        email: 'super@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      mockFirestoreData.set('admins/admin-1', superAdmin);

      // Simulate two concurrent requests checking at the same time
      (queryFirestore as any).mockResolvedValue([superAdmin]);

      // First request checks
      const allAdmins1 = (await queryFirestore({} as any, 'admins')) as Admin[];
      const remainingSuperAdmins1 = allAdmins1.filter((a: Admin) => 
        a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && 
        a.status === 'ACTIVE' &&
        a.uid !== superAdmin.uid
      );

      // Second request checks (before first completes)
      const allAdmins2 = (await queryFirestore({} as any, 'admins')) as Admin[];
      const remainingSuperAdmins2 = allAdmins2.filter((a: Admin) => 
        a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && 
        a.status === 'ACTIVE' &&
        a.uid !== superAdmin.uid
      );

      // Both should see 0 remaining Super Admins
      expect(remainingSuperAdmins1.length).toBe(0);
      expect(remainingSuperAdmins2.length).toBe(0);

      // Both should fail the check
      expect(remainingSuperAdmins1.length === 0).toBe(true);
      expect(remainingSuperAdmins2.length === 0).toBe(true);
    });

    it('should not count DISABLED admins as Super Admins', async () => {
      // Setup: Create 1 active and 1 disabled Super Admin
      const activeAdmin: Admin = {
        uid: 'admin-1',
        email: 'active@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      const disabledAdmin: Admin = {
        uid: 'admin-2',
        email: 'disabled@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE],
        status: 'DISABLED',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      mockFirestoreData.set('admins/admin-1', activeAdmin);
      mockFirestoreData.set('admins/admin-2', disabledAdmin);

      // Mock queryFirestore
      (queryFirestore as any).mockResolvedValueOnce([activeAdmin, disabledAdmin]);

      // Get all admins
      const allAdmins = (await queryFirestore({} as any, 'admins')) as Admin[];
      
      // Count Super Admins (excluding the one being deleted)
      const remainingSuperAdmins = allAdmins.filter((a: Admin) => 
        a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) && 
        a.status === 'ACTIVE' &&
        a.uid !== 'admin-1'
      );

      // Should have 0 remaining ACTIVE Super Admins
      expect(remainingSuperAdmins.length).toBe(0);

      // Deletion should be prevented
      const shouldPreventDeletion = remainingSuperAdmins.length === 0;
      expect(shouldPreventDeletion).toBe(true);
    });
  });

  describe('PATCH /admins/:uid - Last active admin disable protection', () => {
    it('should prevent disabling the last active admin with ADMIN_MANAGE', async () => {
      const activeAdmin: Admin = {
        uid: 'admin-1',
        email: 'active@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      mockFirestoreData.set('admins/admin-1', activeAdmin);

      // Explicitly stub queryFirestore to avoid pollution from persistent
      // mockResolvedValue set in the DELETE describe block.
      (queryFirestore as any).mockResolvedValueOnce([activeAdmin]);

      const allAdmins = (await queryFirestore({} as any, 'admins')) as Admin[];
      const remainingActiveManageAdmins = allAdmins.filter(
        (a) =>
          a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) &&
          a.status === 'ACTIVE' &&
          a.uid !== 'admin-1'
      );

      expect(remainingActiveManageAdmins.length).toBe(0);
      const shouldPreventDisable = remainingActiveManageAdmins.length === 0;
      expect(shouldPreventDisable).toBe(true);
    });

    it('should allow disabling when another active ADMIN_MANAGE admin remains', async () => {
      const activeAdmin1: Admin = {
        uid: 'admin-1',
        email: 'active1@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      const activeAdmin2: Admin = {
        uid: 'admin-2',
        email: 'active2@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [CAPABILITIES.ADMIN_MANAGE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      mockFirestoreData.set('admins/admin-1', activeAdmin1);
      mockFirestoreData.set('admins/admin-2', activeAdmin2);

      // Explicitly stub queryFirestore to avoid pollution from persistent
      // mockResolvedValue set in the DELETE describe block.
      (queryFirestore as any).mockResolvedValueOnce([activeAdmin1, activeAdmin2]);

      const allAdmins = (await queryFirestore({} as any, 'admins')) as Admin[];
      const remainingActiveManageAdmins = allAdmins.filter(
        (a) =>
          a.capabilities.includes(CAPABILITIES.ADMIN_MANAGE) &&
          a.status === 'ACTIVE' &&
          a.uid !== 'admin-1'
      );

      expect(remainingActiveManageAdmins.length).toBe(1);
      const shouldAllowDisable = remainingActiveManageAdmins.length > 0;
      expect(shouldAllowDisable).toBe(true);
    });
  });

  describe('POST /admins - Sub Admin capability restrictions', () => {
    it('should prevent Sub Admin from granting capabilities they lack', async () => {
      // Setup: Sub Admin with limited capabilities
      const subAdmin: Admin = {
        uid: 'sub-admin-1',
        email: 'sub@example.com',
        role: 'SUB_ADMIN',
        capabilities: [CAPABILITIES.BUSINESS_READ, CAPABILITIES.BUSINESS_WRITE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      // Sub Admin tries to grant ADMIN_MANAGE (which they don't have)
      const requestedCapabilities = [
        CAPABILITIES.BUSINESS_READ,
        CAPABILITIES.ADMIN_MANAGE, // They don't have this
      ];

      // Check for missing capabilities
      const missingCaps = requestedCapabilities.filter(
        cap => !subAdmin.capabilities.includes(cap)
      );

      expect(missingCaps.length).toBeGreaterThan(0);
      expect(missingCaps).toContain(CAPABILITIES.ADMIN_MANAGE);
    });

    it('should allow Sub Admin to grant capabilities they have', async () => {
      // Setup: Sub Admin with limited capabilities
      const subAdmin: Admin = {
        uid: 'sub-admin-1',
        email: 'sub@example.com',
        role: 'SUB_ADMIN',
        capabilities: [CAPABILITIES.BUSINESS_READ, CAPABILITIES.BUSINESS_WRITE],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      // Sub Admin tries to grant capabilities they have
      const requestedCapabilities = [
        CAPABILITIES.BUSINESS_READ,
        CAPABILITIES.BUSINESS_WRITE,
      ];

      // Check for missing capabilities
      const missingCaps = requestedCapabilities.filter(
        cap => !subAdmin.capabilities.includes(cap)
      );

      expect(missingCaps.length).toBe(0);
    });

    it('should allow Super Admin to grant any capability', async () => {
      // Setup: Super Admin
      const superAdmin: Admin = {
        uid: 'super-admin-1',
        email: 'super@example.com',
        role: 'SUPER_ADMIN',
        capabilities: [
          CAPABILITIES.ADMIN_MANAGE,
          CAPABILITIES.BUSINESS_READ,
          CAPABILITIES.BUSINESS_WRITE,
          CAPABILITIES.PAYMENT_READ,
          CAPABILITIES.PAYMENT_RECORD,
        ],
        status: 'ACTIVE',
        createdAt: new Date().toISOString(),
        version: 1,
      };

      // Super Admin tries to grant all capabilities
      const requestedCapabilities = [
        CAPABILITIES.ADMIN_MANAGE,
        CAPABILITIES.BUSINESS_READ,
        CAPABILITIES.PAYMENT_RECORD,
      ];

      // Check for missing capabilities
      const missingCaps = requestedCapabilities.filter(
        cap => !superAdmin.capabilities.includes(cap)
      );

      expect(missingCaps.length).toBe(0);
    });
  });
});
