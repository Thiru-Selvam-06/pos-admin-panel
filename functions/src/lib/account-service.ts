import { 
  AccountDoc, 
  CreateAccountPayload, 
  UpdateAccountPayload 
} from '../types';
import { writeAuditLog } from './audit-service';
import { FieldValue, Timestamp } from 'firebase-admin/firestore';
import { checkMemberCapacity } from './member-capacity';
import { db, auth } from './firebase-admin';
import { updatePosLogin } from './pos-login-service';

/**
 * Get account for a business
 */
export async function getAccount(businessId: string): Promise<AccountDoc | null> {
  const snapshot = await db.collection('accounts')
    .where('businessId', '==', businessId)
    .limit(1)
    .get();

  if (snapshot.empty) {
    return null;
  }

  const doc = snapshot.docs[0];
  return {
    id: doc.id,
    ...doc.data()
  } as AccountDoc;
}

/**
 * Create POS account for a business
 * Creates both Firestore document AND Firebase Auth user
 */
export async function createAccount(
  businessId: string,
  payload: CreateAccountPayload,
  adminUid: string,
  adminEmail: string
): Promise<AccountDoc> {
  const { email, password } = payload;

  // Validate
  if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    throw new Error('Valid email is required');
  }

  if (!password || password.length < 6) {
    throw new Error('Password must be at least 6 characters');
  }

  // Check if business exists
  const businessDoc = await db.collection('businesses').doc(businessId).get();
  if (!businessDoc.exists) {
    throw new Error('Business not found');
  }

  const businessData = businessDoc.data();
  if (businessData?.accountId) {
    throw new Error('Business already has an account');
  }

  // Check if email already exists in Auth
  try {
    await auth.getUserByEmail(email);
    throw new Error('Email already in use');
  } catch (error: any) {
    if (error.code !== 'auth/user-not-found') {
      throw error;
    }
    // Email not found - good, we can create
  }

  // Create Firebase Auth user
  const authUser = await auth.createUser({
    email,
    password,
    emailVerified: false,
  });

  const accountRef = db.collection('accounts').doc();
  const now = new Date().toISOString();

  const account: AccountDoc = {
    id: accountRef.id,
    businessId,
    email,
    firebaseUid: authUser.uid,
    status: 'ACTIVE',
    createdAt: now,
    updatedAt: now,
    createdBy: adminUid,
  };

  const businessRef = businessDoc.ref;
  try {
    await db.runTransaction(async tx => {
      const current = await tx.get(businessRef);
      if (!current.exists) throw new Error('Business not found');
      if (current.get('accountId')) throw new Error('Business already has an account');
      await checkMemberCapacity(tx, businessRef);

      const role = current.get('ownerUserId') || current.get('ownerUid') ? 'MANAGER' : 'OWNER';
      const displayName = current.get('displayName') || current.get('name') || businessId;
      const outlets = role === 'OWNER' ? await tx.get(businessRef.collection('outlets')) : null;
      const ownerFields: Record<string, unknown> = {};
      if (outlets) {
        const primary = outlets.docs.find(outlet => outlet.get('status') === 'ACTIVE')?.ref;
        const outlet = primary || businessRef.collection('outlets').doc();
        Object.assign(ownerFields, {
          businessId, displayName, primaryOutletId: outlet.id, ownerUid: authUser.uid,
          ownerUserId: authUser.uid, ownerEmail: email, businessEmail: email,
          currencyCode: current.get('currencyCode') || 'INR', countryCode: current.get('countryCode') || 'IN',
          planTier: current.get('planTier') || 'FREE',
        });
        const createdAt = current.get('createdAt');
        if (typeof createdAt === 'string' && Number.isFinite(Date.parse(createdAt))) {
          ownerFields.createdAt = Timestamp.fromMillis(Date.parse(createdAt));
        }
        if (!primary) {
          tx.set(outlet, {
            businessId, outletId: outlet.id, ownerUserId: authUser.uid, authorizedMemberUids: [authUser.uid],
            status: 'ACTIVE', name: 'Main Outlet', code: 'MAIN', timezone: 'Asia/Kolkata',
            createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
          });
        }
        for (const existing of outlets.docs) {
          tx.update(existing.ref, {
            ownerUserId: authUser.uid, authorizedMemberUids: FieldValue.arrayUnion(authUser.uid),
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
      }
      const member = { businessId, userId: authUser.uid, role, status: 'ACTIVE',
        createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() };
      tx.set(accountRef, account);
      tx.set(businessRef.collection('members').doc(authUser.uid), {
        ...member, outletScope: 'ALL_OUTLETS', assignedOutletIds: [],
        invitedByUserId: current.get('ownerUserId') || current.get('ownerUid') || authUser.uid,
      });
      tx.set(db.collection('users').doc(authUser.uid).collection('businessMemberships').doc(businessId), {
        ...member, businessDisplayName: displayName,
      });
      tx.update(businessRef, {
        accountId: account.id, ...ownerFields, updatedAt: FieldValue.serverTimestamp(),
      });
    });
  } catch (error) {
    // A failed link must not leave an orphan login that prevents a retry.
    if (!(await accountRef.get()).exists) await auth.deleteUser(authUser.uid);
    throw error;
  }

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'account.create',
    resourceType: 'account',
    resourceId: account.id,
    after: account,
    metadata: {
      businessId,
      firebaseUid: authUser.uid,
    },
  });

  return account;
}

