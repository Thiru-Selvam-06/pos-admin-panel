# Instructions

- Following Playwright test failed.
- Explain why, be concise, respect Playwright best practices.
- Provide a snippet of code with the fix, if possible.

# Test info

- Name: 01-auth.spec.ts >> Authentication >> should require authentication for protected routes
- Location: specs\01-auth.spec.ts:75:3

# Error details

```
Error: expect(page).toHaveURL(expected) failed

Expected pattern: /login/
Received string:  "http://localhost:5173/dashboard"
Timeout: 5000ms

Call log:
  - Expect "toHaveURL" with timeout 5000ms
    13 × locator resolved to <html lang="en">…</html>
       - unexpected value "http://localhost:5173/dashboard"

```

# Test source

```ts
  1  | /**
  2  |  * Authentication Flow Tests
  3  |  */
  4  | 
  5  | import { test, expect } from '../fixtures/auth';
  6  | import { TEST_USERS } from '../fixtures/auth';
  7  | 
  8  | test.describe('Authentication', () => {
  9  |   test('should login with valid credentials', async ({ page }) => {
  10 |     await page.goto('/');
  11 | 
  12 |     // Fill login form
  13 |     await page.fill('input[type="email"]', TEST_USERS.superAdmin.email);
  14 |     await page.fill('input[type="password"]', TEST_USERS.superAdmin.password);
  15 |     
  16 |     // Submit
  17 |     await page.click('button[type="submit"]');
  18 | 
  19 |     // Should redirect to dashboard
  20 |     await expect(page).toHaveURL(/dashboard/);
  21 | 
  22 |     // Should show user info
  23 |     await expect(page.locator('[data-testid="user-email"]')).toContainText(TEST_USERS.superAdmin.email);
  24 |   });
  25 | 
  26 |   test('should reject invalid credentials', async ({ page }) => {
  27 |     await page.goto('/');
  28 | 
  29 |     await page.fill('input[type="email"]', 'invalid@test.com');
  30 |     await page.fill('input[type="password"]', 'wrongpassword');
  31 |     
  32 |     await page.click('button[type="submit"]');
  33 | 
  34 |     // Should show error message
  35 |     await expect(page.locator('[role="alert"]')).toBeVisible();
  36 |     await expect(page.locator('[role="alert"]')).toContainText(/invalid|wrong|error/i);
  37 |   });
  38 | 
  39 |   test('should logout successfully', async ({ authenticatedPage }) => {
  40 |     // Click user menu
  41 |     await authenticatedPage.click('[data-testid="user-menu"]');
  42 |     
  43 |     // Click logout
  44 |     await authenticatedPage.click('[data-testid="logout-button"]');
  45 | 
  46 |     // Should redirect to login
  47 |     await expect(authenticatedPage).toHaveURL(/login/);
  48 |   });
  49 | 
  50 |   test('should maintain session after page reload', async ({ authenticatedPage }) => {
  51 |     // Reload page
  52 |     await authenticatedPage.reload();
  53 | 
  54 |     // Should still be logged in
  55 |     await expect(authenticatedPage).toHaveURL(/dashboard|businesses/);
  56 |     await expect(authenticatedPage.locator('[data-testid="user-email"]')).toBeVisible();
  57 |   });
  58 | 
  59 |   test('should refresh token before expiry', async ({ authenticatedPage }) => {
  60 |     // Navigate around
  61 |     await authenticatedPage.goto('/businesses');
  62 |     await expect(authenticatedPage).toHaveURL(/businesses/);
  63 | 
  64 |     // Wait a bit (token should still be valid)
  65 |     await authenticatedPage.waitForTimeout(2000);
  66 | 
  67 |     // Navigate to another page (should auto-refresh token if needed)
  68 |     await authenticatedPage.goto('/dashboard');
  69 |     await expect(authenticatedPage).toHaveURL(/dashboard/);
  70 | 
  71 |     // Should not be logged out
  72 |     await expect(authenticatedPage.locator('[data-testid="user-email"]')).toBeVisible();
  73 |   });
  74 | 
  75 |   test('should require authentication for protected routes', async ({ page }) => {
  76 |     // Try to access dashboard without login
  77 |     await page.goto('/dashboard');
  78 | 
  79 |     // Should redirect to login
> 80 |     await expect(page).toHaveURL(/login/);
     |                        ^ Error: expect(page).toHaveURL(expected) failed
  81 |   });
  82 | });
  83 | 
```