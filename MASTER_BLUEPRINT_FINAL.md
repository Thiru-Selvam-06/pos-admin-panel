# POS Admin Panel: Master Blueprint (Final, V4.2, Free-Tier Edition)

**Date:** 1 December 2026
**Status:** Design baseline for Phase 0. Supersedes V4.1, V4 and V3.2.
**Goal:** $0/month at launch, with a config-only upgrade path to paid plans.

---

## 0. How to read this document

**No design is gap-free, so this one is built to be cheap to change.** Instead of claiming zero gaps, V4 does three things:

1. Lists every assumption that could be wrong (Section 16) and says how Phase 0 proves or disproves it.
2. Keeps V1 small, so there is less surface for errors.
3. Puts hard seams (adapters, versioned schemas, derived state) where change is most likely.

Where a limit or price is quoted, it was checked against official docs on 1 Dec 2026. Re-check before launch, since free tiers change.

---

## 1. Document map

| Part | Sections |
|---|---|
| Product and rules | 2 Locked rules, 4 Admin hierarchy, 5 Subscription lifecycle, 6 Plans, 8 Business ownership |
| Architecture | 3 Free-tier architecture (projects, CPU, daily budget), 7 Offline ticket, 9 Data model, 10 API |
| Safety and quality | 11 Security, 12 Operations, 13 Testing, 17 Acceptance criteria |
| Planning | 14 Upgrade path, 15 Implementation phases, 16 Assumptions to verify, 18 Decision log, 19 Version history |
| History | Appendix A: what changed between versions and which review points were rejected, with reasons |

**Build rule:** if a section here and an older document disagree, this document wins. If something here turns out wrong during Phase 0, change it here first, then build.

---

## 2. Locked product rules

- **Admin levels:** Super Admin, Sub Admin, Worker. Capability-based, not role-name-based.
- **Customer states:** TRIAL, PAID, EXPIRING, FROZEN. No grace period.
- **Trial:** 7 days, 1 business, base-plan features.
- **Plans:** data-driven (documents, not enums). Versioned.
- **One subscription per business.** Account-level cap on number of businesses.
- **Payments V1:** manual ledger, no gateway.
- **Offline:** server-signed entitlement ticket, max 72 hours.
- **Currency V1:** single currency.

---

## 3. Free-tier architecture

```
 Android POS app ──┐   Firebase ID token from the identity project
 Admin web (React) ┘                  │
   (served as static assets           ▼
    by the same Worker)       Cloudflare Worker (Free)
                              verify token → authorize → rate-check
                                          │  Firestore REST + service account
                                          ▼
                              Firebase project "pos-control" (Spark)
                              Firestore only. No client ever connects.

 Identity project (existing, "mark os admin"; Spark):
   Firebase Auth for everyone (admins, shop owners, staff)
   + the POS app's own Firestore data and its Security Rules.
```

### 3.1 Two projects, one place to sign in

- **Auth accounts are per project.** So all sign-in happens in ONE identity project: the existing one. The Worker verifies tokens from that project only (one issuer, one audience). A person has one UID everywhere.
- **POS data stays in the identity project**, because Security Rules use `request.auth`, which only works for tokens from the same project.
- **Control data** (admins, businesses, subscriptions, plans, payments, audit) goes in a **new project, `pos-control`**, reached only by the Worker with a service account. Its quota is separate, so POS traffic can never starve the admin panel. (The free tier covers one database per project, so a second database inside the same project would not help.)
- **Roles come from `admins/{uid}` in `pos-control`.** A shop owner's token sent to an admin endpoint gets `FORBIDDEN`.
- **Admin web app change:** it stops reading Firestore directly for admin data and calls the Worker instead.
- **If the Android app signs in through a different project today**, move it to the identity project now. There are no real users, so this is cheap.

**Honest limit:** the identity/POS project on Spark will not carry 300-500 busy shops. A shop doing 100 sales/day with 2-3 writes per sale uses about 250 writes/day, so about 80 shops reach the 20K daily write limit. Free is for launch and pilot. Plan the POS data upgrade separately (Section 14).

### 3.2 Worker CPU budget (free plan: 10 ms CPU per request)

| Operation | Expected CPU |
|---|---|
| Verify Firebase ID token (RS256 via WebCrypto, public keys cached) | ~1 ms |
| Parse request + JSON | <1 ms |
| Sign entitlement ticket (ES256 via WebCrypto) | ~1-2 ms |
| Firestore REST call (network wait) | **0 ms CPU** |
| Mint Google OAuth token for service account (once per ~50 min, then cached) | ~3-5 ms, amortized |
| **Typical request** | **~3-6 ms** |

