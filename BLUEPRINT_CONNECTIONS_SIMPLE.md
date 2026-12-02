# Blueprint V1.8 - Simple Connection Diagram

## Component Connection Map

```
                                USER BROWSERS
                                     │
                                     │ HTTPS
                                     ▼
                        ┌────────────────────────┐
                        │  Cloudflare Pages      │
                        │  (Static Hosting)      │
                        │                        │
                        │  React + TypeScript    │
                        │  + Vite                │
                        │                        │
                        │  Optional:             │
                        │  Cloudflare Access     │
                        │  gate                  │
                        └────────────────────────┘
                                     │
                                     │ POST /v1/<endpoint>
                                     │ Authorization: Bearer <Firebase_ID_Token>
                                     │
                                     ▼
                        ┌────────────────────────┐
                        │  Cloudflare Worker     │
                        │  (Permanent API)       │
                        │                        │
                        │  • JWT verification    │
                        │  • authPolicy.ts       │
                        │  • Firestore REST      │
                        └────────────────────────┘
                                     │
                    ┌────────────────┼────────────────┐
                    │                │                │
                    ▼                ▼                ▼
         ┌──────────────────┐  ┌──────────┐  ┌──────────────┐
         │ Firebase Auth    │  │ Google   │  │ Firestore    │
         │                  │  │ OAuth2   │  │ (Mumbai)     │
         │ • Token          │  │ Token    │  │              │
         │   validation     │  │ for      │  │ • REST API   │
         │ • Custom claims  │  │ Service  │  │ • Service    │
         │   (admin: true)  │  │ Account  │  │   Account    │
         └──────────────────┘  └──────────┘  └──────────────┘
                    │                              │
                    │                              │
                    └──────────────┬───────────────┘
                                   │
                                   │ Both used by
                                   │ Cloudflare Worker
                                   │
                        ┌──────────▼──────────┐
                        │  ANDROID POS APP    │
                        │                     │
                        │  • WorkerApiClient  │
                        │  • Room DB          │
                        │  • CloudSyncEngine  │
                        └─────────────────────┘
                                   │
                                   │ Direct writes
                                   │ (offline-first)
                                   ▼
                        ┌─────────────────────┐
                        │  Firestore          │
                        │  /businesses/       │
                        │    {businessId}/    │
                        │      outlets/       │
                        │        {outletId}/  │
                        │          records/   │
                        └─────────────────────┘
```

## Data Flow Connections

### 1. Admin User Workflow

```
Admin Browser
    │
    │ 1. Navigate to admin portal
    ▼
Cloudflare Pages (React App)
    │
    │ 2. Sign in with Google
    ▼
Firebase Auth
    │
    │ 3. Returns JWT with { admin: true }
    ▼
React App
    │
    │ 4. POST /v1/createSubscription
    │    Bearer <JWT>
    ▼
Cloudflare Worker
    │
    │ 5. Verify JWT (jose + Google JWKS)
    ├─→ 6. Check authPolicy.ts → ACTIVE_ADMIN
    │   
    │ 7. Check platformAdminAllowlist/{uid}.enabled
    ▼
Firestore REST API
    │
    │ 8. Create subscription document
    │    Update metric shards
    │    Write audit log
    ▼
Success Response → React App
```

### 2. Customer Subscription Claim Workflow

```
Android POS App
    │
    │ 1. User signs in with Phone OTP
    ▼
Firebase Auth (Phone)
    │
    │ 2. Returns JWT with phone_number claim
    ▼
Android App
    │
    │ 3. POST /v1/claimSubscription
    │    Bearer <JWT>
    ▼
Cloudflare Worker
    │
    │ 4. Extract phone from JWT claims (not body!)
    ├─→ 5. Check authPolicy.ts → VERIFIED_PHONE
    │
    │ 6. Query subscriptionPhoneIndex/{phoneDigits}/assignments/*
    │
    ├─→ If multiple found → Return selection list
    │   
    │ 7. User selects → POST again with choice
    │
    │ 8. Transaction:
    │      - Update subscription.status → ACTIVE
    │      - Create subscriptionBusinessIndex/{businessId}
    │      - Update coveredBusinesses subcollection
    ▼
Firestore
    │
    │ 9. Linked!
    ▼
Android App fetches entitlement
```

### 3. Entitlement Resolution Workflow

