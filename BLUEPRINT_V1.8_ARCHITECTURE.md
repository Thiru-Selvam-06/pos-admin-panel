# Mark OS Platform Admin - Blueprint V1.8 Architecture Diagram

**Version:** 1.8 (Security & Verification Amended)  
**Date:** 30 November 2026  
**Status:** Security-Amended Engineering Blueprint — Pending Emulator & Benchmark Verification

---

## System Overview

```
┌─────────────────────────────────────────────────────────────────────┐
│                   MARK OS PLATFORM CONTROL PLANE                    │
│         (Cloudflare Pages + Cloudflare Worker + Firebase)           │
└─────────────────────────────────────────────────────────────────────┘

┌───────────────────────────────────────────────────────────────────────────┐
│                        PRESENTATION LAYER                                 │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │            React Admin Dashboard (TypeScript + Vite)            │    │
│  │                 Hosted on Cloudflare Pages                      │    │
│  │                                                                 │    │
│  │  Pages:                                                         │    │
│  │  • Dashboard (KPIs, Charts, Quick Actions)                     │    │
│  │  • Businesses (Registry, Search, Detail, Archive)              │    │
│  │  • Subscriptions (Active/Pending, Phone Lookup, Claim)         │    │
│  │  • Payments (Ledger, Entry, Corrections, Audit)                │    │
│  │  • Plans (Catalog, Feature/Limit Matrix)                       │    │
│  │  • Activity (Audit Log Viewer)                                 │    │
│  │  • Infrastructure & Health (Worker Metrics, Quotas)            │    │
│  │                                                                 │    │
│  │  Optional: Cloudflare Access gate (admin web only)             │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
                                    │
                                    │ HTTPS POST requests
                                    │ Authorization: Bearer <Firebase_ID_Token>
                                    │
                                    ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                      PRIVILEGED BACKEND LAYER                             │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │               Cloudflare Worker (Permanent API)                 │    │
│  │          POST https://<stable-api-domain>/v1/<endpoint>         │    │
│  │                                                                 │    │
│  │  Authentication Pipeline:                                       │    │
│  │  1. CORS Validation (Admin web portal origin)                  │    │
│  │  2. Payload Limits (1 MB max, JSON Schema)                     │    │
│  │  3. JWT Verification (jose + cached Google JWKS)               │    │
│  │  4. Explicit Route Policy (worker/src/authPolicy.ts)           │    │
│  │     - PUBLIC, AUTHENTICATED_USER, VERIFIED_PHONE               │    │
│  │     - ACTIVE_BUSINESS_MEMBER, BUSINESS_OWNER                   │    │
│  │     - OWNER_OR_ACTIVE_ADMIN, ACTIVE_ADMIN                      │    │
│  │     - ACTIVE_ADMIN_RECENT_AUTH (destructive ops)               │    │
│  │  5. Customer Authorization (uid/phone from token claims)       │    │
│  │  6. Service Account Boundary (Google Cloud Service Account)    │    │
│  │                                                                 │    │
│  │  Web Crypto Only: jose for JWT + isolate-cached JWKS          │    │
│  │  OAuth Token Cache: 5-min pre-expiry refresh window            │    │
│  │  Firestore REST: worker/src/firestore.ts typed wrapper         │    │
│  │  CPU Budget: p95 < 6ms, p99 < 8ms (Workers Free tier)          │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
                                    │
                                    │ Firestore REST API
                                    │ (Service Account Auth)
                                    │
                                    ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                     FIREBASE INFRASTRUCTURE                               │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                    Firebase Authentication                      │    │
│  │                                                                 │    │
│  │  • Admin: Google Sign-In                                       │    │
│  │  • Merchants: Phone OTP OR Google + linkWithCredential         │    │
│  │  • Custom Claims: { admin: true } for platform admins          │    │
│  │  • JWT tokens verified by Cloudflare Worker                    │    │
│  │                                                                 │    │
│  │  ** Blaze Plan Required: Real SMS OTP delivery **              │    │
│  │  ** Region Restriction: India +91 only **                      │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                           DATA LAYER                                      │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                    Cloud Firestore (Mumbai)                     │    │
│  │                 Physical Region: asia-south1                    │    │
│  │                                                                 │    │
│  │  ═══════════════════════════════════════════════════════════   │    │
│  │  EXISTING POS COLLECTIONS (Preserved, Rules Tightened):        │    │
│  │  ═══════════════════════════════════════════════════════════   │    │
│  │                                                                 │    │
│  │  /users/{uid}                                                   │    │
│  │  /users/{uid}/private/contact                                   │    │
│  │  /users/{uid}/businessMemberships/{businessId}                  │    │
│  │                                                                 │    │
│  │  /businesses/{businessId}                                       │    │
│  │    • NEW: primaryOutletId field                                │    │
│  │    • BLOCKED: Direct client updates to planTier, status,       │    │
│  │      ownerUserId, primaryOutletId                              │    │
│  │                                                                 │    │
│  │  /businesses/{businessId}/members/{uid}                         │    │
│  │    • BLOCKED: Direct client creation of non-owner members      │    │
│  │                                                                 │    │
│  │  /businesses/{businessId}/outlets/{outletId}                    │    │
│  │    • BLOCKED: Direct client outlet creation                    │    │
│  │    • BLOCKED: Direct client status mutations                   │    │
│  │    • PRESERVED: Existing granular POS rules (hasOutletAccess,  │    │
│  │      outletScope, role-based record permissions)               │    │
│  │                                                                 │    │
│  │  /businesses/{businessId}/outlets/{outletId}/records/{recordId} │    │
│  │    • UNTOUCHED: Offline-first POS transactional records        │    │
│  │                                                                 │    │
│  │  ═══════════════════════════════════════════════════════════   │    │
│  │  NEW PLATFORM COLLECTIONS (Worker-Only Writes):                │    │
│  │  ═══════════════════════════════════════════════════════════   │    │
│  │                                                                 │    │
│  │  1. plans/{planId}                                              │    │
│  │     • Admin read; Worker write                                 │    │
│  │     • Fields: name, limits (map), features (map), priceMinor   │    │
│  │                                                                 │    │
│  │  2. platformConfig/entitlementCatalog                           │    │
│  │     • Admin read; Worker write                                 │    │
│  │     • Fields: keys (catalog: LIMIT/FEATURE definitions)        │    │
│  │                                                                 │    │
│  │  3. platformConfig/settings                                     │    │
│  │     • Admin read; Worker write                                 │    │
│  │     • Fields: graceDays, offlineCacheDays, metricShardCount    │    │
│  │                                                                 │    │
│  │  4. platformAdminAllowlist/{uid}                                │    │
│  │     • NO client access (Worker + Rules internal)               │    │
│  │     • Fields: enabled (boolean), role ("OWNER")                │    │
│  │     • Checked by BOTH Worker AND firestore.rules               │    │
│  │                                                                 │    │
│  │  5. platformUserMeta/{uid}                                      │    │
│  │     • NO client access (Server-only)                           │    │
│  │     • Fields: trialUsed (boolean), trialSubscriptionId         │    │
│  │     • Per-UID trial guard (handles recycled Indian numbers)    │    │
│  │                                                                 │    │
│  │  6. subscriptions/{subscriptionId}                              │    │
│  │     • Admin read; Worker write                                 │    │
│  │     • Fields: phoneE164, ownerUid, planId, kind                │    │
│  │       (PAID/TRIAL/COMP), status (PENDING_CLAIM,                │    │
│  │       PENDING_BUSINESS, ACTIVE, TRIAL, SUSPENDED, CANCELLED)   │    │
│  │     • NOTE: EXPIRED and GRACE are derived dynamically          │    │
│  │                                                                 │    │
│  │  7. subscriptions/{subscriptionId}/coveredBusinesses/{businessId}│   │
│  │     • Admin read; Worker write                                 │    │
│  │     • Hard V1 limit: max 25 businesses per subscription group  │    │
│  │                                                                 │    │
│  │  8. subscriptionBusinessIndex/{businessId}                      │    │
│  │     • NO client access (Worker-only)                           │    │
│  │     • Sole authoritative business-to-subscription pointer      │    │
│  │     • Worker write with exists: false precondition             │    │
│  │                                                                 │    │
│  │  9. subscriptionPhoneIndex/{phoneDigits}/                       │    │
│  │                           assignments/{subscriptionId}          │    │
│  │     • NO client access (Worker-only)                           │    │
│  │     • Supports multiple independent subscription groups per    │    │
│  │       phone number (10-digit Indian mobile)                    │    │
│  │                                                                 │    │
│  │  10. businessUsage/{businessId}                                 │    │
│  │      • Admin & active member read; Worker write                │    │
│  │      • Fields: activeOutletCount (init: 1),                    │    │
│  │        activeStaffCount (init: 0), reservedStaffCount (init: 0)│    │
│  │      • ** Backfill Required: scripts/backfill-business-usage.mjs│   │
│  │                                                                 │    │
│  │  11. businessOverrides/{businessId}                             │    │
│  │      • Admin read; Worker write                                │    │
│  │      • Fields: limits (map), features (map), expiresAt         │    │
│  │      • Business-level overrides only (maxBusinesses forbidden) │    │
│  │      • ** Expired overrides strictly ignored **                │    │
│  │                                                                 │    │
│  │  12. subscriptionPayments/{paymentId}                           │    │
│  │      • Admin read; Worker write (immutable ledger)             │    │
│  │      • Fields: type (PAYMENT/REVERSAL), amountMinor,           │    │
│  │        method, reference, receivedAt                           │    │
│  │                                                                 │    │
│  │  13. paymentReversalState/{paymentId}                           │    │
│  │      • NO client access (Worker transactional guard)           │    │
│  │      • Over-reversal protection                                │    │
│  │                                                                 │    │
│  │  14. platformDailyMetricShards/{dayKey}_{shardId}               │    │
│  │      • Admin read; Worker write                                │    │
│  │      • Format: {YYYY-MM-DD}_{0..15} (IST timezone)             │    │
│  │      • Write-time distributed sharding (4-8 shards/day)        │    │
│  │      • 30-day dashboard: 120-240 doc reads only                │    │
│  │      • Client cache: 15-30 min for completed past days         │    │
│  │                                                                 │    │
│  │  15. adminAuditLogs/{logId}                                     │    │
│  │      • Admin read; Worker write (same transaction as mutation) │    │
│  │      • Fields: actorUid, action, targetIds, before/after       │    │
│  │                                                                 │    │
│  │  16. idempotencyKeys/{requestId}                                │    │
│  │      • NO client access (Worker duplicate prevention)          │    │
│  │      • UUID v4 from X-Request-ID header + payload hash         │    │
│  │                                                                 │    │
│  │  17. businessInvitations/{invitationId}                         │    │
│  │      • Root collection (not nested under businesses)           │    │
│  │      • Read: Owner or invited phone number                     │    │
│  │      • Create/update/delete: Worker API only                   │    │
│  │      • ** Matches Android CloudTenantSchema.kt **              │    │
│  │                                                                 │    │
│  │  Security Rules:                                                │    │
│  │  • Admin reads: isActiveAdmin() checks both token.admin AND    │    │
│  │    platformAdminAllowlist/{uid}.enabled (eliminates ~1hr JWT   │    │
│  │    stale read window)                                          │    │
│  │  • All writes: false (Worker-only via Service Account)         │    │
│  │  • POS Rules: Preserved verbatim (hasOutletAccess, outletScope)│    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
```

