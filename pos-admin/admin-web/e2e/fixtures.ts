import { test as base, type Page } from '@playwright/test';

// Test user credentials
export const TEST_USER = {
  email: 'admin@test.com',
  password: 'admin123',
};

// Firebase Auth emulator URL
export const AUTH_EMULATOR_URL = 'http://127.0.0.1:9099';

// Extend base test with custom fixtures
type TestFixtures = {
  authenticatedPage: Page;
};

export const test = base.extend<TestFixtures>({
  authenticatedPage: async ({ page }, use) => {
    // Navigate to login page
    await page.goto('/login');
    
    // Wait for login form to be ready
    await page.waitForSelector('input[name="email"]');
    
    // Fill in credentials
    await page.fill('input[name="email"]', TEST_USER.email);
    await page.fill('input[name="password"]', TEST_USER.password);
    
    // Click login button
    await page.click('button[type="submit"]');
    
    // Wait for redirect to dashboard
    await page.waitForURL('**/dashboard');
    
    // Wait for dashboard to load
    await page.waitForSelector('h1:has-text("Dashboard")', { timeout: 10000 });
    
    await use(page);
  },
});

export { expect } from '@playwright/test';