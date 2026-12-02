# POS Admin Panel - Master Blueprint V4.2 (Free Tier)

**Version:** 4.2  
**Date:** 1 December 2026  
**Status:** Production-ready specification  
**Authority:** This document is the single source of truth. If it disagrees with the one-page plan, fix this document first.

---

## 1. Architecture Overview

### 1.1 System Components

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         POS ADMIN PANEL ARCHITECTURE                        │
└─────────────────────────────────────────────────────────────────────────────┘

┌──────────────────┐     HTTPS      ┌──────────────────┐     gRPC/REST     ┌──────────────────┐
│  Admin Web App   │ ◀────────────▶ │ Cloudflare Worker│ ◀──────────────▶ │  Firebase Auth   │
│  (React + TS)    │  /api/v1/*     │  (API Gateway)   │  (Admin SDK)     │  (Existing Proj) │
│  Served by Worker│                │                  │                  │                  │
└──────────────────┘                └────────┬─────────┘                  └──────────────────┘
                                             │
                                    ┌────────┴────────┐
                                    │                 │
                           ┌────────▼────────┐ ┌───────▼────────┐
                           │  pos-control    │ │  Existing POS  │
                           │  (New Project)  │ │  Project       │
                           │  Firestore Only │ │  (Unchanged)   │
                           │  Worker Access  │ │                │
                           └─────────────────┘ └────────────────┘
```

### 1.2 Technology Stack

| Layer | Technology | Cost |
|-------|------------|------|
| **Admin Web** | React 18 + TypeScript + Vite, served as static files by Cloudflare Worker | $0 |
| **API Gateway** | Cloudflare Worker (`/api/v1/*`) | $0 (Free: 100K req/day, 10ms CPU) |
| **Authentication** | Firebase Auth (existing project) - Email/Password | $0 |
| **Admin Database** | Firebase Firestore (new project `pos-control`) | $0 (Spark: 50K reads, 20K writes/day) |
| **POS Database** | Existing Firebase project (unchanged) | $0 for now |
| **Offline Tickets** | ES256 signed JWT (Worker signs, Android verifies) | $0 |

### 1.3 Key Architectural Decisions (Locked)

1. **Three Admin Levels**: Super Admin, Sub Admin, Worker — controlled by capability strings
2. **Subscription States**: TRIAL, PAID, EXPIRING, FROZEN — computed from dates, no cron jobs
3. **One Subscription Per Business**: Document ID = Business ID
4. **Versioned Plans**: Plans are versioned documents; customer stays on their version
5. **Append-Only Payments & Audit**: Mistakes fixed with reversing entries
6. **Offline Signed Tickets**: POS app holds signed ticket valid up to 72 hours
7. **Manual Payments V1**: One currency, no payment gateway, no phone auth
8. **Worker-Only Firestore Access**: Web app and POS app NEVER read `pos-control` directly

---

## 2. Data Model (Firestore Collections in `pos-control`)

### 2.1 Collection: `admins`
```typescript
interface AdminDoc {
  id: string;                    // = Firebase Auth UID
  email: string;
  displayName: string;
  role: 'super' | 'sub' | 'worker';
  capabilities: string[];        // e.g. ["admin.create", "biz.transfer", "plan.version"]
  status: 'active' | 'disabled';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;             // admin UID
  lastLoginAt?: Timestamp;
}
```
**Rules**: Only Super Admins can create/edit admins. Last Super Admin cannot be removed.

### 2.2 Collection: `businesses`
```typescript
interface BusinessDoc {
  id: string;                    // Auto-generated
  name: string;
  ownerEmail: string;            // Firebase Auth email of owner
  ownerUid?: string;             // Firebase Auth UID (when linked)
  accountId: string;             // Reference to accounts/{accountId}
  subscriptionId?: string;       // = business ID (one sub per biz)
  status: 'active' | 'suspended' | 'transferred';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;             // admin UID
}
```

### 2.3 Collection: `accounts`
```typescript
interface AccountDoc {
  id: string;                    // Auto-generated
  businessId: string;            // Reference to businesses/{businessId}
  email: string;                 // Login email for POS app
  passwordHash: string;          // Not stored - Firebase Auth handles this
  firebaseUid?: string;          // Set when account created in Firebase Auth
  status: 'pending' | 'active' | 'disabled';
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}
```

### 2.4 Collection: `plans`
```typescript
interface PlanDoc {
  id: string;                    // e.g. "basic", "pro", "enterprise"
  name: string;
  description: string;
  currency: string;              // e.g. "INR"
  versions: PlanVersion[];       // Versioned pricing/features
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}

interface PlanVersion {
  version: number;               // 1, 2, 3...
  priceMinor: number;            // Price in minor units (paise/cents)
  billingCycleDays: number;      // 30, 90, 365
  features: string[];            // Feature flags
  effectiveFrom: Timestamp;      // When this version becomes available
  deprecatedAt?: Timestamp;      // When no longer assignable
  createdAt: Timestamp;
  createdBy: string;
}
```

### 2.5 Collection: `subscriptions`
```typescript
interface SubscriptionDoc {
  id: string;                    // = Business ID (one sub per business)
  businessId: string;
  planId: string;                // e.g. "pro"
  planVersion: number;           // Version at time of assignment
  status: 'trial' | 'paid' | 'expiring' | 'frozen';  // COMPUTED
  startsAt: Timestamp;
  expiresAt: Timestamp;          // Next renewal date
  trialEndsAt?: Timestamp;       // If trial
  paymentHistory: PaymentRef[];  // Append-only
  createdAt: Timestamp;
  updatedAt: Timestamp;
  createdBy: string;
}

interface PaymentRef {
  paymentId: string;
  amountMinor: number;
  currency: string;
  paidAt: Timestamp;
  recordedBy: string;            // admin UID
  reversalOf?: string;           // If this is a reversal
}
```

### 2.6 Collection: `payments`
```typescript
interface PaymentDoc {
  id: string;                    // Auto-generated
  businessId: string;
  subscriptionId: string;
  amountMinor: number;
  currency: string;
  paidAt: Timestamp;
  recordedBy: string;            // admin UID
  note?: string;
  reversalOf?: string;           // Payment ID being reversed
  isReversal: boolean;
  createdAt: Timestamp;
}
```

### 2.7 Collection: `audit_logs`
```typescript
interface AuditLogDoc {
  id: string;                    // Auto-generated (timestamp-based)
  timestamp: Timestamp;
  adminUid: string;
  adminEmail: string;
  action: string;                // e.g. "admin.create", "biz.transfer", "sub.assign"
  resourceType: string;          // "admin" | "business" | "account" | "plan" | "subscription" | "payment"
  resourceId: string;
  before?: any;                  // Previous state
  after?: any;                   // New state
  metadata?: Record<string, any>;
}
```

### 2.8 Collection: `tickets` (for offline POS access)
```typescript
interface TicketDoc {
  id: string;                    // = businessId
  businessId: string;
  subscriptionId: string;
  planId: string;
  planVersion: number;
  features: string[];
  expiresAt: Timestamp;          // Ticket expiry (max 72h from issue)
  issuedAt: Timestamp;
  issuedBy: string;              // Worker (system)
  signature: string;             // ES256 signature
}
```

---

## 3. API Specification (Cloudflare Worker: `/api/v1/*`)

### 3.1 Authentication
All endpoints require `Authorization: Bearer <Firebase ID Token>` header.
Worker verifies token with Firebase Admin SDK, resolves admin doc from `admins` collection, checks capabilities.

### 3.2 Endpoints

#### Auth & Identity
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/me` | (any authenticated) | Current admin profile + capabilities |
| POST | `/auth/verify` | (any) | Verify token, return admin doc |

#### Admins (Super Admin only)
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/admins` | `admin.list` | List all admins |
| POST | `/admins` | `admin.create` | Create new admin (invite) |
| PATCH | `/admins/:id` | `admin.edit` | Update role/capabilities/status |
| DELETE | `/admins/:id` | `admin.delete` | Disable admin (last super protected) |

#### Businesses
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/businesses` | `biz.list` | List businesses (paginated, filterable) |
| POST | `/businesses` | `biz.create` | Create business + account |
| GET | `/businesses/:id` | `biz.read` | Get business details |
| PATCH | `/businesses/:id` | `biz.edit` | Update business info |
| POST | `/businesses/:id/transfer` | `biz.transfer` | Transfer ownership |
| POST | `/businesses/:id/suspend` | `biz.suspend` | Suspend business |
| POST | `/businesses/:id/resume` | `biz.resume` | Resume business |

#### Accounts
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/businesses/:id/account` | `account.read` | Get account details |
| POST | `/businesses/:id/account` | `account.create` | Create POS account (Firebase Auth user) |
| PATCH | `/businesses/:id/account` | `account.edit` | Update account |
| POST | `/businesses/:id/account/disable` | `account.disable` | Disable account |

#### Plans
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/plans` | `plan.list` | List all plans with versions |
| POST | `/plans` | `plan.create` | Create new plan |
| GET | `/plans/:id` | `plan.read` | Get plan with all versions |
| POST | `/plans/:id/versions` | `plan.version` | Add new version to plan |
| PATCH | `/plans/:id/versions/:version` | `plan.version` | Deprecate/undeprecate version |

#### Subscriptions
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/subscriptions` | `sub.list` | List subscriptions (paginated, filterable) |
| GET | `/subscriptions/:businessId` | `sub.read` | Get subscription for business |
| POST | `/subscriptions` | `sub.assign` | Assign subscription to business |
| POST | `/subscriptions/:businessId/suspend` | `sub.suspend` | Suspend subscription |
| POST | `/subscriptions/:businessId/resume` | `sub.resume` | Resume subscription |
| POST | `/subscriptions/:businessId/renew` | `sub.renew` | Manual renewal (extends expiresAt) |

#### Payments
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/payments` | `payment.list` | List payments (paginated, filterable) |
| POST | `/payments` | `payment.record` | Record payment (extends subscription) |
| POST | `/payments/:id/reverse` | `payment.reverse` | Reverse payment (append reversing entry) |

#### Audit
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/audit` | `audit.read` | List audit logs (paginated, filterable) |

#### POS Ticket (Worker signs, Android verifies)
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| POST | `/pos/ticket` | (internal, called by Worker for POS) | Generate signed ticket for business |

#### Export
| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/export` | `export.all` | JSON export of all collections |

---

## 4. Subscription State Machine (Computed, No Cron)

```
TRIAL ──(trialEndsAt passed)──▶ EXPIRING ──(expiresAt passed)──▶ FROZEN
  │                                                         ▲
  │                                                         │
  └────(payment recorded)──▶ PAID ──(expiresAt passed)──────┘
        ▲                                                  │
        │                                                  │
        └────(payment recorded before expiry)──────────────┘
```

**Rules:**
- Status is COMPUTED from `startsAt`, `trialEndsAt`, `expiresAt`, and `paymentHistory`
- No cron jobs, no background workers
- `GET /subscriptions/:id` returns computed status
- EXPIRING = within 7 days of expiresAt and no payment recorded
- FROZEN = expiresAt passed, no payment to renew

---

## 5. Capability System

### 5.1 Capability Strings

| Capability | Description | Default Role |
|------------|-------------|--------------|
| `admin.list` | List admins | Super |
| `admin.create` | Create new admin | Super |
| `admin.edit` | Edit admin role/caps | Super |
| `admin.delete` | Disable admin | Super |
| `biz.list` | List businesses | Sub, Super |
| `biz.create` | Create business | Sub, Super |
| `biz.read` | Read business details | Worker, Sub, Super |
| `biz.edit` | Edit business info | Sub, Super |
| `biz.transfer` | Transfer ownership | Super |
| `biz.suspend` | Suspend business | Sub, Super |
| `biz.resume` | Resume business | Sub, Super |
| `account.read` | Read account | Worker, Sub, Super |
| `account.create` | Create POS account | Sub, Super |
| `account.edit` | Edit account | Sub, Super |
| `account.disable` | Disable account | Super |
| `plan.list` | List plans | Worker, Sub, Super |
| `plan.create` | Create plan | Super |
| `plan.read` | Read plan details | Worker, Sub, Super |
| `plan.version` | Add/deprecate versions | Super |
| `sub.list` | List subscriptions | Worker, Sub, Super |
| `sub.read` | Read subscription | Worker, Sub, Super |
| `sub.assign` | Assign subscription | Sub, Super |
| `sub.suspend` | Suspend subscription | Sub, Super |
| `sub.resume` | Resume subscription | Sub, Super |
| `sub.renew` | Manual renewal | Sub, Super |
| `payment.list` | List payments | Worker, Sub, Super |
| `payment.record` | Record payment | Sub, Super |
| `payment.reverse` | Reverse payment | Super |
| `audit.read` | Read audit logs | Sub, Super |
| `export.all` | Export all data | Super |

### 5.2 Default Role Capabilities

| Role | Capabilities |
|------|--------------|
| **Super Admin** | ALL capabilities |
| **Sub Admin** | All except: `admin.*`, `plan.create`, `plan.version`, `biz.transfer`, `account.disable`, `payment.reverse`, `export.all` |
| **Worker** | `biz.read`, `account.read`, `plan.list`, `plan.read`, `sub.list`, `sub.read`, `payment.list` |

---

## 6. Security Architecture

### 6.1 Authentication Flow
```
1. Admin signs in via Firebase Auth (email/password) in existing project
2. Firebase returns ID token (JWT)
3. Admin web includes token in Authorization header
4. Cloudflare Worker:
   a. Verifies token with Firebase Admin SDK
   b. Extracts UID, email
   c. Fetches admin doc from pos-control/admins/{uid}
   d. Checks status === 'active'
   e. Resolves capabilities from admin doc
   f. Checks required capability for endpoint
5. If all pass → proceed with request
```

### 6.2 Firestore Rules (pos-control project)
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // DENY ALL CLIENT ACCESS - Only Worker (Admin SDK) can access
    match /{document=**} {
      allow read, write: if false;
    }
  }
}
```
**Critical**: Web app and POS app NEVER access `pos-control` directly. All access via Worker.

### 6.3 Offline Ticket Signing (ES256)
- Worker holds ES256 private key (Cloudflare Worker secret)
- Android app holds public key (hardcoded or fetched once)
- Ticket payload: `{ businessId, subscriptionId, planId, planVersion, features, expiresAt, issuedAt }`
- Max ticket validity: 72 hours
- Android verifies signature + checks `expiresAt` > now + checks `Settings.Global.BOOT_COUNT` for tampering

---

## 7. Implementation Phases

### Phase 0: Reconnaissance (Week 1) — MANDATORY
- [ ] Create Firebase project `pos-control` (Spark plan)
- [ ] Create Firestore database, set rules to deny all
- [ ] Create service account key for Worker
- [ ] Inspect existing Firebase project: auth methods, collections, Android sign-in
- [ ] Inspect Android app: Firebase config, sign-in flow, boot count access
- [ ] Deploy test Worker: verify token → read pos-control doc → sign test ticket
- [ ] Measure CPU time (must stay < 8ms for Free tier)
- [ ] Document findings in Integration Map

### Phase 1: Foundation (Week 2)
- [ ] Repo setup: monorepo with `worker/` and `admin-web/`
- [ ] Worker skeleton: routing, Firebase Admin init, auth middleware
- [ ] Admin web scaffold: React + TS + Vite, login page, AuthProvider
- [ ] Firestore access layer in Worker
- [ ] Unit tests for auth, capabilities, ticket signing
- [ ] Bootstrap first Super Admin (script)

### Phase 2: Admin & Audit (Week 3)
- [ ] Admin CRUD endpoints + capability enforcement
- [ ] Audit logging middleware (auto-log all mutations)
- [ ] Admin web: Admin management UI
- [ ] Last Super Admin protection
- [ ] Integration tests

### Phase 3: Businesses & Accounts (Week 4)
- [ ] Business CRUD + transfer + suspend/resume
- [ ] Account creation (Firebase Auth user via Admin SDK)
- [ ] Account link to business
- [ ] Admin web: Business list, detail, transfer modal

### Phase 4: Plans & Subscriptions (Week 5)
- [ ] Plan CRUD + versioning
- [ ] Subscription assign/suspend/resume/renew
- [ ] Computed status logic (TRIAL/PAID/EXPIRING/FROZEN)
- [ ] Admin web: Plan manager, Subscription manager

### Phase 5: Payments & Dashboard (Week 6)
- [ ] Payment record + reverse (append-only)
- [ ] Dashboard counts by state
- [ ] Admin web: Payment recording, Dashboard

### Phase 6: POS Ticket & Android (Week 7)
- [ ] `/pos/ticket` endpoint (ES256 signing)
- [ ] Android: verify ES256 signature
- [ ] Android: read `Settings.Global.BOOT_COUNT`
- [ ] Android: enforce 72-hour sync, ticket expiry
- [ ] End-to-end test: Worker issues ticket → Android verifies

### Phase 7: Security & Export (Week 8)
- [ ] Security audit: capability bypass attempts, token replay
- [ ] Rate limiting (Cloudflare Free tier rule)
- [ ] JSON export endpoint
- [ ] Admin web: Export button, audit log viewer

### Phase 8: Pilot & Hardening (Week 9)
- [ ] Pilot with 5-10 real shops
- [ ] Load test Worker
- [ ] Monitoring & alerts (Worker CPU, Firestore usage)
- [ ] Runbooks for common operations
- [ ] Documentation

---

## 8. Free Tier Limits & Upgrade Triggers

| Resource | Free Limit | Upgrade Trigger | Upgrade Cost |
|----------|------------|-----------------|--------------|
| Worker Requests | 100,000/day | > 80,000/day sustained | Workers Paid: $5/mo (10M req) |
| Worker CPU | 10ms/request | P95 > 8ms | Workers Paid: 50ms limit |
| Firestore Reads (pos-control) | 50,000/day | > 40,000/day | Blaze: ~$0.06/100K |
| Firestore Writes (pos-control) | 20,000/day | > 16,000/day | Blaze: ~$0.18/100K |
| Firestore Reads (POS project) | 50,000/day | ~80 busy shops | Blaze (POS project) |

**POS project will hit limits first** (~80 busy shops). Plan Blaze upgrade for POS project before wide launch.

---

## 9. Open Questions (Resolve During Phase 0)

1. **Offline Limit**: Do shops accept 72-hour offline maximum?
2. **Currency**: Is one currency (INR) sufficient for V1?
3. **Auth Methods**: Email/password only? (No phone, no Google, no SSO in V1)
4. **Rate Limit**: Is Cloudflare Free tier rate-limit rule available on account?
5. **Existing POS Auth**: Does Android app sign in through existing Firebase project?
6. **Web App Direct Reads**: Does current admin web read Firestore directly? Which collections?
7. **Boot Count Access**: Can Android app read `Settings.Global.BOOT_COUNT` (requires SYSTEM_API)?

---

## 10. File Structure (Monorepo)

```
pos-admin/
├── worker/
│   ├── package.json
│   ├── tsconfig.json
│   ├── wrangler.toml
│   ├── src/
│   │   ├── index.ts                 # Entry point, routing
│   │   ├── middleware/
│   │   │   ├── auth.ts              # Firebase token verification
│   │   │   ├── capabilities.ts      # Capability checking
│   │   │   └── audit.ts             # Audit logging
│   │   ├── services/
│   │   │   ├── firebase.ts          # Admin SDK init
│   │   │   ├── firestore.ts         # Firestore access
│   │   │   ├── tickets.ts           # ES256 signing
│   │   │   └── subscriptions.ts     # Status computation
│   │   ├── routes/
│   │   │   ├── me.ts
│   │   │   ├── admins.ts
│   │   │   ├── businesses.ts
│   │   │   ├── accounts.ts
│   │   │   ├── plans.ts
│   │   │   ├── subscriptions.ts
│   │   │   ├── payments.ts
│   │   │   ├── audit.ts
│   │   │   ├── pos.ts
│   │   │   └── export.ts
│   │   └── utils/
│   │       ├── crypto.ts            # ES256 helpers
│   │       └── validation.ts        # Zod schemas
│   └── test/
│       └── *.test.ts
│
├── admin-web/
│   ├── package.json
│   ├── tsconfig.json
│   ├── vite.config.ts
│   ├── wrangler.toml                # For Worker to serve static files
│   ├── public/
│   ├── src/
│   │   ├── main.tsx
│   │   ├── App.tsx
│   │   ├── pages/
│   │   │   ├── Login.tsx
│   │   │   ├── Dashboard.tsx
│   │   │   ├── Admins.tsx
│   │   │   ├── Businesses.tsx
│   │   │   ├── Accounts.tsx
│   │   │   ├── Plans.tsx
│   │   │   ├── Subscriptions.tsx
│   │   │   ├── Payments.tsx
│   │   │   ├── Audit.tsx
│   │   │   └── Settings.tsx
│   │   ├── components/
│   │   ├── hooks/
│   │   ├── services/
│   │   │   └── api.ts               # Worker API client
│   │   ├── context/
│   │   │   └── AuthContext.tsx
│   │   └── styles/
│   └── test/
│
├── scripts/
│   ├── bootstrap-super-admin.ts
│   └── integration-map.md
│
├── package.json                     # Root workspace
├── tsconfig.base.json
└── README.md
```

---

## 11. Acceptance Criteria (V1)

### Functional
- [ ] Super Admin can create Sub Admins and Workers
- [ ] Sub Admin can create businesses and assign subscriptions
- [ ] Worker can view businesses, subscriptions, payments
- [ ] Subscription status computes correctly (TRIAL/PAID/EXPIRING/FROZEN)
- [ ] Payment recording extends subscription; reversal creates reversing entry
- [ ] Audit log captures all mutations with before/after state
- [ ] POS ticket signed by Worker, verified by Android within 72h
- [ ] JSON export contains all collections

### Security
- [ ] All endpoints verify Firebase ID token
- [ ] All endpoints check capabilities from Firestore admin doc
- [ ] Last Super Admin cannot be removed/disabled
- [ ] Firestore rules deny all client access to pos-control
- [ ] ES256 tickets expire max 72h, include boot count check
- [ ] Rate limiting enabled on Worker

### Performance
- [ ] Worker P95 CPU < 8ms (Free tier) or < 50ms (Paid)
- [ ] Admin web loads < 3s on 3G
- [ ] Dashboard queries < 500ms

### Quality
- [ ] Unit test coverage > 80%
- [ ] Integration tests for all critical flows
- [ ] No TypeScript errors
- [ ] ESLint/Prettier clean

---

## 12. Sign-Off

| Role | Name | Date | Signature |
|------|------|------|-----------|
| Product Manager | | | |
| Technical Architect | | | |
| Security Lead | | | |
| QA Lead | | | |
| DevOps Lead | | | |

---

## 13. Version History

| Version | Date | Changes |
|---------|------|---------|
| 4.0 | 1 Dec 2026 | Initial V4 architecture (Cloudflare Worker + pos-control) |
| 4.1 | 1 Dec 2026 | Added capability system, subscription state machine |
| 4.2 | 1 Dec 2026 | Complete API spec, data model, implementation phases |

---

**This blueprint is the authoritative specification. Implementation must match this document exactly.**