/**
 * Business Routes
 * Manage businesses
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES } from '@pos-admin/shared';
import type { Business, Account } from '@pos-admin/shared';
import {
  validateBody,
  validateQuery,
  validateParams,
  createBusinessSchema,
  updateBusinessSchema,
  transferBusinessSchema,
  BusinessListQuerySchema,
  idParamSchema,
} from '../utils/validation';
import { getFirestoreDoc, setFirestoreDoc, queryFirestore, beginTransaction, commitTransaction, rollbackTransaction, toFirestoreFields } from '../services/firestore';
import { NotFoundError, ConflictError } from '../utils/errors';
import { requireRecentAuth } from '../middleware/auth';

export const businessRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /businesses
 * List all businesses with optional status filter
 */
businessRoutes.get('/', requireCapability(CAPABILITIES.BUSINESS_READ), async (c) => {
  const query = validateQuery(BusinessListQuerySchema, c.req.query());
  
  // Build filters
  const filters = query.status ? [{ field: 'status', op: 'EQUAL' as const, value: query.status }] : undefined;
  
  // Query businesses
  const businesses = await queryFirestore<Business>(
    c.env,
    'businesses',
    filters,
    { field: 'createdAt', direction: 'DESCENDING' },
    query.pageSize + 1
  );
  
  // Check if there are more results
  const hasMore = businesses.length > query.pageSize;
  const items = hasMore ? businesses.slice(0, query.pageSize) : businesses;
  const nextCursor = hasMore ? items[items.length - 1].businessId : null;
  
  return c.json({
    businesses: items,
    nextCursor,
  });
});

/**
 * GET /businesses/:id
 * Get a single business
 */
businessRoutes.get('/:id', requireCapability(CAPABILITIES.BUSINESS_READ), async (c) => {
  const { id } = validateParams(idParamSchema, c.req.param());
  
  const business = await getFirestoreDoc<Business>(c.env, `businesses/${id}`);
  if (!business) {
    throw new NotFoundError('Business', id);
  }
  
  return c.json(business);
});

/**
 * POST /businesses
 * Create a new business
 */
businessRoutes.post('/', requireCapability(CAPABILITIES.BUSINESS_WRITE), async (c) => {
  const body = await validateBody(createBusinessSchema, await c.req.json());
  
  // Check if business already exists
  const existing = await getFirestoreDoc<Business>(c.env, `businesses/${body.businessId}`);
  if (existing) {
    throw new ConflictError('Business already exists');
  }
  
  // Get account and check business limit
  const account = await getFirestoreDoc<Account>(c.env, `accounts/${body.accountId}`);
  if (!account) {
    throw new NotFoundError('Account', body.accountId);
  }
  
  // Check if account is at business limit
  const businessLimit = account.businessLimitOverride || 1; // Default limit is 1
  if (account.businessCount >= businessLimit) {
    throw new ConflictError('Account has reached business limit', {
      currentCount: account.businessCount,
      limit: businessLimit,
    });
  }
  
  // Create business
  const business: Business = {
    businessId: body.businessId,
    accountId: body.accountId,
    name: body.name,
    ownerUid: body.ownerUid,
    ownerEmail: body.ownerEmail,
    memberUids: [],
    status: 'ACTIVE',
    trialUsed: false,
    version: 1,
    createdAt: new Date().toISOString(),
  };

  // Update account business count
  const updatedAccount: Account = {
    ...account,
    businessCount: account.businessCount + 1,
  };

  // Write both atomically via Firestore transaction
  const txId = await beginTransaction(c.env);
  try {
    await commitTransaction(c.env, txId, [
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/businesses/${body.businessId}`,
          fields: toFirestoreFields(business),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/accounts/${body.accountId}`,
          fields: toFirestoreFields(updatedAccount),
        },
      },
    ]);
  } catch (error) {
    await rollbackTransaction(c.env, txId);
    throw error;
  }

  // Audit log
  await logAudit(c, 'business.created', `businesses/${body.businessId}`, null, business);

  return c.json(business, 201);
});

