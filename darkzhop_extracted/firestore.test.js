/**
 * Mark OS — Phase 1C Comprehensive Firestore Security Rules Verification Suite
 *
 * Covers all 14 required zero-trust security domains against the local Firestore emulator
 * using strictly synthetic test data (never touches live Firebase or merchant Room data):
 *   1. Unauthenticated access denial
 *   2. Cross-business access denial
 *   3. Unauthorized outlet access denial
 *   4. Revoked member get AND list denial (even with stale authorizedMemberUids)
 *   5. Stale / tampered authorizedMemberUids denial
 *   6. Role escalation denial & scope invariants
 *   7. Unauthorized entity writes (OWNER / MANAGER / CASHIER / ACCOUNTANT matrix)
 *   8. Valid owner atomic business bootstrap (4-document WriteBatch)
 *   9. Partial or invalid bootstrap rejection
 *  10. Suspended & archived business (and inactive outlet) write restrictions
 *  11. Invalid revision handling (create != 1, stale, skip, cross-device conflict, safe idempotent retry)
 *  12. Unauthorized field modification (shadow fields, immutables, future/backdated timestamps, schema downgrade)
 *  13. Appropriate deletion restrictions (zero permanent deletion, financial non-soft-delete)
 *  14. Valid authorized operations & atomic staff revocation flow
 *
 * Run against local emulator:
 *   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
 */
const { describe, it, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

// Pure compat shims backed exclusively by @firebase/rules-unit-testing's Firestore instance
const doc = (db, ...segments) => db.doc(segments.join('/'));
const collection = (db, ...segments) => db.collection(segments.join('/'));
const getDoc = (ref) => ref.get();
const getDocs = (q) => q.get();
const setDoc = (ref, data) => ref.set(data);
const updateDoc = (ref, data) => ref.update(data);
const deleteDoc = (ref) => ref.delete();
const writeBatch = (db) => db.batch();
const where = (field, op, value) => ({ type: 'where', field, op, value });
const orderBy = (field, direction) => ({ type: 'orderBy', field, direction });
const query = (col, ...constraints) =>
  constraints.reduce((acc, c) => {
    if (c.type === 'where') return acc.where(c.field, c.op, c.value);
    if (c.type === 'orderBy') return c.direction ? acc.orderBy(c.field, c.direction) : acc.orderBy(c.field);
    return acc;
  }, col);
const serverTimestamp = () => new Date(Date.now() - 1000);
const Timestamp = { fromMillis: (ms) => new Date(ms) };

const PROJECT_ID = 'demo-markos-phase1c-security';
const RULES = fs.readFileSync('firestore.rules', 'utf8');

const OWNER_UID = 'user_owner_alpha';
const MANAGER_UID = 'user_manager_beta';
const CASHIER_UID = 'user_cashier_gamma';
const ACCOUNTANT_UID = 'user_accountant_delta';
const REVOKED_UID = 'user_revoked_epsilon';
const OUTSIDER_UID = 'user_outsider_omega';

const BIZ_1 = 'biz_markos_primary';
const BIZ_2 = 'biz_other_tenant';
const OUTLET_1 = 'outlet_chennai_main';
const OUTLET_2 = 'outlet_bengaluru_branch';

const PAST_TS = Timestamp.fromMillis(Date.now() - 60_000);
const OLDER_TS = Timestamp.fromMillis(Date.now() - 120_000);
const FUTURE_TS = Timestamp.fromMillis(Date.now() + 86_400_000);

let testEnv;

function dbFor(uid, tokenClaims) {
  if (!uid) return testEnv.unauthenticatedContext().firestore();
  return tokenClaims
    ? testEnv.authenticatedContext(uid, tokenClaims).firestore()
    : testEnv.authenticatedContext(uid).firestore();
}

function makeBusinessDoc(overrides = {}) {
  return {
    businessId: BIZ_1,
    ownerUserId: OWNER_UID,
    displayName: 'Mark OS Synthetic Retail',
    legalName: 'Mark OS Synthetic Retail Pvt Ltd',
    gstin: '33ABCDE1234F1Z5',
    currencyCode: 'INR',
    countryCode: 'IN',
    status: 'ACTIVE',
    planTier: 'FREE',
    createdAt: PAST_TS,
    updatedAt: PAST_TS,
    ...overrides,
  };
}

function makeMemberDoc(userId, overrides = {}) {
  return {
    businessId: BIZ_1,
    userId,
    role: 'CASHIER',
    outletScope: 'ASSIGNED_OUTLETS',
    assignedOutletIds: [OUTLET_1],
    status: 'ACTIVE',
    invitedByUserId: OWNER_UID,
    createdAt: PAST_TS,
    updatedAt: PAST_TS,
    ...overrides,
  };
}

function makeMembershipIndexDoc(userId, overrides = {}) {
  return {
    userId,
    businessId: BIZ_1,
    businessDisplayName: 'Mark OS Synthetic Retail',
    role: 'OWNER',
    status: 'ACTIVE',
    createdAt: PAST_TS,
    updatedAt: PAST_TS,
    ...overrides,
  };
}

function makeOutletDoc(outletId, overrides = {}) {
  return {
    businessId: BIZ_1,
    outletId,
    ownerUserId: OWNER_UID,
    authorizedMemberUids: [OWNER_UID, MANAGER_UID, CASHIER_UID, ACCOUNTANT_UID, REVOKED_UID],
    name: outletId === OUTLET_1 ? 'Chennai Main Outlet' : 'Bengaluru Branch',
    code: outletId === OUTLET_1 ? 'CHN-01' : 'BLR-02',
    stateCode: outletId === OUTLET_1 ? '33' : '29',
    timezone: 'Asia/Kolkata',
    status: 'ACTIVE',
    createdAt: PAST_TS,
    updatedAt: PAST_TS,
    ...overrides,
  };
}

function makeRecordDoc(outletId, overrides = {}) {
  return {
    businessId: BIZ_1,
    outletId,
    ownerUserId: OWNER_UID,
    authorizedMemberUids: [OWNER_UID, MANAGER_UID, CASHIER_UID, ACCOUNTANT_UID, REVOKED_UID],
    entityType: 'PRODUCT',
    localRecordKey: 'prod_local_101',
    schemaVersion: 1,
    revision: 1,
    deletedFlag: false,
    updatedByUserId: OWNER_UID,
    deviceId: 'pos_device_01',
    createdAt: PAST_TS,
    updatedAt: PAST_TS,
    ...overrides,
  };
}

function makeCheckpointDoc(outletId, deviceId, overrides = {}) {
  return {
    businessId: BIZ_1,
    outletId,
    ownerUserId: OWNER_UID,
    authorizedMemberUids: [OWNER_UID, MANAGER_UID, CASHIER_UID, ACCOUNTANT_UID, REVOKED_UID],
    deviceId,
    lastActorUserId: OWNER_UID,
    lastSyncedRevision: 10,
    appVersion: '1.0.0-debug',
    createdAt: PAST_TS,
    updatedAt: PAST_TS,
    ...overrides,
  };
}

/**
 * Seeds a realistic multi-outlet, multi-role synthetic tenant with an intentionally STALE
 * revoked UID present in outlet/record/checkpoint authorizedMemberUids arrays to prove
 * zero-trust authoritative revocation enforcement.
 */
async function seedStandardTenant(options = {}) {
  const bizStatus = options.businessStatus || 'ACTIVE';
  const outlet1Status = options.outlet1Status || 'ACTIVE';
  const outlet2AuthUids = options.outlet2AuthUids || [
    OWNER_UID,
    MANAGER_UID,
    ACCOUNTANT_UID,
    // Intentionally stale cashier & revoked UIDs to prove rules NEVER trust stale arrays!
    CASHIER_UID,
    REVOKED_UID,
  ];

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();

    // Primary tenant business + 5 members (Owner, Manager, Cashier[outlet-1 only], Accountant[all], Revoked)
    await setDoc(doc(adminDb, 'businesses', BIZ_1), makeBusinessDoc({ status: bizStatus }));
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'members', OWNER_UID),
      makeMemberDoc(OWNER_UID, { role: 'OWNER', outletScope: 'ALL_OUTLETS', assignedOutletIds: [] })
    );
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'members', MANAGER_UID),
      makeMemberDoc(MANAGER_UID, { role: 'MANAGER', outletScope: 'ALL_OUTLETS', assignedOutletIds: [] })
    );
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'members', CASHIER_UID),
      makeMemberDoc(CASHIER_UID, { role: 'CASHIER', outletScope: 'ASSIGNED_OUTLETS', assignedOutletIds: [OUTLET_1] })
    );
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'members', ACCOUNTANT_UID),
      makeMemberDoc(ACCOUNTANT_UID, { role: 'ACCOUNTANT', outletScope: 'ALL_OUTLETS', assignedOutletIds: [] })
    );
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'members', REVOKED_UID),
      makeMemberDoc(REVOKED_UID, {
        role: 'CASHIER',
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        status: 'REVOKED',
      })
    );

    // User membership indexes
    await setDoc(doc(adminDb, 'users', OWNER_UID, 'businessMemberships', BIZ_1), makeMembershipIndexDoc(OWNER_UID, { role: 'OWNER' }));
    await setDoc(doc(adminDb, 'users', CASHIER_UID, 'businessMemberships', BIZ_1), makeMembershipIndexDoc(CASHIER_UID, { role: 'CASHIER' }));

    // Outlets 1 & 2
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1), makeOutletDoc(OUTLET_1, { status: outlet1Status }));
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_2),
      makeOutletDoc(OUTLET_2, { authorizedMemberUids: outlet2AuthUids })
    );

    // Seed records across entity types in OUTLET_1
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), makeRecordDoc(OUTLET_1, { entityType: 'PRODUCT', localRecordKey: 'prod_1' }));
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1'), makeRecordDoc(OUTLET_1, { entityType: 'SALE', localRecordKey: 'sale_1', updatedByUserId: CASHIER_UID, deviceId: 'pos_cashier_1' }));
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_cust_1'), makeRecordDoc(OUTLET_1, { entityType: 'CUSTOMER', localRecordKey: 'cust_1', updatedByUserId: CASHIER_UID, deviceId: 'pos_cashier_1' }));
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_1'), makeRecordDoc(OUTLET_1, { entityType: 'EXPENSE', localRecordKey: 'exp_1' }));
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_pur_1'), makeRecordDoc(OUTLET_1, { entityType: 'PURCHASE', localRecordKey: 'pur_1' }));
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_staff_1'), makeRecordDoc(OUTLET_1, { entityType: 'STAFF', localRecordKey: 'staff_1' }));
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_settings_1'), makeRecordDoc(OUTLET_1, { entityType: 'SETTINGS', localRecordKey: 'settings_1' }));

    // Seed record in OUTLET_2 (with stale CASHIER_UID & REVOKED_UID in authorizedMemberUids)
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'records', 'rec_o2_sale_1'),
      makeRecordDoc(OUTLET_2, { entityType: 'SALE', localRecordKey: 'o2_sale_1', authorizedMemberUids: outlet2AuthUids })
    );

    // Seed sync checkpoints in OUTLET_1 & OUTLET_2
    await setDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01'), makeCheckpointDoc(OUTLET_1, 'pos_device_01'));
    await setDoc(
      doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'syncCheckpoints', 'pos_device_02'),
      makeCheckpointDoc(OUTLET_2, 'pos_device_02', { authorizedMemberUids: outlet2AuthUids })
    );

    // Seed second isolated business owned by OUTSIDER_UID
    await setDoc(doc(adminDb, 'businesses', BIZ_2), makeBusinessDoc({ businessId: BIZ_2, ownerUserId: OUTSIDER_UID, displayName: 'Other Tenant' }));
    await setDoc(
      doc(adminDb, 'businesses', BIZ_2, 'members', OUTSIDER_UID),
      makeMemberDoc(OUTSIDER_UID, { businessId: BIZ_2, role: 'OWNER', outletScope: 'ALL_OUTLETS', assignedOutletIds: [], invitedByUserId: OUTSIDER_UID })
    );
  });
}

