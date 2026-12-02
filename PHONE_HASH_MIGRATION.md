# Phone Hash Migration: SHA-256 to HMAC-SHA256

This document describes the migration from plain SHA-256 phone hashes to HMAC-SHA256 with a server-side secret.

## Overview

**Current State**: Phone numbers are hashed using plain SHA-256 and stored as index document IDs in `subscriptionPhoneIndex`.

**Target State**: Phone numbers are hashed using HMAC-SHA256 with a secret from Firebase Secret Manager. Index IDs are versioned: `hmac_v1_<64-char-hex>`.

## Architecture Changes

### 1. Phone Hashing (`functions/src/lib/phone.ts`)

```typescript
// New HMAC-SHA256 with secret validation
export function hashPhoneE164(phoneE164: string, secret: string): string {
  const validatedSecret = validatePhoneHashSecret(secret);
  return createHmac('sha256', validatedSecret).update(phoneE164, 'utf8').digest('hex');
}

// Versioned index ID helper
export function phoneIndexId(phoneE164: string, secret: string): string {
  const hash = hashPhoneE164(phoneE164, secret);
  return `hmac_v${PHONE_HASH_KEY_VERSION}_${hash}`;
}

// Legacy helper for migration
export function legacyPhoneIndexId(phoneE164: string): string {
  const hash = createHash('sha256').update(phoneE164, 'utf8').digest('hex');
  return `sha256_${hash}`;
}
```

### 2. Secret Management (`functions/src/index.ts`)

```typescript
import { defineSecret } from 'firebase-functions/params';

export const PHONE_HASH_SECRET = defineSecret('PHONE_HASH_SECRET');
```

Bound to 4 Cloud Functions:
- `createSubscription`
- `claimSubscription`
- `getMyEntitlement`
- `linkMySubscription`

### 3. Dual-Read Compatibility (Auto-Migration)

`claimSubscriptionTx` implements dual-read:
1. Try HMAC index first (`hmac_v1_...`)
2. Fall back to legacy index (`sha256_...`)
3. If legacy index found → auto-migrate in same transaction
4. Create HMAC index, update subscription metadata
4. **Retain legacy index** for 30-day verification period

### 4. Conflict Detection

If both HMAC and legacy indexes exist but point to different subscriptions → `failed-precondition` error.

## Migration Process

### Prerequisites

1. **Set the secret** in Firebase Secret Manager:
   ```bash
   # Generate a 32+ byte secret
   openssl rand -hex 32
   
   # Set in Secret Manager
   firebase functions:secrets:set PHONE_HASH_SECRET
   # Paste the generated secret when prompted
   ```

2. **Deploy functions** (with secret binding):
   ```bash
   firebase deploy --only functions
   ```

3. **Verify deployment** - test subscription creation/claiming works.

### Migration Script

Location: `functions/src/scripts/migratePhoneHash.ts`

#### Phase A: Dry Run (Default)

```bash
# Uses PHONE_HASH_SECRET from environment or Secret Manager
export PHONE_HASH_SECRET="your-secret-here"
npx ts-node functions/src/scripts/migratePhoneHash.ts --dry-run
```

Output:
```
=== MIGRATION REPORT ===
Total subscriptions scanned: 120
Already migrated: 0
Legacy records requiring migration: 115
Missing phone number: 2
Legacy hash mismatches: 1
Index conflicts: 2
Records eligible for migration: 115
Errors: 3
```

Records with conflicts or mismatches are **not modified** - marked for manual review.

#### Phase B: Execute Migration

```bash
# Resume from checkpoint if interrupted
npx ts-node functions/src/scripts/migratePhoneHash.ts --execute --resume

# Or fresh run
npx ts-node functions/src/scripts/migratePhoneHash.ts --execute
```

Features:
- **Resumable**: Checkpoint saved to `systemConfig/phoneHashMigration`
- **Concurrent-safe**: Lock prevents concurrent migrations
- **Per-record transactions**: Each subscription migrated atomically
- **Batched**: Processes 100 subscriptions at a time, max 5 concurrent
- **Idempotent**: Re-running skips already-migrated records

#### Phase C: Verification & Cleanup

After migration:
1. **Verify** all subscriptions claimable with HMAC
2. **Monitor** for 30 days
3. **Cleanup** legacy indexes (separate command, not implemented yet):
   ```bash
   # Only after verification period
   npx ts-node functions/src/scripts/cleanupLegacyIndexes.ts --execute
   ```

## Data Model Changes

### Subscription Document
New fields:
```typescript
{
  phoneHash: "hmac_sha256_digest",
  phoneHashAlgorithm: "HMAC-SHA256",
  phoneHashKeyVersion: 1,
  phoneIndexId: "hmac_v1_<digest>",  // Full index ID for efficient lookups
  // ... existing fields
}
```

### Index Documents
- **New**: `subscriptionPhoneIndex/hmac_v1_<64-char-hex>`
- **Legacy**: `subscriptionPhoneIndex/sha256_<64-char-hex>` (retained during migration)

## Security Rules

No changes required. Existing rules already block all client access to `subscriptionPhoneIndex`:

```javascript
match /subscriptionPhoneIndex/{phoneHash} {
  allow read, write: if false;
}
```

All hashing happens server-side in Cloud Functions.

## Testing

Run all tests:
```bash
cd functions
npm test
npm run build
npm run lint
```

Test coverage includes:
- HMAC consistency (same phone + secret = same hash)
- Secret validation (rejects short/missing/non-string)
- Dual-read auto-migration
- Conflict detection
- Concurrent claim protection
- Legacy index auto-migration

## Rollback Procedure

If issues detected after deployment:

1. **Immediate**: Disable affected functions in Firebase Console
2. **Revert code**: Deploy previous version without HMAC
3. **Data**: Legacy indexes preserved → no data loss
4. **Re-migrate**: Fix issues, re-run migration

## Secret Rotation (Future)

To rotate the HMAC secret:
1. Generate new secret v2
2. Deploy migration script for v1→v2 (similar pattern)
3. Use key version field for gradual transition
4. Update `PHONE_HASH_KEY_VERSION` constant

## Commands Summary

```bash
# Development
cd functions
npm test                    # Run all tests
npm run build               # TypeScript compile
npm run lint                # Type check

# Migration
export PHONE_HASH_SECRET="..."
npx ts-node functions/src/scripts/migratePhoneHash.ts --dry-run
npx ts-node functions/src/scripts/migratePhoneHash.ts --execute --resume

# Deployment
firebase functions:secrets:set PHONE_HASH_SECRET
firebase deploy --only functions
```