```
Android POS App
    │
    │ User opens app / switches business
    ▼
POST /v1/getMyEntitlement
{ businessId: "BIZ123" }
Bearer <JWT>
    │
    ▼
Cloudflare Worker
    │
    │ 1. Extract uid from JWT
    ├─→ 2. Check authPolicy.ts → ACTIVE_BUSINESS_MEMBER
    │
    │ 3. Load documents:
    │      businesses/{businessId}
    │      businesses/{businessId}/members/{uid}
    │      subscriptionBusinessIndex/{businessId}
    │      subscriptions/{subscriptionId}
    │      plans/{planId}
    │      businessOverrides/{businessId}
    │      platformConfig/settings
    │
    │ 4. Apply state machine:
    │      status = ACTIVE/TRIAL?
    │      nowMs <= expiresAt + graceMs?
    │      
    │      FAIL-CLOSED:
    │      If PENDING_CLAIM, SUSPENDED, CANCELLED, EXPIRED → FREE
    │
    │ 5. Check override expiry:
    │      businessOverrides.expiresAt?
    │      nowMs < expiresAt? → merge : ignore
    │
    │ 6. Return:
    │      {
    │        status: "ACTIVE",
    │        planId: "PLAN_PRO",
    │        limits: { maxOutlets: 5, maxStaffUsers: 10 },
    │        features: { inventoryTracking: true },
    │        expiresAtMs: 1735689600000
    │      }
    ▼
Android App
    │
    │ 7. Cache entitlement (up to offlineCacheDays)
    │
    │ 8. Enable/disable features dynamically:
    │      if (entitlement.has("inventoryTracking")) { ... }
    │      if (entitlement.limit("maxOutlets") > currentCount) { ... }
    ▼
UI renders based on entitlement
```

## Firestore Collection Relationships

```
platformAdminAllowlist/{uid} ─────┐
                                   │
                                   │ Checked during
                                   │ admin operations
                                   │
platformUserMeta/{uid} ────────────┼─────┐
  (trial tracking)                 │     │
                                   │     │
users/{uid} ──────────────────────┤     │
  ├─ private/contact               │     │
  └─ businessMemberships/          │     │
       {businessId}                │     │
            │                      │     │
            │ Index                │     │
            ▼                      │     │
businesses/{businessId} ───────────┤     │
  ├─ primaryOutletId (NEW)         │     │
  ├─ members/{uid} ────────────────┤     │
  └─ outlets/{outletId}            │     │
       └─ records/{recordId}       │     │
            (POS data - untouched) │     │
            │                      │     │
            ▼                      │     │
subscriptionBusinessIndex/ ────────┤     │
  {businessId} ──┐                 │     │
                 │ Points to       │     │
                 ▼                 │     │
subscriptions/{subscriptionId} ────┤     │
  ├─ phoneE164                     │     │
  ├─ ownerUid ─────────────────────┘     │
  ├─ planId ────────┐                    │
  ├─ status         │                    │
  └─ coveredBusinesses/                  │
       {businessId}                      │
            │                            │
            │ Max 25 businesses          │
            ▼                            │
subscriptionPhoneIndex/ ────────────────┤
  {phoneDigits}/                        │
    assignments/                        │
      {subscriptionId}                  │
            │                           │
            │ One phone can have        │
            │ multiple subscription     │
            │ groups                    │
            ▼                           │
plans/{planId} ─────────────────────────┤
  ├─ limits (map)                       │
  └─ features (map)                     │
            │                           │
            ▼                           │
businessOverrides/{businessId} ─────────┤
  ├─ limits (map)                       │
  ├─ features (map)                     │
  └─ expiresAt ← MUST CHECK!            │
            │                           │
            ▼                           │
businessUsage/{businessId} ─────────────┤
  ├─ activeOutletCount                  │
  ├─ activeStaffCount                   │
  └─ reservedStaffCount                 │
            │                           │
            │ ** Backfill required **   │
            ▼                           │
subscriptionPayments/{paymentId} ───────┤
  └─ type: PAYMENT / REVERSAL           │
            │                           │
            ▼                           │
paymentReversalState/{paymentId} ───────┤
  (over-reversal guard)                 │
            │                           │
            ▼                           │
platformDailyMetricShards/ ─────────────┤
  {dayKey}_{shardId}                    │
  (write-time aggregates)               │
            │                           │
            ▼                           │
adminAuditLogs/{logId} ─────────────────┤
  (every mutation logged)               │
            │                           │
            ▼                           │
idempotencyKeys/{requestId} ────────────┤
  (duplicate prevention)                │
            │                           │
            ▼                           │
businessInvitations/{invitationId} ─────┘
  (ROOT collection, not nested)
  Matches Android CloudTenantSchema.kt
```

## Worker Internal Connections

