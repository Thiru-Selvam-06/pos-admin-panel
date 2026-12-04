import { test, expect } from './fixtures';

test.describe('CRUD Operations - Unauthenticated Access', () => {
  const protectedRoutes = [
    { path: '/admins', heading: 'Admins' },
    { path: '/businesses', heading: 'Businesses' },
    { path: '/plans', heading: 'Plans' },
    { path: '/subscriptions', heading: 'Subscriptions' },
    { path: '/payments', heading: 'Payments' },
    { path: '/audit', heading: 'Audit Logs' },
    { path: '/settings', heading: 'Settings' },
  ];

  for (const route of protectedRoutes) {
    test(`should redirect ${route.path} to login when unauthenticated`, async ({ page }) => {
      await page.goto(route.path);
      await page.waitForURL('**/login', { timeout: 5000 });
      await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
    });
  }
});

test.describe('CRUD Operations - After Login', () => {
  test.beforeEach(async ({ page }) => {
    // Manually log in
    await page.goto('/login');
    await page.waitForSelector('input[name="email"]');
    await page.fill('input[name="email"]', 'admin@test.com');
    await page.fill('input[name="password"]', 'admin123');
    await page.click('button[type="submit"]');
    // Wait for dashboard to load by checking for heading
    await expect(page.locator('h1:has-text("Dashboard")')).toBeVisible({ timeout: 15000 });
  });

  test('should display admins page after login', async ({ page }) => {
    await page.goto('/admins');
    await expect(page.locator('h1:has-text("Admins")')).toBeVisible({ timeout: 10000 });
  });

  test('should display businesses page after login', async ({ page }) => {
    await page.goto('/businesses');
    await expect(page.locator('h1:has-text("Businesses")')).toBeVisible({ timeout: 10000 });
  });

  test('should display plans page after login', async ({ page }) => {
    await page.goto('/plans');
    await expect(page.locator('h1:has-text("Plans")')).toBeVisible({ timeout: 10000 });
  });
});