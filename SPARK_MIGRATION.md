# Mark OS Admin Panel - Spark Plan Migration

## Overview

The Mark OS Admin Panel has been migrated to work on Firebase's **free Spark plan** without requiring Cloud Functions. This document explains the architecture, limitations, and usage.

## Architecture Changes

### Before (Blaze Plan with Cloud Functions)
- Admin web app called 12 Cloud Functions
- Server-side phone hashing (SHA-256) for secure lookups
- Server-validated transactions and audit logs
- Trusted backend enforced all business logic

### After (Spark Plan - Firestore SDK + Security Rules)
- Admin web app uses Firestore SDK directly
- Security enforced by Firestore Security Rules
- Client-side aggregation for dashboard metrics
- No Cloud Functions deployed

## Security Model

### Admin Authorization
- Uses Firebase custom claim: `request.auth.token.admin == true`
- All admin operations validated in Firestore Security Rules
- Admin UID must be set via Firebase Auth Admin SDK

### Firestore Security Rules
All subscription collections enforce admin-only access:
- `subscriptions`: Admin read/write with field validation
- `subscriptionPayments`: Admin create-only (append-only ledger)
- `subscriptionPaymentCorrections`: Admin create-only
- `adminAuditLogs`: Admin create-only
- `businesses`: Admin read access + member access

## Implementation Details

### New Files
- `admin-web/src/lib/firestore-api.ts` - Direct Firestore SDK operations
- Updated `admin-web/src/lib/api.ts` - Routes to Firestore API
- Updated `admin-web/src/lib/firebase.ts` - Firestore initialization

### Admin Operations

#### Dashboard Metrics (`getAdminDashboard`)
- Fetches all businesses, subscriptions, payments, corrections
- Performs client-side aggregation
- Calculates growth percentages and distributions
- **Limitation**: Loads entire collections (acceptable for <1000 records)

#### Business Listing (`listAdminData` kind='businesses')
- Direct Firestore query with ordering
- Client-side filtering and pagination
- Admin can read all business documents

#### Subscription Management
- **Create**: Atomic transaction (subscription + payment + audit log)
- **Update**: Manage lifecycle (renew, extend, suspend, cancel)
- **Search**: Query by subscription ID or list all

#### Payment Recording
- Atomic transaction creates payment + audit log
- Append-only ledger (no updates allowed)
- **Limitation**: No server-side validation of payment amounts

#### Audit Logs
- Client writes audit entries during operations
- **Limitation**: Not cryptographically trustworthy (client-written)

## Critical Limitations

### 1. Phone Number Hashing (BREAKING CHANGE)

**Problem**: SHA-256 phone hashing must be server-side for security.

**Impact**:
- Cannot hash phone numbers securely client-side
- `subscriptionPhoneIndex` collection is deprecated
- Phone-based subscription lookup is **not secure** in Spark plan

**Workarounds**:
1. **Admin Panel**: Search by subscription ID or list all subscriptions
2. **Admin Panel**: Store phone numbers in plaintext `phoneE164` field (search is slower but works)
3. **Mobile App**: Subscription claiming **will not work** without Cloud Functions

**Recommended**: If mobile subscription claiming is critical, keep minimal Cloud Functions on Blaze plan (~$1-2/month).

### 2. Mobile Subscription Claiming

**Current Flow (Requires Cloud Functions)**:
1. Customer verifies phone in Firebase Auth
2. App calls `claimSubscription()` Cloud Function
3. Function validates token with Admin SDK
4. Function hashes phone server-side
5. Function queries `subscriptionPhoneIndex/{hash}`
6. Function updates subscription with `ownerUid`

**Spark Plan Status**: ❌ **BROKEN**

**Alternatives**:
- Admin manually links subscription to Firebase UID (poor UX)
- Admin provides subscription ID to customer (manual process)
- Use external service for phone hashing (additional cost)

### 3. Audit Log Integrity

**Issue**: Client-written audit logs can be forged or manipulated.

**Impact**: Cannot use audit logs for compliance or forensic investigation.

**Mitigation**: Treat audit logs as "convenience logs" not "security logs".

### 4. Payment Correction Validation

**Issue**: Security Rules cannot validate that correction amount doesn't exceed original payment across documents.

**Impact**: Admin could theoretically create corrections larger than original payments.

**Mitigation**: Trust admin users, or implement UI-level validation (not enforced server-side).

### 5. Performance at Scale

**Issue**: Dashboard metrics fetch entire collections and aggregate client-side.

**Impact**: Performance degrades beyond ~500-1000 documents per collection.

**Mitigation**: 
- Limit dashboard queries to recent records
- Use Firestore query limits
- Consider Firebase Extensions (requires Blaze) for aggregation at scale

## Setup Instructions

### 1. Set Admin Custom Claim

Use Firebase Admin SDK or CLI:

```bash
firebase auth:import --project your-project-id admin-users.json
```

Or programmatically:
```typescript
import { getAuth } from 'firebase-admin/auth';

await getAuth().setCustomUserClaims(adminUid, { admin: true });
```

### 2. Deploy Firestore Security Rules

```bash
firebase deploy --only firestore:rules --project your-project-id
```

### 3. Deploy Firestore Indexes

```bash
firebase deploy --only firestore:indexes --project your-project-id
```

