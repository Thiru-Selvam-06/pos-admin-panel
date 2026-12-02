/**
 * Business Management Flow Tests
 */

import { test, expect } from '../fixtures/auth';
import { generateId } from '../../../packages/shared/dist/index.js';

test.describe('Business Management', () => {
  const testBusiness = {
    id: `biz_test_${Date.now()}`,
    name: `Test Business ${Date.now()}`,
    ownerEmail: 'owner@test.com',
  };

  test('should create a new business', async ({ superAdminPage }) => {
    await superAdminPage.goto('/businesses');

    // Click create button
    await superAdminPage.click('[data-testid="create-business-button"]');

    // Fill form
    await superAdminPage.fill('[name="businessId"]', testBusiness.id);
    await superAdminPage.fill('[name="name"]', testBusiness.name);
    await superAdminPage.fill('[name="ownerEmail"]', testBusiness.ownerEmail);

    // Submit
    await superAdminPage.click('[data-testid="submit-business"]');

    // Should show success message
    await expect(superAdminPage.locator('[role="status"]')).toContainText(/success|created/i);

    // Should appear in list
    await expect(superAdminPage.locator(`[data-business-id="${testBusiness.id}"]`)).toBeVisible();
  });

  test('should view business details', async ({ superAdminPage }) => {
    await superAdminPage.goto('/businesses');

    // Click on a business
    await superAdminPage.click(`[data-business-id="${testBusiness.id}"]`);

    // Should show details
    await expect(superAdminPage).toHaveURL(new RegExp(`/businesses/${testBusiness.id}`));
    await expect(superAdminPage.locator('[data-testid="business-name"]')).toContainText(testBusiness.name);
  });

  test('should update business name', async ({ superAdminPage }) => {
    await superAdminPage.goto(`/businesses/${testBusiness.id}`);

    const newName = `Updated ${testBusiness.name}`;

    // Click edit
    await superAdminPage.click('[data-testid="edit-business"]');

    // Update name
    await superAdminPage.fill('[name="name"]', newName);

    // Save
    await superAdminPage.click('[data-testid="save-business"]');

    // Should show success
    await expect(superAdminPage.locator('[role="status"]')).toContainText(/success|updated/i);

    // Should show new name
    await expect(superAdminPage.locator('[data-testid="business-name"]')).toContainText(newName);
  });

  test('should add member to business', async ({ superAdminPage }) => {
    await superAdminPage.goto(`/businesses/${testBusiness.id}`);

    const memberUid = 'test-member-uid-123';

    // Click add member
    await superAdminPage.click('[data-testid="add-member"]');

    // Enter member UID
    await superAdminPage.fill('[name="memberUid"]', memberUid);

    // Submit
    await superAdminPage.click('[data-testid="submit-member"]');

    // Should show in members list
    await expect(superAdminPage.locator(`[data-member-uid="${memberUid}"]`)).toBeVisible();
  });

  test('should transfer business ownership', async ({ superAdminPage }) => {
    await superAdminPage.goto(`/businesses/${testBusiness.id}`);

    const newOwnerUid = 'test-new-owner-uid';
    const newAccountId = 'test-new-account-id';
    const transferReason = 'Test transfer for E2E testing';

    // Click transfer
    await superAdminPage.click('[data-testid="transfer-business"]');

    // Fill transfer form
    await superAdminPage.fill('[name="newAccountId"]', newAccountId);
    await superAdminPage.fill('[name="newOwnerUid"]', newOwnerUid);
    await superAdminPage.fill('[name="reason"]', transferReason);

    // Should require recent auth
    await expect(superAdminPage.locator('[data-testid="recent-auth-modal"]')).toBeVisible();

    // Re-authenticate
    await superAdminPage.fill('[data-testid="reauth-password"]', 'TestPassword123!');
    await superAdminPage.click('[data-testid="reauth-submit"]');

    // Now submit transfer
    await superAdminPage.click('[data-testid="confirm-transfer"]');

    // Should show success
    await expect(superAdminPage.locator('[role="status"]')).toContainText(/success|transferred/i);

    // Should show new owner
    await expect(superAdminPage.locator('[data-testid="business-owner"]')).toContainText(newOwnerUid);
  });

  test('should suspend business', async ({ superAdminPage }) => {
    await superAdminPage.goto(`/businesses/${testBusiness.id}`);

    // Click suspend
    await superAdminPage.click('[data-testid="suspend-business"]');

    // Confirm
    await superAdminPage.click('[data-testid="confirm-suspend"]');

    // Should show suspended status
    await expect(superAdminPage.locator('[data-testid="business-status"]')).toContainText(/suspended/i);
  });

  test('should filter businesses by status', async ({ superAdminPage }) => {
    await superAdminPage.goto('/businesses');

    // Filter by SUSPENDED
    await superAdminPage.selectOption('[name="statusFilter"]', 'SUSPENDED');

    // Should show only suspended businesses
    const businesses = await superAdminPage.locator('[data-business-status="SUSPENDED"]').count();
    expect(businesses).toBeGreaterThan(0);

    // Should not show active businesses
    const activeBusinesses = await superAdminPage.locator('[data-business-status="ACTIVE"]').count();
    expect(activeBusinesses).toBe(0);
  });

  test('should paginate business list', async ({ superAdminPage }) => {
    await superAdminPage.goto('/businesses');

    // Should show pagination if more than 25 businesses
    const nextButton = superAdminPage.locator('[data-testid="next-page"]');
    
    if (await nextButton.isVisible()) {
      // Click next page
      await nextButton.click();

      // Should update URL with cursor
      await expect(superAdminPage).toHaveURL(/cursor=/);

      // Should show different businesses
      await expect(superAdminPage.locator('[data-testid="business-list"]')).toBeVisible();
    }
  });
});
