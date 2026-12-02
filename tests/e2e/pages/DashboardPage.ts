/**
 * Dashboard page object model.
 *
 * Selectors match Dashboard.tsx: metric cards (label in .metric-top span,
 * value in .metric-value), panels, and sidebar navigation.
 */

import { Page, Locator, expect } from '@playwright/test';

export class DashboardPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  async goto() {
    await this.page.goto('/');
    await this.page.waitForURL(/dashboard|\//, { timeout: 15000 });
  }

  /**
   * Locate a metric card by its label text, then read the .metric-value.
   */
  metricCard(label: string): Locator {
    return this.page
      .locator('.metric-card')
      .filter({ has: this.page.getByText(label, { exact: true }) });
  }

  metricValue(label: string): Locator {
    return this.metricCard(label).locator('.metric-value');
  }

  async getMetricValue(label: string): Promise<string> {
    return this.metricValue(label).innerText();
  }

  async waitForStatsLoaded() {
    // Stats are ready when metric cards no longer render the loading dash.
    await this.page.locator('.metric-value').first().waitFor({ state: 'visible', timeout: 15000 });
    await expect(this.page.locator('.metric-card').filter({ hasText: 'Total subscriptions' })).toBeVisible();
  }

  async navigateTo(section: 'dashboard' | 'businesses' | 'subscriptions' | 'payments' | 'admins' | 'plans' | 'audit-logs') {
    const labelMap: Record<string, string> = {
      dashboard: 'Dashboard',
      businesses: 'Businesses',
      subscriptions: 'Subscriptions',
      payments: 'Payments',
      admins: 'Admins',
      plans: 'Plans',
      'audit-logs': 'Audit logs',
    };
    await this.page.locator('.nav-item').filter({ hasText: labelMap[section] }).click();
    await this.page.waitForTimeout(500);
  }
}