Rules to stay under budget:
- Cache Google's public signing keys and the service-account access token in isolate memory and the Cache API. Never re-fetch per request.
- No heavy JSON transforms, no large loops, no crypto beyond the two operations above.
- Max 50 subrequests per invocation on Free. Use Firestore `commit` with many writes in **one** call (up to 500 writes), so one logical operation is one subrequest.
- **Phase 0 spike (mandatory):** deploy a Worker doing verify + one Firestore read + one ticket sign. Read CPU time from `wrangler tail`. **Pass:** p99 below 8 ms. **Fail:** fall back to Workers Paid ($5/mo) with no code change.

### 3.3 Daily budget (control project, 500 businesses)

| Item | Estimate/day | Free limit |
|---|---|---|
| Worker requests (ticket refresh 500 businesses x 2 devices x up to 4, plus admin use) | ~6,000 | 100,000 |
| Firestore reads (2 per ticket issue, plan data cached, admin lists paginated) | ~15,000-25,000 | 50,000 |
| Firestore writes (payments, assignments, audit, daily `lastSeen`) | ~1,000-2,000 | 20,000 |
| Storage | <50 MB | 1 GiB |

Design rules that keep this true:
1. **Reads never write.** Ticket issuance is stateless.
2. `lastSeenAt` is written at most once per business per day.
3. Dashboards read one small index document (`stats/subIndex`), not a collection scan.
4. All lists are paginated (max 25 per page). No unbounded queries.
5. The plan catalog is one document read, cached 5 minutes in the Worker.

**If quota runs out:** Firebase's documented behavior is that a product can be shut off or billed (the docs describe both, so verify on your account). Either way the system degrades safely, because POS devices keep working on their last signed ticket for up to 72 hours (Section 7).

---

## 4. Admin hierarchy

| Level | Can do |
|---|---|
| **Super Admin** | Everything. Manage admins, plans, catalog, delete audit logs, transfer ownership, bulk rollouts. |
| **Sub Admin** | Manage businesses and subscriptions in their scope. Record payments. Create Workers. No plan editing, no audit deletion. |
| **Worker** | Read-only on assigned businesses. Can record support notes. |

**Capability strings** (stored per admin, checked by the Worker on every request):
`business.read`, `business.write`, `business.transfer`, `subscription.read`, `subscription.assign`, `plan.read`, `plan.write`, `payment.read`, `payment.record`, `admin.read`, `admin.manage`, `audit.read`, `audit.delete`, `export.run`

**Rules**
- Role and capabilities are read from `admins/{uid}` in Firestore on every request (cached in the Worker for at most 60 seconds). They are never trusted from the token.
- **Last Super Admin invariant:** `counters/admins.superAdminCount` is updated inside a transaction with the admin change. A transaction that would take it below 1 is rejected.
- **Recent auth:** sensitive actions (admin management, ownership transfer, audit deletion, bulk rollout) require the token's `auth_time` within the last 5 minutes. Otherwise the Worker returns `REAUTH_REQUIRED`.
- A Sub Admin cannot grant capabilities they do not hold.

---

## 5. Subscription lifecycle (derived state)

Stored on `subscriptions/{businessId}`: `trialEndsAt`, `paidUntil`, `planId`, `planVersion`, `adminOverride` (null | `SUSPENDED`).

```
state(now) =
  if adminOverride == SUSPENDED          -> FROZEN
  if paidUntil exists:
      if now <  paidUntil - EXPIRING_DAYS -> PAID
      if now <  paidUntil                 -> EXPIRING
      else                                -> FROZEN
  else:
      if now < trialEndsAt                -> TRIAL
      else                                -> FROZEN
```

- `EXPIRING_DAYS` is a config value (default 7). EXPIRING has full access plus a warning banner.
- **FROZEN:** the POS app is read-only. It may still **upload** records created before the freeze timestamp. It may not create new sales, products or similar.
- **No cron, no expiry writes.** State is computed when a ticket is issued or an admin page loads.
- **Payment recorded:** `paidUntil = max(now, paidUntil) + purchasedDays`, applied in a transaction together with the ledger entry.
- **Trial is once per business.** `trialUsed: true` on the business document prevents repeat trials.

---

## 6. Plans and capabilities

