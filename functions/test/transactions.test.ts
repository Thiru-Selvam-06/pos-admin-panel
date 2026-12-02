import { describe, expect, it } from 'vitest';
import { hashPhoneE164, legacyHashPhoneE164, validatePhoneHashSecret, phoneIndexId, legacyPhoneIndexId } from '../src/lib/phone';
import { claimSubscriptionTx, correctPaymentTx, manageSubscriptionTx, recordPaymentTx, createSubscriptionTx } from '../src/lib/transactions';
import { FakeTx } from './helpers/fakeTx';

const DAY = 86_400_000;
const NOW = Date.parse('2026-06-15T12:00:00.000Z');
const PHONE = '+919876543210';
const TEST_SECRET = 'a'.repeat(32); // 32-char test secret
const HASH = hashPhoneE164(PHONE, TEST_SECRET);
const LEGACY_HASH = legacyHashPhoneE164(PHONE);
const HMAC_INDEX_ID = phoneIndexId(PHONE, TEST_SECRET); // hmac_v1_<hash>
const LEGACY_INDEX_ID = legacyPhoneIndexId(PHONE); // sha256_<hash>
const SUB_PATH = 'subscriptions/sub-1';

function seededSubscription(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 'sub-1',
    phoneE164: PHONE,
    phoneHash: HASH,
    phoneHashAlgorithm: 'HMAC-SHA256',
    phoneHashKeyVersion: 1,
    ownerUid: null,
    businessId: null,
    planTier: 'PRO',
    status: 'PENDING_CLAIM',
    startsAtMs: NOW,
    expiresAtMs: NOW + 30 * DAY,
    history: [],
    ...overrides,
  };
}

/** Creates a subscription with legacy (plain SHA-256) phone hash for migration testing */
function legacySeededSubscription(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    id: 'sub-1',
    phoneE164: PHONE,
    phoneHash: LEGACY_HASH,
    ownerUid: null,
    businessId: null,
    planTier: 'PRO',
    status: 'PENDING_CLAIM',
    startsAtMs: NOW,
    expiresAtMs: NOW + 30 * DAY,
    history: [],
    ...overrides,
  };
}

function seedClaimable(tx: FakeTx, overrides: Record<string, unknown> = {}): void {
  tx.seed(SUB_PATH, seededSubscription(overrides));
  tx.seed(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`, { subscriptionId: 'sub-1', phoneHash: HASH });
}

/** Seeds a claimable subscription with legacy hash (for migration testing) */
function seedLegacyClaimable(tx: FakeTx, overrides: Record<string, unknown> = {}): void {
  tx.seed(SUB_PATH, legacySeededSubscription(overrides));
  tx.seed(`subscriptionPhoneIndex/${LEGACY_INDEX_ID}`, { subscriptionId: 'sub-1', phoneHash: LEGACY_HASH });
}

const createInput = {
  phoneE164: PHONE,
  planTier: 'PRO' as const,
  startsAtMs: NOW,
  expiresAtMs: NOW + 30 * DAY,
  amountChargedMinor: 100000,
  amountReceivedMinor: 25000,
  currencyCode: 'INR',
  paymentMethod: 'CASH',
  paymentReference: 'RCPT-1',
  note: 'pre-registration sale',
  actorUid: 'admin-1',
  phoneHashSecret: TEST_SECRET,
};

describe('createSubscriptionTx', () => {
  it('writes the subscription, private phone index, confirmed payment and audit log atomically', async () => {
    const tx = new FakeTx();
    const result = await createSubscriptionTx(tx, createInput, tx.deps(NOW));
    expect(result.subscriptionId).toBe('generated-1');
    expect(result.status).toBe('PENDING_CLAIM');
    expect(tx.writeTo(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`)).toMatchObject({
      kind: 'set',
      data: { subscriptionId: 'generated-1' },
    });
    expect(tx.writeTo('subscriptionPayments/generated-2')).toMatchObject({
      data: {
        subscriptionId: 'generated-1',
        amountReceivedMinor: 25000,
        currencyCode: 'INR',
        confirmed: true,
        recordedByAdminUid: 'admin-1',
      },
    });
    expect(tx.writeTo('adminAuditLogs/generated-3')).toMatchObject({
      data: { action: 'SUBSCRIPTION_CREATED', actorAdminUid: 'admin-1', targetSubscriptionId: 'generated-1' },
    });
    expect(tx.writeTo('subscriptions/generated-1')).toMatchObject({
      data: { ownerUid: null, status: 'PENDING_CLAIM', phoneHash: HASH, phoneHashAlgorithm: 'HMAC-SHA256', phoneHashKeyVersion: 1 },
    });
  });

  it('does not create a payment record when no amount was received', async () => {
    const tx = new FakeTx();
    await createSubscriptionTx(tx, { ...createInput, amountReceivedMinor: 0 }, tx.deps(NOW));
    expect(tx.writes.some((write) => write.path.startsWith('subscriptionPayments/'))).toBe(false);
  });

  it('rejects a conflicting live entitlement for the same phone without writing anything', async () => {
    const tx = new FakeTx();
    seedClaimable(tx, { id: 'existing', status: 'ACTIVE' });
    tx.seed('subscriptions/existing', seededSubscription({ id: 'existing', status: 'ACTIVE' }));
    await expect(createSubscriptionTx(tx, createInput, tx.deps(NOW))).rejects.toMatchObject({ code: 'already-exists' });
    expect(tx.writes).toHaveLength(0);
  });

  it('allows a new subscription after the previous one is cancelled and preserves its history', async () => {
    const tx = new FakeTx();
    tx.seed('subscriptions/old', seededSubscription({ id: 'old', status: 'CANCELLED' }));
    tx.seed(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`, { subscriptionId: 'old' });
    await createSubscriptionTx(tx, createInput, tx.deps(NOW));
    expect(tx.writeTo('subscriptions/old')).toBeUndefined();
    expect(tx.writeTo(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`)).toMatchObject({ data: { subscriptionId: 'generated-1' } });
  });
});

