/**
 * Plan management E2E tests.
 *
 * Covers: plan creation and plan versioning via the Plan Editor page.
 */

import { test, expect } from '../fixtures/auth';
import { generateId } from '../fixtures/data';
import { PlanEditorPage } from '../pages/PlanEditorPage';

test.describe('Plan Management', () => {
  const planId = `plan_mgmt_${generateId()}`;

  test('should create a new plan', async ({ superAdminPage }) => {
    const plans = new PlanEditorPage(superAdminPage);
    await plans.goto();
    await plans.createPlan({
      planId,
      name: 'E2E Plan',
      description: 'Created by E2E test',
      version: 1,
    });

    await expect(plans.planRow(planId)).toBeVisible();
    await expect(plans.getCurrentVersion(planId)).resolves.toBe('1');
  });

  test('should create a new plan version', async ({ superAdminPage }) => {
    const plans = new PlanEditorPage(superAdminPage);
    await plans.goto();
    await plans.createVersion(planId, {
      version: 2,
      price: '₹3499',
      businessLimit: 5,
      deviceLimit: 5,
      userLimit: 5,
    });

    await expect(plans.getCurrentVersion(planId)).resolves.toBe('2');
  });
});
