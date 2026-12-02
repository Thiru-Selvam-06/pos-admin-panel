/**
 * Dashboard E2E tests.
 *
 * Covers: dashboard stats display (subscription counts + revenue) and that the
 * metric cards render live values once stats load.
 */

import { test, expect } from '../fixtures/auth';
import { DashboardPage } from '../pages/DashboardPage';

test.describe('Dashboard', () => {
  test('should display subscription stats metric cards', async ({ superAdminPage }) => {
    const dashboard = new DashboardPage(superAdminPage);
    await dashboard.goto();
    await dashboard.waitForStatsLoaded();

    const labels = ['Total subscriptions', 'Active', 'Trial', 'Expiring soon', 'Frozen', 'Revenue'];
    for (const label of labels) {
      await expect(dashboard.metricCard(label)).toBeVisible();
      const value = await dashboard.getMetricValue(label);
      expect(value).not.toBe('');
    }
  });

  test('should show numeric subscription counts', async ({ superAdminPage }) => {
    const dashboard = new DashboardPage(superAdminPage);
    await dashboard.goto();
    await dashboard.waitForStatsLoaded();

    const total = await dashboard.getMetricValue('Total subscriptions');
    expect(Number(total)).toBeGreaterThanOrEqual(0);
  });

  test('should persist stats across navigation', async ({ superAdminPage }) => {
    const dashboard = new DashboardPage(superAdminPage);
    await dashboard.goto();
    await dashboard.waitForStatsLoaded();
    const totalBefore = await dashboard.getMetricValue('Total subscriptions');

    await dashboard.navigateTo('businesses');
    await superAdminPage.waitForURL(/businesses/, { timeout: 15000 });

    await dashboard.navigateTo('dashboard');
    await superAdminPage.waitForURL(/dashboard|\//, { timeout: 15000 });
    await dashboard.waitForStatsLoaded();

    const totalAfter = await dashboard.getMetricValue('Total subscriptions');
    expect(totalAfter).toBe(totalBefore);
  });
});
