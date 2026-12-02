/**
 * Plan Editor page object model.
 *
 * Selectors match PlanEditor.tsx: create plan modal (id-based inputs), plan
 * table (planId in <strong>, currentVersion badge, New version button), and
 * the create-plan-version modal (id-scoped inputs).
 */

import { Page, Locator, expect } from '@playwright/test';

export class PlanEditorPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  async goto() {
    await this.page.goto('/plan-editor');
    await this.page.waitForURL(/plan-editor/, { timeout: 15000 });
  }

  async openCreateModal() {
    await this.page.locator('button').filter({ hasText: /Create plan/ }).click();
  }

  async createPlan(data: {
    planId: string;
    name: string;
    description: string;
    version: number;
    price?: string;
    businessLimit?: number;
    deviceLimit?: number;
    userLimit?: number;
  }) {
    await this.openCreateModal();
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#create-plan-id').fill(data.planId);
    await dialog.locator('input#create-plan-name').fill(data.name);
    await dialog.locator('input#create-plan-description').fill(data.description);
    await dialog.locator('input#create-plan-version').fill(String(data.version));
    await dialog.locator('input#create-plan-price').fill(data.price ?? '₹0');
    await dialog.locator('input#create-plan-business-limit').fill(String(data.businessLimit ?? 1));
    await dialog.locator('input#create-plan-device-limit').fill(String(data.deviceLimit ?? 1));
    await dialog.locator('input#create-plan-user-limit').fill(String(data.userLimit ?? 1));
    await dialog.locator('button:has-text("Create")').click();
  }

  planRow(planId: string): Locator {
    return this.page.locator('tr').filter({ has: this.page.locator('strong', { hasText: planId }) });
  }

  async getCurrentVersion(planId: string): Promise<string> {
    return this.planRow(planId).locator('.status-badge').first().innerText();
  }

  async openVersionModal(planId: string) {
    await this.planRow(planId).locator('button:has-text("New version")').click();
  }

  async createVersion(planId: string, data: {
    version: number;
    price?: string;
    businessLimit?: number;
    deviceLimit?: number;
    userLimit?: number;
  }) {
    await this.openVersionModal(planId);
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator(`input#version-number-${planId}`).fill(String(data.version));
    await dialog.locator(`input#version-price-${planId}`).fill(data.price ?? '₹0');
    await dialog.locator(`input#version-business-limit-${planId}`).fill(String(data.businessLimit ?? 1));
    await dialog.locator(`input#version-device-limit-${planId}`).fill(String(data.deviceLimit ?? 1));
    await dialog.locator(`input#version-user-limit-${planId}`).fill(String(data.userLimit ?? 1));
    await dialog.locator('button:has-text("Create version")').click();
  }
}
