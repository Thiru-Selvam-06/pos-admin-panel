# Agent Work Division - POS Admin Panel

## Project Context

**Firebase Project:** `pos-development-7fa10` (Blaze Plan - paid, unlimited)
**Current State:** Admin panel deployed with flickering fixed, but most features incomplete
**Architecture Decision:** Use Firebase Cloud Functions (NOT Cloudflare Worker) since we have Blaze plan
**Workspace:** `c:\Users\user\Desktop\source`

---

## 🔴 AGENT 1 (CRITICAL WORK) - Firebase Functions + Core Backend

### Your Responsibility
Build the **secure backend API layer** using Firebase Cloud Functions with Firebase Admin SDK. This is the foundation that everything else depends on.

### Environment Setup
- **Functions Directory:** `c:\Users\user\Desktop\source\functions`
- **Language:** TypeScript
- **Framework:** Firebase Cloud Functions v2 (2nd gen)
- **Region:** `asia-south1`
- **Runtime:** Node.js 20
- **Admin SDK:** firebase-admin (already installed)

### Critical Tasks (In Order)

#### 1. Set Up Cloud Functions Infrastructure
**Goal:** Working Cloud Functions deployment with HTTPS endpoints

**Files to Create/Modify:**
- `functions/package.json` - Add dependencies
- `functions/tsconfig.json` - TypeScript config
- `functions/src/index.ts` - Main entry point
- `firebase.json` - Functions config

**Dependencies Needed:**
```json
{
  "firebase-functions": "^5.0.0",
  "firebase-admin": "^12.0.0",
  "express": "^4.18.2",
  "cors": "^2.8.5"
}
```

**Deliverable:**
- Deployed function at: `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`
- Health check endpoint: `GET /health` returns `{"status": "ok"}`

---

#### 2. Authentication Middleware
**Goal:** Verify Firebase ID tokens, resolve admin from `admins` collection, check capabilities

**Files to Create:**
- `functions/src/middleware/auth.ts`
- `functions/src/lib/admin-auth.ts`

**What to Build:**
```typescript
// Middleware that:
// 1. Extracts Bearer token from Authorization header
// 2. Verifies token with admin.auth().verifyIdToken()
// 3. Loads admin doc from /admins/{uid}
// 4. Checks if admin is active
// 5. Attaches admin + capabilities to req.admin
// 6. Returns 401/403 on failures

// Capability checker helper:
function requireCapability(cap: string): Middleware
```

**Firestore Collections You'll Read:**
- `admins/{uid}` - Admin documents

**Deliverable:**
- Working auth middleware
- Test endpoint: `GET /me` returns current admin profile

---

#### 3. Business Management API
**Goal:** Full CRUD for businesses with capability checks

**Files to Create:**
- `functions/src/routes/businesses.ts`
- `functions/src/lib/business-service.ts`

**Endpoints to Implement:**
```
GET    /businesses                - List (paginated, filterable)
POST   /businesses                - Create business
GET    /businesses/:id            - Get details
PATCH  /businesses/:id            - Update
POST   /businesses/:id/transfer   - Transfer ownership
POST   /businesses/:id/suspend    - Suspend
POST   /businesses/:id/resume     - Resume
```

**Capability Requirements:**
- `biz.list` - List
- `biz.create` - Create
- `biz.read` - Get details
- `biz.edit` - Update
- `biz.transfer` - Transfer (SUPER_ADMIN only)
- `biz.suspend` - Suspend
- `biz.resume` - Resume

**Business Document Schema:**
```typescript
{
  id: string;              // Auto-generated
  name: string;
  ownerEmail: string;
  ownerUid?: string;
  accountId?: string;      // Link to accounts collection
  status: 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;       // Admin UID
}
```

**Firestore Collections:**
- READ/WRITE: `businesses/{id}`
- WRITE: `adminAuditLogs/{logId}` (audit every change)

**Validation Rules:**
- Name: 1-100 chars, required
- Email: Valid email format
- Status transitions: ACTIVE ↔ SUSPENDED, ACTIVE → ARCHIVED (no reverse)

**Deliverable:**
- All 7 endpoints working
- Audit logs written for every operation
- Pagination with cursor support
- Error handling (400, 403, 404, 500)

---