## Worker API Endpoints (Complete Inventory)

```
┌─────────────────────────────────────────────────────────────────────┐
│                      WORKER API CONTRACT                            │
│           POST https://<stable-api-domain>/v1/<endpoint>            │
└─────────────────────────────────────────────────────────────────────┘

HEALTH & PUBLIC:
─────────────────
GET  /v1/health                           PUBLIC

BUSINESS LIFECYCLE:
───────────────────
POST /v1/registerBusiness                 AUTHENTICATED_USER
POST /v1/archiveBusiness                  OWNER_OR_ACTIVE_ADMIN

OUTLETS:
────────
POST /v1/createOutlet                     BUSINESS_OWNER
POST /v1/updateOutletStatus               BUSINESS_OWNER

STAFF MANAGEMENT:
─────────────────
POST /v1/createStaffInvitation            BUSINESS_OWNER
POST /v1/acceptStaffInvitation            VERIFIED_PHONE
POST /v1/revokeStaffInvitation            BUSINESS_OWNER
POST /v1/removeStaffMember                BUSINESS_OWNER

SUBSCRIPTIONS (ADMIN):
──────────────────────
POST /v1/createSubscription               ACTIVE_ADMIN
POST /v1/manageSubscription               ACTIVE_ADMIN_RECENT_AUTH
POST /v1/grantBusinessAccess              ACTIVE_ADMIN

SUBSCRIPTIONS (CUSTOMER):
─────────────────────────
POST /v1/claimSubscription                VERIFIED_PHONE
POST /v1/linkMySubscription               BUSINESS_OWNER
POST /v1/rebindPhone                      VERIFIED_PHONE
POST /v1/getMyEntitlement                 ACTIVE_BUSINESS_MEMBER

PAYMENTS:
─────────
POST /v1/recordPayment                    ACTIVE_ADMIN
POST /v1/correctPayment                   ACTIVE_ADMIN_RECENT_AUTH

PLANS & CONFIG:
───────────────
POST /v1/managePlan                       ACTIVE_ADMIN_RECENT_AUTH
POST /v1/setBusinessOverrides             ACTIVE_ADMIN
POST /v1/updateSettings                   ACTIVE_ADMIN
```

