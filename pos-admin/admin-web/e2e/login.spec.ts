import { test, expect } from './fixtures';

test.describe('Login Flow', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/login');
    await page.waitForSelector('input[name="email"]');
  });

  test('should display login page with correct elements', async ({ page }) => {
    // Check page title
    await expect(page).toHaveTitle(/POS Admin Panel/);
    
    // Check for logo - Building2 icon is rendered as SVG inside a div
    await expect(page.locator('div[class*="bg-primary-600"] svg')).toBeVisible();
    
    // Check for heading
    await expect(page.locator('h2:has-text("POS Admin Panel")')).toBeVisible();
    
    // Check for email input
    await expect(page.locator('input[name="email"]')).toBeVisible();
    
    // Check for password input
    await expect(page.locator('input[name="password"]')).toBeVisible();
    
    // Check for submit button
    await expect(page.locator('button[type="submit"]:has-text("Sign in")')).toBeVisible();
    
    // Check for show/hide password toggle (Eye icon) - it's the button next to password input
    await expect(page.locator('input[name="password"]').locator('..').locator('button')).toBeVisible();
  });

  test('should show error for invalid credentials', async ({ page }) => {
    await page.fill('input[name="email"]', 'wrong@test.com');
    await page.fill('input[name="password"]', 'wrongpassword');
    await page.click('button[type="submit"]');
    
    // Wait for error message - check for red alert box
    await expect(page.locator('.bg-red-50')).toBeVisible({ timeout: 10000 });
    // Just verify an error is shown (text may vary based on Firebase error)
    await expect(page.locator('.bg-red-50')).toContainText('Error');
  });

  test('should fill login form with valid credentials', async ({ page }) => {
    await page.fill('input[name="email"]', 'admin@test.com');
    await page.fill('input[name="password"]', 'admin123');
    
    // Verify form fields are filled
    await expect(page.locator('input[name="email"]')).toHaveValue('admin@test.com');
    await expect(page.locator('input[name="password"]')).toHaveValue('admin123');
  });

  test('should toggle password visibility', async ({ page }) => {
    const passwordInput = page.locator('input[name="password"]');
    const toggleButton = page.locator('input[name="password"]').locator('..').locator('button');
    
    // Initially password should be hidden
    await expect(passwordInput).toHaveAttribute('type', 'password');
    
    // Click toggle to show password
    await toggleButton.click();
    await expect(passwordInput).toHaveAttribute('type', 'text');
    
    // Click toggle to hide password
    await toggleButton.click();
    await expect(passwordInput).toHaveAttribute('type', 'password');
  });

  test('should have required form attributes', async ({ page }) => {
    const emailInput = page.locator('input[name="email"]');
    const passwordInput = page.locator('input[name="password"]');
    const submitButton = page.locator('button[type="submit"]');
    
    // Check required attributes
    await expect(emailInput).toHaveAttribute('required');
    await expect(passwordInput).toHaveAttribute('required');
    await expect(submitButton).toHaveAttribute('type', 'submit');
  });
});