- `catalog/current` (single document) lists every capability the system knows: key, label, type (boolean | number | enum), default, group. The admin UI renders plan editors from this catalog, so adding a feature means adding a catalog entry, not changing UI code.
- `plans/{planId}` holds metadata. `plans/{planId}/versions/{n}` holds an immutable snapshot: `capabilities`, `limits` (including `businessLimit`, default 1), `priceDisplay`.
- A subscription pins `planId` + `planVersion`. Editing a plan creates a new version and changes nothing for existing customers.
- **Rollout:** Super Admin triggers "move businesses on plan X to version N", processed in chunks of 25 businesses per Firestore commit with a `rollouts/{id}` checkpoint (the doc stores the last processed `businessId`; resume by querying `subscriptions` ordered by document ID, starting after it. Phase 0 tests whether this query needs a composite index on planId plus document ID; if it does, create it before the first rollout). New versions also apply automatically at the next renewal.
- **Account business cap:** `accounts/{accountId}.businessCount` stores the number of businesses. The limit is **not stored**. When a business is created, the Worker reads that account's subscription documents (a handful), computes each state with the Section 5 function, ignores FROZEN ones, and takes the **highest** `businessLimit` among the rest (minimum 1, or `businessLimitOverride` if an admin set one). A stored value would go stale because expiry changes no documents. The check and the `businessCount` increment happen in one transaction.

---

## 7. Offline entitlement ticket

The POS app asks the Worker for a ticket whenever it is online (at launch and every 6 hours while running). The ticket proves what the business may do, even with no internet.

**Payload (JSON, signed ES256):**
```
{ v, kid, bid, planId, planVersion, state, capabilities, limits,
  issuedAt, validUntil, mustSyncBefore, freezeAt, nonce }
```
- `mustSyncBefore = issuedAt + 72h`. After this the app drops to read-only until it syncs.
- `validUntil` = the earlier of subscription end and `mustSyncBefore`.
- **Why ES256, not Ed25519:** every Android version verifies ECDSA P-256 natively.
- The **private key is a Worker secret.** The Android app embeds one or two **public keys** (by `kid`) for rotation. Rotation: add new public key in an app release, begin signing with the new `kid`, retire the old one later.
- **Clock-rollback defense:** `elapsedRealtime()` resets on reboot, so it cannot be the only anchor. The app persists a **time anchor** from the last sync `{serverTime, wallTime, elapsedRealtime, bootCount}` and a **high-water mark** (the latest wall-clock time the app has ever seen, updated at least once a minute while open and on every sale).
  1. If wall time is more than 2 minutes below the high-water mark, treat the ticket as expired (read-only until online).
  2. If the boot count (`Settings.Global.BOOT_COUNT`) is unchanged since the anchor, also require wall-clock elapsed and `elapsedRealtime` elapsed to agree within 10 minutes.
  3. If the device rebooted, skip check 2 and rely on check 1. Never compare elapsed time across a reboot, since that would flag every honest restart.
  4. Ticket expiry is judged against the later of wall time and the high-water mark.
  Clearing app data removes the ticket, so the device must go online again.
- **Honest limit:** a determined user on a rooted device can still tamper with local state. The design limits the damage to one 72-hour window per ticket and makes abuse visible in audit data. It does not make it impossible.
- Reads on the Worker side: `subscriptions/{bid}`, `businesses/{bid}`. The plan version comes from the cached catalog.

---

## 8. Business ownership

- The business document holds `ownerUid`, `ownerEmail` and `accountId`. **Ownership is not proven by a phone number**, since phone auth is out of V1.
- A business is created by an admin with `business.write`, or by the customer's first login if self-signup is enabled later.
- **Transfer** (`business.transfer`, Super Admin or delegated) requires recent auth and a reason. It runs as **one transaction**: update the business's `accountId` and `ownerUid`; decrement the old account's `businessCount`; increment the new account's; reject with `NEW_ACCOUNT_EXCEEDS_LIMIT` if the new count would pass its effective limit (Section 6); write the audit entry in the same commit. The subscription document does not move (its ID is the business ID). Firebase cannot send custom emails on the free plan, so no notification email is sent; the change is visible in the audit log.
- **Who may request a ticket:** `ownerUid` or any UID in `memberUids` (max 20). Members are added and removed with `PATCH /businesses/:id` (`business.write`). The ticket request names the `businessId`, and the Worker checks membership.
- Ownership history lives in the audit log. There is no separate registry collection.
- **Subscription owner and business owner are the same person by default.** If an admin sets them to differ, the business is flagged `ownerMismatch: true` and shown in a Super Admin review list. It is never auto-corrected silently.

---

## 9. Data model (control project)

