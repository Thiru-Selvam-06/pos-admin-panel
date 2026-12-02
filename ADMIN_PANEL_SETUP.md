# Mark OS Admin Panel — Setup and handoff

This guide covers the Firebase configuration, administrator provisioning, deployment, emulator checks, mobile claiming flow, and troubleshooting for the Mark OS Admin Panel.

**Status of this workspace:** all code is local. No live Firebase project was contacted, no production records were seeded, and no credentials or service-account keys were added. Firebase web config values are public client identifiers supplied by the operator at setup time; they are not secrets.

---

## 1. Repository map

| Path | Contents |
| --- | --- |
| `admin-web/` | React 19 + TypeScript + Vite admin site (Dashboard, Businesses, Subscriptions, Payments, Activity). |
| `functions/` | Firebase Functions v2 (TypeScript, Node 20) and Admin SDK. Trusted backend for every privileged operation. |
| `firestore.rules` | The original Mark OS ruleset (`darkzhop_extracted/firestore.rules`) plus additive protected-collection blocks. Original rules are byte-for-byte preserved. |
| `firestore.indexes.json` | Original `records`/`outlets` indexes plus new subscription/payment/audit indexes. |
| `storage.rules` | Copied unchanged from `darkzhop_extracted/storage.rules`. |
| `firebase.json` | Functions (source `functions`), Firestore rules/indexes, storage rules, Hosting (`admin-web/dist`), emulators. |
| `darkzhop_extracted/` | Existing Android POS source. Minimal entitlement integration is added here; POS logic is untouched. |

All Cloud Functions are pinned to **`asia-south1`** (Mumbai). This matches `CloudRegionPolicy.functionsRegion` in the Android app and the web app's `getFunctions(app, 'asia-south1')`.

---

## 2. Prerequisites

- Node.js 20+
- Firebase CLI: `npm install -g firebase-tools`
- Firebase project access (the Android allowlist pins development to `pos-development-7fa10`, database `(default)`, region `asia-south1`)
- Blaze plan for Cloud Functions
- Android SDK/Gradle 9.3.1 if rebuilding the mobile app

### 2.1 Web configuration

Copy `admin-web/.env.example` to `admin-web/.env.local` and fill in the **public** Firebase web app config from Firebase Console → Project settings → Your apps:

```env
VITE_FIREBASE_API_KEY=...
VITE_FIREBASE_AUTH_DOMAIN=...
VITE_FIREBASE_PROJECT_ID=...
VITE_FIREBASE_STORAGE_BUCKET=...
VITE_FIREBASE_MESSAGING_SENDER_ID=...
VITE_FIREBASE_APP_ID=...
VITE_USE_EMULATOR=false
```

Set `VITE_USE_EMULATOR=true` only for local emulator runs. Never commit `.env.local`.

### 2.2 Functions configuration

`functions/.env.example` documents optional reporting settings:

```env
ADMIN_REPORT_TIME_ZONE=Asia/Kolkata
ADMIN_CURRENCY_CODE=INR
```

Defaults are already `Asia/Kolkata` and `INR`. No service account is read from the repo; Admin SDK uses Application Default Credentials in the deployed environment.

---

## 3. Administrator authentication

Security is enforced **server-side**. Every admin callable calls `requireAdmin()`, which requires `request.auth` and a strict `request.auth.token.admin === true`. The web route guard is only a UX convenience and is not a security boundary.

### 3.1 Create the first administrator

A human with Firebase Admin SDK access must set the custom claim from a trusted environment (Cloud Shell, a local script using ADC, or an ops tool). Do **not** paste a service-account key into the repo, the web app, or chat.

```js
// Run in a trusted environment with Application Default Credentials.
const { initializeApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
initializeApp();

async function setAdmin(uid, isAdmin) {
  await getAuth().setCustomUserClaims(uid, { admin: isAdmin });
  console.log(`admin=${isAdmin} for uid=${uid}`);
}
setAdmin('REPLACE_WITH_REAL_UID', true).catch(console.error);
```

The user must then sign out and back in (or call `await currentUser.getIdToken(true)`) so the claim appears in the ID token. Verify in the browser console:

```js
const result = await auth.currentUser.getIdTokenResult(true);
console.log(result.claims.admin); // true
```

Revoke with `{ admin: false }`. Google/email accounts are fine for admins; phone-linked accounts work too. No account merging or UID reassignment is performed anywhere in this system.

---

## 4. Firestore rules and indexes

`firestore.rules` is the full original Mark OS ruleset with the following **additive** blocks inserted after the global deny-all safety net:

- `subscriptions/{id}` — admin read, no client writes
- `subscriptionPhoneIndex/{hash}` — deny all client reads/writes (server-computed SHA-256 of normalized E.164 phone)
- `subscriptionPayments/{id}` — admin read, no client writes
- `subscriptionPaymentCorrections/{id}` — admin read, no client writes
- `adminAuditLogs/{id}` — admin read, no client writes

