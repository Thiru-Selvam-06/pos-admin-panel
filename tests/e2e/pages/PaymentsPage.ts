/**
 * Payments page object model.
 *
 * Selectors match Payments.tsx: record payment modal (id-based inputs), reverse
 * modal (input#reverse-reason), and the payments table (payment-id code cells,
 * CONFIRMED/REVERSED badges, Reverse buttons). Errors are surfaced via alert().
 */

import { Page, Locator, expect } from '@playwright/test';

export class PaymentsPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
  }

  async goto() {
    await this.page.goto('/payments');
    await this.page.waitForURL(/payments/, { timeout: 15000 });
  }

  async openRecordModal() {
    await this.page.locator('button').filter({ hasText: /Record payment/ }).click();
  }

  async recordPayment(data: {
    paymentId: string;
    businessId: string;
    amount: number;
    currency: string;
    days: number;
    method: string;
    reference?: string;
  }) {
    await this.openRecordModal();
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#record-payment-id').fill(data.paymentId);
    await dialog.locator('input#record-business-id').fill(data.businessId);
    await dialog.locator('input#record-amount').fill(String(data.amount));
    await dialog.locator('input#record-currency').fill(data.currency);
    await dialog.locator('input#record-days').fill(String(data.days));
    await dialog.locator('input#record-method').fill(data.method);
    if (data.reference) {
      await dialog.locator('input#record-reference').fill(data.reference);
    }
    await dialog.locator('button:has-text("Record")').click();
  }

  paymentRow(paymentId: string): Locator {
    return this.page.locator('tr').filter({ has: this.page.locator('code.payment-id', { hasText: paymentId }) });
  }

  async getPaymentStatus(paymentId: string): Promise<string> {
    return this.paymentRow(paymentId).locator('.status-badge').first().innerText();
  }

  async clickReverse(paymentId: string) {
    await this.paymentRow(paymentId).locator('button:has-text("Reverse")').click();
  }

  async reversePayment(paymentId: string, reason: string) {
    await this.clickReverse(paymentId);
    const dialog = this.page.locator('[role="dialog"]');
    await dialog.locator('input#reverse-reason').fill(reason);
    await dialog.locator('button:has-text("Reverse")').click();
  }

  async getConfirmedCount(): Promise<number> {
    return this.page.locator('.status-badge').filter({ hasText: 'CONFIRMED' }).count();
  }

  async waitForTable() {
    await this.page.locator('table, .empty-compact').first().waitFor({ state: 'visible', timeout: 15000 });
  }
}