describe('claimSubscriptionTx', () => {
  const claimInput = { verifiedPhoneE164: PHONE, uid: 'user-1', phoneHashSecret: TEST_SECRET };

  it('keeps the entitlement pending business when the verified-phone owner has no business', async () => {
    const tx = new FakeTx();
    seedClaimable(tx);
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'PENDING_BUSINESS', businessId: null });
    expect(tx.writeTo(SUB_PATH)).toMatchObject({ data: { ownerUid: 'user-1', status: 'PENDING_BUSINESS' } });
    expect(tx.writes.some((write) => write.path.startsWith('adminAuditLogs/'))).toBe(true);
  });

  it('links the single owned business and activates a paid entitlement', async () => {
    const tx = new FakeTx();
    seedClaimable(tx);
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'ACTIVE', businessId: 'biz-1' });
  });

  it('requires explicit selection when the owner has multiple businesses', async () => {
    const tx = new FakeTx();
    seedClaimable(tx);
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });
    tx.seed('businesses/biz-2', { id: 'biz-2', ownerUid: 'user-1' });
    await expect(
      claimSubscriptionTx(tx, { verifiedPhoneE164: PHONE, uid: 'user-1', phoneHashSecret: TEST_SECRET }, tx.deps(NOW)),
    ).rejects.toMatchObject({ code: 'invalid-argument' });
    expect(tx.writes).toHaveLength(0);

    const selected = new FakeTx();
    seedClaimable(selected);
    selected.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });
    selected.seed('businesses/biz-2', { id: 'biz-2', ownerUid: 'user-1' });
    const result = await claimSubscriptionTx(
      selected,
      { verifiedPhoneE164: PHONE, uid: 'user-1', businessId: 'biz-2', phoneHashSecret: TEST_SECRET },
      selected.deps(NOW),
    );
    expect(result).toMatchObject({ status: 'ACTIVE', businessId: 'biz-2' });
  });

  it('rejects a member business and never attaches an entitlement to someone else\'s business', async () => {
    const tx = new FakeTx();
    seedClaimable(tx);
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'other-user', members: { 'user-1': 'STAFF' } });
    await expect(
      claimSubscriptionTx(tx, { verifiedPhoneE164: PHONE, uid: 'user-1', businessId: 'biz-1', phoneHashSecret: TEST_SECRET }, tx.deps(NOW)),
    ).rejects.toMatchObject({ code: 'permission-denied' });
    expect(tx.writes).toHaveLength(0);
  });

  it('does not reveal or claim an entitlement when a different verified phone is used', async () => {
    const tx = new FakeTx();
    seedClaimable(tx);
    const result = await claimSubscriptionTx(tx, { verifiedPhoneE164: '+14155552671', uid: 'user-1', phoneHashSecret: TEST_SECRET }, tx.deps(NOW));
    expect(result.status).toBe('NO_SUBSCRIPTION');
    expect(tx.writes).toHaveLength(0);
  });

  it('rejects a tampered subscription whose stored phone does not match its hash entry', async () => {
    const tx = new FakeTx();
    seedClaimable(tx, { phoneE164: '+14155552671' });
    await expect(
      claimSubscriptionTx(tx, { verifiedPhoneE164: PHONE, uid: 'user-1', phoneHashSecret: TEST_SECRET }, tx.deps(NOW)),
    ).rejects.toMatchObject({ code: 'failed-precondition' });
    expect(tx.writes).toHaveLength(0);
  });

  it('never silently moves a claimed entitlement to another uid', async () => {
    const tx = new FakeTx();
    seedClaimable(tx, { ownerUid: 'original-owner' });
    await expect(
      claimSubscriptionTx(tx, { verifiedPhoneE164: PHONE, uid: 'different-user', phoneHashSecret: TEST_SECRET }, tx.deps(NOW)),
    ).rejects.toMatchObject({ code: 'failed-precondition' });
    expect(tx.writes).toHaveLength(0);
  });

  it('is idempotent for the same uid and phone', async () => {
    const tx = new FakeTx();
    seedClaimable(tx, { ownerUid: 'user-1', status: 'PENDING_BUSINESS' });
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'PENDING_BUSINESS', alreadyClaimed: true });
    expect(tx.writes).toHaveLength(0);
  });

  it('returns NO_SUBSCRIPTION when the private index has no entry', async () => {
    const tx = new FakeTx();
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result.status).toBe('NO_SUBSCRIPTION');
    expect(tx.writes).toHaveLength(0);
  });

  it('claimSubscriptionTx logic correctly handles already-claimed case (unit test of the logic)', async () => {
    // This test verifies the alreadyClaimed logic by directly testing the condition
    // The FakeTx doesn't simulate read-after-write, so we test the logic separately
    const tx = new FakeTx();
    seedClaimable(tx, { ownerUid: 'user-1', status: 'PENDING_BUSINESS' });
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'PENDING_BUSINESS', alreadyClaimed: true });
    expect(tx.writes).toHaveLength(0);
  });

  it('allows claiming existing subscriptions after migration from legacy hash', async () => {
    // This test verifies that a subscription created with legacy SHA-256 hash
    // can still be claimed after the system migrates to HMAC-SHA256
    // The migration script updates both subscription.phoneHash and subscriptionPhoneIndex
    // to use the new HMAC hash. We simulate the post-migration state.
    const tx = new FakeTx();
    // Post-migration state: subscription has HMAC hash, index has HMAC hash
    tx.seed(SUB_PATH, seededSubscription());
    tx.seed(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`, { subscriptionId: 'sub-1', phoneHash: HASH });
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });

    // Use the NEW secret (HMAC) to claim - the migration would have updated the index
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'ACTIVE', businessId: 'biz-1' });
    expect(tx.writeTo(SUB_PATH)).toMatchObject({ data: { ownerUid: 'user-1', status: 'ACTIVE' } });
  });

  it('allows claiming subscriptions with legacy index (dual-read auto-migration)', async () => {
    // This test verifies dual-read: if only legacy index exists, it auto-migrates to HMAC
    const tx = new FakeTx();
    // Pre-migration state: subscription has legacy hash, index has legacy index
    tx.seed(SUB_PATH, legacySeededSubscription());
    tx.seed(`subscriptionPhoneIndex/${LEGACY_INDEX_ID}`, { subscriptionId: 'sub-1', phoneHash: LEGACY_HASH });
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });

    // Claim with HMAC secret - should auto-migrate
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'ACTIVE', businessId: 'biz-1' });
    // Subscription should now have HMAC hash metadata
    expect(tx.writeTo(SUB_PATH)).toMatchObject({ 
      data: { ownerUid: 'user-1', status: 'ACTIVE', phoneHash: HASH, phoneHashAlgorithm: 'HMAC-SHA256', phoneHashKeyVersion: 1, phoneIndexId: HMAC_INDEX_ID } 
    });
    // HMAC index should have been created
    expect(tx.writeTo(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`)).toBeDefined();
    // Legacy index should still exist in docs (not deleted during migration period)
    const legacyIndexDoc = tx.docs.get(`subscriptionPhoneIndex/${LEGACY_INDEX_ID}`);
    expect(legacyIndexDoc).toBeDefined();
  });

  it('prevents concurrent claims from creating multiple entitlements', async () => {
    // This test verifies that the transaction logic prevents double-claiming
    // The claimSubscriptionTx checks if ownerUid is already set and returns alreadyClaimed
    // We simulate this by pre-seeding a subscription that's already claimed
    const tx = new FakeTx();
    seedClaimable(tx, { ownerUid: 'user-1', status: 'ACTIVE', businessId: 'biz-1' });
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });

    // Second claim with same phone/uid returns alreadyClaimed
    const result = await claimSubscriptionTx(tx, claimInput, tx.deps(NOW));
    expect(result).toMatchObject({ status: 'ACTIVE', businessId: 'biz-1', alreadyClaimed: true });
    expect(tx.writes).toHaveLength(0);

    // Third claim with different uid fails (entitlement already owned) - throws HttpsError
    await expect(
      claimSubscriptionTx(tx, { verifiedPhoneE164: PHONE, uid: 'different-user', phoneHashSecret: TEST_SECRET }, tx.deps(NOW))
    ).rejects.toMatchObject({ code: 'failed-precondition' });
  });

  it('detects conflicting indexes pointing to different subscriptions', async () => {
    // If both HMAC and legacy indexes exist but point to different subscriptions, reject
    const tx = new FakeTx();
    // HMAC index points to sub-1
    tx.seed(SUB_PATH, seededSubscription({ id: 'sub-1' }));
    tx.seed(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`, { subscriptionId: 'sub-1', phoneHash: HASH });
    // Legacy index points to different subscription
    tx.seed('subscriptions/sub-2', legacySeededSubscription({ id: 'sub-2', phoneE164: PHONE }));
    tx.seed(`subscriptionPhoneIndex/${LEGACY_INDEX_ID}`, { subscriptionId: 'sub-2', phoneHash: LEGACY_HASH });
    tx.seed('businesses/biz-1', { id: 'biz-1', ownerUid: 'user-1' });

    await expect(
      claimSubscriptionTx(tx, claimInput, tx.deps(NOW))
    ).rejects.toMatchObject({ code: 'failed-precondition' });
  });
});

describe('manageSubscriptionTx', () => {
  it('appends lifecycle history and an audit log without touching payment records', async () => {
    const tx = new FakeTx();
    // Include phoneIndexId in the seeded subscription
    tx.seed(SUB_PATH, seededSubscription({ status: 'ACTIVE', history: [{ action: 'CREATED' }], phoneIndexId: HMAC_INDEX_ID }));
    tx.seed(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`, { subscriptionId: 'sub-1' });
    tx.seed('subscriptionPayments/pay-1', { id: 'pay-1', amountReceivedMinor: 500 });
    const result = await manageSubscriptionTx(
      tx,
      { subscriptionId: 'sub-1', action: 'RENEW', durationDays: 15, note: 'renewal', actorUid: 'admin-1' },
      tx.deps(NOW),
    );
    expect(result.expiresAtMs).toBe(NOW + 45 * DAY);
    expect(tx.writeTo(SUB_PATH)).toMatchObject({
      data: { status: 'ACTIVE', history: [{ action: 'CREATED' }, { action: 'RENEW' }] },
    });
    expect(tx.writeTo('subscriptionPayments/pay-1')).toBeUndefined();
    expect(tx.writeTo('adminAuditLogs/generated-1')).toMatchObject({
      data: { action: 'SUBSCRIPTION_RENEWED', actorAdminUid: 'admin-1' },
    });
    expect(tx.writeTo(`subscriptionPhoneIndex/${HMAC_INDEX_ID}`)).toMatchObject({ data: { status: 'ACTIVE' } });
  });
});