/**
 * PATCH /businesses/:id
 * Update a business
 */
businessRoutes.patch('/:id', requireCapability(CAPABILITIES.BUSINESS_WRITE), async (c) => {
  const { id } = validateParams(idParamSchema, c.req.param());
  const body = await validateBody(updateBusinessSchema, await c.req.json());
  
  // Get existing business
  const business = await getFirestoreDoc<Business>(c.env, `businesses/${id}`);
  if (!business) {
    throw new NotFoundError('Business', id);
  }
  
  // Version check
  if (business.version !== body.version) {
    throw new ConflictError('Version conflict - business was modified by another user');
  }
  
  // Update business
  const before = { ...business };
  const updated: Business = {
    ...business,
    ...(body.name && { name: body.name }),
    ...(body.memberUids && { memberUids: body.memberUids }),
    ...(body.status && { status: body.status }),
    version: business.version + 1,
  };
  
  await setFirestoreDoc(c.env, `businesses/${id}`, updated);
  
  // Audit log
  await logAudit(c, 'business.updated', `businesses/${id}`, before, updated);
  
  return c.json(updated);
});

/**
 * POST /businesses/:id/transfer
 * Transfer business ownership
 */
businessRoutes.post('/:id/transfer', requireCapability(CAPABILITIES.BUSINESS_TRANSFER), requireRecentAuth, async (c) => {
  const { id } = validateParams(idParamSchema, c.req.param());
  const body = await validateBody(transferBusinessSchema, await c.req.json());
  
  // Get business
  const business = await getFirestoreDoc<Business>(c.env, `businesses/${id}`);
  if (!business) {
    throw new NotFoundError('Business', id);
  }
  
  // Get old and new accounts
  const oldAccount = await getFirestoreDoc<Account>(c.env, `accounts/${business.accountId}`);
  const newAccount = await getFirestoreDoc<Account>(c.env, `accounts/${body.newAccountId}`);
  
  if (!oldAccount) {
    throw new NotFoundError('Account', business.accountId);
  }
  if (!newAccount) {
    throw new NotFoundError('Account', body.newAccountId);
  }
  
  // Check new account business limit
  const businessLimit = newAccount.businessLimitOverride || 1;
  if (newAccount.businessCount >= businessLimit) {
    throw new ConflictError('New account has reached business limit', {
      currentCount: newAccount.businessCount,
      limit: businessLimit,
    });
  }
  
  // Update business
  const before = { ...business };
  const updatedBusiness: Business = {
    ...business,
    accountId: body.newAccountId,
    ownerUid: body.newOwnerUid,
    version: business.version + 1,
  };
  
  // Update accounts
  const updatedOldAccount: Account = {
    ...oldAccount,
    businessCount: oldAccount.businessCount - 1,
  };
  
  const updatedNewAccount: Account = {
    ...newAccount,
    businessCount: newAccount.businessCount + 1,
  };
  
  // Write all updates atomically via Firestore transaction
  const txId = await beginTransaction(c.env);
  try {
    await commitTransaction(c.env, txId, [
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/businesses/${id}`,
          fields: toFirestoreFields(updatedBusiness),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/accounts/${business.accountId}`,
          fields: toFirestoreFields(updatedOldAccount),
        },
      },
      {
        update: {
          name: `projects/${c.env.FIREBASE_PROJECT_ID}/databases/(default)/documents/accounts/${body.newAccountId}`,
          fields: toFirestoreFields(updatedNewAccount),
        },
      },
    ]);
  } catch (error) {
    await rollbackTransaction(c.env, txId);
    throw error;
  }

  // Audit log
  await logAudit(c, 'business.transferred', `businesses/${id}`, before, updatedBusiness);
  
  return c.json(updatedBusiness);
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
