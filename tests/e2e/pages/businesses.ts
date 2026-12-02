/**
 * Business page object model
 */

import { Page, Locator } from '@playwright/test';

export class BusinessesPage {
  readonly page: Page;
  readonly createButton: Locator;
  readonly businessList: Locator;
  readonly filterSelect: Locator;
  readonly paginationControls: Locator;

  constructor(page: Page) {
    this.page = page;
    this.createButton = page.locator('[data-testid="create-business-button"]');
    this.businessList = page.locator('[data-testid="business-list"]');
    this.filterSelect = page.locator('[name="statusFilter"]');
    this.paginationControls = page.locator('[data-testid="pagination"]');
  }

  async goto() {
    await this.page.goto('/businesses');
  }

  async getBusinessLocator(businessId: string) {
    return this.page.locator(`[data-business-id="${businessId}"]`);
  }

  async getBusinessByName(name: string) {
    return this.page.locator(`[data-business-name="${name}"]`);
  }

  async getBusinessStatus(businessId: string) {
    return this.page.locator(`[data-business-status][data-business-id="${businessId}"]`);
  }

  async clickBusiness(businessId: string) {
    await this.getBusinessLocator(businessId).click();
  }

  async createBusiness(business: { id: string; name: string; ownerEmail: string }) {
    await this.createButton.click();
    await this.page.fill('[name="businessId"]', business.id);
    await this.page.fill('[name="name"]', business.name);
    await this.page.fill('[name="ownerEmail"]', business.ownerEmail);
    await this.page.click('[data-testid="submit-business"]');
  }

  async filterByStatus(status: string) {
    await this.filterSelect.selectOption(status);
  }

  async getNextPageButton() {
    return this.page.locator('[data-testid="next-page"]');
  }
}
