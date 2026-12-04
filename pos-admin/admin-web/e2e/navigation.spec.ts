import { test, expect } from './fixtures';

const NAV_ITEMS = [
  { name: 'Dashboard', path: '/dashboard' },
  { name: 'Admins', path: '/admins' },
  { name: 'Businesses', path: '/businesses' },
  { name: 'Plans', path: '/plans' },
  { name: 'Subscriptions', path: '/subscriptions' },
  { name: 'Payments', path: '/payments' },
  { name: 'Audit Logs', path: '/audit' },
  { name: 'Settings', path: '/settings' },
];

test.describe('Navigation - Unauthenticated Access', () => {
  test('should redirect all protected routes to login', async ({ page }) => {
    for (const item of NAV_ITEMS) {
      await page.goto(item.path);
      await page.waitForURL('**/login', { timeout: 5000 });
      await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
    }
  });

  test('should show login page for root path', async ({ page }) => {
    await page.goto('/');
    await page.waitForURL('**/login');
    await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
  });

  test('should redirect unknown routes to login', async ({ page }) => {
    await page.goto('/unknown-route');
    await page.waitForURL('**/login');
    await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
  });
});

test.describe('Navigation - After Login', () => {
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

  test('should show navigation on dashboard after login', async ({ page }) => {
    const navLinks = [
      'Dashboard',
      'Admins',
      'Businesses',
      'Plans',
      'Subscriptions',
      'Payments',
      'Audit Logs',
      'Settings',
    ];

    for (const link of navLinks) {
      await expect(page.locator(`nav a:has-text("${link}")`)).toBeVisible();
    }
  });
});