/**
 * Update account
 */
export async function updateAccount(
  accountId: string,
  payload: UpdateAccountPayload,
  adminUid: string,
  adminEmail: string
): Promise<AccountDoc> {
  const accountRef = db.collection('accounts').doc(accountId);
  const doc = await accountRef.get();

  if (!doc.exists) {
    throw new Error('Account not found');
  }

  const before = doc.data() as AccountDoc;

  // Validate
  if (payload.email !== undefined) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(payload.email)) {
      throw new Error('Valid email is required');
    }

    // Update Firebase Auth user email
    if (before.firebaseUid) {
      await auth.updateUser(before.firebaseUid, {
        email: payload.email,
      });
    }
  }

  const updates: Partial<AccountDoc> = {
    ...(payload.email !== undefined && { email: payload.email }),
    updatedAt: new Date().toISOString(),
  };

  await accountRef.update(updates);

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'account.update',
    resourceType: 'account',
    resourceId: accountId,
    before,
    after,
  });

  return after as AccountDoc;
}

/**
 * Disable account
 * Disables both Firestore document AND Firebase Auth user
 */
export async function disableAccount(
  accountId: string,
  adminUid: string,
  adminEmail: string
): Promise<AccountDoc> {
  const accountRef = db.collection('accounts').doc(accountId);
  const doc = await accountRef.get();

  if (!doc.exists) {
    throw new Error('Account not found');
  }

  const before = doc.data() as AccountDoc;

  if (before.status === 'DISABLED') {
    throw new Error('Account is already disabled');
  }

  // Disable Firebase Auth user
  if (before.firebaseUid) {
    await updatePosLogin(before.firebaseUid, 'block');
  }

  const updates = {
    status: 'DISABLED' as const,
    updatedAt: new Date().toISOString(),
  };

  await accountRef.update(updates);

  const after = { ...before, ...updates };

  // Write audit log
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'account.disable',
    resourceType: 'account',
    resourceId: accountId,
    before,
    after,
  });

  return after as AccountDoc;
}

/**
 * Re-enable a previously disabled POS account in both Firestore and Firebase Auth
 */
export async function enableAccount(
  accountId: string,
  adminUid: string,
  adminEmail: string,
): Promise<AccountDoc> {
  const accountRef = db.collection('accounts').doc(accountId);
  const doc = await accountRef.get();

  if (!doc.exists) {
    throw new Error('Account not found');
  }

  const before = doc.data() as AccountDoc;
  if (before.status === 'ACTIVE') {
    throw new Error('Account is already active');
  }

  if (before.firebaseUid) {
    await updatePosLogin(before.firebaseUid, 'unblock');
  }

  const updates = {
    status: 'ACTIVE' as const,
    updatedAt: new Date().toISOString(),
  };
  await accountRef.update(updates);
  const after = { ...before, ...updates };

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'account.enable',
    resourceType: 'account',
    resourceId: accountId,
    before,
    after,
  });

  return after as AccountDoc;
}

/**
 * Generate a Firebase Auth password-reset link for the business's POS account email
 */
export async function generateAccountPasswordReset(
  accountId: string,
  adminUid: string,
  adminEmail: string,
): Promise<{ email: string; resetLink: string }> {
  const doc = await db.collection('accounts').doc(accountId).get();
  if (!doc.exists) {
    throw new Error('Account not found');
  }

  const account = doc.data() as AccountDoc;
  if (!account.email) {
    throw new Error('Account has no email address');
  }

  const resetLink = await auth.generatePasswordResetLink(account.email);

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'account.reset_password',
    resourceType: 'account',
    resourceId: accountId,
    metadata: { businessId: account.businessId, email: account.email },
  });

  return { email: account.email, resetLink };
}
