/**
 * Plan Routes
 * Manage subscription plans
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Plan, PlanVersion } from '@pos-admin/shared';
import {
  validateBody,
  validateParams,
  createPlanSchema,
  createPlanVersionSchema,
  idParamSchema,
} from '../utils/validation';
import { getFirestoreDoc, setFirestoreDoc, queryFirestore } from '../services/firestore';
import { NotFoundError, ConflictError } from '../utils/errors';

export const planRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /plans
 * List all plans with their current versions
 */
planRoutes.get('/', requireCapability(CAPABILITIES.PLAN_READ), async (c) => {
  const plans = await queryFirestore<Plan>(
    c.env,
    'plans',
    undefined,
    { field: 'createdAt', direction: 'ASCENDING' }
  );
  
  return c.json({ plans });
});

/**
 * POST /plans
 * Create a new plan with initial version
 */
planRoutes.post('/', requireCapability(CAPABILITIES.PLAN_WRITE), async (c) => {
  const body = await validateBody(createPlanSchema, await c.req.json());
  
  // Check if plan already exists
  const existing = await getFirestoreDoc<Plan>(c.env, `plans/${body.planId}`);
  if (existing) {
    throw new ConflictError('Plan already exists');
  }
  
  // Create plan
  const plan: Plan = {
    planId: body.planId,
    name: body.name,
    description: body.description,
    currentVersion: body.version.version,
    createdAt: new Date().toISOString(),
  };
  
  await setFirestoreDoc(c.env, `plans/${body.planId}`, plan);
  
  // Create initial version
  const planVersion: PlanVersion = {
    version: body.version.version,
    capabilities: body.version.capabilities,
    limits: body.version.limits,
    priceDisplay: body.version.priceDisplay,
    createdAt: new Date().toISOString(),
  };
  
  await setFirestoreDoc(c.env, `plans/${body.planId}/versions/${body.version.version}`, planVersion);
  
  // Audit log
  await logAudit(c, 'plan.created', `plans/${body.planId}`, null, plan);
  
  return c.json(plan, 201);
});

/**
 * POST /plans/:planId/versions
 * Create a new version of an existing plan
 */
planRoutes.post('/:planId/versions', requireCapability(CAPABILITIES.PLAN_WRITE), async (c) => {
  const { planId } = validateParams(
    idParamSchema.extend({ planId: idParamSchema.shape.id }),
    c.req.param()
  );
  const body = await validateBody(createPlanVersionSchema, await c.req.json());
  
  // Get existing plan
  const plan = await getFirestoreDoc<Plan>(c.env, `plans/${planId}`);
  if (!plan) {
    throw new NotFoundError('Plan', planId);
  }
  
  // Check if version already exists
  const existingVersion = await getFirestoreDoc<PlanVersion>(
    c.env,
    `plans/${planId}/versions/${body.version}`
  );
  if (existingVersion) {
    throw new ConflictError('Plan version already exists');
  }
  
  // Create new version
  const planVersion: PlanVersion = {
    version: body.version,
    capabilities: body.capabilities,
    limits: body.limits,
    priceDisplay: body.priceDisplay,
    createdAt: new Date().toISOString(),
  };
  
  await setFirestoreDoc(c.env, `plans/${planId}/versions/${body.version}`, planVersion);
  
  // Update plan's current version
  const updatedPlan: Plan = {
    ...plan,
    currentVersion: body.version,
  };
  
  await setFirestoreDoc(c.env, `plans/${planId}`, updatedPlan);
  
  // Audit log
  await logAudit(c, 'plan.version.created', `plans/${planId}/versions/${body.version}`, null, planVersion);
  
  return c.json(planVersion, 201);
});

/**
 * Helper: Log audit event
 */
async function logAudit(
  c: any,
  action: string,
  target: string,
  before: any,
  after: any
): Promise<void> {
  const { admin } = c.get('auth');
  const requestId = c.get('requestId');
  const ip = c.req.header('cf-connecting-ip') || c.req.header('x-forwarded-for') || 'unknown';

  const logId = `${Date.now()}_${Math.random().toString(36).substring(7)}`;
  const auditLog = {
    logId,
    actor: admin.uid,
    action,
    target,
    before,
    after,
    ip,
    requestId,
    createdAt: new Date().toISOString(),
  };

  await setFirestoreDoc(c.env, `audit_logs/${logId}`, auditLog);
}