Alternatively, run queries in production and Firebase will prompt to create indexes automatically.

### 4. Configure Admin Web App

Update `.env`:
```
VITE_FIREBASE_API_KEY=your-api-key
VITE_FIREBASE_AUTH_DOMAIN=your-project.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=your-project-id
VITE_FIREBASE_STORAGE_BUCKET=your-project.appspot.com
VITE_FIREBASE_MESSAGING_SENDER_ID=your-sender-id
VITE_FIREBASE_APP_ID=your-app-id
VITE_REPORT_TIMEZONE=Asia/Kolkata
```

### 5. Build and Deploy Admin Web

```bash
cd admin-web
npm install
npm run build
firebase deploy --only hosting --project your-project-id
```

## Testing with Firebase Emulator

### 1. Start Emulators

```bash
firebase emulators:start --only firestore,auth
```

### 2. Configure Admin Web for Emulator

Update `.env.local`:
```
VITE_USE_EMULATOR=true
VITE_FIRESTORE_EMULATOR_HOST=localhost
VITE_FIRESTORE_EMULATOR_PORT=8080
VITE_AUTH_EMULATOR_URL=http://localhost:9099
```

### 3. Create Test Admin User

```bash
firebase auth:import --project demo-test test-users.json
```

Where `test-users.json`:
```json
{
  "users": [{
    "localId": "admin-test-uid",
    "email": "admin@example.com",
    "passwordHash": "...",
    "customAttributes": "{\"admin\":true}"
  }]
}
```

### 4. Run Admin Web Dev Server

```bash
cd admin-web
npm run dev
```

## Known Issues

### Issue 1: Phone-Based Subscription Lookup
**Status**: Not implemented for Spark plan
**Workaround**: Use subscription ID or list all subscriptions
**Solution**: Deploy minimal Cloud Functions (requires Blaze)

### Issue 2: Mobile App Subscription Claiming
**Status**: Broken without Cloud Functions
**Workaround**: Admin manually links subscriptions to Firebase UIDs
**Solution**: Keep `claimSubscription` Cloud Function (requires Blaze)

### Issue 3: Dashboard Performance with Large Datasets
**Status**: Degrades beyond 1000 records per collection
**Workaround**: Use query limits and pagination
**Solution**: Firebase Extensions for aggregation (requires Blaze)

## Cost Analysis

### Spark Plan (Free)
- **Firestore Reads**: 50,000/day (1.5M/month)
- **Firestore Writes**: 20,000/day (600K/month)
- **Storage**: 1 GB
- **Cost**: $0/month

### Estimated Usage (Small Business - 100 customers)
- Dashboard loads: ~400 reads per page load
- Subscription operations: ~10 writes per operation
- **Monthly usage**: ~50K reads, ~5K writes
- **Within Spark limits**: ✅ Yes

### When to Upgrade to Blaze

Consider upgrading if:
1. Mobile subscription claiming is required
2. Dashboard has >1000 businesses or subscriptions
3. Audit log integrity is critical for compliance
4. >50K reads/day or >20K writes/day

**Blaze cost with minimal Cloud Functions**: ~$1-5/month

## Migration Checklist

- [x] Update Firestore Security Rules for admin writes
- [x] Create `firestore-api.ts` with direct SDK operations
- [x] Update `api.ts` to route to Firestore API
- [x] Initialize Firestore in `firebase.ts`
- [x] Add required Firestore indexes
- [x] Document limitations and workarounds
- [ ] Test with Firebase Emulator
- [ ] Deploy rules and indexes to production
- [ ] Verify admin custom claim is set
- [ ] Test all admin operations in production
- [ ] Document mobile app impact
- [ ] Update mobile app (if claiming required) or provide workaround

## Recommendations

### For Production Use
1. ✅ **Use Spark Plan** if:
   - No mobile subscription claiming needed
   - <500 businesses/subscriptions
   - Admin-only operations acceptable
   - Audit logs are convenience, not compliance

2. ⚠️ **Consider Hybrid (Minimal Blaze)** if:
   - Mobile subscription claiming is critical
   - Keep 2-4 Cloud Functions (~$1-2/month)
   - Full security model preserved

3. ❌ **Avoid Spark Plan** if:
   - Cryptographic audit integrity required
   - Mobile app must auto-claim subscriptions
   - >1000 businesses need real-time dashboard

## Support

For issues or questions:
1. Review investigation report: `.agents/tasks/spark-migration/investigation-report.md`
2. Check Firestore Security Rules: `firestore.rules`
3. Review Firestore API implementation: `admin-web/src/lib/firestore-api.ts`
4. Test with Firebase Emulator before deploying to production

## Conclusion

The Mark OS Admin Panel **can function on Spark plan** with the following trade-offs:

**Works ✅**:
- Admin dashboard and analytics
- Business listing and management
- Subscription creation and management
- Payment recording
- Activity logs (non-cryptographic)

**Limited ⚠️**:
- Phone-based search (less efficient)
- Large dataset performance (>1000 records)
- Audit log integrity (client-written)

**Broken ❌**:
- Mobile subscription claiming (requires Cloud Functions)
- Server-side phone hashing (security requirement)

**Decision**: Accept limitations for free tier, or deploy minimal Cloud Functions (~$1-2/month) for full functionality.
