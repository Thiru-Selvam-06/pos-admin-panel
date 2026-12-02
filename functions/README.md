# Mark OS admin trusted backend

Firebase Cloud Functions v2 (TypeScript) + Firebase Admin SDK. This directory contains **no credentials or secrets**. Admin SDK credentials come from the deployment environment / Application Default Credentials only.

## Commands (run from `functions/`)

```powershell
npm install
npm test          # vitest run — pure helpers + injected fake transaction tests
npm run build     # tsc -p tsconfig.json -> lib/
npm run lint      # TypeScript --noEmit
```

Last verified locally: `npm test` → 8 files / 110 tests passed; `npm run build` → exit 0; `npm run lint` → exit 0. All callables are pinned to region `asia-south1` to match the Android app and the web client.

## Collections written by trusted code

| Path | Purpose | Client access |
| --- | --- | --- |
| `subscriptions/{id}` | Entitlement, owner/business links, status, history | Admin read via callable; no client writes |
| `subscriptionPhoneIndex/{sha256(normalizedPhone)}` | Private lookup index; id is a server-computed SHA-256 of E.164 phone | Deny all client reads/writes |
| `subscriptionPayments/{id}` | Confirmed manual collections (integer minor units + currency) | Admin read via callable; append-only |
| `subscriptionPaymentCorrections/{id}` | Append-only VOID / ADJUSTMENT records | Admin read via callable |
| `adminAuditLogs/{id}` | Append-only audit trail for every privileged operation | Admin read via callable |

`subscriptions` stores both `startsAtMs` / `expiresAtMs` (authoritative epoch millis) and ISO `startsAt` / `expiresAt` strings for readability. Never trust a status cached in the browser: `isEntitled()` checks status **and** server-time window.

## Callables and their authorization

All admin callables call `requireAdmin()` first: `context.auth` must exist and `context.auth.token.admin === true` (strict boolean). A browser route guard is not a security boundary. Failures throw `HttpsError('permission-denied')`.

| Callable | Caller | Notes |
| --- | --- | --- |
| `createSubscription` | admin | `{ phone, planTier: 'PRO'\|'ENTERPRISE', isTrial?, startsAt?, durationDays?\|expiresAt?, amountChargedMinor?, amountReceivedMinor?, currencyCode?, paymentMethod?, paymentReference?, note? }`. Phone normalized server-side to E.164; writes subscription + private index + payment + audit in one transaction; rejects conflicting live entitlements. |
| `claimSubscription` | authenticated customer | Phone **only** from verified Firebase token / Admin SDK user record; any phone in the body is ignored. `{ businessId? }` required when the account owns multiple businesses. |
| `getMyEntitlement` | authenticated customer | Refreshes entitlement from server; returns `NO_SUBSCRIPTION` / `FREE` when nothing assigned. |
| `linkMySubscription` | authenticated customer | `{ businessId }`, used after business registration; validates owner UID, never a staff/member business. |
| `manageSubscription` | admin | `{ subscriptionId, action: RENEW\|EXTEND\|CHANGE_PLAN\|SUSPEND\|REACTIVATE\|CANCEL, durationDays?\|expiresAtMs?, planTier?, note? }`. Appends history + audit; payments are never rewritten. |
| `recordSubscriptionPayment` | admin | `{ subscriptionId, amountReceivedMinor > 0, currencyCode?, paymentMethod?, paymentReference?, receivedAtMs?, note? }`. Confirmed collections only; no edit/delete callable. |
| `correctSubscriptionPayment` | admin | `{ paymentId, type: 'VOID'\|'ADJUSTMENT', amountDeltaMinor?, reason? }`. Appends a correction and audit log; original payment is untouched; duplicate VOID rejected. |
| `getAdminDashboard` | admin | `{ timeZone?, limit? }`; bounded to 500 docs per collection. Flattened metrics + `generatedAt`, `timeZone`, `currencyCode`, status counts. |
| `getAdminBusinessSummary` | admin | `{ timeZone?, limit? }`; `{ total, active, freePlan, paidPlans }` derived from the same trusted metrics. |
| `getAdminPaymentSummary` | admin | `{ timeZone?, limit? }`; `{ collectedThisMonth, collectedThisWeek, outstanding, paymentRecords }`, confirmed collections only, corrections honoured, no POS records. |
| `getAdminActivity` | admin | `{ limit?, search?, action?, actorAdminUid? }`; append-only audit feed. |
| `listAdminData` | admin | `{ kind: businesses\|subscriptions\|payments\|activity\|corrections, limit?, offset?, search?, status?, planTier? }`; bounded slices. No POS/merchant collection is exposed. |

