/**
 * Authentication fixtures for Playwright tests
 */

import { test as base, Page } from '@playwright/test';
import { TEST_ADMIN_USERS as TEST_USERS } from './data';

export { TEST_USERS };

export interface AuthFixture {
  authenticatedPage: Page;
  superAdminPage: Page;
  subAdminPage: Page;
}

/**
 * Login helper
 */
export async function login(page: Page, email: string, password: string) {
  await page.goto('/');
  
  // Fill login form - use data-testid for reliability
  await page.fill('[data-testid="login-email"]', email);
  await page.fill('[data-testid="login-password"]', password);
  
  // Click sign in
  await page.click('[data-testid="login-submit"]');
  
  // Wait for dashboard or main page
  await page.waitForURL(/dashboard|businesses/, { timeout: 10000 });
}

/**
 * Logout helper
 */
export async function logout(page: Page) {
  // Click user menu or logout button
  await page.click('[data-testid="user-menu"]');
  await page.click('[data-testid="logout-button"]');
  
  // Wait for login page
  await page.waitForURL(/login/, { timeout: 5000 });
}

/**
 * Extended test with authenticated pages
 */
export const test = base.extend<AuthFixture>({
  authenticatedPage: async ({ browser }, use) => {
    const context = await browser.newContext();
    const page = await context.newPage();
    
    await login(page, TEST_USERS.superAdmin.email, TEST_USERS.superAdmin.password);
    
    await use(page);
    
    await context.close();
  },

  superAdminPage: async ({ browser }, use) => {
    const context = await browser.newContext();
    const page = await context.newPage();
    
    await login(page, TEST_USERS.superAdmin.email, TEST_USERS.superAdmin.password);
    
    await use(page);
    
    await context.close();
  },

  subAdminPage: async ({ browser }, use) => {
    const context = await browser.newContext();
    const page = await context.newPage();
    
    await login(page, TEST_USERS.subAdmin.email, TEST_USERS.subAdmin.password);
    
    await use(page);
    
    await context.close();
  },
});

export { expect } from '@playwright/test';