| Collection / doc | Key | Notes |
|---|---|---|
| `admins/{uid}` | uid | role, capabilities[], status, parentAdminId, createdAt |
| `counters/admins` | fixed | `superAdminCount` (transactional) |
| `accounts/{accountId}` | id | ownerUid, businessCount, businessLimitOverride (optional) |
| `businesses/{businessId}` | id | accountId, name, ownerUid, ownerEmail, memberUids[], status, trialUsed, ownerMismatch, lastSeenAt, version |
| `subscriptions/{businessId}` | **businessId** | One doc per business guarantees uniqueness. planId, planVersion, trialEndsAt, paidUntil, adminOverride |
| `catalog/current` | fixed | capability definitions, signing public keys |
| `plans/{planId}` + `versions/{n}` | id | immutable versions |
| `payments/{paymentId}` | id | **append-only.** businessId, amount, currency, days, method, reference, recordedBy, createdAt |
| `auditLogs/{logId}` | id | **append-only.** actor, action, target, before, after, ip, requestId, createdAt |
| `stats/subIndex` | fixed | One map field `entries.{businessId} = {t: trialEndsAt, p: paidUntil, o: override}`. Updated in the same commit as every subscription change using a field-path update (no read-modify-write, so no contention). The Worker computes counts by state from it using the Section 5 function. **Create a single-field index exemption on `entries`** (Firestore otherwise indexes every sub-field twice and caps a document at 40,000 index entries, about 6,600 businesses). With the exemption the 1 MiB size limit applies. Plan to shard (`subIndex-0`, `subIndex-1`, ...) at 5,000 businesses per document. |
| `stats/revenue` | fixed | Revenue totals per month, updated with increment transforms in the payment commit |
| `rollouts/{id}` | id | checkpoint for plan rollouts |

**Corrections to payments:** no edits or deletes. A mistaken payment is reversed by a new negative entry in the **same currency** (V1 is single currency, so no conversion). The Worker rejects any currency other than `catalog/current.baseCurrency`, so no payment-history lookup is needed. The `paidUntil` change is made in the same transaction.

**Audit log rules:** written in the same Firestore commit as the mutation it records (atomic, so no change goes unlogged). Only Super Admin with `audit.delete` can delete, and the deletion itself writes an audit entry. Retention: no automatic expiry. Firestore's docs say TTL deletes have no free usage and need billing enabled, so on Spark a Super Admin runs a manual archive about every 90 days (export, then delete in batches of 500). Audit volume is a few hundred rows a day, so 1 GiB lasts years.

**Security Rules for `pos-control`:**
```
rules_version = '2';
service cloud.firestore {
  match /databases/{db}/documents {
    // Clients never touch the control project directly.
    // All reads and writes go through the Worker (service account).
    match /{document=**} { allow read, write: if false; }
  }
}
```
This is the strongest default: the Worker is the only door. The admin web app talks only to the Worker, and uses Firebase Auth only to obtain an ID token.

---

## 10. API (~28 endpoints, all under `/api/v1`)

All endpoints require `Authorization: Bearer <ID token>`. Standard error body: `{ error: { code, message, requestId } }`. Codes: `UNAUTHENTICATED`, `FORBIDDEN`, `REAUTH_REQUIRED`, `NOT_FOUND`, `CONFLICT`, `VALIDATION`, `RATE_LIMITED`, `QUOTA_EXCEEDED`.

| Group | Endpoints | Capability |
|---|---|---|
| **Session** | `GET /me` | any admin |
| **Admins** | `GET /admins`, `POST /admins` (create + send password-reset email), `PATCH /admins/:uid`, `DELETE /admins/:uid` | `admin.read` / `admin.manage` (recent auth) |
| **Accounts** | `GET /accounts`, `POST /accounts`, `PATCH /accounts/:id` | `business.*` |
| **Businesses** | `GET /businesses`, `GET /businesses/:id`, `POST /businesses`, `PATCH /businesses/:id`, `POST /businesses/:id/transfer` | `business.read` / `.write` / `.transfer` |
| **Subscriptions** | `GET /subscriptions/:businessId`, `POST /subscriptions/:businessId/assign`, `POST /subscriptions/:businessId/suspend`, `POST /subscriptions/:businessId/resume` | `subscription.*` |
| **Plans** | `GET /plans`, `POST /plans`, `POST /plans/:id/versions`, `POST /plans/:id/rollout`, `GET /rollouts/:id` | `plan.*` |
| **Catalog** | `GET /catalog`, `PUT /catalog` | `plan.write` |
| **Payments** | `GET /payments`, `POST /payments`, `POST /payments/:id/reverse` | `payment.*` |
| **Audit** | `GET /audit`, `DELETE /audit?before={ts}&limit={n}` (max 500 per call; returns `{deleted, hasMore}`; writes one summary audit entry) | `audit.read` / `.delete` (recent auth) |
| **Dashboard** | `GET /stats` | `business.read` |
| **Export** | `GET /export/:collection` (streams JSON) | `export.run` |
| **POS (same identity-project token)** | `POST /pos/ticket`, `POST /pos/ownership-check` | business owner / staff |