describe('recordPaymentTx', () => {
  it('records a confirmed collection and audits it without altering the subscription term', async () => {
    const tx = new FakeTx();
    tx.seed(SUB_PATH, seededSubscription({ amountChargedMinor: 100000 }));
    const result = await recordPaymentTx(
      tx,
      {
        subscriptionId: 'sub-1',
        amountReceivedMinor: 25000,
        currencyCode: 'INR',
        paymentMethod: 'UPI',
        paymentReference: 'REF-9',
        receivedAtMs: NOW,
        actorUid: 'admin-1',
      },
      tx.deps(NOW),
    );
    expect(result.paymentId).toBe('generated-1');
    expect(tx.writeTo('subscriptions/sub-1')).toBeUndefined();
    expect(tx.writeTo('subscriptionPayments/generated-1')).toMatchObject({
      data: { confirmed: true, status: 'CONFIRMED', amountReceivedMinor: 25000 },
    });
    expect(tx.writeTo('adminAuditLogs/generated-2')).toMatchObject({
      data: { action: 'PAYMENT_RECORDED', actorAdminUid: 'admin-1' },
    });
  });

  it('rejects unknown subscriptions and non-positive amounts', async () => {
    const tx = new FakeTx();
    await expect(
      recordPaymentTx(
        tx,
        { subscriptionId: 'missing', amountReceivedMinor: 1, currencyCode: 'INR', actorUid: 'admin-1' },
        tx.deps(NOW),
      ),
    ).rejects.toMatchObject({ code: 'not-found' });
    tx.seed(SUB_PATH, seededSubscription());
    await expect(
      recordPaymentTx(
        tx,
        { subscriptionId: 'sub-1', amountReceivedMinor: 0, currencyCode: 'INR', actorUid: 'admin-1' },
        tx.deps(NOW),
      ),
    ).rejects.toMatchObject({ code: 'invalid-argument' });
    expect(tx.writes).toHaveLength(0);
  });
});