## Entitlement Resolution Flow

```
┌─────────────────────────────────────────────────────────────────────┐
│              ENTITLEMENT RESOLUTION (Fail-Closed)                   │
└─────────────────────────────────────────────────────────────────────┘

Request: POST /v1/getMyEntitlement
         Authorization: Bearer <Firebase_ID_Token>
         Body: { businessId }

Step 1: Verify Business Status
      ↓
   business.status === "ACTIVE"?
      ↓ NO → Throw 403 "BUSINESS_INACTIVE"
      ↓ YES
      ↓
Step 2: Verify Caller Membership
      ↓
   member.status === "ACTIVE"?
      ↓ NO → Throw 403 "FORBIDDEN"
      ↓ YES
      ↓
Step 3: Subscription Lookup
      ↓
   subscriptionBusinessIndex/{businessId} exists?
      ↓ NO → Return FREE entitlement
      ↓ YES
      ↓
   Load: subscription, plan, overrides, settings
      ↓
Step 4: State Machine Evaluation
      ↓
   subscription.status in ["ACTIVE", "TRIAL"]?
      ↓ AND nowMs <= expiresAt + graceMs?
      ↓
      ├─ YES + nowMs > expiresAt → effectiveStatus = "GRACE"
      ├─ YES + nowMs <= expiresAt → effectiveStatus = "ACTIVE"/"TRIAL"
      └─ NO → effectiveStatus = "EXPIRED"
      ↓
Step 5: Fail-Closed Check
      ↓
   effectiveStatus in ["ACTIVE", "TRIAL", "GRACE"]?
      ↓ NO → Return FREE entitlement
      ↓ AND plan.active === true?
      ↓ NO → Return FREE entitlement
      ↓ YES
      ↓
Step 6: Override Expiry & Merge
      ↓
   businessOverrides.expiresAt?
      ↓ AND nowMs < expiresAt?
      ↓ YES → Merge plan + overrides
      ↓ NO  → Use plan only
      ↓
Return: {
  status: effectiveStatus,
  planId,
  expiresAtMs,
  limits: { ...plan.limits, ...overrides.limits },
  features: { ...plan.features, ...overrides.features },
  serverNowMs
}

FAIL-CLOSED STATES → FREE:
  • PENDING_CLAIM
  • PENDING_BUSINESS
  • SUSPENDED
  • CANCELLED
  • EXPIRED (outside grace period)
  • Invalid plan or inactive plan
  • Expired business overrides (strictly ignored)
```

