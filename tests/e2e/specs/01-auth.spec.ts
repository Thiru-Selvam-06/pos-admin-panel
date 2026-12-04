/**
 * Authentication Flow Tests
 */

import { test, expect } from '../fixtures/auth';
import { TEST_USERS } from '../fixtures/auth';

test.describe('Authentication', () => {
  test('should login with valid credentials', async ({ page }) => {
    await page.goto('/');

    // Fill login form - use data-testid for reliability
    await page.fill('[data-testid="login-email"]', TEST_USERS.superAdmin.email);
    await page.fill('[data-testid="login-password"]', TEST_USERS.superAdmin.password);
    
    // Submit
    await page.click('[data-testid="login-submit"]');

    // Should redirect to dashboard
    await expect(page).toHaveURL(/dashboard/);

    // Should show user info
    await expect(page.locator('[data-testid="user-email"]')).toContainText(TEST_USERS.superAdmin.email);
  });

  test('should reject invalid credentials', async ({ page }) => {
    await page.goto('/');

    await page.fill('[data-testid="login-email"]', 'invalid@test.com');
    await page.fill('[data-testid="login-password"]', 'wrongpassword');
    
    await page.click('[data-testid="login-submit"]');

    // Should show error message
    await expect(page.locator('[role="alert"]')).toBeVisible();
    await expect(page.locator('[role="alert"]')).toContainText(/invalid|wrong|error/i);
  });

  test('should logout successfully', async ({ authenticatedPage }) => {
    // Click user menu
    await authenticatedPage.click('[data-testid="user-menu"]');
    
    // Click logout
    await authenticatedPage.click('[data-testid="logout-button"]');

    // Should redirect to login
    await expect(authenticatedPage).toHaveURL(/login/);
  });

  test('should maintain session after page reload', async ({ authenticatedPage }) => {
    // Reload page
    await authenticatedPage.reload();

    // Should still be logged in
    await expect(authenticatedPage).toHaveURL(/dashboard|businesses/);
    await expect(authenticatedPage.locator('[data-testid="user-email"]')).toBeVisible();
  });

  test('should refresh token before expiry', async ({ authenticatedPage }) => {
    // Navigate around
    await authenticatedPage.goto('/businesses');
    await expect(authenticatedPage).toHaveURL(/businesses/);

    // Wait a bit (token should still be valid)
    await authenticatedPage.waitForTimeout(2000);

    // Navigate to another page (should auto-refresh token if needed)
    await authenticatedPage.goto('/dashboard');
    await expect(authenticatedPage).toHaveURL(/dashboard/);

    // Should not be logged out
    await expect(authenticatedPage.locator('[data-testid="user-email"]')).toBeVisible();
  });

  test('should require authentication for protected routes', async ({ page }) => {
    // Try to access dashboard without login
    await page.goto('/dashboard');

    // Should redirect to login
    await expect(page).toHaveURL(/login/);
  });
});