#### 4. Account Management API
**Goal:** POS account creation and management (separate from business owner)

**Files to Create:**
- `functions/src/routes/accounts.ts`
- `functions/src/lib/account-service.ts`

**Endpoints to Implement:**
```
GET    /businesses/:businessId/account        - Get account
POST   /businesses/:businessId/account        - Create account
PATCH  /businesses/:businessId/account        - Update
POST   /businesses/:businessId/account/disable - Disable
```

**Capability Requirements:**
- `account.read` - Get
- `account.create` - Create
- `account.edit` - Update
- `account.disable` - Disable (SUPER_ADMIN only)

**Account Document Schema:**
```typescript
{
  id: string;              // Auto-generated
  businessId: string;
  email: string;           // POS app login email
  firebaseUid?: string;    // Set when created in Firebase Auth
  status: 'PENDING' | 'ACTIVE' | 'DISABLED';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;       // Admin UID
}
```

**What to Do:**
1. Create account document in Firestore `accounts/{id}`
2. Create user in Firebase Auth with email/password
3. Store `firebaseUid` in account doc
4. Update business doc with `accountId`
5. Write audit log

**Firestore Collections:**
- READ/WRITE: `accounts/{id}`
- READ/WRITE: `businesses/{id}` (update accountId)
- WRITE: `adminAuditLogs/{logId}`

**Firebase Auth Operations:**
- `admin.auth().createUser({ email, password })`
- `admin.auth().updateUser(uid, { disabled: true })`

**Deliverable:**
- All 4 endpoints working
- Account creation creates Firebase Auth user
- Disable action disables both Firestore doc and Auth user
- Audit logs for every operation

---

#### 5. Subscription Management API
**Goal:** Assign, manage, suspend, resume, renew subscriptions

**Files to Create:**
- `functions/src/routes/subscriptions.ts`
- `functions/src/lib/subscription-service.ts`

**Endpoints to Implement:**
```
GET    /subscriptions                       - List
GET    /subscriptions/:businessId           - Get
POST   /subscriptions                       - Assign subscription
POST   /subscriptions/:businessId/suspend   - Suspend
POST   /subscriptions/:businessId/resume    - Resume
POST   /subscriptions/:businessId/renew     - Manual renewal
```

**Capability Requirements:**
- `sub.list` - List
- `sub.read` - Get
- `sub.assign` - Assign
- `sub.suspend` - Suspend
- `sub.resume` - Resume
- `sub.renew` - Manual renew

**Subscription Status Logic (COMPUTED):**
```typescript
function computeStatus(sub: Subscription): Status {
  const now = Date.now();
  
  if (sub.trialEndsAt && now < sub.trialEndsAt) {
    return 'TRIAL';
  }
  
  if (now > sub.expiresAt) {
    return 'FROZEN';
  }
  
  const daysUntilExpiry = (sub.expiresAt - now) / (24 * 60 * 60 * 1000);
  if (daysUntilExpiry <= 7) {
    return 'EXPIRING';
  }
  
  return 'PAID';
}
```

**Subscription Document Schema:**
```typescript
{
  id: string;                    // = businessId (one sub per business)
  businessId: string;
  planId: string;
  planVersion: number;
  startsAt: Timestamp;
  expiresAt: Timestamp;
  trialEndsAt?: Timestamp;
  status: 'TRIAL' | 'PAID' | 'EXPIRING' | 'FROZEN';  // COMPUTED
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}
```

**Operations:**
- **Assign:** Create subscription, write audit log
- **Suspend:** Set status = 'FROZEN', expiresAt = now
- **Resume:** Restore previous expiresAt, recompute status
- **Renew:** Extend expiresAt by plan's billing cycle days

**Firestore Collections:**
- READ/WRITE: `subscriptions/{businessId}`
- READ: `plans/{planId}` (to get billing cycle)
- WRITE: `adminAuditLogs/{logId}`

**Deliverable:**
- All 6 endpoints working
- Status computed dynamically (never stored)
- Renew extends expiry correctly
- Audit logs for every operation

---

#### 6. Payment Recording API
**Goal:** Record payments, reverse payments, extend subscriptions

**Files to Create:**
- `functions/src/routes/payments.ts`
- `functions/src/lib/payment-service.ts`

