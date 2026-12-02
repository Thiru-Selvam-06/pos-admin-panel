/**
 * Admin management E2E tests.
 *
 * Covers: admin create / edit / delete (with re-auth), and last-super-admin
 * protection (cannot delete or disable the last active Super Admin).
 */

import { test, expect } from '../fixtures/auth';
import { TEST_ADMIN_USERS } from '../fixtures/data';
import { generateId } from '../fixtures/data';
import { AdminManagementPage } from '../pages/AdminManagementPage';
import { ApiHelper } from '../helpers/api';

test.describe('Admin Management', () => {
  const newAdminUid = `admin_e2e_${generateId()}`;
  const newAdminEmail = `admin_e2e_${generateId()}@test.com`;
  let api: ApiHelper;
  let superAdminUid: string;

  test.beforeAll(async ({ superAdminPage }) => {
    api = new ApiHelper(superAdminPage);
    await api.ensureToken();

    // Identify the currently logged-in Super Admin (candidate "last admin").
    const meRes = await api.get('/me');
    expect(meRes.status()).toBe(200);
    const me = await meRes.json();
    superAdminUid = me.uid;
    expect(me.role).toBe('SUPER_ADMIN');
  });

  test('should create a new admin', async ({ superAdminPage }) => {
    const admins = new AdminManagementPage(superAdminPage);
    await admins.goto();
    await admins.createAdmin({
      uid: newAdminUid,
      email: newAdminEmail,
      role: 'SUB_ADMIN',
      capabilities: ['business.read', 'business.write', 'subscription.read'],
    });

    await expect(admins.adminRow(newAdminUid)).toBeVisible();
    await expect(admins.adminRow(newAdminUid).locator('strong')).toContainText(newAdminEmail);
  });

  test('should edit an admin (role and status)', async ({ superAdminPage }) => {
    const admins = new AdminManagementPage(superAdminPage);
    await admins.goto();
    await admins.editAdmin(newAdminUid, { role: 'SUPER_ADMIN', status: 'ACTIVE' });

    const role = await admins.getAdminRole(newAdminUid);
    expect(role).toContain('SUPER_ADMIN');
    const status = await admins.getAdminStatus(newAdminUid);
    expect(status).toContain('ACTIVE');
  });

  test('should delete an admin with re-authentication', async ({ superAdminPage }) => {
    const admins = new AdminManagementPage(superAdminPage);
    await admins.goto();
    await admins.deleteAdmin(newAdminUid, TEST_ADMIN_USERS.superAdmin.password);

    await expect(admins.adminRow(newAdminUid)).not.toBeVisible();
  });

  test('should not allow deleting the last active Super Admin (API)', async ({ superAdminPage }) => {
    // List admins to confirm this is the only active Super Admin.
    const listRes = await api.get('/admins');
    const list = await listRes.json();
    const activeSupers = (list.admins as Array<{ role: string; status: string; uid: string }>).filter(
      (a) => a.role === 'SUPER_ADMIN' && a.status === 'ACTIVE',
    );

    if (activeSupers.length === 1 && activeSupers[0].uid === superAdminUid) {
      const delRes = await api.del(`/admins/${superAdminUid}`);
      expect(delRes.status()).toBe(409);
      const body = await delRes.json();
      expect(['FORBIDDEN', 'CONFLICT']).toContain(body.error.code);
    } else {
      test.skip(true, 'More than one active Super Admin exists; last-admin protection not applicable');
    }
  });

  test('should not allow disabling the last active Super Admin (API)', async ({ superAdminPage }) => {
    const listRes = await api.get('/admins');
    const list = await listRes.json();
    const activeSupers = (list.admins as Array<{ role: string; status: string; uid: string }>).filter(
      (a) => a.role === 'SUPER_ADMIN' && a.status === 'ACTIVE',
    );

    if (activeSupers.length === 1 && activeSupers[0].uid === superAdminUid) {
      const patchRes = await api.patch(`/admins/${superAdminUid}`, { status: 'DISABLED' });
      expect([403, 409]).toContain(patchRes.status());
    } else {
      test.skip(true, 'More than one active Super Admin exists');
    }
  });
});
