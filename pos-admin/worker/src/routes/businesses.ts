import { Hono } from 'hono';
import { z } from 'zod';
import { authMiddleware } from '../middleware/auth';
import { requireCapability } from '../middleware/capabilities';
import { logAudit } from '../middleware/audit';
import { 
  createBusiness, getBusiness, listBusinesses, updateBusiness, getBusinessByOwnerEmail,
  createAccount, getAccountByBusinessId, updateAccount
} from '../services/firestore';
import { AuthVariables } from '../middleware/auth';
import { CAPABILITIES } from '../middleware/capabilities';
import { validate, createBusinessSchema, updateBusinessSchema, transferBusinessSchema, createAccountSchema, updateAccountSchema } from '../utils/validation';
import { Timestamp } from 'firebase-admin/firestore';
import { getFirebaseAuth } from '../services/firebase';

const businesses = new Hono<{ Variables: AuthVariables }>();

// GET /api/v1/businesses - List businesses
businesses.get('/', authMiddleware, requireCapability(CAPABILITIES.BIZ_LIST), async (c) => {
  const query = c.req.query();
  const limit = parseInt(query.limit || '20');
  const offset = parseInt(query.offset || '0');
  const status = query.status;
  
  const { businesses: businessList, total } = await listBusinesses({ limit, offset, status });
  
  return c.json({
    data: businessList,
    pagination: { limit, offset, total }
  });
});

// POST /api/v1/businesses - Create business
businesses.post('/', authMiddleware, requireCapability(CAPABILITIES.BIZ_CREATE), async (c) => {
  const currentAdmin = c.get('admin');
  const body = await c.req.json();
  const data = validate(createBusinessSchema, body);
  
  // Check if business already exists for this owner
  const existing = await getBusinessByOwnerEmail(data.ownerEmail);
  if (existing) {
    return c.json({ error: 'Business already exists for this owner email' }, 409);
  }
  
  // Create business
  const business = await createBusiness({
    name: data.name,
    ownerEmail: data.ownerEmail,
    accountId: data.accountId || '', // Will be filled after account creation
    status: 'active',
    createdBy: currentAdmin.id
  });
  
  // Create POS account (Firebase Auth user)
  const auth = getFirebaseAuth();
  const password = generateSecurePassword();
  
  let firebaseUid: string;
  try {
    const userRecord = await auth.createUser({
      email: data.ownerEmail,
      password,
      displayName: data.name,
      emailVerified: false
    });
    firebaseUid = userRecord.uid;
  } catch (error: any) {
    if (error.code === 'auth/email-already-exists') {
      // Try to get existing user
      const existingUser = await auth.getUserByEmail(data.ownerEmail);
      firebaseUid = existingUser.uid;
    } else {
      throw error;
    }
  }
  
  // Create account record
  const account = await createAccount({
    businessId: business.id,
    email: data.ownerEmail,
    firebaseUid,
    status: 'active',
    createdBy: currentAdmin.id
  });
  
  // Update business with account ID
  const updatedBusiness = await updateBusiness(business.id, { accountId: account.id });
  
  await logAudit(c, 'biz.create', 'business', business.id, undefined, updatedBusiness, {
    accountId: account.id,
    firebaseUid
  });
  
  return c.json({ 
    data: updatedBusiness, 
    account: { ...account, password } // Return password only once
  }, 201);
});

// GET /api/v1/businesses/:id - Get business details
businesses.get('/:id', authMiddleware, requireCapability(CAPABILITIES.BIZ_READ), async (c) => {
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const business = await getBusiness(id);
  
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  // Get associated account
  const account = await getAccountByBusinessId(id);
  
  return c.json({ data: { ...business, account } });
});

// PATCH /api/v1/businesses/:id - Update business
businesses.patch('/:id', authMiddleware, requireCapability(CAPABILITIES.BIZ_EDIT), async (c) => {
  const currentAdmin = c.get('admin');
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(updateBusinessSchema, body);
  
  const business = await getBusiness(id);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  const beforeState = { ...business };
  const updatedBusiness = await updateBusiness(id, data);
  
  await logAudit(c, 'biz.edit', 'business', id, beforeState, updatedBusiness);
  
  return c.json({ data: updatedBusiness });
});

// POST /api/v1/businesses/:id/transfer - Transfer ownership
businesses.post('/:id/transfer', authMiddleware, requireCapability(CAPABILITIES.BIZ_TRANSFER), async (c) => {
  const currentAdmin = c.get('admin');
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(transferBusinessSchema, body);
  
  const business = await getBusiness(id);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  // Check if new owner already has a business
  const existing = await getBusinessByOwnerEmail(data.newOwnerEmail);
  if (existing && existing.id !== id) {
    return c.json({ error: 'New owner already has a business' }, 409);
  }
  
  const beforeState = { ...business };
  
  // Update business owner
  const updatedBusiness = await updateBusiness(id, {
    ownerEmail: data.newOwnerEmail,
    status: 'transferred'
  });
  
  // Update account email
  const account = await getAccountByBusinessId(id);
  if (account) {
    await updateAccount(account.id, { email: data.newOwnerEmail });
    
    // Update Firebase Auth user email
    const auth = getFirebaseAuth();
    if (account.firebaseUid) {
      await auth.updateUser(account.firebaseUid, { email: data.newOwnerEmail });
    }
  }
  
  await logAudit(c, 'biz.transfer', 'business', id, beforeState, updatedBusiness, {
    newOwnerEmail: data.newOwnerEmail
  });
  
  return c.json({ data: updatedBusiness });
});