**Endpoints to Implement:**
```
GET    /payments                 - List
POST   /payments                 - Record payment
POST   /payments/:id/reverse     - Reverse payment
```

**Capability Requirements:**
- `payment.list` - List
- `payment.record` - Record
- `payment.reverse` - Reverse (SUPER_ADMIN only)

**Payment Document Schema:**
```typescript
{
  id: string;              // Auto-generated
  businessId: string;
  subscriptionId: string;  // = businessId
  amountMinor: number;     // Amount in paise/cents
  currency: string;        // 'INR'
  paidAt: Timestamp;
  recordedBy: string;      // Admin UID
  note?: string;
  reversalOf?: string;     // Payment ID being reversed
  isReversal: boolean;
  createdAt: Timestamp;
}
```

**Record Payment Logic:**
1. Create payment doc in `subscriptionPayments/{id}`
2. Update subscription's `expiresAt` (extend by plan's billing cycle)
3. Write audit log
4. Use Firestore transaction for atomicity

**Reverse Payment Logic:**
1. Create reversing payment (negative amount, `reversalOf` set)
2. Update subscription's `expiresAt` (subtract plan's billing cycle)
3. Write audit log
4. Use Firestore transaction

**Firestore Collections:**
- READ/WRITE: `subscriptionPayments/{id}`
- READ/WRITE: `subscriptions/{businessId}` (update expiresAt)
- READ: `plans/{planId}` (get billing cycle)
- WRITE: `adminAuditLogs/{logId}`

**Deliverable:**
- All 3 endpoints working
- Payment recording extends subscription atomically
- Reversal creates negative entry (append-only ledger)
- Transaction ensures consistency
- Audit logs for every operation

---

#### 7. Phone Search API (Secure)
**Goal:** Search subscription by phone number with server-side SHA-256 hashing

**Files to Create:**
- `functions/src/routes/phone-search.ts`
- `functions/src/lib/phone-hash.ts`

**Endpoint to Implement:**
```
GET /subscriptions/search/phone?phoneE164=+918072167070
```

**Capability:** `sub.read`

**How It Works:**
1. Receive phone number in E.164 format (`+918072167070`)
2. Hash with SHA-256 on server: `hash = sha256(phoneE164 + SECRET)`
3. Query `subscriptionPhoneIndex/{hash}` collection
4. Return subscription details

**Phone Index Document Schema:**
```typescript
{
  hash: string;            // SHA-256(phoneE164 + SECRET)
  businessId: string;
  subscriptionId: string;  // = businessId
  createdAt: Timestamp;
}
```

**Secret:**
- Store in environment: `PHONE_HASH_SECRET`
- Get from Firebase Config: `firebase functions:config:set phone.secret="your-random-secret"`
- Access in code: `functions.config().phone.secret`

**Firestore Collections:**
- READ: `subscriptionPhoneIndex/{hash}`
- READ: `subscriptions/{businessId}`

**Security:**
- Phone hashing MUST be server-side only
- Client never sees phone index collection
- Firestore rule: `allow read, write: if false` for subscriptionPhoneIndex

**Deliverable:**
- Phone search endpoint working
- Server-side SHA-256 hashing
- Phone index collection created when subscription assigned
- Returns 404 if phone not found

---

#### 8. Audit Logs API
**Goal:** Queryable audit trail with filters

**Files to Create:**
- `functions/src/routes/audit.ts`
- `functions/src/lib/audit-service.ts`

**Endpoint to Implement:**
```
GET /audit?action=biz.create&actor=adminUid&limit=50&cursor=xyz
```

**Capability:** `audit.read`

**Audit Log Schema:**
```typescript
{
  id: string;              // Auto-generated timestamp-based
  timestamp: Timestamp;
  adminUid: string;
  adminEmail: string;
  action: string;          // e.g. 'biz.create', 'sub.assign'
  resourceType: string;    // 'business' | 'account' | 'subscription' | 'payment'
  resourceId: string;
  before?: any;            // State before change
  after?: any;             // State after change
  metadata?: Record<string, any>;
}
```

**Query Filters:**
- `action` - Filter by action type
- `actor` - Filter by admin UID
- `resourceType` - Filter by resource
- `resourceId` - Filter by specific resource
- `limit` - Page size (default 50, max 100)
- `cursor` - Pagination cursor