The tenant, business, membership, invitation, outlet and POS rules below are unchanged. Verify before deploying:

```powershell
node scripts\verify-merge.js
# Expected: RULES_ORIGINAL_PRESERVED=true, ORIGINAL_INDEXES_PRESERVED=true
git diff --no-index darkzhop_extracted\firestore.rules firestore.rules
```

Deploy from the repository root (not from `darkzhop_extracted/`):

```powershell
firebase deploy --only firestore:rules,firestore:indexes
```

---

## 5. Cloud Functions

```powershell
cd functions
npm install
npm test          # vitest run
npm run build     # tsc -> lib/
npm run lint      # tsc --noEmit
cd ..
firebase deploy --only functions
```

Last verified locally: `npm test` → 8 files / 110 tests passed; `npm run build` → exit 0; `npm run lint` → exit 0.

### Admin callables

| Callable | Purpose |
| --- | --- |
| `createSubscription` | Assign by phone. Server normalizes to E.164, hashes to a private index, writes subscription + first payment + audit in one transaction and rejects conflicting live entitlements. |
| `manageSubscription` | RENEW / EXTEND / CHANGE_PLAN / SUSPEND / REACTIVATE / CANCEL. Append-only history and audit; payments are never rewritten. |
| `recordSubscriptionPayment` | Append a confirmed collection in integer minor units + currency. No edit/delete endpoint. |
| `correctSubscriptionPayment` | Append-only VOID / ADJUSTMENT correction; original payment untouched. |
| `getAdminDashboard`, `getAdminBusinessSummary`, `getAdminPaymentSummary` | Bounded metrics (max 500 docs per collection). |
| `listAdminData` | Bounded slices for Businesses, Subscriptions, Payments and Activity screens. No POS collections are exposed. |
| `getAdminActivity` | Append-only admin audit feed. |

### Customer callables

| Callable | Purpose |
| --- | --- |
| `getMyEntitlement` | Refreshes the signed-in user's entitlement from server state. Phone comes from the verified token only. |
| `linkMySubscription` | `{ businessId }` — explicit business selection after registration. |
| `claimSubscription` | `{ businessId? }` — phone-based claim; any phone in the request body is ignored. |

---

## 6. Web app

```powershell
cd admin-web
npm install
npm test          # domain helper tests
npm run build     # output: admin-web/dist
npm run dev       # local development
cd ..
firebase deploy --only hosting
```

Hosting points at `admin-web/dist` with a SPA rewrite to `/index.html`. The UI renders em dashes/empty states for genuinely empty collections; it never seeds or invents records. There is no lint script in `admin-web`; `npm run build` runs `tsc --noEmit && vite build`.

Verified locally: `npm test` → 8 files / 44 tests passed; `npm run build` → exit 0 (78 modules, CSS 36.02 kB, JS 494.63 kB). All admin reads/writes use callables in region `asia-south1`; the browser has no Firestore client and cannot write protected collections.

---

## 7. Subscription assignment workflow

1. Admin enters the customer's mobile number, plan (`PRO`, `ENTERPRISE`, or trial), start/duration/expiry, and optional payment details.
2. `createSubscription` normalizes the phone server-side (E.164), stores only a SHA-256 lookup hash in `subscriptionPhoneIndex`, and creates the subscription in `PENDING_CLAIM` with an audit record.
3. The customer installs the app and verifies the **same** phone number with Firebase Phone Auth on their existing UID.
4. On session-ready, the app calls `getMyEntitlement`; the backend reads the phone from `token.phone_number`, cross-checks the Admin SDK user record, and claims the subscription in a transaction. No client-supplied phone is trusted.
5. If the account owns exactly one business it is linked automatically. With multiple businesses the app calls `linkMySubscription({ businessId })`. With none, status remains `PENDING_BUSINESS`.
6. The app receives tier/status/expiry from the backend and must replicate the authoritative tier to the linked business document after linking (the backend deliberately does not overwrite business documents).
7. Expired/cancelled subscriptions never block a new assignment. Existing history, owners and payments are preserved.

Google Sign-In accounts without a linked phone are rejected with `failed-precondition`; they must link phone auth to the same UID. Different Firebase accounts are never merged.

---

## 8. Revenue and analytics definitions

- **Registered businesses** — real business documents using the repository's actual lifecycle rules (archived/deleted excluded).
- **Active subscriptions** — real `subscriptions` records whose status and server-time window entitle them.
- **Platform revenue** — only confirmed Mark OS `subscriptionPayments` collections (integer minor units + explicit currency), minus audited `VOID`/`ADJUSTMENT` corrections, clamped per payment at zero. Merchant POS sales are never queried or counted.
- **Outstanding** — `max(0, amountChargedMinor - effectiveReceivedMinor)` only where both are explicitly recorded.
- **Time** — `Asia/Kolkata` day/week/month boundaries, server time for writes and expiry. Percentages are `null` when a comparison baseline is zero (never `NaN`/`Infinity`).