**Conventions**
- **Creates are idempotent by construction.** The client generates the ID (UUID) for payments, businesses and similar records. The Worker writes with a "document must not exist" precondition. A retry returns `CONFLICT` with the existing record, which the client treats as success. A double-click or network retry cannot record a payment twice, at zero extra writes.
- **Updates use optimistic concurrency.** Mutable documents carry a `version` number. The client sends the version it saw, and a stale one gets `CONFLICT`.
- Every list endpoint takes `pageSize` (max 25) and a `cursor`.
- All request bodies are validated against a schema (Zod). Unknown fields are rejected.

---

## 11. Security

- **Token verification:** check RS256 signature against Google's published keys, then `iss`, `aud` (the correct project), `exp`, `iat`, and a non-empty `sub`. Cache keys using the response's cache headers.
- **Authorization:** capabilities loaded from `admins/{uid}`. Disabled admins are rejected immediately (the 60 s cache is bypassed for `status` changes by writing a `revokedAt` the Worker also checks via a short cached read).
- **Rate limiting on Free:**
  1. Every endpoint needs a valid token, which removes anonymous abuse.
  2. One Cloudflare edge rate-limiting rule on `/api/*` (the free plan allows a limited number of rules; confirm in your dashboard).
  3. Optional per-user throttle with a Durable Object (SQLite-backed Durable Objects are available on the Free plan; verify limits in Phase 0).
  4. Suggested caps: 60/min for reads, 20/min for writes, 5/min for sensitive actions.
- **Secrets:** service-account JSON and ticket-signing private key live as Worker secrets, never in the repo or Firestore.
- **CORS:** not needed (same origin). Reject all cross-origin requests.
- **Headers:** strict CSP, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, HSTS.
- **Input:** schema validation on every body, parameterized Firestore paths, strict ID format checks (alphanumeric, bounded length).
- **Brute force:** Firebase Auth has built-in sign-in throttling. Enable email enumeration protection. Firebase's default minimum password length is weak, and a client-side check can be bypassed. In Phase 0 check whether Firebase's configurable password policy is available on your plan (A15). Until then, admins sign in with long passwords by policy, and Super Admins get 2FA when a free option fits.
- **Optional hardening:** require 2FA for Super Admins once a free option fits (TOTP via a library, to be decided in Phase 0).

---

## 12. Operations without paid tooling