## Business Lifecycle Slot Semantics

```
┌─────────────────────────────────────────────────────────────────────┐
│                  BUSINESS STATUS SLOT SEMANTICS                     │
└─────────────────────────────────────────────────────────────────────┘

ACTIVE:
  • Occupies 1 business slot in subscription group
  • Counted in coveredBusinessCount
  • subscriptionBusinessIndex/{businessId} exists
  
SUSPENDED:
  • Slot remains RESERVED (does not release capacity)
  • Still counted in coveredBusinessCount
  • subscriptionBusinessIndex/{businessId} still exists
  • Business operations blocked
  
ARCHIVED:
  • Slot is RELEASED via POST /v1/archiveBusiness
  • subscriptionBusinessIndex/{businessId} DELETED
  • coveredBusinessCount DECREMENTED
  • All historical POS data PRESERVED
  • /businesses/{businessId}/outlets/{outletId}/records/{recordId} untouched
```

## Quota Enforcement Classification

```
┌─────────────────────────────────────────────────────────────────────┐
│                    QUOTA ENFORCEMENT STRATEGY                       │
└─────────────────────────────────────────────────────────────────────┘

HARD SERVER-ENFORCED (Transactional):
  • maxBusinesses
  • maxOutlets
  • maxStaffUsers
  
  Enforcement:
    1. Worker reads businessUsage/{businessId}
    2. Validates: activeCount < maxLimit
    3. Transaction atomically increments counter + creates resource
    4. Transaction fails if capacity exceeded
  
SOFT CLIENT PRE-CHECK + SERVER RECONCILIATION (V1):
  • maxProducts
  • maxBillsPerMonth
  
  Enforcement:
    1. Android UI checks limit before creation
    2. Background sync outbox NEVER blocked or destroyed
    3. Future quota-aware sync engine will reconcile
    4. Explicitly SOFT until Phase N+1
```

