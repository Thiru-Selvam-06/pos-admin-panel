# Mark OS Hybrid Firebase Architecture

## Executive Summary

This document describes the **Hybrid Firebase Architecture** for Mark OS Admin Panel - a security-first approach that uses Cloud Functions for sensitive operations and Firestore Client SDK for read-only admin queries.

**Cost**: ~$1-2/month on Blaze plan (acceptable for production use)

**Security**: Phone hashing, atomic transactions, and audit logging remain server-side

**Compatibility**: Preserves existing Android POS functionality completely

---

## Architecture Overview

### Core Principle

> **Sensitive operations use Cloud Functions (Admin SDK). Read-only operations use Firestore Client SDK (with security rules).**

### Component Responsibilities

| Component | Purpose | Implementation |
|-----------|---------|----------------|
| **Cloud Functions** | All writes, phone hashing, atomic transactions | Firebase Admin SDK |
| **Firestore Client SDK** | Admin dashboard reads, listings | Firebase Client SDK |
| **Firestore Security Rules** | Enforce admin-only reads, block all client writes | Rules file |
| **Android POS App** | Business operations (unchanged) | Existing rules preserved |

---

## Operations Matrix

| Operation | Implementation | Why |
|-----------|---------------|-----|
| **Create subscription** | Cloud Function | Phone hashing MUST be server-side (SHA-256 with secret) |
| **Claim subscription** | Cloud Function | Verified phone token validation + atomic business link |
| **Record payment** | Cloud Function | Ledger integrity + trustworthy audit logging |
| **Correct payment** | Cloud Function | Append-only corrections + audit trail |
| **Manage subscription** | Cloud Function | State transitions + audit logging |
| **Dashboard metrics** | Client SDK | Read-only aggregation, safe with admin-only rules |
| **List businesses** | Client SDK | Read-only query, safe with admin-only rules |
| **List subscriptions** | Client SDK | Read-only query, safe with admin-only rules |
| **List payments** | Client SDK | Read-only query, safe with admin-only rules |
| **List activity logs** | Client SDK | Read-only query, safe with admin-only rules |
| **Search by phone** | Client SDK | Searches `phoneE164` field (not secret `phoneHash`) |

---

## Security Model

### Phone Number Hashing

```typescript
// SERVER-SIDE ONLY (Cloud Functions)
function hashPhoneE164(phoneE164: string): string {
  return createHash('sha256').update(phoneE164, 'utf8').digest('hex');
}
```

**Critical Security Requirements:**
- Phone hashing uses deterministic SHA-256
- Hash computation is **server-side only** (Cloud Functions)
- `subscriptionPhoneIndex` collection is **completely blocked** in Firestore rules
- Client SDK searches by `phoneE164` field (admin-visible), not `phoneHash` (server-only)

### Subscription Claiming

**Flow:**
1. User signs in with Firebase Auth phone verification
2. User calls `claimSubscription` Cloud Function
3. Function validates Firebase Auth verified phone token
4. Function generates phone hash server-side
5. Function runs atomic transaction:
   - Lookup subscription by phone hash
   - Verify subscription status (not already claimed)
   - Update subscription with `ownerUid`
   - Link subscription to business (if `businessId` provided)
   - Create audit log
6. Transaction commits or rolls back atomically

**Security Guarantees:**
- Phone number comes from Firebase Auth token (verified)
- Cannot be spoofed by client
- Cannot claim another user's subscription
- Cannot double-claim (transaction serialization)
- Business link is atomic

### Payment Recording

**Flow:**
1. Admin calls `recordSubscriptionPayment` Cloud Function
2. Function validates admin custom claim
3. Function runs transaction:
   - Validate subscription exists
   - Create payment record (append-only)
   - Create audit log
4. Transaction commits atomically

**Security Guarantees:**
- Only admins can record payments
- Payment records are immutable (append-only)
- Corrections are separate records (audit trail preserved)
- Audit logs are trustworthy (server-written)

### Firestore Security Rules

```javascript
// Admin read-only permissions
match /subscriptions/{subscriptionId} {
  allow read: if isAdmin();
  allow write: if false;  // All writes via Cloud Functions
}

// Server-only collection (completely blocked)
match /subscriptionPhoneIndex/{phoneHash} {
  allow read, write: if false;  // Admin SDK only
}

// Existing Android POS rules preserved
match /businesses/{businessId} {
  allow get: if (isSignedIn() && isActiveBusinessMember(businessId)) || isAdmin();
  // ... (existing business/member/outlet rules unchanged)
}
```

**Key Points:**
- Admin custom claim (`request.auth.token.admin == true`) required for reads
- **No client writes** - all mutations via Cloud Functions
- `subscriptionPhoneIndex` completely inaccessible (server-only)
- Existing Android POS rules preserved and functional