```
┌─────────────────────────────────────────────────────────┐
│              CLOUDFLARE WORKER INTERNALS                │
└─────────────────────────────────────────────────────────┘

Incoming Request
    │
    ▼
┌───────────────────────┐
│ CORS Validation       │
│ (Admin web origin)    │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ Payload Limits        │
│ (1 MB max JSON)       │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ JWT Verification      │
│ jose + cached JWKS    │
│ from Google           │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ authPolicy.ts         │
│ Explicit route lookup │
│ (NO wildcards)        │
└───────────────────────┘
    │
    ├─→ PUBLIC
    ├─→ AUTHENTICATED_USER
    ├─→ VERIFIED_PHONE
    ├─→ ACTIVE_BUSINESS_MEMBER
    ├─→ BUSINESS_OWNER
    ├─→ OWNER_OR_ACTIVE_ADMIN
    ├─→ ACTIVE_ADMIN ───────┐
    └─→ ACTIVE_ADMIN_RECENT_AUTH
                            │
                            │ For ACTIVE_ADMIN:
                            ▼
                ┌─────────────────────────┐
                │ Check JWT token.admin   │
                │ AND                     │
                │ platformAdminAllowlist/ │
                │ {uid}.enabled === true  │
                └─────────────────────────┘
    │
    ▼
┌───────────────────────┐
│ idempotencyKeys check │
│ (UUID v4 + hash)      │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ OAuth Token Cache     │
│ (5-min pre-refresh)   │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ Firestore REST API    │
│ worker/src/           │
│ firestore.ts          │
│                       │
│ • beginTransaction    │
│ • batchGet (max 8)    │
│ • commit              │
│ • 3-attempt retry on  │
│   ABORTED (409)       │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ Business Logic        │
│ (quota checks,        │
│  state machines,      │
│  validations)         │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ Audit Log Write       │
│ (same transaction)    │
└───────────────────────┘
    │
    ▼
┌───────────────────────┐
│ Metric Shard Update   │
│ (if applicable)       │
└───────────────────────┘
    │
    ▼
Success Response
```

## Dashboard Analytics Connection

```
┌─────────────────────────────────────────────────────────┐
│           DASHBOARD METRICS (Write-Time Sharding)       │
└─────────────────────────────────────────────────────────┘

Event: Business Registration
    │
    ▼
Cloudflare Worker
    │
    │ 1. Calculate IST date (Asia/Kolkata, UTC+05:30)
    │    dayKey = "2026-11-30"
    │
    │ 2. Calculate shard
    │    shardId = fnv1a32(businessId) % 16
    │    Example: shardId = 7
    │
    │ 3. Within Firestore transaction:
    │    
    │    CREATE businesses/{businessId}
    │    CREATE businessUsage/{businessId}
    │    
    │    UPDATE platformDailyMetricShards/2026-11-30_7
    │      businessesRegistered += 1
    │    
    │    CREATE adminAuditLogs/{logId}
    │
    │ 4. Commit transaction
    ▼
Success

─────────────────────────────────────────────────────────

React Admin Dashboard
    │
    │ User opens dashboard (defaults to 30 days)
    ▼
Query Firestore (Client SDK direct read):
    │
    │ WHERE dayKey >= "2026-11-01"
    │   AND dayKey <= "2026-11-30"
    │
    │ Returns: 240 documents (30 days × 8 shards/day)
    │
    │ Browser aggregates:
    │   Sum all businessesRegistered fields
    │   Sum all netCollectionsMinor fields
    │   Sum all paymentCount fields
    │
    │ Cache in localStorage (15-30 min)
    │   Completed past days: full cache
    │   Today: fetch every refresh
    ▼
Render charts
```

## Security Boundary Connections

```
┌─────────────────────────────────────────────────────────┐
│                   SECURITY BOUNDARIES                   │
└─────────────────────────────────────────────────────────┘

CLIENT (Browser/Android)
    │
    │ Can read:
    │   • Own user document
    │   • Businesses where active member
    │   • Own private/contact
    │
    │ CANNOT write:
    │   • ANYTHING in platform collections
    │   • Business planTier, status, primaryOutletId
    │   • Outlet creation or status changes
    │   • Member documents (except self-reads)
    │
    │ CAN write (POS only):
    │   • /businesses/{businessId}/outlets/{outletId}/records/{recordId}
    │   • (Offline-first sync, unchanged)
    │
    ▼
FIRESTORE SECURITY RULES
    │
    │ function isActiveAdmin() {
    │   return request.auth != null
    │     && request.auth.token.admin == true
    │     && exists(platformAdminAllowlist/{uid})
    │     && get(platformAdminAllowlist/{uid}).data.enabled == true
    │ }
    │
    │ Closes ~1 hour JWT stale read window!
    │
    ▼
CLOUDFLARE WORKER (Service Account)
    │
    │ authPolicy.ts explicit registry:
    │   /v1/registerBusiness     → AUTHENTICATED_USER
    │   /v1/createOutlet         → BUSINESS_OWNER
    │   /v1/createSubscription   → ACTIVE_ADMIN
    │   /v1/recordPayment        → ACTIVE_ADMIN
    │   /v1/correctPayment       → ACTIVE_ADMIN_RECENT_AUTH
    │   ... (all endpoints explicitly mapped)
    │
    │ Unmapped routes → HTTP 404/403
    │ NO wildcard matching
    │
    ▼
FIRESTORE (Service Account writes)
    │
    │ All writes go through Worker
    │ Atomic transactions
    │ Audit logs in same transaction
    │ Idempotency keys prevent duplicates
    │
    ▼
DATA PERSISTED
```