---

## 8.1 Android entitlement integration

Minimal, additive changes in `darkzhop_extracted/`:

| File | Change |
| --- | --- |
| `app/src/main/java/com/example/data/cloud/CloudEntitlement.kt` | Fail-closed snapshot parsed only from `getMyEntitlement`; malformed/missing/unknown data becomes `FREE / NO_SUBSCRIPTION / entitled=false`; `isCurrentlyEntitled()` rechecks status, tier and server-time window. |
| `app/src/main/java/com/example/data/cloud/CloudEntitlementRepository.kt` | Coroutine wrapper for `getMyEntitlement`, `claimSubscription`, `linkMySubscription` via `MarkOsCloudFoundation.getFunctionsOrNull()`. Request bodies contain at most `businessId`; never a phone. Offline/unauthenticated failures never grant access. |
| `app/src/main/java/com/example/data/cloud/CloudConnectionModels.kt` | Optional `entitlement` snapshot on `CloudConnectionUiState`. |
| `app/src/main/java/com/example/ui/viewmodel/CloudConnectionViewModel.kt` | Refreshes entitlement after server-verified session check and business registration; links the newly registered business only when the server reports an assigned subscription; clears state on logout/sign-out/UID change; stale refreshes cannot cross UID boundaries. |
| `app/src/test/java/com/example/data/cloud/CloudEntitlementParserTest.kt`, `CloudEntitlementFailClosedTest.kt` | 9 entitlement unit tests covering parsing, expiry, hostile flags, malformed timestamps and unknown tiers. |

Verified: targeted entitlement tests exit 0 (4/4), `gradle :app:compileDebugKotlin` exit 0. The full debug unit suite reports 13 pre-existing Robolectric/Room `SQLiteCantOpenDatabaseException` failures in unrelated Phase 7–9/migration tests; no entitlement test is among them.

The app still needs a human to deploy the functions, ensure verified phone numbers on customer Auth accounts, and replicate the authoritative tier to the linked business document after linking. No POS logic or unrelated authentication/business logic was changed.

---

## 9. Emulator smoke test

```powershell
# Terminal 1
firebase emulators:start --only auth,firestore,functions,hosting

# Terminal 2 — set a claim on an emulator test user using Admin SDK with
# FIREBASE_AUTH_EMULATOR_HOST=127.0.0.1:9099, then sign in to the admin site
# with VITE_USE_EMULATOR=true in admin-web/.env.local.
```

Checks to perform:

1. Sign in as a user **without** `admin: true` → every admin call returns `permission-denied` and no protected data is displayed.
2. Sign in as a user **with** `admin: true` → Dashboard/Businesses/Subscriptions/Payments/Activity render with real emulator records only; empty collections show empty states.
3. Create a subscription by phone → verify `subscriptionPhoneIndex` document ID is a 64-hex SHA-256, not a phone number.
4. Sign in as the customer in the mobile app → `getMyEntitlement` claims the subscription once; a second claim attempt does not duplicate it.
5. Record a payment and a VOID correction → revenue decreases by exactly the corrected amount and the original payment document is unchanged.

---

## 10. Testing and troubleshooting

| Symptom | Cause / fix |
| --- | --- |
| `permission-denied` on every admin page | Claim missing or stale. Set `{ admin: true }` with Admin SDK, then force token refresh and sign in again. |
| `functions/unavailable` or wrong region | Confirm functions are deployed in `asia-south1` and the web/mobile clients use the same region. |
| Customer claims nothing | The phone verified in Firebase Auth must exactly match (after E.164 normalization) the phone used by the admin. Google-only accounts must link phone auth to the same UID. |
| `already-exists` on create/claim | A live entitlement for that phone/UID already exists. Use `manageSubscription` instead of creating a duplicate. |
| `failed-precondition` on linking | Chosen business is not owned by the authenticated UID, or multiple businesses require an explicit `businessId`. |
| Revenue looks too low | Only confirmed subscription collections count; check `confirmed`/`status`, corrections and currency filtering. POS sales are intentionally excluded. |
| Rules deploy overwrites tenant rules | Deploy the root `firestore.rules`, not `darkzhop_extracted/firestore.rules`. |

Verification evidence from this workspace: backend `npm test` 8 files / 110 tests passed; `npm run build` and `npm run lint` exit 0; web `npm test` 8 files / 44 tests passed and `npm run build` exit 0; Android 9 entitlement tests passed and `compileDebugKotlin` exit 0; `node scripts/verify-merge.js` exits 0 with `RULES_ORIGINAL_PRESERVED=true` and `ORIGINAL_INDEXES_PRESERVED=true`; no secrets or `.env` files with real values were created. No live Firebase project was contacted.