Dashboard response fields used by the web UI: `registeredBusinesses`, `newBusinessesToday`, `newBusinessesYesterday`, `activeSubscriptions`, `trialSubscriptions`, `freeBusinesses`, `expiringSoon`, `revenueMinor`, `revenueByCurrency`, `revenueChangePercent`, `businessGrowthPercent`, `distribution`. These match `admin-web/src/lib/metrics.ts`. `revenueMinor` is in the configured reporting currency (`ADMIN_CURRENCY_CODE`, default `INR`); mixed-currency totals are available in `revenueByCurrency`.

## Security decisions and assumptions

1. **Verified phone identity:** only `token.phone_number` (cross-checked against `auth.getUser(uid).phoneNumber`) can claim an entitlement. Google Sign-In accounts without a linked phone are rejected with `failed-precondition` and must complete Firebase phone linking on the same UID; no account merging or recreation is performed.
2. **No cross-UID merge:** a subscription already owned by a different UID is rejected, never reassigned. A wrong phone does not reveal that a subscription exists (`NO_SUBSCRIPTION`).
3. **Business linking:** with exactly one owned business it is linked automatically; with several, `businessId` is mandatory; with none the status stays `PENDING_BUSINESS`. Ownership is read from `ownerUid` (fallback `ownerId`/`owner`); `members` entries never qualify. Existing repository uses business-level `planTier`; after backend linking the app should refresh/replicate the tier to that business — this backend does not overwrite business documents because the exact authoritative write path was not present in this workspace.
4. **Race safety:** create and claim run in Firestore transactions that read the phone-hash index before writing it. Duplicate live claims are rejected with `already-exists`; two UIDs racing to claim the same index cannot both win. Expired/cancelled subscriptions never block a new entitlement, and old documents/history are preserved.
5. **Payments/revenue:** integer minor units only; `amountChargedMinor` is never revenue. Only `subscriptionPayments` docs with `confirmed: true` / `status: 'CONFIRMED'` count, minus audited correction deltas, clamped per payment at zero. Merchant POS/bill/cashbook records are never queried or added. Outstanding balance is `max(0, charged - received)` only when both are recorded.
6. **Time/reporting:** server `Date.now()` for all writes and expiry decisions. Default reporting timezone `Asia/Kolkata` (`ADMIN_REPORT_TIME_ZONE` override); today/yesterday use zoned calendar boundaries, weekly comparison uses two equal-length rolling 7-day windows. Percentages are `null` when the previous value is zero/empty (never `NaN`/`Infinity`). Day-start calculation uses the offset at the queried instant; this is exact for Asia/Kolkata and approximate only for zones with a midnight DST transition.
7. **Bounded queries:** every dashboard/list query is capped at 500 documents per collection. At larger scale, a trusted aggregate reconciled from these source collections is required; do not scan POS records.
8. **Rules:** `firestore.rules` in the repo root is the existing Mark OS ruleset from `darkzhop_extracted/firestore.rules` with additive protected-collection blocks for subscriptions, the private phone index, payment ledger, corrections and audit logs. All original tenant/business/membership/POS rules are preserved unchanged and no global `/users` list permission was added. A human with Firebase access must still deploy the rules and indexes. Admin SDK bypasses rules, which is why every callable validates claims independently.
9. **Deploys:** indexes in `firestore.indexes.json` support phone-hash/status conflict checks, owner/business lookup, payments and audit ordering. They must be deployed by someone with Firebase project access.

## Human steps requiring Firebase project access (not performed here)

- Provision admins with the custom claim from a trusted environment, e.g. `admin.auth().setCustomUserClaims(uid, { admin: true })` using Admin SDK with project credentials, then force token refresh on the client. Never put a service-account key in the repo or the web app. Remove the claim with `{ admin: false }` to revoke.
- `firestore.rules` already contains the original Mark OS ruleset plus additive protected-collection blocks; review the diff against `darkzhop_extracted/firestore.rules`, then deploy rules and indexes: `firebase deploy --only firestore:rules,firestore:indexes`.
- Deploy functions after build: `firebase deploy --only functions`.
- Build the web app in `admin-web/` and deploy hosting (`firebase deploy --only hosting`); `firebase.json` targets `admin-web/dist`.
- Run emulator-based end-to-end/rules checks before production: `firebase emulators:start --only auth,firestore,functions` with emulator env vars set, then exercise the callables from a test harness. No live Firebase project was contacted during this work and no production data was seeded.

## Test coverage notes

Vitest covers phone normalization/hashing, plan/amount/currency/term validation, admin-claim check (strict claim + no body trust), entitlement/status and lifecycle transitions, revenue/corrections/currency grouping, timezone and dashboard metrics, and transaction logic via injected fake Firestore transactions (duplicate/conflict, no cross-UID claim, business ownership, multi-business selection, pending business, lifecycle history, payments and corrections). Emulator-based rules tests remain a manual deployment-time check because they require a Firebase project context and emulator setup.