**Firestore Collections:**
- READ: `adminAuditLogs/{logId}`

**Deliverable:**
- Audit logs endpoint with filters
- Pagination support
- Helper function to write audit logs (used by all other endpoints)

---

#### 9. Export API
**Goal:** Export all admin data as JSON

**Files to Create:**
- `functions/src/routes/export.ts`

**Endpoint to Implement:**
```
GET /export
```

**Capability:** `export.all` (SUPER_ADMIN only)

**What to Export:**
- All documents from: `admins`, `businesses`, `accounts`, `plans`, `subscriptions`, `subscriptionPayments`, `subscriptionPaymentCorrections`, `adminAuditLogs`
- Format: JSON object with collection names as keys

**Response:**
```json
{
  "exportedAt": "2025-01-10T12:00:00Z",
  "collections": {
    "admins": [...],
    "businesses": [...],
    "accounts": [...],
    "plans": [...],
    "subscriptions": [...],
    "subscriptionPayments": [...],
    "subscriptionPaymentCorrections": [...],
    "adminAuditLogs": [...]
  }
}
```

**Deliverable:**
- Export endpoint returns complete JSON
- Large exports handled (consider streaming if > 10MB)

---

### Testing Your Work

**Manual Testing:**
```bash
# Get access token
firebase login
export TOKEN=$(firebase auth:print-id-token)

# Test endpoints
curl -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/me

curl -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses

curl -X POST -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Test Business","ownerEmail":"test@example.com"}' \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses
```

**Automated Testing:**
- Write tests in `functions/test/` using Mocha + Chai
- Use Firebase emulators for testing
- Run: `npm test`

---

### Deployment Commands

```bash
cd c:\Users\user\Desktop\source\functions
npm install
npm run build
firebase deploy --only functions --project pos-development-7fa10
```

---

### Success Criteria

✅ All endpoints deployed and accessible
✅ Authentication middleware working
✅ Capability checks enforced
✅ Audit logs written for all mutations
✅ Transactions used for critical operations
✅ Error handling (400, 401, 403, 404, 500)
✅ Phone hashing is server-side only
✅ No security vulnerabilities

---

### Files You'll Create

```
functions/
├── package.json
├── tsconfig.json
├── .gitignore
├── src/
│   ├── index.ts                    # Main entry
│   ├── middleware/
│   │   └── auth.ts                 # Auth middleware
│   ├── routes/
│   │   ├── businesses.ts           # Business CRUD
│   │   ├── accounts.ts             # Account management
│   │   ├── subscriptions.ts        # Subscription ops
│   │   ├── payments.ts             # Payment recording
│   │   ├── phone-search.ts         # Phone search
│   │   ├── audit.ts                # Audit logs
│   │   └── export.ts               # Data export
│   ├── lib/
│   │   ├── admin-auth.ts           # Admin resolution
│   │   ├── business-service.ts     # Business logic
│   │   ├── account-service.ts      # Account logic
│   │   ├── subscription-service.ts # Subscription logic
│   │   ├── payment-service.ts      # Payment logic
│   │   ├── phone-hash.ts           # Phone hashing
│   │   └── audit-service.ts        # Audit logging
│   └── types/
│       └── index.ts                # Shared types
└── test/
    └── *.test.ts                   # Tests
```

---

### Coordination with Agent 2

**What Agent 2 Depends On:**
- Your deployed function URL: `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`
- All endpoints working and documented
- Error response format consistent

**Communication:**
- When you deploy, update `admin-web/src/lib/api-client.ts` with the function URL
- Document all endpoints in `FUNCTIONS_API.md`
- Let Agent 2 know when each endpoint is ready

**Don't Touch:**
- `admin-web/` directory (Agent 2's responsibility)
- UI files, React components
- Vite config

---

## Your Deliverable

When done, create `FUNCTIONS_COMPLETE.md` with:
1. Deployed function URL
2. All endpoint URLs documented
3. Capability requirements per endpoint
4. Example curl commands for testing
5. Any known issues or limitations

---

**START HERE:**
1. Set up `functions/` directory structure
2. Deploy hello world function
3. Implement auth middleware
4. Build endpoints one by one in the order listed above
5. Test each endpoint before moving to next
6. Deploy incrementally (don't wait until everything is done)

Good luck! 🚀