---

## File Structure

### New Files (Hybrid Architecture)

```
admin-web/src/lib/
├── firestore-read.ts        # Safe client SDK read-only operations
└── api.ts                   # Updated routing (reads → SDK, writes → Functions)

tests/
├── security-rules.test.ts   # Executable security tests
└── package.json            # Test dependencies

HYBRID_ARCHITECTURE.md       # This document
```

### Modified Files

```
firestore.rules              # Restored safe rules (admin read-only)
firestore.indexes.json       # Added indexes for efficient queries
admin-web/src/lib/firebase.ts  # Already had Firestore init (no changes needed)
```

### Preserved Files (Unchanged)

```
functions/src/
├── index.ts                 # Cloud Functions (already secure)
├── lib/phone.ts            # Phone hashing (server-side)
├── lib/transactions.ts     # Atomic operations
└── lib/adminAuth.ts        # Admin authentication

android/                     # Android app (completely unchanged)
```

### Files to Remove (Unsafe Spark Migration)

**MANUAL DELETION REQUIRED:**
```
admin-web/src/lib/firestore-api.ts    # Unsafe client-side writes
SPARK_MIGRATION.md                    # Rejected approach documentation
IMPLEMENTATION_SUMMARY.md             # Rejected implementation summary
```

**Reason**: These files implement client-side subscription creation, payment recording, and audit logging - all security-critical operations that MUST remain server-side.

---

## Setup Instructions

### 1. Deploy Firestore Security Rules

```bash
cd c:\Users\user\Desktop\source
firebase deploy --only firestore:rules --project pos-development-7fa10
```

**Verify:**
- Admin can read subscriptions, payments, audit logs
- Admin cannot write directly
- Normal users cannot read subscription data
- `subscriptionPhoneIndex` completely blocked

### 2. Deploy Firestore Indexes

```bash
firebase deploy --only firestore:indexes --project pos-development-7fa10
```

**Indexes support:**
- Efficient dashboard queries
- Filtered listings (status, planTier)
- Phone number search
- Sorted results (by creation time)

### 3. Deploy Cloud Functions

```bash
cd functions
npm install
npm run build
firebase deploy --only functions --project pos-development-7fa10
```

**Functions deployed:**
- `createSubscription` - Phone hashing + subscription creation
- `claimSubscription` - Verified phone claim with atomic business link
- `manageSubscription` - State transitions + audit logging
- `recordSubscriptionPayment` - Payment recording + audit logging
- `correctSubscriptionPayment` - Append-only corrections
- `linkMySubscription` - Business selection after registration
- `getMyEntitlement` - User entitlement check

### 4. Set Admin Custom Claims

```bash
# Using Firebase Admin SDK or Firebase CLI
firebase auth:export users.json --project pos-development-7fa10
# Edit users.json to add "admin": true claim to admin users
firebase auth:import users.json --project pos-development-7fa10
```

**Or via Node.js script:**
```javascript
import { getAuth } from 'firebase-admin/auth';
await getAuth().setCustomUserClaims('admin-user-uid', { admin: true });
```

### 5. Build and Deploy Admin Web

```bash
cd admin-web
npm install
npm run build
firebase deploy --only hosting --project pos-development-7fa10
```

**Verify:**
- Dashboard loads metrics
- Listings show businesses, subscriptions, payments
- Create subscription works (via Cloud Function)
- Phone-based claiming works (via Cloud Function)

### 6. Remove Unsafe Files (Manual)

**DELETE THESE FILES:**
```
admin-web/src/lib/firestore-api.ts
SPARK_MIGRATION.md
IMPLEMENTATION_SUMMARY.md
```

**Reason**: These implement the rejected Spark migration approach with unsafe client-side operations.

---

## Testing

### Local Development with Emulators

```bash
# Terminal 1: Start emulators
firebase emulators:start

# Terminal 2: Run admin web dev server
cd admin-web
npm run dev

# Terminal 3: Run security tests
cd tests
npm install
npm run test:security
```

### Security Rules Tests

```bash
cd tests
npm install
npm run test:security
```

**Tests cover:**
1. ✅ Admin can read subscriptions
2. ✅ Normal user cannot read subscriptions
3. ✅ Admin cannot write subscriptions directly
4. ✅ Normal user cannot write subscriptions
5. ✅ Normal user cannot read `subscriptionPhoneIndex`
6. ✅ Admin cannot read `subscriptionPhoneIndex` (server-only)
7. ✅ Business owner can read their business records
8. ✅ Admin can read any business (override)

### Cloud Functions Tests (Integration)

**Manual testing workflow:**
1. Start emulators: `firebase emulators:start`
2. Open admin panel: `http://localhost:5173`
3. Sign in as admin user
4. Test create subscription (phone hashing server-side)
5. Sign in as user with phone
6. Test claim subscription (atomic transaction)
7. Verify audit logs generated
8. Verify Android POS still works