// POST /api/v1/businesses/:id/suspend - Suspend business
businesses.post('/:id/suspend', authMiddleware, requireCapability(CAPABILITIES.BIZ_SUSPEND), async (c) => {
  const currentAdmin = c.get('admin');
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json().catch(() => ({}));
  const reason = body.reason;
  
  const business = await getBusiness(id);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  const beforeState = { ...business };
  const updatedBusiness = await updateBusiness(id, { status: 'suspended' });
  
  // Disable associated account
  const account = await getAccountByBusinessId(id);
  if (account) {
    await updateAccount(account.id, { status: 'disabled' });
    if (account.firebaseUid) {
      const auth = getFirebaseAuth();
      await auth.updateUser(account.firebaseUid, { disabled: true });
    }
  }
  
  await logAudit(c, 'biz.suspend', 'business', id, beforeState, updatedBusiness, { reason });
  
  return c.json({ data: updatedBusiness });
});

// POST /api/v1/businesses/:id/resume - Resume business
businesses.post('/:id/resume', authMiddleware, requireCapability(CAPABILITIES.BIZ_RESUME), async (c) => {
  const currentAdmin = c.get('admin');
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  
  const business = await getBusiness(id);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  const beforeState = { ...business };
  const updatedBusiness = await updateBusiness(id, { status: 'active' });
  
  // Enable associated account
  const account = await getAccountByBusinessId(id);
  if (account) {
    await updateAccount(account.id, { status: 'active' });
    if (account.firebaseUid) {
      const auth = getFirebaseAuth();
      await auth.updateUser(account.firebaseUid, { disabled: false });
    }
  }
  
  await logAudit(c, 'biz.resume', 'business', id, beforeState, updatedBusiness);
  
  return c.json({ data: updatedBusiness });
});

// GET /api/v1/businesses/:id/account - Get account
businesses.get('/:id/account', authMiddleware, requireCapability(CAPABILITIES.ACCOUNT_READ), async (c) => {
  const id = c.req.param('id');
  if (!id) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const account = await getAccountByBusinessId(id);
  
  if (!account) {
    return c.json({ error: 'Account not found' }, 404);
  }
  
  return c.json({ data: account });
});

// POST /api/v1/businesses/:id/account - Create account (if not exists)
businesses.post('/:id/account', authMiddleware, requireCapability(CAPABILITIES.ACCOUNT_CREATE), async (c) => {
  const currentAdmin = c.get('admin');
  const businessId = c.req.param('id');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(createAccountSchema, body);
  
  if (data.businessId !== businessId) {
    return c.json({ error: 'Business ID mismatch' }, 400);
  }
  
  const existing = await getAccountByBusinessId(businessId);
  if (existing) {
    return c.json({ error: 'Account already exists for this business' }, 409);
  }
  
  const business = await getBusiness(businessId);
  if (!business) {
    return c.json({ error: 'Business not found' }, 404);
  }
  
  // Create Firebase Auth user
  const auth = getFirebaseAuth();
  const password = generateSecurePassword();
  const userRecord = await auth.createUser({
    email: data.email,
    password,
    displayName: business.name,
    emailVerified: false
  });
  
  const account = await createAccount({
    businessId,
    email: data.email,
    firebaseUid: userRecord.uid,
    status: 'active',
    createdBy: currentAdmin.id
  });
  
  await logAudit(c, 'account.create', 'account', account.id, undefined, account, { businessId });
  
  return c.json({ data: { ...account, password } }, 201);
});

// PATCH /api/v1/businesses/:id/account - Update account
businesses.patch('/:id/account', authMiddleware, requireCapability(CAPABILITIES.ACCOUNT_EDIT), async (c) => {
  const currentAdmin = c.get('admin');
  const businessId = c.req.param('id');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  const body = await c.req.json();
  const data = validate(updateAccountSchema, body);
  
  const account = await getAccountByBusinessId(businessId);
  if (!account) {
    return c.json({ error: 'Account not found' }, 404);
  }
  
  const beforeState = { ...account };
  const updatedAccount = await updateAccount(account.id, data);
  
  // Update Firebase Auth if email changed
  if (data.email && data.email !== account.email && account.firebaseUid) {
    const auth = getFirebaseAuth();
    await auth.updateUser(account.firebaseUid, { email: data.email });
  }
  
  await logAudit(c, 'account.edit', 'account', account.id, beforeState, updatedAccount);
  
  return c.json({ data: updatedAccount });
});

// POST /api/v1/businesses/:id/account/disable - Disable account
businesses.post('/:id/account/disable', authMiddleware, requireCapability(CAPABILITIES.ACCOUNT_DISABLE), async (c) => {
  const currentAdmin = c.get('admin');
  const businessId = c.req.param('id');
  if (!businessId) {
    return c.json({ error: 'Business ID required' }, 400);
  }
  
  const account = await getAccountByBusinessId(businessId);
  if (!account) {
    return c.json({ error: 'Account not found' }, 404);
  }
  
  const beforeState = { ...account };
  const updatedAccount = await updateAccount(account.id, { status: 'disabled' });
  
  if (account.firebaseUid) {
    const auth = getFirebaseAuth();
    await auth.updateUser(account.firebaseUid, { disabled: true });
  }
  
  await logAudit(c, 'account.disable', 'account', account.id, beforeState, updatedAccount);
  
  return c.json({ data: updatedAccount });
});

function generateSecurePassword(length: number = 16): string {
  const charset = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*';
  const array = new Uint8Array(length);
  crypto.getRandomValues(array);
  return Array.from(array, byte => charset[byte % charset.length]).join('');
}

export default businesses;