## Android POS Integration

```
┌─────────────────────────────────────────────────────────────────────┐
│              ANDROID POS INTEGRATION CHANGES                        │
└─────────────────────────────────────────────────────────────────────┘

PRESERVED (No Changes):
  • Local Room DB scoped by: cloud:{uid}:{businessId}:{outletId}
  • Room-first outbox writing directly to Firestore
  • /businesses/{businessId}/outlets/{outletId}/records/{recordId}
  • CloudSyncEngine.kt (untouched sync path)
  • PosDatabase.kt (local offline-first storage)

MODIFIED:
  • CloudBusiness.toCreateMap() → serialize primaryOutletId
  • CloudBusinessRegistrationRepository → route through POST /v1/registerBusiness
  • CloudTeamAccessRepository → route staff invitations through Worker API

NEW COMPONENTS:
  • WorkerApiClient (OkHttp, 10s timeouts, ID token injection, 401 refresh retry)
  • CloudEntitlementRepository (fetch POST /v1/getMyEntitlement)
  • Entitlement Cache (cache up to offlineCacheDays, max 7 days)
  • Outlets Management UI (POST /v1/createOutlet, updateOutletStatus)
  • Business Archival (POST /v1/archiveBusiness)
  • Phone Rebind & Claim Flow (linkWithCredential + selection modal)
  • Dynamic entitlement checks: entitlement.has("featureKey"), entitlement.limit("limitKey")
```

## Dashboard Analytics (Sharded Metrics)

```
┌─────────────────────────────────────────────────────────────────────┐
│          DASHBOARD ANALYTICS (Write-Time Sharding)                  │
└─────────────────────────────────────────────────────────────────────┘

Problem: Dashboard query explosion (60-180 daily aggregates, 2000-row caps)

Solution: Write-time distributed daily metric shards

shardId = fnv1a32(eventId) % 16

Document Structure:
  platformDailyMetricShards/{dayKey}_{shardId}
  
  Example:
    2026-11-30_00
    2026-11-30_01
    ...
    2026-11-30_15

Write Path:
  Every business registration, payment, reversal atomically updates
  the shard for today's IST date (Asia/Kolkata, UTC+05:30)

Read Path:
  Admin web app executes single bounded range query:
    dayKey >= startKey AND dayKey <= endKey
  
  30-day dashboard: 120-240 doc reads (4-8 shards/day)
  Client cache: 15-30 min for completed past days
  Fetch only today's active shards on refresh

Scaling:
  V1: 4-8 shards/day (configured in platformConfig/settings.metricShardCount)
  Scale to 16 only if write contention occurs
```

## Security Architecture Summary