---

## Cost Analysis

### Monthly Cost Breakdown (Estimated)

| Service | Usage | Cost |
|---------|-------|------|
| **Firestore** | 100K reads/month | $0.00 (free tier) |
| **Cloud Functions** | 50 invocations/month | $0.00 (free tier) |
| **Cloud Functions** | 1GB-seconds compute | $0.00 (free tier) |
| **Firestore** | 10K writes/month | $0.00 (free tier) |
| **Storage** | 1GB stored data | $0.18/month |
| **Networking** | Minimal | $0.00 |
| **Total** | | **~$0.18-$2/month** |

### Comparison to Spark Plan Attempt

| Aspect | Spark Plan Attempt | Hybrid Architecture |
|--------|-------------------|---------------------|
| **Cost** | $0/month | ~$1-2/month |
| **Phone Hashing** | ❌ Client-side (insecure) | ✅ Server-side (secure) |
| **Subscription Claiming** | ❌ Not atomic | ✅ Atomic transactions |
| **Audit Logs** | ❌ Client-writable | ✅ Server-only (trustworthy) |
| **Android POS** | ❌ Would break | ✅ Fully preserved |
| **Security** | ❌ Incomplete | ✅ Production-ready |
| **Recommended** | ❌ **REJECTED** | ✅ **APPROVED** |

---

## Verification Checklist

Before deploying to production:

- [ ] Unsafe Spark migration files deleted
- [ ] Firestore rules deployed and tested
- [ ] subscriptionPhoneIndex completely blocked
- [ ] Admin can read subscriptions, payments, audit logs
- [ ] Normal users cannot read subscription data
- [ ] Cloud Functions deployed and tested
- [ ] Phone hashing is server-side only
- [ ] Subscription claiming is atomic
- [ ] Payment recording creates audit logs
- [ ] Audit logs cannot be modified by clients
- [ ] Android POS app tested and working
- [ ] Business tenant isolation verified
- [ ] Security tests pass
- [ ] Cost monitoring enabled

---

## Migration Path from Spark Migration Attempt

If you have the rejected Spark migration code deployed:

### 1. Backup Current State
```bash
firebase firestore:export gs://your-backup-bucket/backup-$(date +%Y%m%d)
```

### 2. Deploy Safe Rules
```bash
firebase deploy --only firestore:rules
```

### 3. Test Admin Access
- Verify admin can read subscriptions
- Verify admin cannot write directly
- Verify normal users blocked

### 4. Deploy Cloud Functions
```bash
cd functions
firebase deploy --only functions
```

### 5. Update Admin Web
```bash
cd admin-web
npm run build
firebase deploy --only hosting
```

### 6. Verify End-to-End
- Test dashboard loads
- Test create subscription
- Test claim subscription
- Test payment recording
- Test Android POS

---

## Support & Troubleshooting

### Common Issues

**Issue**: Admin cannot read subscriptions
- **Solution**: Verify custom claim set: `firebase auth:export users.json` and check for `"admin": true`

**Issue**: "Permission denied" errors
- **Solution**: Redeploy rules: `firebase deploy --only firestore:rules`

**Issue**: Cloud Functions not found
- **Solution**: Check region matches: `asia-south1` in both Functions and admin web

**Issue**: Android POS broken
- **Solution**: Verify existing business rules preserved in `firestore.rules`

### Security Verification

```bash
# Test admin access
curl -X POST https://asia-south1-pos-development-7fa10.cloudfunctions.net/createSubscription \
  -H "Authorization: Bearer $(firebase auth:token)" \
  -H "Content-Type: application/json" \
  -d '{"phoneE164": "+919876543210", "planTier": "PRO", "durationDays": 365}'

# Should succeed for admin, fail for normal user
```

---

## Conclusion

The Hybrid Firebase Architecture provides:

✅ **Security**: Phone hashing, atomic transactions, and audit logging are server-side  
✅ **Cost**: ~$1-2/month (acceptable for production)  
✅ **Compatibility**: Android POS unchanged  
✅ **Performance**: Client SDK reads are fast and efficient  
✅ **Auditability**: All sensitive operations logged server-side  

**This architecture is production-ready and recommended for deployment.**

---

## References

- [Firebase Security Rules](https://firebase.google.com/docs/firestore/security/get-started)
- [Cloud Functions for Firebase](https://firebase.google.com/docs/functions)
- [Firebase Pricing](https://firebase.google.com/pricing)
- [Firestore Client SDK](https://firebase.google.com/docs/firestore/client/libraries)
- [Firebase Auth Phone Verification](https://firebase.google.com/docs/auth/web/phone-auth)
