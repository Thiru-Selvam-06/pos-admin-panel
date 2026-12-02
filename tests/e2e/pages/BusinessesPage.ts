/**
 * Businesses page object model.
 *
 * Selectors match Businesses.tsx (id-based form inputs, text-based action
 * buttons, status badges). The app has no data-testid attributes.
 */

import { Page, Locator, expect } from '@playwright/test';

export class BusinessesPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  async goto() {
    await this.page.goto('/businesses');
    await this.page.waitForURL(/businesses/, { timeout: 15000 });
  }

  readonly createButton = (p: Page) => p.locator('button').filter({ hasText: /Create business/ });

  async openCreateModal() {
    await this.createButton(this.page).click();
  }

  async createBusiness(data: {
    businessId: string;
    accountId: string;
    name: string;
    ownerUid: string;
    ownerEmail: string;
  }) {
    await this.openCreateModal();
    await this.page.fill('input#create-business-id', data.businessId);
    await this.page.fill('input#create-account-id', data.accountId);
    await this.page.fill('input#create-business-name', data.name);
    await this.page.fill('input#create-owner-uid', data.ownerUid);
    await this.page.fill('input#create-owner-email', data.ownerEmail);
    // Primary "Create" button in the modal footer.
    await this.page.locator('[role="dialog"]').locator('button:has-text("Create")').click();
  }

  /**
   * Locate the table row for a business by its businessId (rendered in <small>).
   */
  businessRow(businessId: string): Locator {
    return this.page
      .locator('tr')
      .filter({ has: this.page.locator('small.muted', { hasText: businessId }) });
  }

  async getBusinessName(businessId: string): Promise<string> {
    return this.businessRow(businessId).locator('strong').first().innerText();
  }

  async getBusinessStatus(businessId: string): Promise<string> {
    return this.businessRow(businessId).locator('.status-badge').first().innerText();
  }

  async clickView(businessId: string) {
    await this.businessRow(businessId).locator('button:has-text("View")').click();
  }

  async clickEdit(businessId: string) {
    await this.businessRow(businessId).locator('button:has-text("Edit")').click();
  }

  async clickTransfer(businessId: string) {
    await this.businessRow(businessId).locator('button:has-text("Transfer")').click();
  }

  async clickReactivate(businessId: string) {
    await this.businessRow(businessId).locator('button:has-text("Reactivate")').click();
  }

  async filterByStatus(status: 'ALL' | 'ACTIVE' | 'SUSPENDED') {
    await this.page.selectOption('select[aria-label="Status filter"]', status);
  }

  async transferBusiness(businessId: string, data: {
    newAccountId: string;
    newOwnerUid: string;
    reason: string;
  }) {
    await this.clickTransfer(businessId);
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#transfer-account-id').fill(data.newAccountId);
    await dialog.locator('input#transfer-owner-uid').fill(data.newOwnerUid);
    await dialog.locator('input#transfer-reason').fill(data.reason);
    await dialog.locator('button:has-text("Transfer")').click();
  }

  async setBusinessStatus(businessId: string, status: 'ACTIVE' | 'SUSPENDED') {
    // Open edit/reactivate modal and set the New status select, then Save.
    const isActive = (await this.getBusinessStatus(businessId)).toUpperCase() === 'ACTIVE';
    if (isActive && status === 'SUSPENDED') await this.clickEdit(businessId);
    else if (!isActive && status === 'ACTIVE') await this.clickReactivate(businessId);
    else return; // already in desired status

    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('select').selectOption(status);
    await dialog.locator('button:has-text("Save")').click();
  }

  async getStatusBadgeLocator(businessId: string) {
    return this.businessRow(businessId).locator('.status-badge');
  }
}
