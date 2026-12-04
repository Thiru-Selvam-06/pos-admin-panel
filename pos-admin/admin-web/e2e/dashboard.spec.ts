import { test, expect } from './fixtures';

test.describe('Dashboard - Unauthenticated Access', () => {
  test('should redirect to login when accessing dashboard without auth', async ({ page }) => {
    await page.goto('/dashboard');
    await page.waitForURL('**/login');
    await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
  });

  test('should redirect to login when accessing admins without auth', async ({ page }) => {
    await page.goto('/admins');
    await page.waitForURL('**/login');
    await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
  });

  test('should redirect to login when accessing businesses without auth', async ({ page }) => {
    await page.goto('/businesses');
    await page.waitForURL('**/login');
    await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
  });

  test('should redirect to login when accessing all protected routes', async ({ page }) => {
    const protectedRoutes = [
      '/dashboard',
      '/admins',
      '/businesses',
      '/plans',
      '/subscriptions',
      '/payments',
      '/audit',
      '/settings',
    ];

    for (const route of protectedRoutes) {
      await page.goto(route);
      await page.waitForURL('**/login', { timeout: 5000 });
      await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
    }
  });
});

test.describe('Dashboard - Authenticated (Manual Login)', () => {
  test.beforeEach(async ({ page }) => {
    // Manually log in for these tests
    await page.goto('/login');
    await page.waitForSelector('input[name="email"]');
    await page.fill('input[name="email"]', 'admin@test.com');
    await page.fill('input[name="password"]', 'admin123');
    await page.click('button[type="submit"]');
    // Wait for dashboard to load by checking for heading
    await expect(page.locator('h1:has-text("Dashboard")')).toBeVisible({ timeout: 15000 });
  });

  test('should load dashboard after successful login', async ({ page }) => {
    await expect(page.locator('h1:has-text("Dashboard")')).toBeVisible();
  });
});