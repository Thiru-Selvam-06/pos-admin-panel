/**
 * Subscriptions page object model.
 *
 * Selectors match Subscriptions.tsx: the "Assign plan" modal (id-based inputs)
 * and metric cards. Note: the current UI renders an empty-compact state and
 * does not expose per-business suspend/resume buttons from this page; those
 * actions are exercised via the API helper in the specs.
 */

import { Page, Locator, expect } from '@playwright/test';

export class SubscriptionsPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  async goto() {
    await this.page.goto('/subscriptions');
    await this.page.waitForURL(/subscriptions/, { timeout: 15000 });
  }

  async openAssignModal() {
    await this.page.locator('button').filter({ hasText: /Assign plan/ }).click();
  }

  async assignPlan(data: { businessId: string; planId: string; planVersion: number }) {
    await this.openAssignModal();
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#assign-business-id').fill(data.businessId);
    await dialog.locator('input#assign-plan-id').fill(data.planId);
    await dialog.locator('input#assign-plan-version').fill(String(data.planVersion));
    await dialog.locator('button:has-text("Assign")').click();
  }

  metricCard(label: string): Locator {
    return this.page
      .locator('.metric-card')
      .filter({ has: this.page.getByText(label, { exact: true }) });
  }

  async getMetricValue(label: string): Promise<string> {
    return this.metricCard(label).locator('.metric-value').innerText();
  }

  async waitForGuidanceMessage() {
    await expect(this.page.locator('.empty-compact')).toBeVisible();
  }
}
