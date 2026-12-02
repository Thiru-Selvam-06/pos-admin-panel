import { Hono } from 'hono';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { 
  createPlan, getPlan, listPlans, addPlanVersion, updatePlanVersion 
} from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';
import { validate, createPlanSchema, addPlanVersionSchema, updatePlanVersionSchema } from '../utils/validation';
import { Timestamp } from 'firebase-admin/firestore';

const plans = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/plans - List all plans
plans.get('/', authMiddleware, requireCapability(CAPABILITIES.PLAN_LIST), async (c) => {
  const planList = await listPlans();
  return c.json({ data: planList });
});

// POST /api/v1/plans - Create new plan
plans.post('/', authMiddleware, requireCapability(CAPABILITIES.PLAN_CREATE), async (c) => {
  const currentAdmin = c.get('admin');
  const body = await c.req.json();
  const data = validate(createPlanSchema, body);
  
  // Check if plan ID already exists
  const planId = data.id as string; // Schema validates required string
  const existing = await getPlan(planId);
  if (existing) {
    return c.json({ error: 'Plan with this ID already exists' }, 409);
  }
  
  // Convert version effectiveFrom strings to Timestamps
  const versions = data.versions.map(v => ({
    ...v,
    effectiveFrom: Timestamp.fromDate(new Date(v.effectiveFrom)),
    deprecatedAt: v.deprecatedAt ? Timestamp.fromDate(new Date(v.deprecatedAt)) : undefined,
    createdAt: Timestamp.now(),
    createdBy: currentAdmin.id
  }));
  
  const plan = await createPlan({
    id: planId,
    name: data.name,
    description: data.description || '',
    currency: data.currency as string, // Schema has default 'INR'
    versions,
    createdBy: currentAdmin.id
  });
  
  await logAudit(c, 'plan.create', 'plan', plan.id, undefined, plan);
  
  return c.json({ data: plan }, 201);
});

// GET /api/v1/plans/:id - Get plan with versions
plans.get('/:id', authMiddleware, requireCapability(CAPABILITIES.PLAN_READ), async (c) => {
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Plan ID required' }, 400);
  }
  const plan = await getPlan(id);
  
  if (!plan) {
    return c.json({ error: 'Plan not found' }, 404);
  }
  
  return c.json({ data: plan });
});

// POST /api/v1/plans/:id/versions - Add new version to plan
plans.post('/:id/versions', authMiddleware, requireCapability(CAPABILITIES.PLAN_VERSION), async (c) => {
  const currentAdmin = c.get('admin');
  const planId = c.req.param('id');
  if (!planId) {
    return c.json({ error: 'Plan ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(addPlanVersionSchema, body);
  
  const plan = await getPlan(planId);
  if (!plan) {
    return c.json({ error: 'Plan not found' }, 404);
  }
  
  // Check if version already exists
  if (plan.versions.some(v => v.version === data.version)) {
    return c.json({ error: 'Version already exists' }, 409);
  }
  
  const version = {
    ...data,
    effectiveFrom: Timestamp.fromDate(new Date(data.effectiveFrom)),
    deprecatedAt: data.deprecatedAt ? Timestamp.fromDate(new Date(data.deprecatedAt)) : undefined,
    createdAt: Timestamp.now(),
    createdBy: currentAdmin.id
  };
  
  const beforeState = { ...plan };
  const updatedPlan = await addPlanVersion(planId, version);
  
  await logAudit(c, 'plan.version', 'plan', planId, beforeState, updatedPlan, { action: 'add_version', version: data.version });
  
  return c.json({ data: updatedPlan });
});

// PATCH /api/v1/plans/:id/versions/:version - Update/deprecate version
plans.patch('/:id/versions/:version', authMiddleware, requireCapability(CAPABILITIES.PLAN_VERSION), async (c) => {
  const currentAdmin = c.get('admin');
  const planId = c.req.param('id');
  if (!planId) {
    return c.json({ error: 'Plan ID required' }, 400);
  }
  const versionNumber = parseInt(c.req.param('version') || '0');
  if (!versionNumber) {
    return c.json({ error: 'Version number required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(updatePlanVersionSchema, body);
  
  const plan = await getPlan(planId);
  if (!plan) {
    return c.json({ error: 'Plan not found' }, 404);
  }
  
  const versionExists = plan.versions.some(v => v.version === versionNumber);
  if (!versionExists) {
    return c.json({ error: 'Version not found' }, 404);
  }
  
  const beforeState = { ...plan };
  const updatedPlan = await updatePlanVersion(planId, versionNumber, {
    ...data,
    deprecatedAt: data.deprecatedAt ? Timestamp.fromDate(new Date(data.deprecatedAt)) : undefined
  });
  
  await logAudit(c, 'plan.version', 'plan', planId, beforeState, updatedPlan, { 
    action: 'update_version', 
    version: versionNumber 
  });
  
  return c.json({ data: updatedPlan });
});

export default plans;