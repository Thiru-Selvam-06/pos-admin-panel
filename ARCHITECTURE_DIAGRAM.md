# Mark OS Admin Panel - Architecture Diagram

## System Overview

```
┌─────────────────────────────────────────────────────────────────────┐
│                      Mark OS Admin Panel                             │
│                   (Firebase Hybrid Architecture)                     │
└─────────────────────────────────────────────────────────────────────┘

┌───────────────────────────────────────────────────────────────────────────┐
│                           PRESENTATION LAYER                              │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                    React Admin Dashboard                        │    │
│  │                  (admin-web/ - Next.js App)                     │    │
│  │                                                                 │    │
│  │  Components:                                                    │    │
│  │  • BusinessDashboard  • SubscriptionList                       │    │
│  │  • PaymentHistory     • BusinessDetails                        │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
                                    │
                                    │ HTTPS
                                    │
                    ┌───────────────┴───────────────┐
                    │                               │
                    ▼                               ▼
┌──────────────────────────────────┐  ┌────────────────────────────────┐
│      READS (Client SDK)          │  │   WRITES (Cloud Functions)     │
├──────────────────────────────────┤  ├────────────────────────────────┤
│                                  │  │                                │
│  firestore-read.ts               │  │  api.ts (HTTP Client)          │
│  • listBusinesses()              │  │  • createSubscription()        │
│  • getBusinessById()             │  │  • claimSubscription()         │
│  • listSubscriptions()           │  │  • recordPayment()             │
│  • listPayments()                │  │  • manageSubscription()        │
│  • getDashboardMetrics()         │  │                                │
│                                  │  │                                │
│  Direct Firestore SDK calls      │  │  HTTPS Callable Functions      │
│  (Read-only access)              │  │  (Authenticated endpoints)     │
│                                  │  │                                │
└──────────────────────────────────┘  └────────────────────────────────┘
                    │                               │
                    │                               │
                    │          Firebase Auth        │
                    └───────────────┬───────────────┘
                                    │
                                    │ Admin-only rules
                                    │ (custom claims)
                                    │
                                    ▼
┌───────────────────────────────────────────────────────────────────────────┐
│                      FIREBASE INFRASTRUCTURE                              │
├───────────────────────────────────────────────────────────────────────────┤
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                    Firebase Authentication                      │    │
│  │                                                                 │    │
│  │  • Admin role verification (custom claims)                     │    │
│  │  • request.auth.token.admin === true                           │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                   Cloud Functions (Node.js)                     │    │
│  │                     (functions/src/)                            │    │
│  │                                                                 │    │
│  │  Sensitive Operations (HTTPS Callable):                        │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  createSubscription                            │            │    │
│  │  │  • HMAC-SHA256 phone hashing                   │            │    │
│  │  │  • Atomic writes (Firestore transactions)      │            │    │
│  │  │  • Business + subscription + initial payment   │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  claimSubscription                             │            │    │
│  │  │  • HMAC-SHA256 phone hashing                   │            │    │
│  │  │  • Atomic mobile app claiming                  │            │    │
│  │  │  • Status: unclaimed → active                  │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  recordPayment                                 │            │    │
│  │  │  • Payment recording + subscription renewal    │            │    │
│  │  │  • Atomic transaction                          │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  manageSubscription                            │            │    │
│  │  │  • Status changes (pause, cancel, reactivate)  │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │                                                                 │    │
│  │  Security Layer (lib/):                                        │    │
│  │  • phone.ts - HMAC-SHA256 hashing with secret validation      │    │
│  │  • transactions.ts - Atomic Firestore operations              │    │
│  │  • adminAuth.ts - Admin role verification                     │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
│  ┌─────────────────────────────────────────────────────────────────┐    │
│  │                   Firebase Secret Manager                       │    │
│  │                                                                 │    │
│  │  • PHONE_HASH_SECRET (32+ bytes)                               │    │
│  │  • Auto-injected into Cloud Functions                          │    │
│  │  • No hardcoded fallback (security enforced)                   │    │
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
│  │                    Cloud Firestore                              │    │
│  │                                                                 │    │
│  │  Collections:                                                   │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  businesses/                                   │            │    │
│  │  │  • id, name, phoneIndexId (hashed)             │            │    │
│  │  │  • phoneIndexVersion ('hmac_v1')               │            │    │
│  │  │  • currentSubscriptionId                       │            │    │
│  │  │  • registeredAt, lastActive                    │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  subscriptions/                                │            │    │
│  │  │  • id, businessId, phoneIndexId (hashed)       │            │    │
│  │  │  • status (unclaimed, active, paused, expired) │            │    │
│  │  │  • expiresAt, mobileDeviceId                   │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  payments/                                     │            │    │
│  │  │  • id, businessId, subscriptionId              │            │    │
│  │  │  • amount, paidAt, phoneIndexId (hashed)       │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │  ┌────────────────────────────────────────────────┐            │    │
│  │  │  phone_index/                                  │            │    │
│  │  │  • phoneIndexId (doc ID - hashed)              │            │    │
│  │  │  • businessId (reference)                      │            │    │
│  │  │  • phoneIndexVersion ('hmac_v1')               │            │    │
│  │  └────────────────────────────────────────────────┘            │    │
│  │                                                                 │    │
│  │  Security Rules:                                                │    │
│  │  • Admin reads: request.auth.token.admin == true               │    │
│  │  • All writes: false (Cloud Functions only)                    │    │
│  │                                                                 │    │
│  └─────────────────────────────────────────────────────────────────┘    │
│                                                                           │
└───────────────────────────────────────────────────────────────────────────┘
```

