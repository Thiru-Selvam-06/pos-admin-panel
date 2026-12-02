/**
 * Admin Management page object model.
 *
 * Selectors match AdminManagement.tsx: create admin modal (id-based inputs,
 * capability checkboxes), the admins table (UID code cells, role/status badges,
 * Edit/Delete text actions), the Last Admin warning banner, and the re-auth
 * modal (input#reauth-password, Confirm). Deleting any admin triggers re-auth.
 */

import { Page, Locator, expect } from '@playwright/test';

export class AdminManagementPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  async goto() {
    await this.page.goto('/admin-management');
    await this.page.waitForURL(/admin-management/, { timeout: 15000 });
  }

  async openCreateModal() {
    await this.page.locator('button').filter({ hasText: /Create admin/ }).click();
  }

  async createAdmin(data: {
    uid: string;
    email: string;
    role: string;
    capabilities?: string[];
  }) {
    await this.openCreateModal();
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#create-admin-uid').fill(data.uid);
    await dialog.locator('input#create-admin-email').fill(data.email);
    await dialog.locator('select#create-admin-role').selectOption(data.role);
    if (data.capabilities) {
      // Uncheck all, then check only the desired ones.
      const allCaps = await this.page.locator('input[id^="cap-"]').all();
      for (const cb of allCaps) {
        if (await cb.isChecked()) await cb.uncheck();
      }
      for (const cap of data.capabilities) {
        await this.page.locator(`input#cap-${cap}`).check();
      }
    }
    await dialog.locator('button:has-text("Create")').click();
  }

  adminRow(uid: string): Locator {
    return this.page.locator('tr').filter({ has: this.page.locator('code.payment-id', { hasText: uid }) });
  }

  async getAdminRole(uid: string): Promise<string> {
    return this.adminRow(uid).locator('.status-badge').nth(1).innerText(); // role badge
  }

  async getAdminStatus(uid: string): Promise<string> {
    return this.adminRow(uid).locator('.status-badge').last().innerText(); // status badge
  }

  async clickEdit(uid: string) {
    await this.adminRow(uid).locator('button:has-text("Edit")').click();
  }

  async clickDelete(uid: string) {
    await this.adminRow(uid).locator('button:has-text("Delete")').click();
  }

  async editAdmin(uid: string, data: { role?: string; status?: 'ACTIVE' | 'DISABLED'; capabilities?: string[] }) {
    await this.clickEdit(uid);
    const dialog = this.page.locator('[role="dialog"]');
    if (data.role) await dialog.locator('select').first().selectOption(data.role);
    if (data.status) await dialog.locator('select').last().selectOption(data.status);
    if (data.capabilities) {
      for (const cap of data.capabilities) {
        await this.page.locator(`input#edit-cap-${uid}-${cap}`).check();
      }
    }
    await dialog.locator('button:has-text("Save")').click();
  }

  /**
   * Delete an admin, handling the required re-auth step.
   */
  async deleteAdmin(uid: string, password: string) {
    await this.clickDelete(uid);
    await this.reauthenticate(password);
  }

  async reauthenticate(password: string) {
    // The delete flow shows a re-auth modal; last-super-admin also renders a
    // warning banner before the same re-auth modal.
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#reauth-password').fill(password);
    await dialog.locator('button:has-text("Confirm")').click();
  }

  async isCreateAdminButtonVisible(): Promise<boolean> {
    return this.page.locator('button').filter({ hasText: /Create admin/ }).isVisible();
  }

  async lastAdminWarningVisible(): Promise<boolean> {
    return this.page.locator('.warning-banner.critical, text="Last Super Admin"').first().isVisible();
  }

  getReauthDialog() {
    return this.page.locator('[role="dialog"]').filter({ has: this.page.locator('input#reauth-password') });
  }
}
