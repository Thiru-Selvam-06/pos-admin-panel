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
interface MigrationReport {
    totalScanned: number;
    migrated: number;
    alreadyMigrated: number;
    skipped: number;
    failed: number;
    conflicts: number;
    missingPhone: number;
    legacyHashMismatch: number;
    errors: string[];
}
declare function normalizePhoneE164(input: unknown): string | null;
declare function legacyHashPhoneE164(phoneE164: string): string;
declare function hmacHashPhoneE164(phoneE164: string): string;
/** Legacy index ID - tries both prefixed and non-prefixed formats */
declare function getLegacyIndexIds(phoneE164: string): string[];
declare function hmacIndexId(phoneE164: string): string;
declare function runMigration(): Promise<MigrationReport>;
export { runMigration, legacyHashPhoneE164, hmacHashPhoneE164, normalizePhoneE164, getLegacyIndexIds as legacyIndexId, hmacIndexId };
