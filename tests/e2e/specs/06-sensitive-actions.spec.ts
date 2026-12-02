/**
 * Sensitive actions E2E tests.
 *
 * Covers: re-authentication required for sensitive actions (delete admin,
 * business transfer). The delete-admin flow surfaces a re-auth modal that must
 * be completed before the action proceeds; cancelling aborts it.
 */

import { test, expect } from '../fixtures/auth';
import { TEST_ADMIN_USERS } from '../fixtures/data';
import { generateId } from '../fixtures/data';
import { BusinessesPage } from '../pages/BusinessesPage';
import { AdminManagementPage } from '../pages/AdminManagementPage';

test.describe('Sensitive Actions', () => {
  const businessId = `biz_sens_${generateId()}`;
  const adminUid = `admin_sens_${generateId()}`;
  const adminEmail = `admin_sens_${generateId()}@test.com`;

  test.beforeAll(async ({ superAdminPage }) => {
    const businesses = new BusinessesPage(superAdminPage);
    await businesses.goto();
    await businesses.createBusiness({
      businessId,
      accountId: `acct_sens_${generateId()}`,
      name: 'E2E Sensitive Business',
      ownerUid: `uid_sens_${generateId()}`,
      ownerEmail: `owner_sens_${generateId()}@test.com`,
    });

    const admins = new AdminManagementPage(superAdminPage);
    await admins.goto();
    await admins.createAdmin({
      uid: adminUid,
      email: adminEmail,
      role: 'SUB_ADMIN',
      capabilities: ['business.read', 'business.write'],
    });
  });

  test('delete admin requires re-authentication', async ({ superAdminPage }) => {
    const admins = new AdminManagementPage(superAdminPage);
    await admins.goto();

    await admins.clickDelete(adminUid);

    // Re-auth modal should appear.
    const reauth = admins.getReauthDialog();
    await expect(reauth).toBeVisible();
    await expect(reauth.locator('input#reauth-password')).toBeVisible();

    // Completing re-auth deletes the admin.
    await admins.reauthenticate(TEST_ADMIN_USERS.superAdmin.password);
    await expect(admins.adminRow(adminUid)).not.toBeVisible();
  });

  test('cancelling re-authentication aborts the delete', async ({ superAdminPage }) => {
    const admins = new AdminManagementPage(superAdminPage);
    await admins.goto();

    await admins.createAdmin({
      uid: `tmp_${generateId()}`,
      email: `tmp_${generateId()}@test.com`,
      role: 'WORKER',
      capabilities: ['business.read'],
    });

    await admins.createAdmin({
      uid: adminUid,
      email: adminEmail,
      role: 'WORKER',
      capabilities: ['business.read'],
    });

    await admins.clickDelete(adminUid);
    const reauth = admins.getReauthDialog();
    await expect(reauth).toBeVisible();

    // Cancel the re-auth dialog.
    await reauth.locator('button:has-text("Cancel")').click();

    // Admin should still exist.
    await expect(admins.adminRow(adminUid)).toBeVisible();
  });

  test('business transfer completes via the transfer modal', async ({ superAdminPage }) => {
    const businesses = new BusinessesPage(superAdminPage);
    await businesses.goto();

    let transferError: string | null = null;
    superAdminPage.on('dialog', (dialog) => {
      transferError = dialog.message();
      void dialog.dismiss();
    });

    await businesses.transferBusiness(businessId, {
      newAccountId: `acct_new_${generateId()}`,
      newOwnerUid: `uid_new_${generateId()}`,
      reason: 'E2E sensitive transfer test',
    });

    // Transfer modal should have closed and no error alert should have appeared.
    await expect(businesses.page.locator('[role="dialog"]')).toBeHidden({ timeout: 5000 });
    expect(transferError).toBeNull();
  });
});