## Security Architecture

```
┌────────────────────────────────────────────────────────────────────┐
│                     SECURITY BOUNDARIES                            │
└────────────────────────────────────────────────────────────────────┘

Phone Number Security (HMAC-SHA256):
─────────────────────────────────────
  Raw Phone: +1234567890
       ↓
  Normalize (libphonenumber-js)
       ↓
  HMAC-SHA256(phone, PHONE_HASH_SECRET)
       ↓
  Hashed: "hmac_v1_a3f2d8e9..."
       ↓
  Stored in: phoneIndexId field
  
  ✓ Secret stored in Firebase Secret Manager
  ✓ 32+ byte minimum enforced
  ✓ No hardcoded fallback
  ✓ Not enumerable (rainbow tables ineffective)

Authentication & Authorization:
───────────────────────────────
  Client Request
       ↓
  Firebase Auth Token (JWT)
       ↓
  Custom Claims: { admin: true }
       ↓
  ┌──────────────────────────────┐
  │  Cloud Functions:            │
  │  validateAdminAuth()         │
  │  • Checks token.admin        │
  │  • Throws if unauthorized    │
  └──────────────────────────────┘
       ↓
  ┌──────────────────────────────┐
  │  Firestore Rules:            │
  │  match /businesses/{id} {    │
  │    allow read: if            │
  │      request.auth.token.admin│
  │      == true;                │
  │    allow write: if false;    │
  │  }                           │
  └──────────────────────────────┘

Data Write Path (Atomic):
─────────────────────────
  Client → Cloud Function
       ↓
  Admin Auth Check
       ↓
  Transaction Start
       ↓
  ┌────────────────────────┐
  │ Firestore Transaction  │
  │ • Read existing data   │
  │ • Validate constraints │
  │ • Write all changes    │
  │ • Commit atomically    │
  └────────────────────────┘
       ↓
  Success/Failure Response
```

## Data Flow Diagram

