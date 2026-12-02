/**
 * Security E2E tests.
 *
 * Covers: capability-based UI gating and 403 forbidden responses.
 * A Sub Admin (no plan.write / admin.manage) must not see create controls and
 * must receive 403 when calling plan/admin-write endpoints via the API.
 */

import { test, expect } from '../fixtures/auth';
import { AdminManagementPage } from '../pages/AdminManagementPage';
import { ApiHelper } from '../helpers/api';

test.describe('Security / Capability-based Access', () => {
  let api: ApiHelper;

  test.beforeAll(async ({ subAdminPage }) => {
    api = new ApiHelper(subAdminPage);
    await api.ensureToken();
  });

  test('sub admin cannot see the Create plan control (no plan.write)', async ({ subAdminPage }) => {
    await subAdminPage.goto('/plan-editor');
    await subAdminPage.waitForTimeout(1000);
    const createPlan = subAdminPage.locator('button').filter({ hasText: /Create plan/ });
    await expect(createPlan).not.toBeVisible();
  });

  test('sub admin cannot see the Create admin control (no admin.manage)', async ({ subAdminPage }) => {
    await subAdminPage.goto('/admin-management');
    await subAdminPage.waitForTimeout(1000);
    const admins = new AdminManagementPage(subAdminPage);
    await expect(admins.isCreateAdminButtonVisible()).resolves.toBe(false);
  });

  test('sub admin can list businesses (has business.read)', async ({ subAdminPage }) => {
    await subAdminPage.goto('/businesses');
    await subAdminPage.waitForURL(/businesses/, { timeout: 15000 });
    await expect(subAdminPage.locator('h1')).toContainText('Businesses');
  });

  test('sub admin receives 403 when creating a plan (no plan.write)', async () => {
    const res = await api.post('/plans', {
      planId: `sec_plan_${Date.now()}`,
      name: 'Forbidden Plan',
      description: 'Should be rejected',
      version: {
        version: 1,
        capabilities: {},
        limits: { businessLimit: 1, deviceLimit: 1, userLimit: 1 },
        priceDisplay: '₹0',
        createdAt: new Date().toISOString(),
      },
    });
    expect(res.status()).toBe(403);
  });

  test('sub admin receives 403 when creating an admin (no admin.manage)', async () => {
    const res = await api.post('/admins', {
      uid: `sec_admin_${Date.now()}`,
      email: `sec_admin_${Date.now()}@test.com`,
      role: 'WORKER',
      capabilities: ['business.read'],
    });
    expect(res.status()).toBe(403);
  });
});