- **Backups:** `GET /export/:collection` returns JSON. Run a manual export weekly (Super Admin) and keep the files off-platform. Cloudflare R2 has a free allowance but may require a payment method on file; verify before relying on it. Firestore managed export is a paid-plan feature.
- **Audit archive (about every 90 days):** Super Admin exports `auditLogs` older than 180 days with `GET /export/auditLogs`, stores the file off-platform, then deletes them via `DELETE /audit` in batches of 500.
- **Monitoring:** `wrangler tail` for live debugging, Cloudflare dashboard analytics, and the audit log. Add a free uptime ping (for example UptimeRobot's free tier) on `/api/v1/health`.
- **Quota watch:** check the Firebase console (Firestore, Usage tab) for both projects and the Cloudflare Workers dashboard (requests, CPU) once a week, and daily during the pilot. Set a Google Cloud budget alert if the project is ever upgraded. No in-Worker counters: Worker instances do not share memory, so such counts would be wrong.
- **Deploy:** GitHub Actions free tier or `wrangler deploy` by hand. Environments: `dev` (own Firebase project, emulator-friendly) and `prod`.
- **Rollback:** Cloudflare keeps previous Worker versions, so rollback is one command. Data changes use additive schema only (new fields optional), so older code keeps working.

---

## 13. Testing

- **Unit (target 80%):** state function, ticket signing and verification, capability checks, token validation edge cases (expired, wrong audience, wrong issuer, tampered signature).
- **Integration (100% of critical flows):** admin creation, last-Super-Admin protection under two concurrent requests, assign plan, record payment, reverse payment, business transfer, plan rollout with an induced mid-run failure and resume.
- **Security:** privilege escalation attempts, Sub Admin granting capabilities they lack, replayed old tokens, forged tickets, cross-project tokens, oversized bodies, ID injection.
- **Android:** ticket accepted/rejected, 72-hour expiry, clock set backward, FROZEN read-only, upload of pre-freeze records, key rotation with two `kid`s.
- **Performance:** p95 under 500 ms from India for typical calls. CPU p99 under 8 ms (the free-tier gate).
- **Scale smoke test:** 500 synthetic businesses, 25 concurrent ticket requests, all within the daily budget in Section 3.3.
- **Test tooling:** Firebase Emulator Suite (free) plus Vitest and Miniflare for Workers.

---

## 14. Upgrade path (config, not rewrite)

All external dependencies sit behind small interfaces: `TokenVerifier`, `Datastore`, `TicketSigner`, `RateLimiter`, `Clock`, `Mailer`. Upgrading swaps an implementation or a config value.

| Trigger | Upgrade | Approx. cost | Code change |
|---|---|---|---|
| Worker CPU p99 over 8 ms, or over 100K requests/day | Cloudflare Workers Paid | $5/mo base | None |
| Firestore reads/writes near daily limit, or need managed backups | Firebase Blaze on `pos-control` (set budget alerts) | Pay-as-you-go, likely a few dollars at this scale | None |
| POS sales data exceeds Spark | Blaze on the identity/POS project | Grows with usage; the dominant future cost | None for admin panel |
| Need automatic backups | R2 or Blaze export + scheduled Worker | Low | Add a cron handler |
| Need online payments | Razorpay/Stripe webhook into `POST /payments` | Gateway fees | New endpoint only |
| Need SMS/phone verification | Firebase Phone Auth (Blaze) | Per-SMS | Add auth method |

---

## 15. Implementation phases

| Phase | Duration | Output |
|---|---|---|
| **0. Reconnaissance + spikes** | 3-4 days | Integration map of existing Firebase project and Android app. CPU spike (Section 3.2). Confirm which project is the identity project and that the Android app signs in there. Written answers to Section 16. |
| 1. Foundation | 1 week | Repo, Worker skeleton, token verification, Firestore adapter, emulator tests, CI |
| 2. Admins and roles | 1 week | Admin CRUD, capability checks, last-Super-Admin invariant, audit logging |
| 3. Businesses and accounts | 1 week | Business CRUD, caps, transfer |
| 4. Plans and catalog | 1 week | Versioned plans, catalog-driven editor |
| 5. Subscriptions and payments | 1 week | Derived state, assign, ledger, reversal, stats |
| 6. Entitlement tickets + Android | 1-2 weeks | Signing, `/pos/ticket`, Android verification, offline and clock tests |
| 7. Admin web | runs alongside 2-6 | React + TypeScript UI, generated API client |
| 8. Hardening | 1 week | Security tests, rate limits, headers, exports, runbooks |
| 9. Pilot | 1-2 weeks | 5-10 real businesses, watch quotas and CPU |

**Total about 8-10 weeks** for one developer. Each phase ends with a demo and passing tests before the next begins.

**Runbooks to write in Phase 8:** bootstrap first Super Admin, invite admin, assign plan, record and reverse payment, transfer ownership, rotate signing key, resume failed rollout, handle quota exhaustion, manual backup and restore.

---

## 16. Assumptions and open questions (close these in Phase 0)

| # | Assumption | How to verify | If wrong |
|---|---|---|---|
| A1 | Free Worker CPU stays under 10 ms for verify + sign | CPU spike | Workers Paid, $5/mo |
| A2 | The existing project can be the single identity project and the Android app signs in there | Inspect Android auth setup | Move Android sign-in to it (no real users yet, so cheap) |
| A3 | A Worker can verify identity-project tokens and read/write `pos-control` Firestore with a service account | Spike | Use one project and move to Blaze early |
| A4 | Cloudflare free dashboard rate-limit rule is available | Check dashboard | Use Durable Object throttle |
| A5 | Free Durable Object SQLite limits are enough for throttling | Check docs and test | Skip per-user throttle at V1 |
| A6 | Spark over-quota behavior (shut off vs billed) is acceptable | Check Firebase console and docs | Add stricter client caching |
| A7 | Android app can embed a public key and verify ES256 | Android recon | Use HMAC with server-side verification only |
| A8 | Invites can be password-reset emails (flow on Workers: create the user through the Identity Toolkit REST API with a random password, then call `sendOobCode` with `PASSWORD_RESET`, which sends the email; the Admin SDK does not run on Workers). Firebase sends auth emails only, never custom messages. | Send test emails | Add a free transactional email provider |
| A9 | 72-hour offline limit suits real shops | Ask 3-5 shop owners | Make it a catalog value |
| A10 | Single currency is acceptable for V1 | Confirm with the business | Add currency field now (cheap) and enforce same-currency rules |
| A11 | Customers sign in with email/password | Confirm | Add Google sign-in (free) |
| A12 | `stats/subIndex` stays under 1 MiB at target scale | Measure with 500 synthetic entries | Shard by account |
| A13 | Ordered-by-document-ID rollout query works without a composite index | Test on emulator and real project | Add the index |
| A14 | `Settings.Global.BOOT_COUNT` exists on the Android versions in use | Android recon | Fall back to high-water mark only |
| A15 | Firebase password policy (minimum length) is available without paying | Check Authentication settings and Identity Platform docs | Rely on long-password policy + 2FA for admins |
| A16 | Single-field index exemption on `stats/subIndex.entries` can be created on Spark | Create it in Phase 0 and write 500 test entries | Shard earlier (about 1,000 per document) |

---

## 17. Acceptance criteria (V1)

- [ ] First Super Admin can be bootstrapped with a documented, one-time procedure.
- [ ] The last Super Admin cannot be deleted or demoted, even under concurrent requests.
- [ ] A Sub Admin cannot exceed their capabilities by any API call.
- [ ] A business can have only one subscription (uniqueness by document ID).
- [ ] Business transfer keeps both account counters correct and rejects over-limit transfers.
- [ ] Dashboard counts by state match a recount from subscription documents at boundary timestamps.
- [ ] Effective business limit is correct after: a subscription expires, a plan is assigned, and an admin sets `businessLimitOverride`.
- [ ] A failed plan rollout resumes from its checkpoint without double-processing.
- [ ] Only the owner and up to 20 members can request a ticket for a business.
- [ ] Audit deletion works in batches of 500 and writes one summary audit entry.
- [ ] TRIAL, PAID, EXPIRING, FROZEN transitions are correct at boundary timestamps (tested with a fake clock).
- [ ] A payment and its `paidUntil` change are atomic; a reversal restores the correct date.
- [ ] POS ticket verifies offline for 72 hours and is rejected after; clock rollback is detected, and an honest reboot is never flagged.
- [ ] FROZEN blocks new records but allows uploading earlier ones.
- [ ] Every mutation produces an audit entry in the same commit.
- [ ] Worker CPU p99 is under 8 ms and daily Firestore usage is under 50% of the free quota in the pilot.
- [ ] Manual export and restore are tested end to end.
- [ ] Switching to Workers Paid or Firebase Blaze requires no code change.

---

## 18. Decision log

| Decision | Reason | Revisit when |
|---|---|---|
| Free tiers for V1 | Zero cost while validating | Any Section 14 trigger fires |
| Worker as the only door to Firestore | Single place for auth, audit and invariants; rules can deny all client access | Never expected |
| Derived subscription state | No cron, fewer writes, fewer states to corrupt | If billing needs per-day proration |
| ES256 tickets | Native on every Android version; private key never leaves the Worker | Key rotation policy change |
| One identity project + one control project | One UID per person; control quota isolated from POS traffic | If POS stays tiny |
| Effective limit computed, not stored | Derived state means stored values go stale | If account sizes grow large |
| Client-generated IDs for creates | Free, race-free idempotency | Never expected |
| Manual payments | Fastest to ship | Payment volume becomes an operational burden |
| Deferred: phone auth, gateway, auto backups, multi-currency | Not needed to launch; each has a listed upgrade path | See Section 14 |

---

## 19. Version history

- **V4.2 (1 Dec 2026):** second review checked; added businessLimit to plans, subIndex index exemption, audit delete parameters, dropped in-Worker counters, corrected password and invite claims (Appendix A.3).
- **V4.1 (1 Dec 2026):** reviewed V4; fixed identity model, transfer counters, effective limit, clock defense, stats index, audit retention, idempotency (Appendix A.2).
- **V4 (1 Dec 2026):** free-tier redesign, two-project split, derived state, reduced scope, assumptions register.
- **V3.2:** gap and flaw fixes, Cloudflare Paid requirement (now reversed).
- **V3.1 and earlier:** superseded.

---

## Appendix A: Change history and review log

### A.1 What changed from V3.2 (V4)

| Topic | V3.2 | V4 | Why |
|---|---|---|---|
| Cloudflare plan | Workers Paid, $5/mo | **Workers Free, $0** | Cloudflare's CPU limit counts only time your code executes. Waiting on `fetch()`, KV or database calls does not count. V3.2 wrongly added Firestore wait time to its CPU estimate. |
| Admin web hosting | Separate | **Served by the same Worker** (static assets) | One deploy, same origin (no CORS), static asset requests are free. |
| Subscription expiry | Implied background jobs | **Derived state, computed from timestamps** | No cron, no writes when a subscription expires. |
| Rate limiting | Per-endpoint table | **Auth-required everywhere + one edge rule + optional Durable Object** | Free-plan friendly. |
| Phone auth | Optional | **Removed from V1** | SMS can cost money. Email/password only. |
| Endpoints | 47 | **~28** | Cut scope that is not needed to launch. |
| Collections | 15 | **10** | Merged where a field was enough. |
| Backups | Firestore export | **Admin-triggered JSON export** | Managed Firestore export needs the paid plan. |
| Control plane datastore | Shared with POS | **Own Firebase project** | POS sales traffic would eat the free quota (see Section 3). |

---

### A.2 What changed in V4.1

V4 was reviewed by an outside reader. Each point was checked against the official docs before being adopted or rejected.

**Adopted**

| Change | Why |
|---|---|
| **Sign-in lives in ONE Firebase project** (the existing one). Control data goes in a second project that only the Worker touches. | Firebase Auth accounts exist per project, so V4's "accept tokens from two projects" left the same person with two unrelated UIDs and no way to link them. |
| Business transfer updates **both** account counters in one transaction. | V4 checked the target's capacity but never decremented the old account. |
| Effective business limit is **computed on demand**, not stored. | Expiry is derived from dates and changes no documents, so a stored limit would silently go stale. |
| Clock-rollback defense uses a **persisted high-water mark plus boot count**. | `elapsedRealtime()` resets on reboot, so V4's check could not work across restarts. (The reviewer's proposed fix would have falsely flagged every honest reboot, so a different fix is used.) |
| Single currency is a **catalog constant**. | Simpler and cheaper than looking up a business's payment history on every payment. |
| Dashboard counts come from a **subscription index document**, not `stats/summary` counters. | Derived state changes with time and no write, so stored per-state counters would drift. |
| **Audit TTL removed.** Manual archive runbook instead. | Firestore's docs say TTL deletes have no free usage and need billing enabled. |
| Idempotency uses **client-generated IDs + create-only writes**, and a `version` field for updates. | V4's `lastRequestId` only remembered the last request per document. |
| Transfer "notify old owner by email" removed. | Firebase sends auth emails only, not custom messages. |