```
┌────────────────────────────────────────────────────────────────────┐
│                     SUBSCRIPTION LIFECYCLE                         │
└────────────────────────────────────────────────────────────────────┘

1. CREATE SUBSCRIPTION:
   ────────────────────
   Admin Dashboard
        ↓ POST /createSubscription
        ↓ { businessName, phone, email, mobileDeviceId?, expiresAt }
        ↓
   Cloud Function
        ↓ validateAdminAuth()
        ↓ hashPhoneE164(phone, secret) → phoneIndexId
        ↓
   Firestore Transaction
        ↓ Check phone_index (duplicate prevention)
        ↓ Create business document
        ↓ Create subscription document (status: unclaimed)
        ↓ Create phone_index document
        ↓ Create initial payment record
        ↓ COMMIT
        ↓
   Response: { businessId, subscriptionId }

2. CLAIM SUBSCRIPTION (Mobile App):
   ────────────────────────────────
   Mobile App
        ↓ POST /claimSubscription
        ↓ { phone, mobileDeviceId }
        ↓
   Cloud Function
        ↓ validateAdminAuth()
        ↓ hashPhoneE164(phone, secret) → phoneIndexId
        ↓
   Firestore Transaction
        ↓ Find subscription by phoneIndexId
        ↓ Check status === 'unclaimed'
        ↓ Update subscription.mobileDeviceId
        ↓ Update subscription.status = 'active'
        ↓ COMMIT
        ↓
   Response: { subscriptionId, status: 'active' }

3. RECORD PAYMENT:
   ───────────────
   Admin Dashboard
        ↓ POST /recordPayment
        ↓ { businessId, amount, renewMonths }
        ↓
   Cloud Function
        ↓ validateAdminAuth()
        ↓
   Firestore Transaction
        ↓ Get business & subscription
        ↓ Create payment document
        ↓ Update subscription.expiresAt (+renewMonths)
        ↓ Update subscription.status = 'active'
        ↓ COMMIT
        ↓
   Response: { paymentId, newExpiresAt }

4. READ DATA (Dashboard):
   ──────────────────────
   Admin Dashboard
        ↓ Firestore SDK (direct)
        ↓ collection('businesses').get()
        ↓ collection('subscriptions').get()
        ↓ collection('payments').get()
        ↓
   Firestore Rules
        ↓ Check: request.auth.token.admin == true
        ↓ Allow read
        ↓
   Data returned to client
```

## Technology Stack

```
┌────────────────────────────────────────────────────────────────────┐
│                        TECHNOLOGY STACK                            │
└────────────────────────────────────────────────────────────────────┘

Frontend:
  • Next.js (React framework)
  • Firebase SDK 9+ (modular)
  • TypeScript
  • Tailwind CSS (assumed)

Backend:
  • Firebase Cloud Functions (Node.js)
  • TypeScript
  • Firebase Admin SDK
  • libphonenumber-js (phone normalization)
  • Node.js crypto (HMAC-SHA256)

Infrastructure:
  • Firebase Authentication (custom claims)
  • Cloud Firestore (NoSQL database)
  • Firebase Secret Manager
  • Firebase Hosting (assumed)

Testing:
  • Jest (unit tests)
  • Firebase Emulators (local testing)
  • 140 test cases across 8 suites
```

## Security Considerations

### ✅ Implemented Security Features

1. **HMAC-SHA256 Phone Hashing**
   - Secret stored in Firebase Secret Manager
   - 32+ byte secret validation enforced
   - No hardcoded fallback
   - Versioned hash scheme (hmac_v1_)
   - Migration support for legacy SHA-256 hashes

2. **Admin-Only Access**
   - Custom claims: `{ admin: true }`
   - Verified in Cloud Functions
   - Enforced in Firestore rules

3. **Write Protection**
   - All writes blocked at Firestore rule level
   - Only Cloud Functions can write (server-side)
   - Prevents client-side tampering

4. **Atomic Transactions**
   - All multi-document operations use Firestore transactions
   - Prevents partial writes
   - Maintains data consistency

5. **Phone Number Normalization**
   - libphonenumber-js ensures E.164 format
   - Prevents hash collisions from format variations

### 🔒 Pre-Deployment Checklist

- [ ] Set PHONE_HASH_SECRET in Firebase Secret Manager (32+ bytes)
- [ ] Deploy Cloud Functions with HMAC implementation
- [ ] Deploy Firestore security rules (admin-only reads)
- [ ] Verify admin custom claims are set for admin users
- [ ] Run end-to-end tests in Firebase emulators
- [ ] Verify phone hashing with real secret
- [ ] Test subscription creation → claim → payment flow
- [ ] Verify audit trail completeness

## Cost Estimate

**Firebase Blaze Plan (Pay-as-you-go):**

- Cloud Functions: ~$0.40/month (estimated 1000 invocations)
- Firestore: ~$0.60/month (estimated 100 reads/writes per day)
- Secret Manager: $0.06/month (1 secret, 1000 accesses)
- **Total: ~$1-2/month** (acceptable for production)

**Free tier covers:**
- Firebase Auth (unlimited)
- Hosting (10GB/month)
- Emulators (unlimited local testing)

---

**Generated:** 2024-01-XX  
**Project:** Mark OS Admin Panel  
**Architecture:** Hybrid Firebase (Client SDK reads + Cloud Functions writes)  
**Security Level:** HMAC-SHA256 phone hashing, admin-only access, atomic transactions