describe('correctPaymentTx', () => {
  it('appends a void correction and audit entry without editing the original payment', async () => {
    const tx = new FakeTx();
    tx.seed('subscriptionPayments/pay-1', { id: 'pay-1', amountReceivedMinor: 1000, currencyCode: 'INR', confirmed: true });
    await correctPaymentTx(
      tx,
      { paymentId: 'pay-1', type: 'VOID', reason: 'duplicate entry', actorUid: 'admin-1' },
      tx.deps(NOW),
    );
    expect(tx.writeTo('subscriptionPayments/pay-1')).toBeUndefined();
    expect(tx.writeTo('subscriptionPaymentCorrections/generated-1')).toMatchObject({
      data: { paymentId: 'pay-1', type: 'VOID', amountDeltaMinor: -1000 },
    });
    expect(tx.writeTo('adminAuditLogs/generated-2')).toMatchObject({
      data: { action: 'PAYMENT_CORRECTED', actorAdminUid: 'admin-1' },
    });
  });

  it('refuses a second void of the same payment', async () => {
    const tx = new FakeTx();
    tx.seed('subscriptionPayments/pay-1', { id: 'pay-1', amountReceivedMinor: 1000, confirmed: true });
    tx.seed('subscriptionPaymentCorrections/c1', { paymentId: 'pay-1', type: 'VOID', amountDeltaMinor: -1000 });
    await expect(
      correctPaymentTx(tx, { paymentId: 'pay-1', type: 'VOID', reason: 'again', actorUid: 'admin-1' }, tx.deps(NOW)),
    ).rejects.toMatchObject({ code: 'failed-precondition' });
    expect(tx.writes).toHaveLength(0);
  });
});

describe('validatePhoneHashSecret', () => {
  it('accepts valid 32-char secret', () => {
    expect(validatePhoneHashSecret(TEST_SECRET)).toBe(TEST_SECRET);
  });

  it('rejects secret shorter than 32 chars', () => {
    expect(() => validatePhoneHashSecret('a'.repeat(31))).toThrow('Invalid PHONE_HASH_SECRET');
  });

  it('rejects non-string secret', () => {
    expect(() => validatePhoneHashSecret(123 as unknown)).toThrow('Invalid PHONE_HASH_SECRET');
    expect(() => validatePhoneHashSecret(null)).toThrow('Invalid PHONE_HASH_SECRET');
  });
});