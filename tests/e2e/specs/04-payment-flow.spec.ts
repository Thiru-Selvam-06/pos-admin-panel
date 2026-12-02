/**
 * Payment flow E2E tests.
 *
 * Covers: record payment → reverse payment → idempotency (duplicate paymentId)
 * → reversal bounds. Recording/reversing is done via the Payments page UI;
 * idempotency and bounds are asserted through the API.
 */

import { test, expect } from '../fixtures/auth';
import { generateId } from '../fixtures/data';
import { BusinessesPage } from '../pages/BusinessesPage';
import { PaymentsPage } from '../pages/PaymentsPage';
import { ApiHelper } from '../helpers/api';

test.describe('Payment Flow', () => {
  const businessId = `biz_pay_${generateId()}`;
  const paymentId = `pay_${generateId()}`;
  let api: ApiHelper;

  test.beforeAll(async ({ superAdminPage }) => {
    api = new ApiHelper(superAdminPage);
    await api.ensureToken();

    const businesses = new BusinessesPage(superAdminPage);
    await businesses.goto();
    await businesses.createBusiness({
      businessId,
      accountId: `acct_pay_${generateId()}`,
      name: 'E2E Payment Business',
      ownerUid: `uid_pay_${generateId()}`,
      ownerEmail: `owner_pay_${generateId()}@test.com`,
    });
  });

  test('should record a payment and show it as confirmed', async ({ superAdminPage }) => {
    const payments = new PaymentsPage(superAdminPage);
    await payments.goto();
    await payments.recordPayment({
      paymentId,
      businessId,
      amount: 2999,
      currency: 'INR',
      days: 30,
      method: 'UPI',
      reference: 'ref_e2e_1',
    });

    await payments.waitForTable();
    const status = await payments.getPaymentStatus(paymentId);
    expect(status).toBe('CONFIRMED');
  });

  test('should reverse a recorded payment', async ({ superAdminPage }) => {
    const payments = new PaymentsPage(superAdminPage);
    await payments.goto();
    await payments.reversePayment(paymentId, 'E2E reversal test');

    const status = await payments.getPaymentStatus(paymentId);
    expect(status).toBe('REVERSED');
  });

  test('should reject a duplicate paymentId (idempotency)', async ({ superAdminPage }) => {
    const dupRes = await api.post('/payments', {
      paymentId,
      businessId,
      amount: 2999,
      currency: 'INR',
      days: 30,
      method: 'UPI',
      reference: 'ref_e2e_duplicate',
    });
    expect(dupRes.status()).toBe(409);
  });

  test('should not reverse an already-reversed payment (bounds check)', async ({ superAdminPage }) => {
    // The payment was already reversed above; attempting again should fail.
    const revRes = await api.post(`/payments/${paymentId}/reverse`, { reason: 'second reversal attempt' });
    expect(revRes.status()).not.toBe(200);
  });
});
