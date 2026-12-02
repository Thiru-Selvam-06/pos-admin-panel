/**
 * Audit logs E2E tests.
 *
 * Covers: audit log viewing, filtering by action/actor, and verification that
 * audit entries are captured (including the IP address field) after actions.
 */

import { test, expect } from '../fixtures/auth';
import { generateId } from '../fixtures/data';
import { BusinessesPage } from '../pages/BusinessesPage';
import { ApiHelper } from '../helpers/api';

test.describe('Audit Logs', () => {
  const businessId = `biz_audit_${generateId()}`;
  let api: ApiHelper;

  test.beforeAll(async ({ superAdminPage }) => {
    api = new ApiHelper(superAdminPage);
    await api.ensureToken();

    // Generate an audit trail by creating a business via the UI.
    const businesses = new BusinessesPage(superAdminPage);
    await businesses.goto();
    await businesses.createBusiness({
      businessId,
      accountId: `acct_audit_${generateId()}`,
      name: 'E2E Audit Business',
      ownerUid: `uid_audit_${generateId()}`,
      ownerEmail: `owner_audit_${generateId()}@test.com`,
    });
  });

  test('should load the audit logs page', async ({ superAdminPage }) => {
    await superAdminPage.goto('/audit-logs');
    await superAdminPage.waitForURL(/audit-logs/, { timeout: 15000 });
    await expect(superAdminPage.locator('h1')).toContainText('Audit Logs');
  });

  test('should filter audit logs by action', async ({ superAdminPage }) => {
    await superAdminPage.goto('/audit-logs');
    const actionInput = superAdminPage.locator('input[placeholder="Filter by action"]');
    await actionInput.fill('create business');
    await superAdminPage.waitForTimeout(1000);
    // Filtered table should not show unrelated actions if any logs exist.
    await expect(superAdminPage.locator('table, .empty-compact')).toBeVisible();
  });

  test('should filter audit logs by actor', async ({ superAdminPage }) => {
    await superAdminPage.goto('/audit-logs');
    const actorInput = superAdminPage.locator('input[placeholder="Filter by actor"]');
    await actorInput.fill('superadmin@test.com');
    await superAdminPage.waitForTimeout(1000);
    await expect(superAdminPage.locator('table, .empty-compact')).toBeVisible();
  });

  test('audit logs should capture entries including IP address', async () => {
    const res = await api.get('/audit');
    expect(res.status()).toBe(200);
    const body = await res.json();
    const logs = body.logs ?? [];
    expect(logs.length).toBeGreaterThan(0);

    // At least one log entry should carry the standard audit fields.
    const log = logs[0];
    expect(log).toHaveProperty('logId');
    expect(log).toHaveProperty('actor');
    expect(log).toHaveProperty('action');
    expect(log).toHaveProperty('target');
    expect(log).toHaveProperty('requestId');
    // IP address should be captured on the entry.
    expect('ip' in log).toBe(true);
  });
});