**Not adopted**

| Review claim | Verdict |
|---|---|
| "Move the web app to Cloudflare Pages because Workers has a 1 MB script limit." | Wrong. The Free script limit is 3 MB compressed, and static assets are separate: up to 20,000 files, 25 MiB each, with free unlimited requests. Keep Worker static assets. |
| "Two Firestore databases in one project isolate the quota." | Wrong. The free tier applies to **one database per project**. Quota isolation needs two projects. |
| "Firestore cannot resume a rollout from a document ID." | Wrong. Firestore can order by document ID and start after a given ID. V4's checkpoint design stands (Phase 0 confirms the query). |
| "Stats writes eat 10-20% of the write quota because 500 businesses sync twice a day." | Wrong premise. Ticket requests write nothing. Only admin mutations write, so a few hundred a day at most. (The stats design still changed, for the drift reason above.) |

---

### A.3 What changed in V4.2

A second outside review of V4.1 was checked point by point.

**Adopted**

| Change | Why |
|---|---|
| Plan versions explicitly carry `limits.businessLimit` (default 1). | V4.1 used this value but never defined where it lives. |
| `stats/subIndex` gets a **single-field index exemption** on `entries`, and a lower safe size. | Firestore indexes every map sub-field automatically, ascending and descending. Each document may have at most 40,000 index entries. At 3 sub-fields per business that is 6 entries each, so the document would hit the limit near 6,600 businesses, before the 1 MiB size limit. The reviewer's byte-size math missed this. |
| `DELETE /audit` now has explicit parameters. | The old "range" wording was unclear. |
| Usage counters inside the Worker are **dropped**. | Cloudflare runs many Worker instances that do not share memory, so any in-memory counter undercounts badly. Use the Firebase and Cloudflare dashboards instead (no writes, no code). |
| Membership management line added. | `memberUids` was already in the data model, but nothing said who edits it. |
| Password-length claim corrected (see Section 11). | V4.1 promised 12 characters, which Firebase does not enforce by default. |

**Not adopted (or corrected)**

| Review claim | Verdict |
|---|---|
| "Equality filter plus ordering by document ID needs a composite index." | Not established. Firestore's built-in single-field indexes also sort by document name, so this query may work without one. It stays a Phase 0 test (A13). If it fails, creating the index is free and takes minutes. |
| "`generatePasswordResetLink` sends the email, and V4.1's flow is unclear." | Wrong. That Admin SDK call only returns a link, and the Admin SDK does not run on Workers. The Worker uses the Identity Toolkit REST API: create the user, then `sendOobCode` with `PASSWORD_RESET`, which sends the email. A8 now spells this out. |
| "`memberUids` is missing from the data model." | Already present in V4.1. |
| "Enforce 12-character passwords with client-side checks." | Weak. A client-side check can be bypassed by calling Firebase's API directly. See Section 11. |
| "Firebase minimum password length is hardcoded at 6." | Out of date. Google documents configurable password policies, but under Identity Platform. Whether that is free on Spark is unverified, so it is a Phase 0 check (A15). |
