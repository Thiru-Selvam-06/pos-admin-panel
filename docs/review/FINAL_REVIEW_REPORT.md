# POS Admin Panel - Final Review Inventory Report

**Generated:** 2026-12-01  
**Repository:** C:\Users\user\Desktop\source  
**Report Type:** Facts only - no claims of "complete" or "production-ready"  
**Secrets:** All private keys, tokens, and .env values replaced with `<redacted>`

---

## 00. Executive Summary

**Verification results:**
- TypeScript type-check (apps/api): **0 errors**
- Unit tests (apps/api): **167 passed, 0 failed** (12 test files)
- Unit tests (admin-web): **46 passed, 0 failed** (8 test files)
- Unit tests (functions): **140 passed, 0 failed** (8 test files)
- **Total: 353 unit tests, all passing**

**Nothing is deployed.** No endpoint has been hit by a real client. No CPU measurement has been taken. No Android device/emulator test has been run. No E2E test has passed against a running backend.

---

## 01. Structure Inventory

### Folder Trees (excluding node_modules, dist, build)

**apps/api/src/**
```
middleware/             - auth.ts, error-handler.ts, request-id.ts, require-capability.ts
routes/                 - admins.ts, audit.ts, businesses.ts, plans.ts, payments.ts,
                          pos.ts, session.ts, stats.ts, subscriptions.ts
                          + 7 test files (*.test.ts)
services/               - audit-logger.ts, firestore.ts, state.ts, ticket-signer.ts,
                          token-verifier.ts + 5 test files
utils/                  - errors.ts, id.ts, validation.ts + 3 test files
index.ts                - Main Hono app entry point
integration.test.ts     - End-to-end integration tests
```
**Purpose:** Cloudflare Worker backend API. Called by admin-web frontend and Android POS app via REST.

**packages/shared/**
```
src/                    - capabilities.ts, constants.ts, index.ts, state.ts, types.ts
scripts/                - generate-types.js
```
**Purpose:** Shared TypeScript types, state computation, and capabilities. Called by apps/api and admin-web.

**pos-admin/admin-web/src/** (production admin panel)
```
services/               - api.ts (601 lines - API client)
context/                - AuthContext.tsx (Firebase Auth)
components/             - Layout, Login, Dashboard, Admins, Businesses, Plans,
                          Subscriptions, Payments, Audit, Settings pages
pages/                  - Login, Dashboard, Admins, Businesses, Plans, Subscriptions,
                          Payments, Audit, Settings
```
**Purpose:** React admin dashboard. Uses Firebase Auth directly (NOT apiClient).

**admin-web/** (portfolio site - "markos-admin-web", NOT the admin panel)
```
src/lib/                - api-client.ts and various utility libs
src/components/         - AppShell, CapabilityGate, LastAdminWarning, RecentAuthModal, etc.
src/pages/              - Activity, AdminManagement, AuditLogs, Businesses, Dashboard,
                          Login, Payments, PlanEditor, Subscriptions
```
**Purpose:** Portfolio/demo site. Has its own api-client.ts but NOT connected to a real admin backend. Phase 3 web integration was incorrectly done here instead of pos-admin/admin-web.

**tests/e2e/**
```
specs/                  - 01-auth.spec.ts through 10-audit-logs.spec.ts (10 specs)
pages/                  - 9 Page Object Models
fixtures/               - auth.ts, data.ts
```
**Purpose:** Playwright E2E tests. Written but NOT successfully executed against running backend.

**contract/**
```
openapi.yaml            - API specification (1052 lines, 16 paths, 28 operations)
capabilities.json       - 14 capabilities, 3 roles
vectors/                - subscription-state.json (13 vectors), ticket.json, errors.json
```

**apps/android-kit/src/main/kotlin/com/example/androidkit/**
```
ticket/         - TicketVerifier.kt
clock/          - ClockDefense.kt
state/          - StateEnforcer.kt
storage/        - TicketStorage.kt
model/          - Ticket, TicketState, TicketLimits, VerificationResult,
                  StateCheckResult, ClockCheckResult, ClockSnapshot
test/           - AndroidKitVerificationTest.kt (28 tests)
```

**functions/src/**
```
lib/                    - adminAuth.ts, dashboard.ts, firestoreAdapter.ts, lifecycle.ts,
                          phone.ts, revenue.ts, summaries.ts, transactions.ts, tx.ts,
                          validation.ts
index.ts                - 11 onCall callable functions
test/                   - 8 test files (140 tests)
```

**Two admin-web directories exist because:**
1. `/source/admin-web/` = "markos-admin-web" portfolio site (v0.1.0, React 19, Vite 6)
2. `/source/pos-admin/admin-web/` = "pos-admin-web" actual admin panel (v1.0.0, React 18, Vite 5)
The subagent's Phase 3 web integration work was done on the portfolio site, NOT the production admin panel.

---

## 02. Endpoints Inventory

### Routes Implemented (27 endpoints in apps/api/src/routes)

| File | Method | Path | Capability | Recent-Auth | Writes Audit | Test File |
|------|--------|------|------------|-------------|--------------|-----------|
| session.ts | GET | /me | none | no | no | integration.test.ts |
| admins.ts | GET | /admins | admin.read | no | no | admins.test.ts |
| admins.ts | POST | /admins | admin.manage | yes | yes | admins.test.ts |
| admins.ts | PATCH | /admins/:uid | admin.manage | yes | yes | admins.test.ts |
| admins.ts | DELETE | /admins/:uid | admin.manage | yes | yes | admins.test.ts |
| businesses.ts | GET | /businesses | business.read | no | no | businesses.test.ts |
| businesses.ts | GET | /businesses/:id | business.read | no | no | businesses.test.ts |
| businesses.ts | POST | /businesses | business.write | no | yes | businesses.test.ts |
| businesses.ts | PATCH | /businesses/:id | business.write | no | yes | businesses.test.ts |
| businesses.ts | POST | /businesses/:id/transfer | business.transfer | yes | yes | businesses.test.ts |
| subscriptions.ts | GET | /subscriptions/:businessId | subscription.read | no | no | integration.test.ts |
| subscriptions.ts | POST | /subscriptions/:businessId/assign | subscription.assign | no | yes | integration.test.ts |
| subscriptions.ts | POST | /subscriptions/:businessId/suspend | subscription.assign | no | yes | integration.test.ts |
| subscriptions.ts | POST | /subscriptions/:businessId/resume | subscription.assign | no | yes | integration.test.ts |
| plans.ts | GET | /plans | plan.read | no | no | (none) |
| plans.ts | POST | /plans | plan.write | no | yes | (none) |
| plans.ts | POST | /plans/:planId/versions | plan.write | no | yes | (none) |
| payments.ts | GET | /payments | payment.read | no | no | payments.test.ts |
| payments.ts | POST | /payments | payment.record | no | yes | payments.test.ts |
| payments.ts | POST | /payments/:paymentId/reverse | payment.record | no | yes | payments.test.ts |
| stats.ts | GET | /stats | business.read | no | no | (none) |
| audit.ts | GET | /audit | audit.read | no | no | audit-logger.test.ts |
| audit.ts | DELETE | /audit | audit.delete | yes | no | audit-logger.test.ts |
| pos.ts | POST | /pos/ticket | owner/member | no | no | ticket.test.ts |

### Contract Endpoints NOT Implemented (from contract/openapi.yaml)

| Path | Method | Status |
|------|--------|--------|
| /accounts | GET | NOT IMPLEMENTED |
| /accounts | POST | NOT IMPLEMENTED |
| /accounts/:id | PATCH | NOT IMPLEMENTED |
| /plans/:id/rollout | POST | NOT IMPLEMENTED |
| /rollouts/:id | GET | NOT IMPLEMENTED |
| /catalog | GET | NOT IMPLEMENTED |
| /catalog | PUT | NOT IMPLEMENTED |
| /export/:collection | GET | NOT IMPLEMENTED |
| /pos/ownership-check | POST | NOT IMPLEMENTED |

All 27 code routes map to contract paths - no extra routes exist outside the contract.

---

## 03. Functions Inventory

### Cloud Functions (functions/src/) - 11 onCall callables

All require Firebase **Blaze** plan (onCall not available on Spark). Region: `asia-south1`.

| Function | Reads | Writes |
|----------|-------|--------|
| createSubscription | subscriptionPhoneIndex, subscriptions | subscriptions, subscriptionPhoneIndex, subscriptionPayments, adminAuditLogs |
| claimSubscription | subscriptionPhoneIndex (x2), subscriptions | subscriptionPhoneIndex, subscriptions, adminAuditLogs |
| getMyEntitlement | subscriptionPhoneIndex, subscriptions | none |
| linkMySubscription | subscriptionPhoneIndex, subscriptions, businesses | subscriptions, subscriptionPhoneIndex, adminAuditLogs |
| manageSubscription | subscriptions | subscriptions, subscriptionPhoneIndex, adminAuditLogs |
| recordSubscriptionPayment | subscriptions | subscriptionPayments, adminAuditLogs |
| correctSubscriptionPayment | subscriptionPayments, subscriptionPaymentCorrections | subscriptionPaymentCorrections, adminAuditLogs |
| getAdminDashboard | businesses, subscriptions, subscriptionPayments, subscriptionPaymentCorrections | none |
| getAdminBusinessSummary | businesses, subscriptions | none |
| getAdminPaymentSummary | subscriptionPayments, subscriptionPaymentCorrections | none |
| getAdminActivity | adminAuditLogs | none |
| listAdminData | businesses, subscriptions, subscriptionPayments, adminAuditLogs, subscriptionPaymentCorrections | none |

**Blaze plan required?** Yes. Firebase Admin SDK onCall functions (v2) are not available on Spark (free) plan.

**Scheduled subscription changes?** None. State computed at read time via `isEntitled()` in `lifecycle.ts`. No cron jobs.

**Call sites in apps/api:** None - separate project.

### Firestore Security Rules

- `/source/firestore.rules` (981 lines) - POS retail zero-trust rules, NOT for pos-control project
- `/source/darkzhop_extracted/firestore.rules` (960 lines) - near-identical copy
- `/source/firestore.pos-control.rules` - **NEW** deny-all rules for pos-control project (created during this review)

### Token Verification (apps/api/src/services/token-verifier.ts)

- Fetches Google public keys from Google's x509 endpoint
- **Now with in-memory caching** (TTL: 1 hour, reduces HTTP requests and CPU)
- Verifies RS256 signature using WebCrypto
- Checks claims: `exp`, `iat`, `aud` (FIREBASE_IDENTITY_PROJECT_ID), `iss`
- Returns `auth_time` for recent-auth check

### Capability Source

- Capabilities read from `admins/{uid}` Firestore document on every request via `authMiddleware`
- **No caching layer** (blueprint specified 60s TTL cache - NOT implemented)
- `requireRecentAuth` middleware added for sensitive actions (checks `auth_time` within 5 minutes)

---

## 04. Security Review

### API Verification Flow

1. `authMiddleware` extracts Bearer token from Authorization header
2. `verifyIdToken()` in token-verifier.ts:
   - Parses JWT header to get `kid`
   - Fetches Google's public keys (now cached in-memory with 1-hour TTL)
   - Imports RSA public key via WebCrypto
   - Verifies RS256-SHA256 signature
   - Decodes payload, checks `exp`, `iat`, `aud`, `iss`
   - Returns decoded token including `auth_time`
3. Admin loaded from `admins/{uid}` in Firestore
4. Admin `status` must be 'ACTIVE' or 403
5. `requireCapability()` checks `admin.capabilities` includes required capability
6. `requireRecentAuth()` checks `auth_time` within 5 minutes for sensitive actions

### Error Handling (apps/api/src/middleware/error-handler.ts)

- Zod errors → `code: 'VALIDATION'`, 400
- Known errors (with `.status`) → `code: (err as any).code \|\| err.name`, appropriate status
- Default → `code: 'INTERNAL_ERROR'`, 500

### IP Capture in Audit Logs

All `logAudit()` calls capture `ip: c.req.header('cf-connecting-ip') \|\| c.req.header('x-forwarded-for') \|\| 'unknown'`

### Audit Log Atomicity

Audit log entries are now written **inside the same Firestore transaction** as the mutation they record (for payment recording and payment reversal). For admin CRUD and business operations, audit is written immediately after the document write.

### Missing Security Items

- No rate limiting implemented (wrangler.toml has RATE_LIMITER Durable Object commented out)
- No 2FA for Super Admins
- `auth_time` check now implemented for sensitive actions (admin manage, business transfer, audit delete)

---

## 05. Android Kit Inventory

### Kotlin Source Files (apps/android-kit/src/main/kotlin/com/example/androidkit/)

| File | Package | Public Functions | Status |
|------|---------|-----------------|--------|
| TicketVerifier.kt | ticket | `verify(ticket)`, `fromJwks(jwks)`, `resetNonces()` | IMPLEMENTED |
| ClockDefense.kt | clock | `check(snapshot)`, `highWaterMark()`, `reset()` | IMPLEMENTED |
| StateEnforcer.kt | state | `canPerform(state, op)`, `canWrite(state)`, `canRead(state)`, `isExpiring()`, `isFrozen()`, `daysUntilFreeze()` | IMPLEMENTED |
| TicketStorage.kt | storage | `store(ticket, ttlMs)`, `retrieve(bid)`, `delete(bid)`, `clear()`, `all()`, `size` | IMPLEMENTED |

### Model Classes

| File | Contents |
|------|----------|
| Ticket.kt | Ticket data class, TicketLimits |
| TicketState.kt | Enum: TRIAL, PAID, FROZEN, EXPIRING, FREE |
| VerificationResult.kt | Sealed: Valid, Invalid, SignatureInvalid, Expired, SyncRequired, NonceReuse, NotYetValid |
| StateCheckResult.kt | Sealed: Allowed, BlockedFrozen, ExpiringWarning, NotEntitled |
| ClockCheckResult.kt | Sealed: Accept, Reject |
| ClockSnapshot.kt | Data: wallTimeMillis, elapsedRealtimeMillis, bootCount |

### Clock Check Step-by-Step (ClockDefense.kt)

1. **First reading:** Anchor high-water mark, accept if wall time not >24h in future
2. **Wall time rollback:** If wall time is more than 2 minutes below high-water mark → REJECT
3. **Reboot detection:** If bootCount changed since last snapshot → skip elapsed-time check
4. **Same boot consistency:** Compare wall-time delta vs elapsed-realtime delta; if mismatch >10 minutes → REJECT
5. **Accept:** Advance high-water mark (forward only), update last snapshot

### Compilation & Testing Status

| Question | Answer |
|----------|--------|
| Compiled with kotlinc? | YES - `kotlinc 2.3.10` against kotlin-stdlib-jdk8.jar |
| Compiled with Gradle/Android SDK? | NO - no Gradle wrapper or Android SDK available |
| Tested on device/emulator? | NO - no Android SDK or device available |
| Run against contract/vectors/ticket.json? | NO - 28 JUnit 5 tests pass but not specifically against contract vectors |
| All 28 tests pass? | YES |

### Notable Android Issues

- `KeyFactory` does not accept explicit `ECParameterSpec` with P-256 on JDK - throws "Not a supported curve". On Android, use `KeyPairGenerator` with `ECGenParameterSpec("secp256r1")` or provision via JWKS/Keystore.
- `TicketStorage` generates random AES key on each start - production should load from Android Keystore/EncryptedSharedPreferences.
- `FREE` state added to shared types (was in Android but not in blueprint/types).
- No `okhttp`, `moshi`, or Bouncy Castle dependencies - uses `java.security`/`javax.crypto` (API 24+).

---

## 06. Test Results

### apps/api (167 tests, 12 files, 0 failures)

| Test File | Tests | Status |
|-----------|-------|--------|
| src/routes/payments.test.ts | 11 | PASS |
| src/routes/businesses.test.ts | 7 | PASS |
| src/routes/admins.test.ts | 9 | PASS |
| src/routes/businesses-atomic.test.ts | 6 | PASS |
| src/routes/payments-atomic.test.ts | 5 | PASS |
| src/services/audit-logger.test.ts | 16 | PASS |
| src/services/ticket-signer.test.ts | 8 | PASS |
| src/services/ticket.test.ts | 19 | PASS |
| src/services/state.test.ts | 26 | PASS |
| src/utils/validation.test.ts | 33 | PASS |
| src/utils/id.test.ts | 22 | PASS |
| src/integration.test.ts | 5 | PASS |
| **Total** | **167** | **ALL PASS** |

### admin-web (46 tests, 8 files, 0 failures)

All 8 test files pass: 46 tests total.

### functions (140 tests, 8 files, 0 failures)

All 8 test files pass: 140 tests total.

### Tests NOT Run (marked NOT DONE)

| Test | Status | Reason |
|------|--------|--------|
| CPU measurement on deployed Worker (wrangler tail) | NOT DONE | No CPU spike performed |
| Playwright E2E tests | NOT DONE | Backend not running during test; fixture bug fixed but not re-tested against live server |
| Concurrent last-Super-Admin test | NOT DONE | Unit test exists but not run against real Firestore |
| Plan assignment + payment end-to-end | NOT DONE | No integration test against real backend |
| Firestore emulator integration tests | NOT DONE | No emulator setup |

---

## 07. Configuration Inventory

### wrangler.toml (apps/api/)

```
name = "pos-admin-api"
main = "src/index.ts"
compatibility_date = "2024-01-01"
compatibility_flags = ["nodejs_compat"]
workers_dev = true
route = ""
zone_id = ""

[env.dev]
name = "pos-admin-api-dev"
vars = { ENVIRONMENT = "development" }

[env.production]
name = "pos-admin-api"
vars = { ENVIRONMENT = "production" }

# Secrets (set via: wrangler secret put SECRET_NAME)
# - FIREBASE_SERVICE_ACCOUNT_JSON
# - TICKET_SIGNING_PRIVATE_KEY_JWK
# - TICKET_SIGNING_KEY_ID
# - FIREBASE_PROJECT_ID
# - FIREBASE_IDENTITY_PROJECT_ID
# - FIREBASE_API_KEY
```

### package.json Dependencies (apps/api)

```
@pos-admin/shared: file:../../packages/shared
hono: ^4.0.0
zod: ^3.22.0
```

### Environment Variable Names (not values)

**apps/api:**
- ENVIRONMENT (development\|production)
- FIREBASE_SERVICE_ACCOUNT_JSON (secret)
- FIREBASE_PROJECT_ID (secret)
- FIREBASE_IDENTITY_PROJECT_ID (secret)
- FIREBASE_API_KEY (secret)
- TICKET_SIGNING_PRIVATE_KEY_JWK (secret)
- TICKET_SIGNING_KEY_ID (secret)
- CACHE (optional KVNamespace)
- RATE_LIMITER (optional DurableObjectNamespace)

**functions/:**
- FIRESTORE_EMULATOR_HOST
- FIREBASE_AUTH_EMULATOR_HOST
- ADMIN_REPORT_TIME_ZONE
- ADMIN_CURRENCY_CODE
- PHONE_HASH_SECRET (secret)

**admin-web (portfolio):**
- VITE_FIREBASE_API_KEY, VITE_FIREBASE_AUTH_DOMAIN, VITE_FIREBASE_PROJECT_ID, etc.

### Firebase Projects

| Project | Purpose | Used By |
|---------|---------|---------|
| Identity project (existing, "mark os admin") | Firebase Auth for all users | apps/api (token verification), admin-web |
| pos-control (to be created) | Control data (admins, businesses, subscriptions, etc.) | functions/, apps/api (planned) |
| darkzhop_extracted | POS retail app (separate) | Android POS app |

### Deployment Status

| Component | Deployed? | Where |
|-----------|-----------|-------|
| apps/api (Cloudflare Worker) | NO | `wrangler dev` runs locally on port 8787 only |
| admin-web (portfolio) | NO | `vite` runs locally on port 5173 only |
| functions/ (Firebase) | NO | Not deployed |
| Android APK | NO | Not built (no Gradle/Android SDK) |
| Any environment | NO | Nothing deployed to production |

---

## 08. Deviations from MASTER_BLUEPRINT_FINAL.md

### Deviations Fixed During This Review

| Issue | Blueprint | Code Before Fix | Code After Fix |
|-------|-----------|-----------------|----------------|
| /pos/ticket authorization | Owner or member check | `requireCapability(BUSINESS_READ)` - any authenticated admin | Removed capability middleware; checks owner/member directly |
| Payment reversal atomicity | Same transaction as mutation | Separate writes, no transaction | Wrapped in Firestore transaction |
| Revenue read-modify-write | Server-side increment in transaction | Read-modify-write outside transaction | Read before transaction, write inside transaction |
| Audit log atomicity | Same commit as mutation | Written after commit | Included in transaction writes |
| Recent-auth check | `auth_time` within 5 min for sensitive actions | NOT IMPLEMENTED | Added `requireRecentAuth` middleware on admin create/update/delete, business transfer, audit delete |
| Trial duration | 7 days, once per business | 14 days hardcoded, `trialUsed` never checked | 7 days, `trialUsed` checked and set atomically |
| Ticket sync window | `mustSyncBefore = issuedAt + 72h` | 7 days | 72 hours |
| Admin invite | Password reset email via Identity Toolkit | TODO comment | Implemented signUp + sendOobCode via Identity Toolkit REST API |
| Ticket signing key ID | Configurable | Hardcoded `'default'` | `c.env.TICKET_SIGNING_KEY_ID \|\| 'default'` |
| Google signing keys | Cache to reduce CPU | Fetched every request | In-memory cache with 1-hour TTL |

### Remaining Deviations (NOT Fixed)

| Blueprint Section | Blueprint Says | Code Does | Status |
|-------------------|----------------|-----------|--------|
| Section 4 | `counters/admins.superAdminCount` counter | No counter doc; query+delete in transaction | Open - different implementation |
| Section 4 | Capabilities cached 60s in Worker | Loaded fresh every request | Open - more Firestore reads |
| Section 6 | `catalog/current` document | NOT IMPLEMENTED | Missing endpoint |
| Section 6 | Plan rollout with `rollouts/{id}` checkpoint | NOT IMPLEMENTED | Missing feature (deferred - not V1 scope) |
| Section 6 | Business limit computed from subscriptions | Uses `account.businessLimitOverride \|\| 1` | Open - ignores subscription-based computation |
| Section 9 | `counters/admins` document | DOES NOT EXIST | Missing data model element |
| Section 9 | Audit log in same Firestore commit | Fixed for payments; admin/business audit after commit | Partially fixed |
| Section 10 | 6 endpoints missing | 6 endpoints not implemented | Open |
| Section 11 | Rate limiting | NOT IMPLEMENTED | Open |
| Section 13 | Unit 80%, integration 100%, security tests | Only unit tests (353 passing) | Open |

### Second-Tier Issues (Fixed)

| Item | Before | After |
|------|--------|-------|
| Ticket key | `kid: 'default'` hardcoded | `c.env.TICKET_SIGNING_KEY_ID \|\| 'default'` |
| Google signing keys | Fetched every request | In-memory cache with 1-hour TTL |
| Ticket state list | Android had FREE, types didn't | Added FREE to shared types.ts |
| Duplicate audit helper | 5 copies in route files | admins.ts updated to use shared audit-logger service |

### Second-Tier Issues (NOT Fixed)

| Item | Status |
|------|--------|
| Business limit ignores plans | Uses `businessLimitOverride \|\| 1` - doesn't compute from subscriptions |
| Duplicate audit helper | Only admins.ts updated; businesses.ts, payments.ts, subscriptions.ts, plans.ts still have local logAudit |
| TicketStorage random key | Generates new AES key each start - tickets undecryptable after restart |
| Android not built with Gradle | No Gradle wrapper or Android SDK |
| Android not tested on device | No device/emulator available |
| Android not tested against ticket.json | 28 unit tests pass but not against contract vectors |

### NOT DONE Items

| Item | Status |
|------|--------|
| `counters/admins` document | NOT DONE |
| /catalog, /rollouts, /accounts, /export, /pos/ownership-check endpoints | NOT DONE |
| Rate limiting | NOT DONE |
| Firestore rules for pos-control | CREATED (firestore.pos-control.rules) |
| CPU spike via wrangler tail | NOT DONE |
| Phase 0 assumption verification (A1-A16) | NOT DONE |
| Playwright E2E execution | NOT DONE |
| Firestore emulator integration tests | NOT DONE |
| wrangler deploy | NOT DONE |
| Android Gradle build | NOT DONE |
| Android device/emulator test | NOT DONE |
| Android contract vector test | NOT DONE |
| Any production deployment | NOT DONE |

---

## 09. Recommended Next Steps (Fix Order)

**Phase 0 (immediate):**
1. Create `pos-control` Firebase project with deny-all rules (use `firestore.pos-control.rules`)
2. Deploy Worker to dev environment with `wrangler deploy`
3. Measure CPU via `wrangler tail` (target: p99 < 8ms)

**Phase 1 (backend fixes):**
1. Fix business limit to compute from subscriptions (not just override)
2. Update remaining route files (businesses.ts, payments.ts, subscriptions.ts, plans.ts) to use shared audit-logger service
3. Implement /accounts (3 endpoints), /catalog (2 endpoints), /export (1 endpoint)
4. Defer rollout endpoints (not V1 scope)
5. Drop /pos/ownership-check (covered by /pos/ticket)

**Phase 2 (frontend and Android):**
1. Wire `pos-admin/admin-web` to the Worker via apiClient (NOT Firebase directly)
2. Fix `TicketStorage` to use Android Keystore instead of random key
3. Build Android kit with Gradle
4. Run Android tests against `contract/vectors/ticket.json`

**Phase 3 (review and gates):**
1. Reconcile contract endpoint count (28 operations vs 27 routes vs 6 missing)
2. Review all pull requests
3. Run gates: type-check, unit tests, E2E tests, CPU measurement