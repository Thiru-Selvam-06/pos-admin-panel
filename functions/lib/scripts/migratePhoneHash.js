"use strict";
/**
 * Migration script to convert legacy plain SHA-256 phone hashes to HMAC-SHA256.
 *
 * This script implements a staged, resumable migration with checkpointing.
 *
 * Usage:
 *   # Dry run (default, no modifications)
 *   npx ts-node functions/src/scripts/migratePhoneHash.ts --dry-run
 *
 *   # Execute migration
 *   npx ts-node functions/src/scripts/migratePhoneHash.ts --execute
 *
 *   # Resume from checkpoint
 *   npx ts-node functions/src/scripts/migratePhoneHash.ts --execute --resume
 *
 * Requires PHONE_HASH_SECRET to be set in environment or Google Secret Manager.
 */
Object.defineProperty(exports, "__esModule", { value: true });
exports.runMigration = runMigration;
exports.legacyHashPhoneE164 = legacyHashPhoneE164;
exports.hmacHashPhoneE164 = hmacHashPhoneE164;
exports.normalizePhoneE164 = normalizePhoneE164;
exports.legacyIndexId = getLegacyIndexIds;
exports.hmacIndexId = hmacIndexId;
const app_1 = require("firebase-admin/app");
const firestore_1 = require("firebase-admin/firestore");
const node_crypto_1 = require("node:crypto");
const max_1 = require("libphonenumber-js/max");
const secret_manager_1 = require("@google-cloud/secret-manager");
const node_crypto_2 = require("node:crypto");
// Configuration
const BATCH_SIZE = 100;
const MAX_CONCURRENT = 5;
const CHECKPOINT_COLLECTION = 'systemConfig';
const CHECKPOINT_DOC = 'phoneHashMigration';
const MIGRATION_VERSION = 1;
const LOCK_LEASE_MS = 5 * 60 * 1000; // 5 minute lease
const MIGRATION_PROCESS_ID = (0, node_crypto_2.randomUUID)();
let db;
let secret;
let dryRun = true;
let resume = false;
// Initialize Firebase Admin
function initializeFirebase() {
    if ((0, app_1.getApps)().length === 0) {
        (0, app_1.initializeApp)();
    }
    db = (0, firestore_1.getFirestore)();
}
// Fetch secret from Google Secret Manager or environment
async function fetchSecret() {
    const envSecret = process.env.PHONE_HASH_SECRET;
    if (envSecret) {
        return envSecret;
    }
    try {
        const client = new secret_manager_1.SecretManagerServiceClient();
        const projectId = process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT;
        if (!projectId) {
            throw new Error('GOOGLE_CLOUD_PROJECT not set');
        }
        const name = `projects/${projectId}/secrets/PHONE_HASH_SECRET/versions/latest`;
        const [accessResponse] = await client.accessSecretVersion({ name });
        const secretValue = accessResponse.payload?.data?.toString();
        if (!secretValue) {
            throw new Error('Secret value is empty');
        }
        return secretValue;
    }
    catch (error) {
        throw new Error(`Failed to fetch PHONE_HASH_SECRET: ${error instanceof Error ? error.message : String(error)}`);
    }
}
// Validate secret
function validateSecret(secret) {
    if (!secret || typeof secret !== 'string') {
        throw new Error('PHONE_HASH_SECRET must be a non-empty string');
    }
    if (Buffer.byteLength(secret, 'utf8') < 32) {
        throw new Error('PHONE_HASH_SECRET must be at least 32 bytes');
    }
}
// Normalization using libphonenumber-js (matches production code)
function normalizePhoneE164(input) {
    if (typeof input !== 'string' || !input.trim()) {
        return null;
    }
    const parsed = (0, max_1.parsePhoneNumberFromString)(input.trim(), 'IN');
    if (!parsed || !parsed.isValid()) {
        return null;
    }
    if (parsed.ext) {
        return null;
    }
    // Additional validation: Indian mobile numbers must start with 6-9
    if (parsed.country === 'IN') {
        const nationalNumber = parsed.nationalNumber;
        if (nationalNumber && !/^[6-9]\d{9}$/.test(nationalNumber)) {
            return null;
        }
    }
    return parsed.number;
}
// Hash functions
function legacyHashPhoneE164(phoneE164) {
    return (0, node_crypto_1.createHash)('sha256').update(phoneE164, 'utf8').digest('hex');
}
function hmacHashPhoneE164(phoneE164) {
    return (0, node_crypto_1.createHmac)('sha256', secret).update(phoneE164, 'utf8').digest('hex');
}
/** Legacy index ID - tries both prefixed and non-prefixed formats */
function getLegacyIndexIds(phoneE164) {
    const normalized = normalizePhoneE164(phoneE164);
    if (!normalized)
        return [];
    const legacyHash = (0, node_crypto_1.createHash)('sha256').update(normalized, 'utf8').digest('hex');
    const rawHash = (0, node_crypto_1.createHash)('sha256').update(normalized, 'utf8').digest('hex');
    // Try both prefixed and non-prefixed (for compatibility with different legacy versions)
    return [
        `sha256_${legacyHash}`, // Current prefixed format
        legacyHash, // Non-prefixed format
        `sha256_${rawHash}`, // Alternative prefixed
        rawHash, // Alternative non-prefixed
    ];
}
function hmacIndexId(phoneE164) {
    const normalized = normalizePhoneE164(phoneE164);
    if (!normalized)
        throw new Error('Invalid phone for HMAC index');
    const hash = (0, node_crypto_1.createHmac)('sha256', secret).update(normalized, 'utf8').digest('hex');
    return `hmac_v1_${hash}`;
}
// Migration checkpoint functions with process ID and lease
async function acquireLock() {
    const checkpointRef = db.collection(CHECKPOINT_COLLECTION).doc(CHECKPOINT_DOC);
    const now = Date.now();
    const leaseExpiry = now + LOCK_LEASE_MS;
    const result = await db.runTransaction(async (tx) => {
        const doc = await tx.get(checkpointRef);
        const data = doc.data();
        if (data && data.status === 'running') {
            // Check if lease has expired
            if (data.leaseExpiry && data.leaseExpiry > now) {
                return false; // Another active migration
            }
            // Lease expired, we can take over
        }
        tx.set(checkpointRef, {
            status: 'running',
            version: MIGRATION_VERSION,
            processId: MIGRATION_PROCESS_ID,
            leaseExpiry,
            lastProcessedDocId: null,
            totalScanned: 0,
            migrated: 0,
            alreadyMigrated: 0,
            skipped: 0,
            failed: 0,
            conflicts: 0,
            startedAt: now,
            updatedAt: now,
            errors: [],
        }, { merge: true });
        return true;
    });
    return result;
}
async function renewLease() {
    const checkpointRef = db.collection(CHECKPOINT_COLLECTION).doc(CHECKPOINT_DOC);
    const now = Date.now();
    const leaseExpiry = now + LOCK_LEASE_MS;
    await db.runTransaction(async (tx) => {
        const doc = await tx.get(checkpointRef);
        const data = doc.data();
        if (!data || data.processId !== MIGRATION_PROCESS_ID) {
            throw new Error('Migration lock lost - another process took over');
        }
        tx.set(checkpointRef, {
            leaseExpiry,
            updatedAt: now,
        }, { merge: true });
    });
}
async function releaseLock(success, finalData) {
    const checkpointRef = db.collection(CHECKPOINT_COLLECTION).doc(CHECKPOINT_DOC);
    await db.runTransaction(async (tx) => {
        const doc = await tx.get(checkpointRef);
        const data = doc.data();
        if (!data || data.processId !== MIGRATION_PROCESS_ID) {
            // Lock already lost, don't overwrite
            return;
        }
        tx.set(checkpointRef, {
            ...finalData,
            status: success ? 'completed' : 'failed',
            updatedAt: Date.now(),
        }, { merge: true });
    });
}
async function loadCheckpoint() {
    const checkpointRef = db.collection(CHECKPOINT_COLLECTION).doc(CHECKPOINT_DOC);
    const doc = await checkpointRef.get();
    if (!doc.exists)
        return null;
    return doc.data();
}
async function updateCheckpoint(data) {
    const checkpointRef = db.collection(CHECKPOINT_COLLECTION).doc(CHECKPOINT_DOC);
    await db.runTransaction(async (tx) => {
        const doc = await tx.get(checkpointRef);
        const existing = doc.data();
        if (!existing || existing.processId !== MIGRATION_PROCESS_ID) {
            throw new Error('Migration lock lost - cannot update checkpoint');
        }
        tx.set(checkpointRef, { ...data, updatedAt: Date.now() }, { merge: true });
    });
}
// Process a single subscription
async function processSubscription(subDoc, report) {
    const subData = subDoc.data();
    const subId = subDoc.id;
    const phoneE164 = subData.phoneE164;
    const currentPhoneHash = subData.phoneHash;
    if (!phoneE164) {
        report.missingPhone++;
        report.errors.push(`Subscription ${subId}: missing phoneE164`);
        return;
    }
    const normalizedPhone = normalizePhoneE164(phoneE164);
    if (!normalizedPhone) {
        report.skipped++;
        report.errors.push(`Subscription ${subId}: invalid phoneE164 format: ${phoneE164}`);
        return;
    }
    const hmacHash = (0, node_crypto_1.createHmac)('sha256', secret).update(normalizedPhone, 'utf8').digest('hex');
    const hmacIdxId = `hmac_v1_${hmacHash}`;
    // Check if already migrated
    if (currentPhoneHash === hmacHash) {
        const hmacIndex = await db.collection('subscriptionPhoneIndex').doc(hmacIdxId).get();
        if (hmacIndex.exists && hmacIndex.data()?.subscriptionId === subId) {
            report.alreadyMigrated++;
            return;
        }
        // Index missing - will be created below
    }
    // Try to find legacy index (try multiple formats)
    const legacyIndexIds = getLegacyIndexIds(phoneE164);
    let legacyIndex = null;
    let matchedLegacyId = null;
    for (const lid of legacyIndexIds) {
        const doc = await db.collection('subscriptionPhoneIndex').doc(lid).get();
        if (doc.exists) {
            const data = doc.data();
            if (data) {
                legacyIndex = { id: doc.id, data };
                matchedLegacyId = lid;
                break;
            }
        }
    }
    if (!legacyIndex) {
        report.legacyHashMismatch++;
        report.errors.push(`Subscription ${subId}: no legacy index found for ${normalizedPhone}`);
        return;
    }
    // Verify legacy index points to this subscription
    if (legacyIndex.data.subscriptionId !== subId) {
        report.conflicts++;
        report.errors.push(`Subscription ${subId}: legacy index ${matchedLegacyId} points to ${legacyIndex.data.subscriptionId}`);
        return;
    }
    // Check for HMAC index conflicts
    const hmacIndex = await db.collection('subscriptionPhoneIndex').doc(hmacIdxId).get();
    if (hmacIndex.exists) {
        const hmacSubId = hmacIndex.data()?.subscriptionId;
        if (hmacSubId && hmacSubId !== subId) {
            report.conflicts++;
            report.errors.push(`Subscription ${subId}: HMAC index conflicts with ${hmacSubId}`);
            return;
        }
    }
    if (dryRun) {
        report.migrated++;
        return;
    }
    // Execute migration in a transaction
    await db.runTransaction(async (tx) => {
        const subRef = db.collection('subscriptions').doc(subId);
        const subSnapshot = await tx.get(subRef);
        if (!subSnapshot.exists)
            throw new Error(`Subscription ${subId} not found`);
        const freshData = subSnapshot.data();
        if (freshData.phoneE164 !== phoneE164)
            throw new Error(`Phone changed for ${subId}`);
        // Update subscription with HMAC hash and metadata
        tx.update(subRef, {
            phoneHash: hmacHash,
            phoneHashAlgorithm: 'HMAC-SHA256',
            phoneHashKeyVersion: 1,
            phoneIndexId: hmacIdxId,
            updatedAtMs: Date.now(),
        });
        // Create HMAC index
        tx.set(db.collection('subscriptionPhoneIndex').doc(hmacIdxId), {
            phoneHash: hmacHash,
            subscriptionId: subId,
            status: freshData.status,
            updatedAtMs: Date.now(),
        });
        // Update payments with new hash - need to find by all possible legacy hashes
        for (const lid of legacyIndexIds) {
            const payments = await db.collection('subscriptionPayments').where('phoneHash', '==', lid).get();
            for (const paymentDoc of payments.docs) {
                tx.update(paymentDoc.ref, { phoneHash: hmacHash });
            }
        }
        // Note: We intentionally KEEP the legacy index document for verification period
    });
    report.migrated++;
}
// Lease renewal loop
let leaseRenewalInterval = null;
function startLeaseRenewal() {
    leaseRenewalInterval = setInterval(async () => {
        try {
            await renewLease();
        }
        catch (error) {
            console.error('Failed to renew lease:', error);
            process.exit(1);
        }
    }, LOCK_LEASE_MS / 3); // Renew at 1/3 of lease time
}
function stopLeaseRenewal() {
    if (leaseRenewalInterval) {
        clearInterval(leaseRenewalInterval);
        leaseRenewalInterval = null;
    }
}
// Main migration function
async function runMigration() {
    const report = {
        totalScanned: 0,
        migrated: 0,
        alreadyMigrated: 0,
        skipped: 0,
        failed: 0,
        conflicts: 0,
        missingPhone: 0,
        legacyHashMismatch: 0,
        errors: [],
    };
    console.log(`Starting phone hash migration (dryRun: ${dryRun}, processId: ${MIGRATION_PROCESS_ID})`);
    const startTime = Date.now();
    // Acquire lock
    const lockAcquired = await acquireLock();
    if (!lockAcquired) {
        throw new Error('Another migration is already running (active lease)');
    }
    startLeaseRenewal();
    let lastDocId = null;
    if (resume) {
        const checkpoint = await loadCheckpoint();
        if (checkpoint?.lastProcessedDocId) {
            lastDocId = checkpoint.lastProcessedDocId;
            console.log(`Resuming from checkpoint: ${lastDocId}`);
        }
    }
    try {
        while (true) {
            let query = db.collection('subscriptions')
                .orderBy(firestore_1.FieldPath.documentId())
                .limit(BATCH_SIZE);
            if (lastDocId) {
                const lastDoc = await db.collection('subscriptions').doc(lastDocId).get();
                if (lastDoc.exists) {
                    query = query.startAfter(lastDoc);
                }
            }
            const snapshot = await query.get();
            if (snapshot.empty)
                break;
            console.log(`Processing batch of ${snapshot.docs.length} subscriptions...`);
            // Process with controlled concurrency
            const queue = [...snapshot.docs];
            const running = [];
            for (const doc of queue) {
                const promise = processSubscription(doc, report).finally(() => {
                    const idx = running.indexOf(promise);
                    if (idx >= 0)
                        running.splice(idx, 1);
                });
                running.push(promise);
                if (running.length >= MAX_CONCURRENT) {
                    await Promise.race(running);
                }
            }
            await Promise.all(running);
            lastDocId = snapshot.docs[snapshot.docs.length - 1].id;
            report.totalScanned += snapshot.docs.length;
            // Update checkpoint periodically
            if (!dryRun) {
                await updateCheckpoint({
                    lastProcessedDocId: lastDocId,
                    totalScanned: report.totalScanned,
                    migrated: report.migrated,
                    alreadyMigrated: report.alreadyMigrated,
                    skipped: report.skipped,
                    failed: report.failed,
                    conflicts: report.conflicts,
                });
            }
            console.log(`  Scanned: ${report.totalScanned}, Migrated: ${report.migrated}, Already: ${report.alreadyMigrated}, Skipped: ${report.skipped}, Conflicts: ${report.conflicts}`);
        }
        console.log('\nMigration completed successfully!');
        console.log(`Total time: ${((Date.now() - startTime) / 1000).toFixed(2)}s`);
        return report;
    }
    catch (error) {
        console.error('Migration failed:', error);
        throw error;
    }
    finally {
        stopLeaseRenewal();
        await releaseLock(report.errors.length === 0, {
            lastProcessedDocId: lastDocId,
            totalScanned: report.totalScanned,
            migrated: report.migrated,
            alreadyMigrated: report.alreadyMigrated,
            skipped: report.skipped,
            failed: report.failed,
            conflicts: report.conflicts,
            errors: report.errors,
        });
    }
}
// Print report
function printReport(report) {
    console.log('\n=== MIGRATION REPORT ===');
    console.log(`Total subscriptions scanned: ${report.totalScanned}`);
    console.log(`Already migrated: ${report.alreadyMigrated}`);
    console.log(`Legacy records requiring migration: ${report.migrated}`);
    console.log(`Missing phone number: ${report.missingPhone}`);
    console.log(`Legacy hash mismatches: ${report.legacyHashMismatch}`);
    console.log(`Index conflicts: ${report.conflicts}`);
    console.log(`Records eligible for migration: ${report.migrated}`);
    console.log(`Errors: ${report.errors.length}`);
    if (report.errors.length > 0) {
        console.log('\nErrors (first 10):');
        report.errors.slice(0, 10).forEach(e => console.log(`  - ${e}`));
    }
}
// CLI entry point
async function main() {
    const args = process.argv.slice(2);
    dryRun = !args.includes('--execute');
    resume = args.includes('--resume');
    if (args.includes('--help') || args.includes('-h')) {
        console.log(`
Phone Hash Migration Script

Usage:
  npx ts-node functions/src/scripts/migratePhoneHash.ts [options]

Options:
  --dry-run       Default. Scan only, no modifications.
  --execute       Actually perform the migration.
  --resume        Resume from last checkpoint.
  --help, -h      Show this help.

Environment:
  PHONE_HASH_SECRET           HMAC secret (required for --execute)
  GOOGLE_CLOUD_PROJECT       GCP project ID (for Secret Manager)
`);
        process.exit(0);
    }
    if (!dryRun) {
        console.log('Fetching PHONE_HASH_SECRET...');
        secret = await fetchSecret();
        validateSecret(secret);
        console.log('Secret validated.');
    }
    initializeFirebase();
    try {
        const report = await runMigration();
        printReport(report);
        process.exit(report.errors.length > 0 ? 1 : 0);
    }
    catch (error) {
        console.error('Fatal error:', error);
        process.exit(1);
    }
}
if (require.main === module) {
    main().catch(console.error);
}
//# sourceMappingURL=migratePhoneHash.js.map