describe('Mark OS Phase 1C — Hardened Firestore Security Rules Suite', () => {
  before(async () => {
    const [host, portStr] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085').split(':');
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host,
        port: Number(portStr),
        rules: RULES,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  // ---------------------------------------------------------------------------
  // 1. UNAUTHENTICATED ACCESS DENIAL
  // ---------------------------------------------------------------------------
  describe('1. Unauthenticated access denial', () => {
    it('denies all reads, queries, and writes across every collection when unauthenticated', async () => {
      await seedStandardTenant();
      const unauth = dbFor(null);

      await assertFails(getDoc(doc(unauth, 'users', OWNER_UID)));
      await assertFails(getDocs(collection(unauth, 'users')));
      await assertFails(getDoc(doc(unauth, 'users', OWNER_UID, 'private', 'contact')));
      await assertFails(getDoc(doc(unauth, 'businesses', BIZ_1)));
      await assertFails(getDocs(collection(unauth, 'businesses')));
      await assertFails(getDoc(doc(unauth, 'businesses', BIZ_1, 'members', OWNER_UID)));
      await assertFails(getDoc(doc(unauth, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertFails(getDocs(collection(unauth, 'businesses', BIZ_1, 'outlets')));
      await assertFails(getDoc(doc(unauth, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1')));
      await assertFails(getDocs(collection(unauth, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
      await assertFails(getDoc(doc(unauth, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01')));
      await assertFails(setDoc(doc(unauth, 'businesses', 'biz_unauth'), makeBusinessDoc({ businessId: 'biz_unauth' })));
    });
  });

  // ---------------------------------------------------------------------------
  // 2. CROSS-BUSINESS ACCESS DENIAL
  // ---------------------------------------------------------------------------
  describe('2. Cross-business tenant isolation', () => {
    it('blocks an authenticated owner of another business from reading, listing, or writing tenant BIZ_1', async () => {
      await seedStandardTenant();
      const outsider = dbFor(OUTSIDER_UID);

      await assertFails(getDoc(doc(outsider, 'businesses', BIZ_1)));
      await assertFails(getDocs(query(collection(outsider, 'businesses'), where('ownerUserId', '==', OWNER_UID))));
      await assertFails(getDoc(doc(outsider, 'businesses', BIZ_1, 'members', OWNER_UID)));
      await assertFails(getDocs(collection(outsider, 'businesses', BIZ_1, 'members')));
      await assertFails(getDoc(doc(outsider, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertFails(getDocs(collection(outsider, 'businesses', BIZ_1, 'outlets')));
      await assertFails(getDoc(doc(outsider, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1')));
      await assertFails(getDocs(collection(outsider, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
      await assertFails(getDoc(doc(outsider, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01')));
      await assertFails(
        setDoc(
          doc(outsider, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_evil'),
          makeRecordDoc(OUTLET_1, { updatedByUserId: OUTSIDER_UID, createdAt: serverTimestamp(), updatedAt: serverTimestamp() })
        )
      );
      // Cannot fabricate membership index pointing to another tenant
      await assertFails(
        setDoc(
          doc(outsider, 'users', OUTSIDER_UID, 'businessMemberships', BIZ_1),
          makeMembershipIndexDoc(OUTSIDER_UID, { role: 'OWNER', createdAt: serverTimestamp(), updatedAt: serverTimestamp() })
        )
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 3. UNAUTHORIZED OUTLET ACCESS DENIAL
  // ---------------------------------------------------------------------------
  describe('3. Outlet-level isolation (ALL_OUTLETS vs ASSIGNED_OUTLETS)', () => {
    it('allows ASSIGNED_OUTLETS cashier on OUTLET_1 and strictly blocks OUTLET_2 even with stale authorizedMemberUids', async () => {
      await seedStandardTenant();
      const cashier = dbFor(CASHIER_UID);

      // Allowed on assigned OUTLET_1
      await assertSucceeds(getDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertSucceeds(
        getDocs(query(collection(cashier, 'businesses', BIZ_1, 'outlets'), where('outletId', 'in', [OUTLET_1])))
      );
      await assertSucceeds(getDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1')));
      await assertSucceeds(getDocs(collection(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
      await assertSucceeds(getDocs(collection(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints')));

      // Denied on unassigned OUTLET_2 (even though OUTLET_2 has stale CASHIER_UID in authorizedMemberUids!)
      await assertFails(getDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_2)));
      await assertFails(getDocs(collection(cashier, 'businesses', BIZ_1, 'outlets')));
      await assertFails(
        getDocs(query(collection(cashier, 'businesses', BIZ_1, 'outlets'), where('outletId', 'in', [OUTLET_1, OUTLET_2])))
      );
      await assertFails(
        getDocs(query(collection(cashier, 'businesses', BIZ_1, 'outlets'), where('authorizedMemberUids', 'array-contains', CASHIER_UID)))
      );
      await assertFails(getDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'records', 'rec_o2_sale_1')));
      await assertFails(getDocs(collection(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'records')));
      await assertFails(getDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'syncCheckpoints', 'pos_device_02')));
      await assertFails(getDocs(collection(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'syncCheckpoints')));
    });

    it('allows ALL_OUTLETS manager and accountant across both OUTLET_1 and OUTLET_2', async () => {
      await seedStandardTenant();
      const manager = dbFor(MANAGER_UID);
      const accountant = dbFor(ACCOUNTANT_UID);

      await assertSucceeds(getDocs(collection(manager, 'businesses', BIZ_1, 'outlets')));
      await assertSucceeds(getDocs(collection(manager, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'records')));
      await assertSucceeds(getDocs(collection(accountant, 'businesses', BIZ_1, 'outlets')));
      await assertSucceeds(getDocs(collection(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_2, 'records')));
    });
  });

  // ---------------------------------------------------------------------------
  // 4. REVOKED MEMBER GET AND LIST DENIAL
  // ---------------------------------------------------------------------------
  describe('4. Immediate revocation enforcement (get AND list)', () => {
    it('denies revoked member on get AND list across business, outlets, records, and checkpoints even while authorizedMemberUids is stale', async () => {
      await seedStandardTenant();
      const revoked = dbFor(REVOKED_UID);

      // Revoked member CAN still inspect own membership doc to detect REVOKED status
      await assertSucceeds(getDoc(doc(revoked, 'businesses', BIZ_1, 'members', REVOKED_UID)));

      // Denied everywhere else — including list queries filtering on stale authorizedMemberUids!
      await assertFails(getDoc(doc(revoked, 'businesses', BIZ_1)));
      await assertFails(getDocs(collection(revoked, 'businesses', BIZ_1, 'members')));
      await assertFails(getDocs(query(collection(revoked, 'businesses', BIZ_1, 'members'), where('userId', '==', REVOKED_UID))));
      await assertFails(getDoc(doc(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertFails(getDocs(collection(revoked, 'businesses', BIZ_1, 'outlets')));
      await assertFails(getDocs(query(collection(revoked, 'businesses', BIZ_1, 'outlets'), where('outletId', '==', OUTLET_1))));
      await assertFails(
        getDocs(query(collection(revoked, 'businesses', BIZ_1, 'outlets'), where('authorizedMemberUids', 'array-contains', REVOKED_UID)))
      );
      await assertFails(getDoc(doc(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1')));
      await assertFails(getDocs(collection(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
      await assertFails(
        getDocs(
          query(
            collection(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records'),
            where('authorizedMemberUids', 'array-contains', REVOKED_UID)
          )
        )
      );
      await assertFails(getDoc(doc(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01')));
      await assertFails(getDocs(collection(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints')));
      await assertFails(
        getDocs(
          query(
            collection(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints'),
            where('authorizedMemberUids', 'array-contains', REVOKED_UID)
          )
        )
      );
      await assertFails(
        setDoc(
          doc(revoked, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_revoked_write'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SALE',
            updatedByUserId: REVOKED_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 5. STALE / TAMPERED authorizedMemberUids DENIAL
  // ---------------------------------------------------------------------------
  describe('5. Stale and tampered authorizedMemberUids protection', () => {
    it('rejects record/checkpoint creation or update with mismatched or tampered authorizedMemberUids', async () => {
      await seedStandardTenant();
      const cashier = dbFor(CASHIER_UID);
      const manager = dbFor(MANAGER_UID);
      const owner = dbFor(OWNER_UID);

      // Cashier cannot inject outsider or omit outlet members on record create
      await assertFails(
        setDoc(
          doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_tampered_uids'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SALE',
            updatedByUserId: CASHIER_UID,
            authorizedMemberUids: [OWNER_UID, CASHIER_UID, OUTSIDER_UID],
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Cashier cannot create checkpoint with stale/mismatched authorizedMemberUids
      await assertFails(
        setDoc(
          doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_tampered'),
          makeCheckpointDoc(OUTLET_1, 'pos_tampered', {
            lastActorUserId: CASHIER_UID,
            authorizedMemberUids: [OWNER_UID, OUTSIDER_UID],
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Manager cannot alter authorizedMemberUids on existing record
      await assertFails(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          authorizedMemberUids: [OWNER_UID, MANAGER_UID],
          revision: 2,
          updatedByUserId: MANAGER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Owner cannot set record authorizedMemberUids to a list that does NOT match parent outlet
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          authorizedMemberUids: [OWNER_UID, OUTSIDER_UID],
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Owner CAN resync record authorizedMemberUids AFTER updating parent outlet's authorizedMemberUids
      const cleanUids = [OWNER_UID, MANAGER_UID, CASHIER_UID, ACCOUNTANT_UID];
      await assertSucceeds(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1), {
          authorizedMemberUids: cleanUids,
          updatedAt: serverTimestamp(),
        })
      );
      await assertSucceeds(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          authorizedMemberUids: cleanUids,
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 6. ROLE ESCALATION DENIAL & SCOPE INVARIANTS
  // ---------------------------------------------------------------------------
  describe('6. Role escalation denial and membership invariants', () => {
    it('prevents privilege escalation, plan tampering, ownership changes, and invalid scope states', async () => {
      await seedStandardTenant();
      const cashier = dbFor(CASHIER_UID);
      const manager = dbFor(MANAGER_UID);
      const owner = dbFor(OWNER_UID);

      // Cashier & Manager cannot self-promote or edit members
      await assertFails(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'members', CASHIER_UID), {
          role: 'OWNER',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'members', CASHIER_UID), {
          role: 'MANAGER',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        setDoc(
          doc(manager, 'businesses', BIZ_1, 'members', 'user_new_staff'),
          makeMemberDoc('user_new_staff', { invitedByUserId: MANAGER_UID, createdAt: serverTimestamp(), updatedAt: serverTimestamp() })
        )
      );

      // Owner cannot promote staff to OWNER or create a second OWNER
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'members', MANAGER_UID), {
          role: 'OWNER',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        setDoc(
          doc(owner, 'businesses', BIZ_1, 'members', 'user_second_owner'),
          makeMemberDoc('user_second_owner', {
            role: 'OWNER',
            outletScope: 'ALL_OUTLETS',
            assignedOutletIds: [],
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Owner cannot self-upgrade planTier or reassign ownerUserId
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1), {
          planTier: 'PRO',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1), {
          ownerUserId: MANAGER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Scope invariants: ASSIGNED_OUTLETS cannot be empty; ALL_OUTLETS must have empty assignedOutletIds
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'members', CASHIER_UID), {
          outletScope: 'ASSIGNED_OUTLETS',
          assignedOutletIds: [],
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'members', MANAGER_UID), {
          outletScope: 'ALL_OUTLETS',
          assignedOutletIds: [OUTLET_1],
          updatedAt: serverTimestamp(),
        })
      );

      // Cashier cannot forge OWNER role inside own /users/{uid}/businessMemberships/{biz}
      await assertFails(
        updateDoc(doc(cashier, 'users', CASHIER_UID, 'businessMemberships', BIZ_1), {
          role: 'OWNER',
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 7. UNAUTHORIZED ENTITY WRITES (STRICT RBAC MATRIX)
  // ---------------------------------------------------------------------------
  describe('7. Strict role-by-entity permission matrix', () => {
    it('enforces CASHIER least privilege (SALE & CUSTOMER create only; CUSTOMER update only)', async () => {
      await seedStandardTenant();
      const cashier = dbFor(CASHIER_UID);

      // Allowed creates: SALE and CUSTOMER
      await assertSucceeds(
        setDoc(
          doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_new_sale'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SALE',
            localRecordKey: 'sale_new',
            updatedByUserId: CASHIER_UID,
            deviceId: 'pos_cashier_1',
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertSucceeds(
        setDoc(
          doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_new_cust'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'CUSTOMER',
            localRecordKey: 'cust_new',
            updatedByUserId: CASHIER_UID,
            deviceId: 'pos_cashier_1',
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Denied creates: PRODUCT, EXPENSE, PURCHASE, RAW_MATERIAL, STAFF, SETTINGS
      for (const forbiddenType of ['PRODUCT', 'EXPENSE', 'PURCHASE', 'RAW_MATERIAL', 'STAFF', 'SETTINGS']) {
        await assertFails(
          setDoc(
            doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', `rec_cashier_${forbiddenType}`),
            makeRecordDoc(OUTLET_1, {
              entityType: forbiddenType,
              localRecordKey: `key_${forbiddenType}`,
              updatedByUserId: CASHIER_UID,
              createdAt: serverTimestamp(),
              updatedAt: serverTimestamp(),
            })
          )
        );
      }

      // Allowed update: CUSTOMER operational revision
      await assertSucceeds(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_cust_1'), {
          revision: 2,
          updatedByUserId: CASHIER_UID,
          deviceId: 'pos_cashier_1',
          updatedAt: serverTimestamp(),
        })
      );

      // Denied update: Cashier cannot mutate committed SALE, PRODUCT, or soft-delete CUSTOMER
      await assertFails(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1'), {
          revision: 2,
          updatedByUserId: CASHIER_UID,
          deviceId: 'pos_cashier_1',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          updatedByUserId: CASHIER_UID,
          deviceId: 'pos_cashier_1',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_cust_1'), {
          revision: 3,
          deletedFlag: true,
          updatedByUserId: CASHIER_UID,
          deviceId: 'pos_cashier_1',
          updatedAt: serverTimestamp(),
        })
      );
    });

    it('enforces MANAGER operational scope (blocks STAFF, SETTINGS, outlet status, and member admin)', async () => {
      await seedStandardTenant();
      const manager = dbFor(MANAGER_UID);

      // Allowed creates & updates: PRODUCT, EXPENSE, SALE
      await assertSucceeds(
        setDoc(
          doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_mgr_exp'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'EXPENSE',
            localRecordKey: 'exp_mgr_1',
            updatedByUserId: MANAGER_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertSucceeds(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1'), {
          revision: 2,
          updatedByUserId: MANAGER_UID,
          deviceId: 'pos_mgr_1',
          updatedAt: serverTimestamp(),
        })
      );

      // Denied: STAFF and SETTINGS creates & updates
      await assertFails(
        setDoc(
          doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_mgr_staff'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'STAFF',
            localRecordKey: 'staff_mgr_1',
            updatedByUserId: MANAGER_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertFails(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_settings_1'), {
          revision: 2,
          updatedByUserId: MANAGER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      // Denied: Manager cannot archive/deactivate outlet
      await assertFails(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1), {
          status: 'INACTIVE',
          updatedAt: serverTimestamp(),
        })
      );
    });

    it('enforces ACCOUNTANT strict read-only permissions across all business resources', async () => {
      await seedStandardTenant();
      const accountant = dbFor(ACCOUNTANT_UID);

      // Reads succeed
      await assertSucceeds(getDoc(doc(accountant, 'businesses', BIZ_1)));
      await assertSucceeds(getDocs(collection(accountant, 'businesses', BIZ_1, 'outlets')));
      await assertSucceeds(getDocs(collection(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
      await assertSucceeds(getDocs(collection(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints')));

      // All writes fail
      await assertFails(
        setDoc(
          doc(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_acc_sale'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SALE',
            updatedByUserId: ACCOUNTANT_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertFails(
        updateDoc(doc(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1'), {
          revision: 2,
          updatedByUserId: ACCOUNTANT_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        setDoc(
          doc(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_acc'),
          makeCheckpointDoc(OUTLET_1, 'pos_acc', {
            lastActorUserId: ACCOUNTANT_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertFails(
        updateDoc(doc(accountant, 'businesses', BIZ_1, 'outlets', OUTLET_1), {
          name: 'Tampered Name',
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 8. VALID OWNER ATOMIC BUSINESS BOOTSTRAP (4-DOCUMENT WRITEBATCH)
  // ---------------------------------------------------------------------------
  describe('8. Atomic 4-document owner business bootstrap', () => {
    it('commits business + owner member + first outlet + user membership index in one atomic WriteBatch', async () => {
      const founderUid = 'user_founder_atomic';
      const newBizId = 'biz_atomic_new';
      const firstOutletId = 'outlet_atomic_main';
      const founderDb = dbFor(founderUid);

      const batch = writeBatch(founderDb);
      batch.set(doc(founderDb, 'businesses', newBizId), {
        businessId: newBizId,
        ownerUserId: founderUid,
        displayName: 'Sunrise Mart',
        currencyCode: 'INR',
        countryCode: 'IN',
        status: 'ACTIVE',
        planTier: 'FREE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      batch.set(doc(founderDb, 'businesses', newBizId, 'members', founderUid), {
        businessId: newBizId,
        userId: founderUid,
        role: 'OWNER',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        status: 'ACTIVE',
        invitedByUserId: founderUid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      batch.set(doc(founderDb, 'businesses', newBizId, 'outlets', firstOutletId), {
        businessId: newBizId,
        outletId: firstOutletId,
        ownerUserId: founderUid,
        authorizedMemberUids: [founderUid],
        name: 'Main Store',
        code: 'MAIN-01',
        stateCode: '33',
        timezone: 'Asia/Kolkata',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      batch.set(doc(founderDb, 'users', founderUid, 'businessMemberships', newBizId), {
        userId: founderUid,
        businessId: newBizId,
        businessDisplayName: 'Sunrise Mart',
        role: 'OWNER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });

      await assertSucceeds(batch.commit());

      // Verify newly bootstrapped business & first outlet are immediately readable by founder
      await assertSucceeds(getDoc(doc(founderDb, 'businesses', newBizId)));
      await assertSucceeds(getDoc(doc(founderDb, 'businesses', newBizId, 'outlets', firstOutletId)));
      await assertSucceeds(getDocs(collection(founderDb, 'users', founderUid, 'businessMemberships')));
    });
  });

  // ---------------------------------------------------------------------------
  // 9. PARTIAL OR INVALID BOOTSTRAP REJECTION
  // ---------------------------------------------------------------------------
  describe('9. Partial or invalid bootstrap rejection', () => {
    it('rejects standalone business, missing membership index, missing member, tampered planTier, or duplicate bootstrap', async () => {
      const founderUid = 'user_founder_invalid';
      const founderDb = dbFor(founderUid);

      // 9a. Standalone business without member & index
      await assertFails(
        setDoc(doc(founderDb, 'businesses', 'biz_orphan_1'), {
          businessId: 'biz_orphan_1',
          ownerUserId: founderUid,
          displayName: 'Orphan Store',
          currencyCode: 'INR',
          countryCode: 'IN',
          status: 'ACTIVE',
          planTier: 'FREE',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        })
      );

      // 9b. Business + member WITHOUT user membership index
      const missingIndexBatch = writeBatch(founderDb);
      missingIndexBatch.set(doc(founderDb, 'businesses', 'biz_partial_1'), {
        businessId: 'biz_partial_1',
        ownerUserId: founderUid,
        displayName: 'Partial Store',
        currencyCode: 'INR',
        countryCode: 'IN',
        status: 'ACTIVE',
        planTier: 'FREE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      missingIndexBatch.set(doc(founderDb, 'businesses', 'biz_partial_1', 'members', founderUid), {
        businessId: 'biz_partial_1',
        userId: founderUid,
        role: 'OWNER',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        status: 'ACTIVE',
        invitedByUserId: founderUid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertFails(missingIndexBatch.commit());

      // 9c. Atomic batch attempting PRO planTier
      const proPlanBatch = writeBatch(founderDb);
      proPlanBatch.set(doc(founderDb, 'businesses', 'biz_pro_hack'), {
        businessId: 'biz_pro_hack',
        ownerUserId: founderUid,
        displayName: 'Hack Store',
        currencyCode: 'INR',
        countryCode: 'IN',
        status: 'ACTIVE',
        planTier: 'PRO',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      proPlanBatch.set(doc(founderDb, 'businesses', 'biz_pro_hack', 'members', founderUid), {
        businessId: 'biz_pro_hack',
        userId: founderUid,
        role: 'OWNER',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        status: 'ACTIVE',
        invitedByUserId: founderUid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      proPlanBatch.set(doc(founderDb, 'users', founderUid, 'businessMemberships', 'biz_pro_hack'), {
        userId: founderUid,
        businessId: 'biz_pro_hack',
        businessDisplayName: 'Hack Store',
        role: 'OWNER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertFails(proPlanBatch.commit());

      // 9d. Atomic batch where first outlet injects an unauthorized member UID
      const badOutletBatch = writeBatch(founderDb);
      badOutletBatch.set(doc(founderDb, 'businesses', 'biz_bad_outlet'), {
        businessId: 'biz_bad_outlet',
        ownerUserId: founderUid,
        displayName: 'Bad Outlet Store',
        currencyCode: 'INR',
        countryCode: 'IN',
        status: 'ACTIVE',
        planTier: 'FREE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      badOutletBatch.set(doc(founderDb, 'businesses', 'biz_bad_outlet', 'members', founderUid), {
        businessId: 'biz_bad_outlet',
        userId: founderUid,
        role: 'OWNER',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        status: 'ACTIVE',
        invitedByUserId: founderUid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      badOutletBatch.set(doc(founderDb, 'businesses', 'biz_bad_outlet', 'outlets', 'outlet_1'), {
        businessId: 'biz_bad_outlet',
        outletId: 'outlet_1',
        ownerUserId: founderUid,
        authorizedMemberUids: [founderUid, OUTSIDER_UID],
        name: 'Main Store',
        code: 'M1',
        timezone: 'Asia/Kolkata',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      badOutletBatch.set(doc(founderDb, 'users', founderUid, 'businessMemberships', 'biz_bad_outlet'), {
        userId: founderUid,
        businessId: 'biz_bad_outlet',
        businessDisplayName: 'Bad Outlet Store',
        role: 'OWNER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertFails(badOutletBatch.commit());

      // 9e. Standalone outlet creation without business
      await assertFails(
        setDoc(doc(founderDb, 'businesses', 'biz_nonexistent', 'outlets', 'outlet_ghost'), {
          businessId: 'biz_nonexistent',
          outletId: 'outlet_ghost',
          ownerUserId: founderUid,
          authorizedMemberUids: [founderUid],
          name: 'Ghost',
          code: 'G1',
          timezone: 'Asia/Kolkata',
          status: 'ACTIVE',
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 10. SUSPENDED & ARCHIVED BUSINESS (AND INACTIVE OUTLET) WRITE RESTRICTIONS
  // ---------------------------------------------------------------------------
  describe('10. Business & outlet lifecycle restrictions', () => {
    it('blocks operational writes and client self-reactivation on SUSPENDED business while preserving reads and staff revocation', async () => {
      await seedStandardTenant({ businessStatus: 'SUSPENDED' });
      const owner = dbFor(OWNER_UID);
      const cashier = dbFor(CASHIER_UID);

      // Reads remain available for audit/export
      await assertSucceeds(getDoc(doc(owner, 'businesses', BIZ_1)));
      await assertSucceeds(getDocs(collection(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));

      // Operational & financial writes blocked
      await assertFails(
        setDoc(
          doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_susp_sale'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SALE',
            updatedByUserId: CASHIER_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01'), {
          lastSyncedRevision: 11,
          lastActorUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1), {
          name: 'Renamed While Suspended',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1), {
          displayName: 'Renamed Business',
          updatedAt: serverTimestamp(),
        })
      );
      // Owner CANNOT unilaterally reactivate SUSPENDED -> ACTIVE
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1), {
          status: 'ACTIVE',
          updatedAt: serverTimestamp(),
        })
      );
      // Owner CANNOT add new staff while suspended
      await assertFails(
        setDoc(
          doc(owner, 'businesses', BIZ_1, 'members', 'user_new_while_susp'),
          makeMemberDoc('user_new_while_susp', { createdAt: serverTimestamp(), updatedAt: serverTimestamp() })
        )
      );

      // Administrative security revocation of staff IS allowed while suspended (atomic member + index)
      const revokeBatch = writeBatch(owner);
      revokeBatch.update(doc(owner, 'businesses', BIZ_1, 'members', CASHIER_UID), {
        status: 'REVOKED',
        updatedAt: serverTimestamp(),
      });
      revokeBatch.update(doc(owner, 'users', CASHIER_UID, 'businessMemberships', BIZ_1), {
        status: 'REVOKED',
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(revokeBatch.commit());
    });

    it('makes ARCHIVED business strictly read-only for all writes including owner', async () => {
      await seedStandardTenant({ businessStatus: 'ARCHIVED' });
      const owner = dbFor(OWNER_UID);

      await assertSucceeds(getDoc(doc(owner, 'businesses', BIZ_1)));
      await assertSucceeds(getDocs(collection(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));

      await assertFails(updateDoc(doc(owner, 'businesses', BIZ_1), { status: 'ACTIVE', updatedAt: serverTimestamp() }));
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'members', CASHIER_UID), { status: 'REVOKED', updatedAt: serverTimestamp() })
      );
      await assertFails(deleteDoc(doc(owner, 'businesses', BIZ_1, 'members', CASHIER_UID)));
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
    });

    it('blocks record and checkpoint writes on an INACTIVE outlet', async () => {
      await seedStandardTenant({ outlet1Status: 'INACTIVE' });
      const owner = dbFor(OWNER_UID);

      await assertFails(
        setDoc(
          doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_inactive_outlet'),
          makeRecordDoc(OUTLET_1, { createdAt: serverTimestamp(), updatedAt: serverTimestamp() })
        )
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 11. INVALID REVISION HANDLING & SAFE IDEMPOTENT RETRY
  // ---------------------------------------------------------------------------
  describe('11. Revision integrity & safe equal-revision idempotent retry', () => {
    it('enforces create revision == 1, strict +1 progression, rejects cross-device equal-revision conflict, and permits safe same-device idempotent retry', async () => {
      await seedStandardTenant();
      const owner = dbFor(OWNER_UID);
      const manager = dbFor(MANAGER_UID);
      const cashier = dbFor(CASHIER_UID);

      // Create with revision != 1 fails
      await assertFails(
        setDoc(
          doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_bad_rev_create'),
          makeRecordDoc(OUTLET_1, { revision: 5, createdAt: serverTimestamp(), updatedAt: serverTimestamp() })
        )
      );

      // Revision skip (1 -> 3) fails
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 3,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Equal-revision conflicting overwrite by a DIFFERENT device fails
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 1,
          deviceId: 'pos_device_OTHER',
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Equal-revision conflicting overwrite by a DIFFERENT user fails
      await assertFails(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 1,
          deviceId: 'pos_device_01',
          updatedByUserId: MANAGER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Equal-revision overwrite trying to flip deletedFlag fails even for same actor & device
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 1,
          deletedFlag: true,
          deviceId: 'pos_device_01',
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Safe idempotent equal-revision retry by exact SAME actor & device succeeds
      await assertSucceeds(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 1,
          deviceId: 'pos_device_01',
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Normal monotonic revision +1 succeeds, then stale revision (1 < 2) fails
      await assertSucceeds(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          deviceId: 'pos_device_02',
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 1,
          deviceId: 'pos_device_02',
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Sync checkpoint cannot regress lastSyncedRevision
      await assertFails(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01'), {
          lastSyncedRevision: 9,
          lastActorUserId: CASHIER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertSucceeds(
        updateDoc(doc(cashier, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01'), {
          lastSyncedRevision: 11,
          lastActorUserId: CASHIER_UID,
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 12. UNAUTHORIZED FIELD MODIFICATION
  // ---------------------------------------------------------------------------
  describe('12. Strict schema, immutable fields, and timestamp guards', () => {
    it('rejects shadow fields, immutable field tampering, future/backdated timestamps, and schema downgrades', async () => {
      await seedStandardTenant();
      const owner = dbFor(OWNER_UID);

      // Shadow / unexpected field on record create
      await assertFails(
        setDoc(
          doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_shadow'),
          makeRecordDoc(OUTLET_1, {
            shadowInjectedField: true,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Immutable field mutation: entityType, localRecordKey, createdAt
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1'), {
          entityType: 'PRODUCT',
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          localRecordKey: 'prod_hijacked',
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          createdAt: serverTimestamp(),
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Future timestamp (> request.time) fails
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: FUTURE_TS,
        })
      );

      // Backdated timestamp (< existing.updatedAt) fails
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: OLDER_TS,
        })
      );

      // Schema version downgrade fails
      await assertSucceeds(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          schemaVersion: 2,
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          schemaVersion: 1,
          revision: 3,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Impersonating another actor in updatedByUserId fails
      await assertFails(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          revision: 3,
          updatedByUserId: CASHIER_UID,
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 13. APPROPRIATE DELETION RESTRICTIONS
  // ---------------------------------------------------------------------------
  describe('13. Data deletion & financial audit retention protection', () => {
    it('forbids permanent deletion of businesses, outlets, and all records, and forbids soft-deletion of financial records', async () => {
      await seedStandardTenant();
      const owner = dbFor(OWNER_UID);
      const manager = dbFor(MANAGER_UID);

      // Permanent deletion strictly forbidden even for OWNER
      await assertFails(deleteDoc(doc(owner, 'businesses', BIZ_1)));
      await assertFails(deleteDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertFails(deleteDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_1')));
      await assertFails(deleteDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1')));

      // Soft-delete (deletedFlag: true) FORBIDDEN on financial records (SALE, EXPENSE, PURCHASE) & SETTINGS
      for (const protectedRecord of ['rec_sale_1', 'rec_exp_1', 'rec_pur_1', 'rec_settings_1']) {
        await assertFails(
          updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', protectedRecord), {
            deletedFlag: true,
            revision: 2,
            updatedByUserId: OWNER_UID,
            updatedAt: serverTimestamp(),
          })
        );
      }

      // Cannot create any record pre-marked deletedFlag: true
      await assertFails(
        setDoc(
          doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_pre_deleted'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'PRODUCT',
            deletedFlag: true,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Non-financial operational soft-delete ALLOWED for MANAGER (PRODUCT) and OWNER (STAFF)
      await assertSucceeds(
        updateDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
          deletedFlag: true,
          revision: 2,
          updatedByUserId: MANAGER_UID,
          updatedAt: serverTimestamp(),
        })
      );
      await assertSucceeds(
        updateDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_staff_1'), {
          deletedFlag: true,
          revision: 2,
          updatedByUserId: OWNER_UID,
          updatedAt: serverTimestamp(),
        })
      );

      // Stale device syncCheckpoint delete ALLOWED for OWNER only
      await assertFails(deleteDoc(doc(manager, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01')));
      await assertSucceeds(deleteDoc(doc(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'syncCheckpoints', 'pos_device_01')));
    });
  });

  // ---------------------------------------------------------------------------
  // 14. VALID AUTHORIZED OPERATIONS & ATOMIC STAFF LIFECYCLE
  // ---------------------------------------------------------------------------
  describe('14. Valid authorized operations, PII isolation, and atomic staff onboarding/revocation', () => {
    it('supports owner-only user profile + isolated PII, composite queries, and atomic staff onboarding + revocation', async () => {
      await seedStandardTenant();
      const owner = dbFor(OWNER_UID);
      const cashier = dbFor(CASHIER_UID);

      // User profile & isolated PII
      await assertSucceeds(
        setDoc(doc(owner, 'users', OWNER_UID), {
          userId: OWNER_UID,
          displayName: 'Arun Owner',
          preferredLanguage: 'en',
          activeBusinessId: BIZ_1,
          activeOutletId: OUTLET_1,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        })
      );
      await assertSucceeds(
        setDoc(doc(owner, 'users', OWNER_UID, 'private', 'contact'), {
          userId: OWNER_UID,
          email: 'owner@synthetic.example',
          phone: '+919000000000',
          updatedAt: serverTimestamp(),
        })
      );
      // Cross-user PII read denied
      await assertFails(getDoc(doc(cashier, 'users', OWNER_UID, 'private', 'contact')));

      // Composite query aligned with firestore.indexes.json (entityType + updatedAt DESC)
      await assertSucceeds(
        getDocs(
          query(
            collection(owner, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records'),
            where('entityType', '==', 'SALE'),
            orderBy('updatedAt', 'desc')
          )
        )
      );

      // Atomic staff onboarding (member + staff's user businessMembership index) by OWNER
      const newStaffUid = 'user_new_cashier_99';
      const onboardBatch = writeBatch(owner);
      onboardBatch.set(doc(owner, 'businesses', BIZ_1, 'members', newStaffUid), {
        businessId: BIZ_1,
        userId: newStaffUid,
        role: 'CASHIER',
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        status: 'ACTIVE',
        invitedByUserId: OWNER_UID,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      onboardBatch.set(doc(owner, 'users', newStaffUid, 'businessMemberships', BIZ_1), {
        userId: newStaffUid,
        businessId: BIZ_1,
        businessDisplayName: 'Mark OS Synthetic Retail',
        role: 'CASHIER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(onboardBatch.commit());

      // New staff immediately reads own membership index & assigned outlet
      const newStaffDb = dbFor(newStaffUid);
      await assertSucceeds(getDocs(collection(newStaffDb, 'users', newStaffUid, 'businessMemberships')));
      await assertSucceeds(getDoc(doc(newStaffDb, 'businesses', BIZ_1, 'outlets', OUTLET_1)));

      // Atomic staff revocation by OWNER immediately blocks newStaffDb
      const revokeBatch = writeBatch(owner);
      revokeBatch.update(doc(owner, 'businesses', BIZ_1, 'members', newStaffUid), {
        status: 'REVOKED',
        updatedAt: serverTimestamp(),
      });
      revokeBatch.update(doc(owner, 'users', newStaffUid, 'businessMemberships', BIZ_1), {
        status: 'REVOKED',
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(revokeBatch.commit());

      await assertFails(getDoc(doc(newStaffDb, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertFails(getDocs(collection(newStaffDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
    });

    it('accepts Phase 3 optional bounded business registration fields and rejects oversized values', async () => {
      const merchantUid = 'user_merchant_phase3';
      const bizId = 'biz_phase3_store';
      const outletId = 'out_phase3_main';
      const merchantDb = dbFor(merchantUid);

      // Valid atomic registration with optional businessType, businessPhone, businessEmail, businessAddress
      const validBatch = writeBatch(merchantDb);
      validBatch.set(doc(merchantDb, 'businesses', bizId), {
        businessId: bizId,
        ownerUserId: merchantUid,
        displayName: 'Kaveri Supermart',
        legalName: 'Kaveri Retail Enterprises',
        gstin: '33AAACR5055K1Z5',
        businessType: 'Grocery & Supermarket',
        businessPhone: '+919876543210',
        businessEmail: 'billing@kaverimart.example',
        businessAddress: '42 Anna Salai, Chennai 600002',
        currencyCode: 'INR',
        countryCode: 'IN',
        status: 'ACTIVE',
        planTier: 'FREE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      validBatch.set(doc(merchantDb, 'businesses', bizId, 'members', merchantUid), {
        businessId: bizId,
        userId: merchantUid,
        role: 'OWNER',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        status: 'ACTIVE',
        invitedByUserId: merchantUid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      validBatch.set(doc(merchantDb, 'businesses', bizId, 'outlets', outletId), {
        businessId: bizId,
        outletId,
        ownerUserId: merchantUid,
        authorizedMemberUids: [merchantUid],
        name: 'Anna Salai Main',
        code: 'MAIN',
        stateCode: '33',
        timezone: 'Asia/Kolkata',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      validBatch.set(doc(merchantDb, 'users', merchantUid, 'businessMemberships', bizId), {
        userId: merchantUid,
        businessId: bizId,
        businessDisplayName: 'Kaveri Supermart',
        role: 'OWNER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(validBatch.commit());

      // Owner can update businessAddress within 300 chars, but oversized businessAddress (>300) or businessType (>48) is rejected
      await assertSucceeds(
        updateDoc(doc(merchantDb, 'businesses', bizId), {
          businessAddress: '42 Anna Salai, Ground Floor, Chennai 600002',
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(merchantDb, 'businesses', bizId), {
          businessAddress: 'A'.repeat(301),
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(
        updateDoc(doc(merchantDb, 'businesses', bizId), {
          businessType: 'T'.repeat(49),
          updatedAt: serverTimestamp(),
        })
      );
    });
  });

  // ---------------------------------------------------------------------------
  describe('15. Phase 4B phone-bound staff invitations, isolation, and atomic acceptance', () => {
    const INVITEE_UID = 'user_invitee_staff_1';
    const INVITEE_PHONE = '+919876500002';
    const WRONG_PHONE = '+919876599999';
    const INVITE_ID = 'inv_biz1_9876500002_1';

    it('enforces phone-bound visibility, prevents privilege escalation, preserves invitee business, and supports re-invite after revocation', async () => {
      await seedStandardTenant();
      const ownerDb = dbFor(OWNER_UID);
      const cashierDb = dbFor(CASHIER_UID);
      const unauthDb = dbFor(null);
      const inviteeWrongPhoneDb = dbFor(INVITEE_UID, { phone_number: WRONG_PHONE });
      const inviteeGoogleOnlyDb = dbFor(INVITEE_UID); // no phone_number claim
      const inviteeVerifiedDb = dbFor(INVITEE_UID, { phone_number: INVITEE_PHONE });

      // Invitee already owns BIZ_2 before being invited to BIZ_1
      await testEnv.withSecurityRulesDisabled(async (ctx) => {
        const admin = ctx.firestore();
        await setDoc(doc(admin, 'businesses', BIZ_2), makeBusinessDoc({
          businessId: BIZ_2,
          ownerUserId: INVITEE_UID,
          displayName: 'Invitee Own Store',
        }));
        await setDoc(doc(admin, 'businesses', BIZ_2, 'members', INVITEE_UID), makeMemberDoc(INVITEE_UID, {
          businessId: BIZ_2,
          role: 'OWNER',
          outletScope: 'ALL_OUTLETS',
          assignedOutletIds: [],
          invitedByUserId: INVITEE_UID,
        }));
        await setDoc(doc(admin, 'users', INVITEE_UID, 'businessMemberships', BIZ_2), makeMembershipIndexDoc(INVITEE_UID, {
          businessId: BIZ_2,
          businessDisplayName: 'Invitee Own Store',
          role: 'OWNER',
        }));
      });

      const validInvitePayload = {
        invitationId: INVITE_ID,
        businessId: BIZ_1,
        ownerUserId: OWNER_UID,
        businessDisplayName: 'Mark OS Synthetic Retail',
        invitedPhoneE164: INVITEE_PHONE,
        invitedName: 'Priya Cashier',
        role: 'CASHIER',
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        status: 'PENDING',
        invitedByUserId: OWNER_UID,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };

      // Non-owners & unauthenticated users cannot create invitations; OWNER role invite forbidden
      await assertFails(setDoc(doc(unauthDb, 'businessInvitations', INVITE_ID), validInvitePayload));
      await assertFails(setDoc(doc(cashierDb, 'businessInvitations', INVITE_ID), validInvitePayload));
      await assertFails(
        setDoc(doc(ownerDb, 'businessInvitations', 'inv_escalate_owner'), {
          ...validInvitePayload,
          invitationId: 'inv_escalate_owner',
          role: 'OWNER',
          outletScope: 'ALL_OUTLETS',
          assignedOutletIds: [],
        })
      );

      // Active OWNER creates valid phone-bound invitation
      await assertSucceeds(setDoc(doc(ownerDb, 'businessInvitations', INVITE_ID), validInvitePayload));

      // Visibility isolation: unfiltered list DENIED; wrong phone & Google-only DENIED; matching verified phone ALLOWED
      await assertFails(getDocs(collection(inviteeVerifiedDb, 'businessInvitations')));
      await assertFails(getDoc(doc(unauthDb, 'businessInvitations', INVITE_ID)));
      await assertFails(getDoc(doc(inviteeWrongPhoneDb, 'businessInvitations', INVITE_ID)));
      await assertFails(
        getDocs(query(collection(inviteeWrongPhoneDb, 'businessInvitations'), where('invitedPhoneE164', '==', INVITEE_PHONE)))
      );
      await assertFails(getDoc(doc(inviteeGoogleOnlyDb, 'businessInvitations', INVITE_ID)));
      await assertSucceeds(getDoc(doc(inviteeVerifiedDb, 'businessInvitations', INVITE_ID)));
      await assertSucceeds(
        getDocs(query(collection(inviteeVerifiedDb, 'businessInvitations'), where('invitedPhoneE164', '==', INVITEE_PHONE)))
      );
      // Owner queries sent invitations scoped to ownerUserId
      await assertSucceeds(
        getDocs(query(collection(ownerDb, 'businessInvitations'), where('ownerUserId', '==', OWNER_UID)))
      );

      // Security checks on acceptance: privilege escalation, scope widening, or partial non-atomic accept MUST FAIL
      const escalateBatch = writeBatch(inviteeVerifiedDb);
      escalateBatch.update(doc(inviteeVerifiedDb, 'businessInvitations', INVITE_ID), {
        status: 'ACCEPTED',
        acceptedByUid: INVITEE_UID,
        updatedAt: serverTimestamp(),
      });
      escalateBatch.set(doc(inviteeVerifiedDb, 'businesses', BIZ_1, 'members', INVITEE_UID), {
        businessId: BIZ_1,
        userId: INVITEE_UID,
        role: 'MANAGER', // Escalation from CASHIER -> DENIED
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        status: 'ACTIVE',
        invitedByUserId: OWNER_UID,
        invitationId: INVITE_ID,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      escalateBatch.set(doc(inviteeVerifiedDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_1), {
        userId: INVITEE_UID,
        businessId: BIZ_1,
        businessDisplayName: 'Mark OS Synthetic Retail',
        role: 'MANAGER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertFails(escalateBatch.commit());

      // Valid atomic 3-doc acceptance by verified invitee SUCCEEDS
      const acceptBatch = writeBatch(inviteeVerifiedDb);
      acceptBatch.update(doc(inviteeVerifiedDb, 'businessInvitations', INVITE_ID), {
        status: 'ACCEPTED',
        acceptedByUid: INVITEE_UID,
        updatedAt: serverTimestamp(),
      });
      acceptBatch.set(doc(inviteeVerifiedDb, 'businesses', BIZ_1, 'members', INVITEE_UID), {
        businessId: BIZ_1,
        userId: INVITEE_UID,
        role: 'CASHIER',
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        status: 'ACTIVE',
        invitedByUserId: OWNER_UID,
        invitationId: INVITE_ID,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      acceptBatch.set(doc(inviteeVerifiedDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_1), {
        userId: INVITEE_UID,
        businessId: BIZ_1,
        businessDisplayName: 'Mark OS Synthetic Retail',
        role: 'CASHIER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(acceptBatch.commit());

      // Joined staff immediately reads BIZ_1 & OUTLET_1, and their own BIZ_2 ownership remains untouched
      await assertSucceeds(getDoc(doc(inviteeVerifiedDb, 'businesses', BIZ_1)));
      await assertSucceeds(getDoc(doc(inviteeVerifiedDb, 'businesses', BIZ_1, 'outlets', OUTLET_1)));
      await assertFails(getDoc(doc(inviteeVerifiedDb, 'businesses', BIZ_1, 'outlets', OUTLET_2)));
      await assertSucceeds(getDoc(doc(inviteeVerifiedDb, 'businesses', BIZ_2)));
      await assertSucceeds(getDoc(doc(inviteeVerifiedDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_2)));

      // Owner revokes joined staff -> BIZ_1 reads immediately fail
      const revokeBatch = writeBatch(ownerDb);
      revokeBatch.update(doc(ownerDb, 'businesses', BIZ_1, 'members', INVITEE_UID), {
        status: 'REVOKED',
        updatedAt: serverTimestamp(),
      });
      revokeBatch.update(doc(ownerDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_1), {
        status: 'REVOKED',
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(revokeBatch.commit());
      await assertFails(getDoc(doc(inviteeVerifiedDb, 'businesses', BIZ_1)));

      // Re-inviting previously revoked staff as MANAGER succeeds atomically while preserving existing createdAt
      const REINVITE_ID = 'inv_biz1_9876500002_2';
      await assertSucceeds(
        setDoc(doc(ownerDb, 'businessInvitations', REINVITE_ID), {
          ...validInvitePayload,
          invitationId: REINVITE_ID,
          role: 'MANAGER',
          outletScope: 'ALL_OUTLETS',
          assignedOutletIds: [],
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        })
      );
      const reacceptBatch = writeBatch(inviteeVerifiedDb);
      reacceptBatch.update(doc(inviteeVerifiedDb, 'businessInvitations', REINVITE_ID), {
        status: 'ACCEPTED',
        acceptedByUid: INVITEE_UID,
        updatedAt: serverTimestamp(),
      });
      reacceptBatch.update(doc(inviteeVerifiedDb, 'businesses', BIZ_1, 'members', INVITEE_UID), {
        role: 'MANAGER',
        outletScope: 'ALL_OUTLETS',
        assignedOutletIds: [],
        status: 'ACTIVE',
        invitedByUserId: OWNER_UID,
        invitationId: REINVITE_ID,
        updatedAt: serverTimestamp(),
      });
      reacceptBatch.update(doc(inviteeVerifiedDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_1), {
        role: 'MANAGER',
        status: 'ACTIVE',
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(reacceptBatch.commit());
      await assertSucceeds(getDoc(doc(inviteeVerifiedDb, 'businesses', BIZ_1, 'outlets', OUTLET_2)));
    });
  });

  // ---------------------------------------------------------------------------
  // 16. PHASE 5 TYPED RECORD PAYLOADS, IMAGE GUARD & RBAC
  // ---------------------------------------------------------------------------
  describe('16. Phase 5 typed payload sync, image guard, and catalog/settings RBAC', () => {
    it('allows Owner/Manager catalog & customer payloadJson sync, blocks base64 image blobs, and protects SETTINGS from non-owners', async () => {
      await seedStandardTenant();
      const ownerDb = dbFor(OWNER_UID);
      const managerDb = dbFor(MANAGER_UID);
      const cashierDb = dbFor(CASHIER_UID);

      // Owner writes SETTINGS & CATEGORY with payloadJson
      await assertSucceeds(
        setDoc(
          doc(ownerDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'SETTINGS_1'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SETTINGS',
            localRecordKey: '1',
            payloadJson: JSON.stringify({ storeName: 'Alpha Bakery', currencySymbol: '₹' }),
            payloadHash: 'hash_settings_1',
            clientUpdatedAtMs: Date.now() - 1000,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Manager creates CATEGORY and PRODUCT_VARIANT
      await assertSucceeds(
        setDoc(
          doc(managerDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'CATEGORY_bev'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'CATEGORY',
            localRecordKey: 'cat_bev',
            updatedByUserId: MANAGER_UID,
            payloadJson: JSON.stringify({ id: 'cat_bev', name: 'Beverages', sortOrder: 1 }),
            payloadHash: 'hash_cat_1',
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Manager cannot update SETTINGS
      await assertFails(
        updateDoc(doc(managerDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'SETTINGS_1'), {
          revision: 2,
          updatedByUserId: MANAGER_UID,
          payloadJson: JSON.stringify({ storeName: 'Hijacked' }),
          updatedAt: serverTimestamp(),
        })
      );

      // Reject binary / base64 data:image payload in Firestore records
      await assertFails(
        setDoc(
          doc(ownerDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'PRODUCT_bad_img'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'PRODUCT',
            localRecordKey: 'bad_img',
            payloadJson: JSON.stringify({ name: 'Latte', imageUrl: 'data:image/png;base64,AAAA' }),
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Cashier cannot create CATEGORY or PRODUCT_VARIANT
      await assertFails(
        setDoc(
          doc(cashierDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'CATEGORY_cashier'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'CATEGORY',
            localRecordKey: 'cat_c',
            updatedByUserId: CASHIER_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 17. PHASE 6 IMMUTABLE STOCK LEDGER & CASHIER ATOMIC SALE STOCK DELTA
  // ---------------------------------------------------------------------------
  describe('17. Phase 6 append-only stockLedger and atomic sale stock delta enforcement', () => {
    it('enforces append-only stockLedger and allows cashier product stock delta only alongside a new SALE stockLedger entry', async () => {
      await seedStandardTenant();
      const ownerDb = dbFor(OWNER_UID);
      const cashierDb = dbFor(CASHIER_UID);

      const opId = 'stk_sale_001_prod_1';
      // Cashier CAN atomically record SALE stockLedger entry + decrement rec_prod_1 in one batch
      const atomicBatch = writeBatch(cashierDb);
      atomicBatch.set(doc(cashierDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'stockLedger', opId), {
        businessId: BIZ_1,
        outletId: OUTLET_1,
        ownerUserId: OWNER_UID,
        operationId: opId,
        targetEntityType: 'PRODUCT',
        targetRecordId: 'rec_prod_1',
        targetLocalKey: 'prod_1',
        movementType: 'SALE',
        delta: -2,
        unitCost: 85.0,
        referenceId: 'REC-001',
        actorUserId: CASHIER_UID,
        deviceId: 'pos_cashier_1',
        createdAt: serverTimestamp(),
      });
      atomicBatch.update(doc(cashierDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1'), {
        revision: 2,
        updatedByUserId: CASHIER_UID,
        deviceId: 'pos_cashier_1',
        stockLedgerOperationId: opId,
        payloadJson: JSON.stringify({ stockQuantity: 8 }),
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(atomicBatch.commit());

      // Cashier CANNOT forge a PURCHASE or MANUAL_ADJUSTMENT stockLedger entry
      await assertFails(
        setDoc(doc(cashierDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'stockLedger', 'stk_fake_adj'), {
          businessId: BIZ_1,
          outletId: OUTLET_1,
          ownerUserId: OWNER_UID,
          operationId: 'stk_fake_adj',
          targetEntityType: 'PRODUCT',
          targetRecordId: 'rec_prod_1',
          targetLocalKey: 'prod_1',
          movementType: 'MANUAL_ADJUSTMENT',
          delta: 100,
          referenceId: 'ADJ-1',
          actorUserId: CASHIER_UID,
          deviceId: 'pos_cashier_1',
          createdAt: serverTimestamp(),
        })
      );

      // Even Owner cannot mutate or delete an existing stockLedger entry (immutable ledger!)
      await assertFails(
        updateDoc(doc(ownerDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'stockLedger', opId), {
          delta: -99,
        })
      );
      await assertFails(
        deleteDoc(doc(ownerDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'stockLedger', opId))
      );
    });
  });

  // ---------------------------------------------------------------------------
  // 18. OWNER-CONTROLLED GRANULAR INDIVIDUAL-MEMBER PERMISSIONS
  // ---------------------------------------------------------------------------
  describe('18. Owner-controlled granular individual-member permissions (Cashier A vs Cashier B)', () => {
    const CASHIER_A_UID = 'user_cashier_a_bills_only';
    const CASHIER_B_UID = 'user_cashier_b_extended';
    const INVITEE_UID = 'user_invitee_custom_perms';

    it('enforces distinct saved custom permissions for two CASHIER members in the same business and outlet', async () => {
      await seedStandardTenant();

      await testEnv.withSecurityRulesDisabled(async (ctx) => {
        const adminDb = ctx.firestore();
        const expandedUids = [OWNER_UID, MANAGER_UID, CASHIER_UID, ACCOUNTANT_UID, CASHIER_A_UID, CASHIER_B_UID];
        await updateDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1), {
          authorizedMemberUids: expandedUids,
        });
        for (const recId of ['rec_prod_1', 'rec_sale_1', 'rec_cust_1', 'rec_exp_1', 'rec_pur_1', 'rec_staff_1']) {
          await updateDoc(doc(adminDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', recId), {
            authorizedMemberUids: expandedUids,
          });
        }
        // Cashier A: strictly bills & products only
        await setDoc(
          doc(adminDb, 'businesses', BIZ_1, 'members', CASHIER_A_UID),
          makeMemberDoc(CASHIER_A_UID, {
            role: 'CASHIER',
            outletScope: 'ASSIGNED_OUTLETS',
            assignedOutletIds: [OUTLET_1],
            permissions: ['VIEW_DASHBOARD', 'CREATE_BILL', 'VIEW_PRODUCTS'],
            permissionsCustomized: true,
          })
        );
        // Cashier B: bills + products + expenses + returns/refunds
        await setDoc(
          doc(adminDb, 'businesses', BIZ_1, 'members', CASHIER_B_UID),
          makeMemberDoc(CASHIER_B_UID, {
            role: 'CASHIER',
            outletScope: 'ASSIGNED_OUTLETS',
            assignedOutletIds: [OUTLET_1],
            permissions: [
              'VIEW_DASHBOARD',
              'CREATE_BILL',
              'VIEW_PRODUCTS',
              'VIEW_EXPENSES',
              'CREATE_EXPENSES',
              'VIEW_SALES_HISTORY',
              'VIEW_RETURNS',
              'CREATE_SALES_RETURN',
              'ISSUE_REFUND',
            ],
            permissionsCustomized: true,
          })
        );
      });

      const cashierADb = dbFor(CASHIER_A_UID);
      const cashierBDb = dbFor(CASHIER_B_UID);
      const ownerDb = dbFor(OWNER_UID);
      const outletUids = [OWNER_UID, MANAGER_UID, CASHIER_UID, ACCOUNTANT_UID, CASHIER_A_UID, CASHIER_B_UID];

      // Cashier A CAN read PRODUCT & list filtered ['PRODUCT', 'SALE'], and create SALE
      await assertSucceeds(getDoc(doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_prod_1')));
      await assertSucceeds(
        getDocs(
          query(
            collection(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records'),
            where('entityType', 'in', ['PRODUCT', 'SALE'])
          )
        )
      );
      await assertSucceeds(
        setDoc(
          doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_sale_by_a'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'SALE',
            localRecordKey: 'sale_a_1',
            authorizedMemberUids: outletUids,
            updatedByUserId: CASHIER_A_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Cashier A is DENIED EXPENSE, PURCHASE, STAFF reads, unfiltered list, and EXPENSE / REFUND creates
      await assertFails(getDoc(doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_1')));
      await assertFails(getDoc(doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_pur_1')));
      await assertFails(getDoc(doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_staff_1')));
      await assertFails(getDocs(collection(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records')));
      await assertFails(
        setDoc(
          doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_by_a_denied'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'EXPENSE',
            localRecordKey: 'exp_a_denied',
            authorizedMemberUids: outletUids,
            updatedByUserId: CASHIER_A_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertFails(
        setDoc(
          doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_refund_by_a_denied'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'REFUND_RECORD',
            localRecordKey: 'ref_a_denied',
            authorizedMemberUids: outletUids,
            updatedByUserId: CASHIER_A_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );

      // Cashier B (same CASHIER role!) CAN read EXPENSE, list ['PRODUCT', 'SALE', 'EXPENSE'], and create EXPENSE + REFUND_RECORD
      await assertSucceeds(getDoc(doc(cashierBDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_1')));
      await assertSucceeds(
        getDocs(
          query(
            collection(cashierBDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records'),
            where('entityType', 'in', ['PRODUCT', 'SALE', 'EXPENSE'])
          )
        )
      );
      await assertSucceeds(
        setDoc(
          doc(cashierBDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_by_b'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'EXPENSE',
            localRecordKey: 'exp_b_1',
            authorizedMemberUids: outletUids,
            updatedByUserId: CASHIER_B_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      await assertSucceeds(
        setDoc(
          doc(cashierBDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_refund_by_b'),
          makeRecordDoc(OUTLET_1, {
            entityType: 'REFUND_RECORD',
            localRecordKey: 'ref_b_1',
            authorizedMemberUids: outletUids,
            updatedByUserId: CASHIER_B_UID,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          })
        )
      );
      // Cashier B is STILL denied PURCHASE and STAFF because owner did not grant them
      await assertFails(getDoc(doc(cashierBDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_pur_1')));
      await assertFails(getDoc(doc(cashierBDb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_staff_1')));

      // Cashier A CANNOT self-escalate permissions on their own member doc
      await assertFails(
        updateDoc(doc(cashierADb, 'businesses', BIZ_1, 'members', CASHIER_A_UID), {
          permissions: ['VIEW_DASHBOARD', 'CREATE_BILL', 'VIEW_PRODUCTS', 'VIEW_EXPENSES', 'CREATE_EXPENSES'],
          updatedAt: serverTimestamp(),
        })
      );

      // Owner CAN live-grant VIEW_EXPENSES + CREATE_EXPENSES to Cashier A -> takes effect immediately
      await assertSucceeds(
        updateDoc(doc(ownerDb, 'businesses', BIZ_1, 'members', CASHIER_A_UID), {
          permissions: ['VIEW_DASHBOARD', 'CREATE_BILL', 'VIEW_PRODUCTS', 'VIEW_EXPENSES', 'CREATE_EXPENSES'],
          permissionsCustomized: true,
          updatedAt: serverTimestamp(),
        })
      );
      await assertSucceeds(getDoc(doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_1')));

      // Owner live-revokes EXPENSE permissions from Cashier A -> immediately blocked again
      await assertSucceeds(
        updateDoc(doc(ownerDb, 'businesses', BIZ_1, 'members', CASHIER_A_UID), {
          permissions: ['VIEW_DASHBOARD', 'CREATE_BILL', 'VIEW_PRODUCTS'],
          permissionsCustomized: true,
          updatedAt: serverTimestamp(),
        })
      );
      await assertFails(getDoc(doc(cashierADb, 'businesses', BIZ_1, 'outlets', OUTLET_1, 'records', 'rec_exp_1')));
    });

    it('enforces exact custom permissions preservation during atomic invitation acceptance (prevents invitee self-escalation)', async () => {
      await seedStandardTenant();
      const invId = 'inv_custom_001';
      const invitePhone = '+919876543210';
      const invitePerms = ['VIEW_DASHBOARD', 'CREATE_BILL', 'VIEW_PRODUCTS'];

      await testEnv.withSecurityRulesDisabled(async (ctx) => {
        const adminDb = ctx.firestore();
        await setDoc(doc(adminDb, 'businessInvitations', invId), {
          invitationId: invId,
          businessId: BIZ_1,
          ownerUserId: OWNER_UID,
          businessDisplayName: 'Mark OS Synthetic Retail',
          invitedPhoneE164: invitePhone,
          invitedName: 'Custom Cashier',
          role: 'CASHIER',
          outletScope: 'ASSIGNED_OUTLETS',
          assignedOutletIds: [OUTLET_1],
          permissions: invitePerms,
          permissionsCustomized: true,
          status: 'PENDING',
          invitedByUserId: OWNER_UID,
          createdAt: PAST_TS,
          updatedAt: PAST_TS,
        });
      });

      const inviteeDb = dbFor(INVITEE_UID, { phone_number: invitePhone });

      // Attempt 1: Invitee tries to sneak VIEW_SALARIES into their member doc -> DENIED
      const evilBatch = writeBatch(inviteeDb);
      evilBatch.set(doc(inviteeDb, 'businesses', BIZ_1, 'members', INVITEE_UID), {
        businessId: BIZ_1,
        userId: INVITEE_UID,
        role: 'CASHIER',
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        permissions: [...invitePerms, 'VIEW_SALARIES'],
        permissionsCustomized: true,
        status: 'ACTIVE',
        invitedByUserId: OWNER_UID,
        invitationId: invId,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      evilBatch.set(doc(inviteeDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_1), {
        userId: INVITEE_UID,
        businessId: BIZ_1,
        businessDisplayName: 'Mark OS Synthetic Retail',
        role: 'CASHIER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      evilBatch.update(doc(inviteeDb, 'businessInvitations', invId), {
        status: 'ACCEPTED',
        acceptedByUid: INVITEE_UID,
        updatedAt: serverTimestamp(),
      });
      await assertFails(evilBatch.commit());

      // Attempt 2: Invitee accepts with exact owner-configured permissions -> SUCCEEDS
      const validBatch = writeBatch(inviteeDb);
      validBatch.set(doc(inviteeDb, 'businesses', BIZ_1, 'members', INVITEE_UID), {
        businessId: BIZ_1,
        userId: INVITEE_UID,
        role: 'CASHIER',
        outletScope: 'ASSIGNED_OUTLETS',
        assignedOutletIds: [OUTLET_1],
        permissions: invitePerms,
        permissionsCustomized: true,
        status: 'ACTIVE',
        invitedByUserId: OWNER_UID,
        invitationId: invId,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      validBatch.set(doc(inviteeDb, 'users', INVITEE_UID, 'businessMemberships', BIZ_1), {
        userId: INVITEE_UID,
        businessId: BIZ_1,
        businessDisplayName: 'Mark OS Synthetic Retail',
        role: 'CASHIER',
        status: 'ACTIVE',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      validBatch.update(doc(inviteeDb, 'businessInvitations', invId), {
        status: 'ACCEPTED',
        acceptedByUid: INVITEE_UID,
        updatedAt: serverTimestamp(),
      });
      await assertSucceeds(validBatch.commit());
    });
  });
});