## Phone Number Handling (NO HASHING in Blueprint!)

```
┌─────────────────────────────────────────────────────────┐
│          PHONE NUMBER STORAGE (Plain 10-digit)          │
└─────────────────────────────────────────────────────────┘

Admin creates subscription:
    │
    │ POST /v1/createSubscription
    │ { phone: "+919876543210", planId: "PLAN_PRO", ... }
    │
    ▼
Cloudflare Worker
    │
    │ 1. Normalize to E.164: "+919876543210"
    │
    │ 2. Extract 10 digits: "9876543210"
    │
    │ 3. Transaction:
    │    
    │    CREATE subscriptions/{subscriptionId}
    │      phoneE164: "+919876543210"
    │      status: "PENDING_CLAIM"
    │    
    │    CREATE subscriptionPhoneIndex/9876543210
    │      phoneE164: "+919876543210"
    │    
    │    CREATE subscriptionPhoneIndex/9876543210/assignments/{subscriptionId}
    │      status: "PENDING_CLAIM"
    │
    ▼
Customer claims with phone OTP:
    │
    │ Firebase Auth verifies phone
    │ JWT contains: { phone_number: "+919876543210" }
    │
    ▼
POST /v1/claimSubscription (NO phone in body!)
    │
    ▼
Cloudflare Worker
    │
    │ 1. Extract phone from JWT claims (NEVER from body)
    │    phone = jwt.phone_number = "+919876543210"
    │
    │ 2. Extract 10 digits: "9876543210"
    │
    │ 3. Query:
    │    subscriptionPhoneIndex/9876543210/assignments/*
    │      WHERE status = "PENDING_CLAIM"
    │
    │ 4. If multiple → Return selection list
    │    If single → Auto-select
    │
    │ 5. User confirms selection
    │
    │ 6. Transaction:
    │    
    │    UPDATE subscriptions/{subscriptionId}
    │      status: "ACTIVE"
    │      ownerUid: {uid}
    │    
    │    UPDATE subscriptionPhoneIndex/9876543210/assignments/{subscriptionId}
    │      status: "CLAIMED"
    │      ownerUid: {uid}
    │
    ▼
CLAIMED!

NOTE: NO HMAC-SHA256 hashing in Blueprint!
      Plain 10-digit storage in subscriptionPhoneIndex
```

## Two-Tier Storage Pattern

```
┌─────────────────────────────────────────────────────────┐
│              TWO-TIER STORAGE PATTERN                   │
└─────────────────────────────────────────────────────────┘

TIER 1: Authoritative Pointers (Worker-Only)
    │
    ├─→ subscriptionBusinessIndex/{businessId}
    │     Sole pointer: business → subscription
    │     Worker write with exists: false precondition
    │
    ├─→ subscriptionPhoneIndex/{phoneDigits}
    │     Sole pointer: phone → subscription(s)
    │     Supports multiple groups per phone
    │
    └─→ platformAdminAllowlist/{uid}
          Admin authorization
          Checked by BOTH Worker AND Rules

TIER 2: Mirrored Data (Read Performance)
    │
    ├─→ subscriptions/{subscriptionId}/coveredBusinesses/{businessId}
    │     Mirror of linked businesses
    │     Max 25 per subscription
    │
    ├─→ businesses/{businessId}.planTier
    │     ** DEPRECATED compatibility field **
    │     Not authoritative!
    │     subscriptionBusinessIndex is truth
    │
    └─→ businessUsage/{businessId}
          Transactional counters
          activeOutletCount, activeStaffCount
          ** Requires backfill before hard enforcement **
```

---

## Summary: What Connects to What

1. **Admin Browser** → Cloudflare Pages (React app)
2. **Cloudflare Pages** → Cloudflare Worker (`POST /v1/*` with JWT)
3. **Cloudflare Worker** → Firebase Auth (JWT verification via Google JWKS)
4. **Cloudflare Worker** → Google OAuth2 (Service Account token for Firestore)
5. **Cloudflare Worker** → Firestore REST API (all database operations)
6. **Android POS App** → Firebase Auth (Phone OTP sign-in)
7. **Android POS App** → Cloudflare Worker (entitlement checks, business operations)
8. **Android POS App** → Firestore Direct (offline-first POS records sync, unchanged)
9. **Firestore Security Rules** → `platformAdminAllowlist` (admin verification)
10. **Admin Dashboard** → Firestore Client SDK (direct reads for metrics/lists)

**NO Cloud Functions exist in this architecture!**