```
┌─────────────────────────────────────────────────────────────────────┐
│                   SECURITY BOUNDARIES (V1.8)                        │
└─────────────────────────────────────────────────────────────────────┘

1. Granular POS Rules Isolation:
   ✓ Existing Android POS Security Rules preserved verbatim
   ✓ hasOutletAccess(), outletScope, role-based record permissions untouched
   ✓ Direct client creates/deactivations blocked at top levels only

2. Root Staff Invitation Path Fix:
   ✓ Corrected from nested to /businessInvitations/{invitationId}
   ✓ Matches Android CloudTenantSchema.kt

3. Explicit Endpoint Authorization Registry:
   ✓ worker/src/authPolicy.ts (no wildcard URL prefix matching)
   ✓ Unmapped routes fail closed with HTTP 404/403

4. Fail-Closed Entitlement Resolver:
   ✓ Paid/trial access restricted to ACTIVE, TRIAL, GRACE only
   ✓ PENDING_CLAIM, PENDING_BUSINESS, SUSPENDED, CANCELLED, EXPIRED → FREE
   ✓ Validates active business membership before returning entitlements

5. Expiry-Enforced Business Overrides:
   ✓ expiresAt timestamps enforced on businessOverrides
   ✓ Expired overrides strictly ignored during resolution

6. Dashboard Read & Telemetry Optimization:
   ✓ Default 30-day analytics view (4-8 shards/day)
   ✓ 15-30 min client caching for completed days
   ✓ Infrastructure monitoring: Worker CPU/latency, Firestore quotas, SMS metrics

7. Honest Test Status & 26 Mandatory Gates:
   ✓ All tests marked [PENDING EXECUTION]
   ✓ Requires execution evidence artifacts before launch

8. Business Usage Backfill Script:
   ✓ scripts/backfill-business-usage.mjs
   ✓ Must populate counters for existing businesses before hard quota enforcement

9. Comprehensive Launch Runbook:
   ✓ Evidence validation
   ✓ Backfill execution
   ✓ Budget alert checks
   ✓ All mandatory No-Go blockers
```

## Two Control Planes (Completely Decoupled)

```
┌─────────────────────────────────────────────────────────────────────┐
│                      TWO CONTROL PLANES                             │
└─────────────────────────────────────────────────────────────────────┘

CUSTOMER SUBSCRIPTION PLANS:
  FREE → PLAN_BASIC → PLAN_PRO → PLAN_ENTERPRISE
  (Business logic, feature/limit entitlements)

INFRASTRUCTURE BILLING TIERS:
  Firebase: Spark (Free) vs. Blaze (Pay-as-you-go)
  Cloudflare Workers: Free vs. Paid
  
  Completely independent!
  
  Example:
    Customer on PLAN_ENTERPRISE (paid subscription)
    Infrastructure on Firebase Blaze + Cloudflare Workers Free
    
    Cost: ~$1-2/month infrastructure
    Revenue: Customer subscription price
```

## Production Launch Requirements

```
┌─────────────────────────────────────────────────────────────────────┐
│              NON-NEGOTIABLE NO-GO BLOCKERS                          │
└─────────────────────────────────────────────────────────────────────┘

1. Firebase Blaze Billing + India +91 SMS Region Restriction
   ⚠ PhoneAuthProvider requires Blaze for production SMS OTP
   ⚠ Budget alerts: 50%, 90%, 100%

2. Firestore Physical Region: asia-south1 (Mumbai)
   ⚠ Verify before production initialization

3. entitlementCatalog Completeness
   ⚠ No missing or placeholder limit/feature keys

4. 100% Test Evidence + Backfill Completion
   ⚠ All 26 test gates: [PENDING EXECUTION] → [PASS]
   ⚠ Exact test commands, raw terminal output, CI run IDs
   ⚠ Staging Worker CPU benchmark: p95 < 6ms, p99 < 8ms, zero 1102 errors
   ⚠ scripts/backfill-business-usage.mjs executed with evidence

5. No Google Cloud Functions Used
   ⚠ Cloudflare Worker only (permanent API)
```

---

## Key Differences vs. Current Implementation

**Current Implementation (c:\Users\user\Desktop\source):**
- Firebase Cloud Functions (Node.js) - 4 HTTPS Callable functions
- HMAC-SHA256 phone hashing with Firebase Secret Manager
- Admin dashboard routes writes to `firestore-api.ts` (CLIENT SDK)
- Hybrid architecture (reads: Client SDK, writes: should be Functions but aren't)

**Blueprint V1.8 Architecture:**
- Cloudflare Worker (Permanent API) - NO Cloud Functions
- Phone numbers stored in `subscriptionPhoneIndex` (10-digit Indian mobile)
- Admin dashboard routes ALL writes to Cloudflare Worker
- Cloudflare Pages for admin web hosting (not Next.js)
- Worker uses Firestore REST API with Service Account
- Explicit authorization registry (`worker/src/authPolicy.ts`)
- Write-time sharded metrics for dashboard analytics
- 26 mandatory test gates before launch
- Business usage backfill script required

**THIS IS A COMPLETELY DIFFERENT SYSTEM.**
