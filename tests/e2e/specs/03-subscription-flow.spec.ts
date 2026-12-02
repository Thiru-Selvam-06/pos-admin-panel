/**
 * Subscription lifecycle E2E tests.
 *
 * Covers: assign plan → suspend → resume, verifying state through both the UI
 * (Subscriptions page) and the API (getSubscription). Business creation and
 * plan seeding are done as prerequisites.
 */

import { test, expect } from '../fixtures/auth';
import { generateId } from '../fixtures/data';
import { BusinessesPage } from '../pages/BusinessesPage';
import { SubscriptionsPage } from '../pages/SubscriptionsPage';
import { ApiHelper } from '../helpers/api';

test.describe('Subscription Flow', () => {
  const planId = `plan_e2e_${generateId()}`;
  const businessId = `biz_e2e_${generateId()}`;
  const ownerEmail = `owner_${generateId()}@test.com`;
  let api: ApiHelper;

  test.beforeAll(async ({ superAdminPage }) => {
    api = new ApiHelper(superAdminPage);
    await api.ensureToken();

    // Seed a plan via the API so it can be assigned.
    const planRes = await api.post('/plans', {
      planId,
      name: 'E2E Test Plan',
      description: 'Plan created for subscription flow E2E',
      version: {
        version: 1,
        capabilities: {},
        limits: { businessLimit: 1, deviceLimit: 1, userLimit: 1 },
        priceDisplay: '₹2999',
        createdAt: new Date().toISOString(),
      },
    });
    expect([200, 201]).toContain(planRes.status());

    // Seed a business via the UI.
    const businesses = new BusinessesPage(superAdminPage);
    await businesses.goto();
    await businesses.createBusiness({
      businessId,
      accountId: `acct_${generateId()}`,
      name: 'E2E Test Business',
      ownerUid: `uid_${generateId()}`,
      ownerEmail,
    });
  });

  test('should assign a plan to a business', async ({ superAdminPage }) => {
    const subs = new SubscriptionsPage(superAdminPage);
    await subs.goto();
    await subs.assignPlan({ businessId, planId, planVersion: 1 });

    // Verify via API that the subscription was assigned.
    const subRes = await api.get(`/subscriptions/${businessId}`);
    expect(subRes.status()).toBe(200);
    const sub = await subRes.json();
    expect(sub.planId).toBe(planId);
    expect(sub.planVersion).toBe(1);
  });

  test('should suspend a subscription', async ({ superAdminPage }) => {
    await api.post(`/subscriptions/${businessId}/suspend`, { reason: 'E2E suspend test' });

    const subRes = await api.get(`/subscriptions/${businessId}`);
    expect(subRes.status()).toBe(200);
    const sub = await subRes.json();
    expect(sub.adminOverride).toBe('SUSPENDED');
  });

  test('should resume a suspended subscription', async ({ superAdminPage }) => {
    await api.post(`/subscriptions/${businessId}/resume`);

    const subRes = await api.get(`/subscriptions/${businessId}`);
    expect(subRes.status()).toBe(200);
    const sub = await subRes.json();
    expect(sub.adminOverride).toBeNull();
  });

  test('should show updated subscription counts on the dashboard', async ({ superAdminPage }) => {
    const subs = new SubscriptionsPage(superAdminPage);
    await subs.goto();
    const total = await subs.getMetricValue('Total');
    expect(Number(total)).toBeGreaterThanOrEqual(1);
  });
});
