/**
 * Login page object model.
 *
 * Selectors match the actual Login.tsx DOM (id-based inputs, role-based alerts,
 * text-based buttons). The app has no data-testid attributes.
 */

import { Page, Locator, expect } from '@playwright/test';

export class LoginPage {
  readonly page: Page;
  readonly emailInput: Locator;
  readonly passwordInput: Locator;
  readonly submitButton: Locator;
  readonly googleButton: Locator;
  readonly errorMessage: Locator;

  constructor(page: Page) {
    this.page = page;
    this.emailInput = page.locator('input#login-email');
    this.passwordInput = page.locator('input#login-password');
    this.submitButton = page.locator('button[type="submit"]');
    this.googleButton = page.locator('button:has-text("Continue with Google")');
    this.errorMessage = page.locator('[role="alert"]');
  }

  async goto() {
    await this.page.goto('/');
    await this.page.waitForURL(/login|\//, { timeout: 10000 });
  }

  async login(email: string, password: string) {
    await this.emailInput.fill(email);
    await this.passwordInput.fill(password);
    await this.submitButton.click();
  }

  async assertErrorVisible() {
    await expect(this.errorMessage).toBeVisible();
  }

  async assertErrorContains(text: string) {
    await expect(this.errorMessage).toContainText(text);
  }

  async waitForDashboard() {
    await this.page.waitForURL(/\/dashboard|\/|businesses/, { timeout: 15000 });
  }
}
