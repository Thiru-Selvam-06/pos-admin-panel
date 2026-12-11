# MarkOS Android App & POS Backend — Handoff Prompt & Error Checklist

**Firebase Project:** `pos-development-7fa10`  
**Admin Panel URL:** `https://pos-development-7fa10.web.app`  
**Admin Backend API Base URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`  
**Related Contract Reference:** [`ANDROID_ADMIN_CONNECTOR.md`](./ANDROID_ADMIN_CONNECTOR.md)  
**Firebase Codebase Separation:** Admin Panel uses `"codebase": "admin-panel"` (`api`, `sendPublishedPosBroadcast`, `sendScheduledPosBroadcasts`). The Android POS backend repo must deploy strictly under `"codebase": "default"` (or its own named codebase) and **never** use `--force`.

---

## Copy-Paste Handoff Prompt (Send to Android / POS-Backend Developer)

```text
Review our Android MarkOS POS app and Android POS Firebase backend repository against
ANDROID_HANDOFF_CHECKLIST.md and ANDROID_ADMIN_CONNECTOR.md
(API Base URL: https://asia-south1-pos-development-7fa10.cloudfunctions.net/api, Project: pos-development-7fa10).

Fix the current production errors first (especially Phone OTP 2FA redeployment under codebase "default",
same-Gmail duplicate business creation on login, <5s sync on plan/feature toggle changes, and
archived/deleted business handling), then complete and verify every checkbox below. Report the exact
files changed and verification output for each item.
```

---

## Part 1 — Current Errors, Root Causes & Status

| # | Symptom / Error Reported | Root Cause | Admin Side Status | What Android App / POS Backend Must Do |
|---|---|---|---|---|
| 1 | **Phone login / OTP fails with `"Could not send a code"`** | Earlier Firebase deploys (before codebase isolation at `ff2e89f`) deleted 4 POS-backend functions from `pos-development-7fa10`: `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, `reviewAtomicCheckout`. Currently only `commitAtomicFinancialOperation`, `markosMedia`, `readAtomicFinancialReport` (`default`) and `api`, `sendPublishedPosBroadcast`, `sendScheduledPosBroadcasts` (`admin-panel`) are deployed. | **Isolated** (`admin-panel` codebase now deploys without `--force` and does not touch `default`). Those 4 functions never existed in this Admin Panel repo. | **POS Backend Repo:** Ensure `firebase.json` uses `"codebase": "default"` (or dedicated codebase name != `admin-panel`) and redeploy `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, `reviewAtomicCheckout` with `--only functions:default`. |
| 2 | **Signing in with the same Gmail creates a new business instead of loading the old one** | 1) Admin-created or email-edited businesses lacked `ownerUserId`/`members`/`businessMemberships` links.<br>2) Deleted businesses stay as `status = "ARCHIVED"` in Firestore, so if Android ignores archived businesses it assumes 0 businesses and triggers onboarding.<br>3) Phone login (`uid_phone`) vs Google login (`uid_google`) produces different Firebase UIDs unless linked.<br>4) Legacy string `updatedAt` timestamps broke Firestore deserialization before `bc665df`. | **Fixed in Admin Backend (`a28f34d`):** `GET /client/me` auto-links unclaimed verified-email businesses, backfills missing `ownerUserId`/`members`/`businessMemberships`, and repairs string timestamps. **Businesses -> Archived / Trash** tabs now expose **Unarchive**, **Restore**, and **Delete permanently**. | **Android App:** Call `GET /client/me` **before** creating a new business on Google sign-in. Handle `ARCHIVED` businesses cleanly (show workspace locked/archived state instead of silently creating a duplicate), and link Phone + Google credentials (`linkWithCredential`) when both auth methods are supported. |
| 3 | **Editing business name fell back to default store name & "Limited workspace access (Account-only)"** | Admin updates previously wrote ISO strings instead of Firestore `Timestamp` to `businesses/{id}.updatedAt` and `users/{uid}/businessMemberships/{id}.updatedAt`, failing `firestore.rules` (`isValidTimestamp`) and Android deserialization. | **Fixed & Deployed (`bc665df`):** All business & rule writes use `FieldValue.serverTimestamp()`, and `GET /client/me` + `GET /client/entitlements` auto-repair any string timestamps. | **Android App:** Ensure workspace name reads `business.displayName` / `business.name` from `/client/entitlements`, `businesses/{businessId}`, and `businessMemberships/{businessId}`, and guard Firestore timestamp parsing gracefully while refreshing via `GET /client/entitlements`. |
| 4 | **Changing plan (`Trial -> Monthly`) or turning off a module (`pos.inventory`, `pos.reports.*`) does not apply within 5 seconds** | 1) Legacy APKs omitting `reportPolicySchema=1` hit `READ_ONLY` lock.<br>2) Explicit `false` overrides were overridden when `"pos.*": true` existed in the plan.<br>3) Subscription/rule writes didn't bump `businesses.updatedAt` or send instant push wakeups.<br>4) Android only refreshed on long polling intervals instead of immediate listeners/FCM. | **Fixed & Deployed (`dd3a63c`, `f343c72`):** Explicit `false` overrides win over `pos.*`; paid plans keep legacy APKs unlocked unless `forceUpdate` blocks version; Admin writes bump `businesses.updatedAt` and send `markos_sync` / `markos_rollout` FCM data pushes. | **Android App:** Attach immediate Firestore snapshot listeners (`0-1s`), react immediately to `markos_sync` & `markos_rollout` FCM messages by calling `GET /client/entitlements` + `POST /client/ack`, and evaluate explicit `false` BEFORE `pos.*` wildcard. |
| 5 | **Deleted / permanently purged business behavior** | Deleting in Android sets `businesses/{id}.status = "ARCHIVED"`. Permanent deletion in Admin Panel (`DELETE /businesses/:id/purge?force=true`) deletes Firestore docs (`404 Business not found`). | **Fixed & Deployed (`a4d6a1d`):** Admin Panel has **Archived** and **Trash** tabs with **Unarchive**, **Restore**, and **Delete permanently** (typing `DELETE`). | **Android App:** Lock UI when `status` is `SUSPENDED` / `ARCHIVED` (`enforcement.accessMode == "BLOCKED"`). On `404 Business not found`, wipe local Room/DataStore business cache and redirect cleanly to login/workspace selector. |

---

## Part 2 — Android POS Backend & App Implementation Checklist

### 1. Firebase Functions Deployment & Phone OTP Recovery (POS Backend Repo)
- [ ] Configure `firebase.json` in the POS backend repo to deploy under its own codebase (`"codebase": "default"` or `"pos-app"`), **separate** from `"admin-panel"`.
- [ ] Verify deploy scripts never pass `--force` when targeting shared Firebase project `pos-development-7fa10`.
- [ ] Redeploy and test the missing callable/HTTP functions from the POS backend repo:
  - [ ] `requestTwoFactorSms`
  - [ ] `verifyTwoFactorSms`
  - [ ] `commitAtomicCheckout`
  - [ ] `reviewAtomicCheckout`
- [ ] Verify Phone OTP sign-in end-to-end on a physical device (`"Could not send a code"` resolved) and confirm Play Integrity / SHA-1 / SHA-256 fingerprints in Firebase Console.

### 2. Auth, Gmail Sign-In & Workspace Discovery (`GET /client/me`)
- [ ] On every sign-in (Google/Gmail, Email/Password, or Phone OTP), call `GET /client/me` with `Authorization: Bearer <firebaseIdToken>` **before** checking local cache or running new-business onboarding.
- [ ] Only trigger new-business creation if `GET /client/me` returns **zero** active businesses **and** confirm whether the user has an `ARCHIVED` or `SUSPENDED` business so the app shows a clear locked/archived message instead of silently creating duplicate businesses.
- [ ] If both Phone OTP and Google/Gmail login are offered on the same user account, link credentials with Firebase `linkWithCredential` so both login methods resolve to the same `uid` (`ownerUserId`).
- [ ] Ensure Firestore writes for new businesses conform to [`firestore.rules`](./firestore.rules) (`FieldValue.serverTimestamp()` for `createdAt` / `updatedAt` — never ISO strings).

### 3. Real-Time Sync (`<= 5s` Live Updates & Restart Persistence)
- [ ] Call `GET /client/entitlements?businessId=<id>&appVersion=<semver>&deviceId=<deviceId>&manufacturer=<...>&model=<...>&androidVersion=<...>&androidSdkInt=<...>&appVersionCode=<...>` on cold start, login, workspace switch, and `onResume`.
- [ ] Include `reportPolicySchema=1` on `GET /client/entitlements` and `reportPolicySchema: 1` on `POST /client/ticket` in the next Android release to enforce granular `pos.reports.*` tree controls.
- [ ] Attach Firestore `addSnapshotListener` streams immediately upon opening a business:
  - [ ] `businesses/{businessId}` (watch `displayName`, `name`, `status`, `trash`, `accessOverrides`, `forceReauthAt`, `subscriptionStatus`, `subscriptionExpiresAtMs`, `updatedAt`, `updatedAtMs`)
  - [ ] `subscriptions/{businessId}` (watch `planId`, `planName`, `planVersion`, `expiresAt`, `trialEndsAt`, `updatedAt`)
  - [ ] `businesses/{businessId}/members/{uid}` (watch `status`, `role`, `permissions`, `permissionsCustomized`, `assignedOutletIds`)
  - [ ] `businesses/{businessId}/devices/{deviceId}` (watch `status`)
  - [ ] `platformConfig/clientPolicy` (watch `maintenanceMode`, `forceUpdate`, `minSupportedAppVersion`, `updatedAt`)
- [ ] Handle FCM background/foreground pushes in `FirebaseMessagingService.onMessageReceived`:
  - [ ] When `data["kind"] == "markos_sync"` or `"markos_rollout"`, trigger immediate `GET /client/entitlements` + local state refresh + `POST /client/ack` (even while user stays idle on a screen).
- [ ] Persist refreshed entitlements, plan badge (`Free Trial` vs `planName`), and `displayName` atomically to local encrypted storage / Room so changes survive app restart offline.

### 4. Capability Gating, Report Controls & Plan State Enforcement
- [ ] Implement exact capability resolution so explicit `false` restrictions override `"pos.*": true`:
  ```kotlin
  fun hasCapability(caps: Map<String, Boolean>, key: String): Boolean {
      caps[key]?.let { return it }
      return caps["pos.*"] == true
  }
  ```
- [ ] Gate every operational module in navigation & UI from `plan.capabilities` (which already merges per-business `accessOverrides` over plan defaults):
  - [ ] `pos.billing` — Billing, Checkout & Invoices
  - [ ] `pos.inventory` — Inventory, Stock & Raw Materials
  - [ ] `pos.offline` — Offline Mode & Local Queuing
  - [ ] `pos.multiOutlet` — Multi-Outlet Switcher & Outlet Management
  - [ ] `pos.reports` & `pos.reports.*` (`overview`, `sales_customers`, `finance_accounting`, `inventory_purchases`, `business_operations` and child reports) — Hide/block disabled report sections immediately
  - [ ] `pos.loyalty` / `pos.apiAccess` — Conditional modules
- [ ] Enforce numeric plan limits (`plan.limits.businessLimit`, `deviceLimit`, `userLimit`) in local checks.
- [ ] Enforce `enforcement.accessMode` (`FULL`, `EXPIRING_WARNING`, `READ_ONLY`, `BLOCKED`):
  - [ ] `FULL` (`TRIAL` / `PAID`): Full read & write access.
  - [ ] `EXPIRING_WARNING` (`EXPIRING`): Allow writes + display renewal banner with `enforcement.daysUntilExpiry`.
  - [ ] `READ_ONLY` (`FROZEN` / expired / future-scheduled): Block new invoices/edits (`canWrite = false`); allow viewing history & uploading pre-expiry queued records.
  - [ ] `BLOCKED` (`SUSPENDED`, `ARCHIVED`, `deviceRevoked`, `maintenanceMode`, or `forceUpdate && updateRequired`): Lock operational POS workspace immediately and display `enforcement.blockReason`.
- [ ] On `404 Business not found` (business permanently deleted via **Delete permanently**): clear cached workspace & offline ticket and route to workspace picker / login.

### 5. Offline ES256 Entitlement Tickets (`GET /pos/jwks`, `POST /client/ticket`)
- [ ] Fetch and cache ECDSA P-256 (`ES256`) public keys from `GET /pos/jwks`.
- [ ] Refresh signed JWT offline tickets via `POST /client/ticket` (`{ businessId, deviceId, appVersion, reportPolicySchema: 1 }`) whenever online entitlements sync.
- [ ] Verify ES256 JWT signature (`kid`), `sub` (`uid`), `deviceId`, `expiresAt`, `mustSyncBefore`, and `ClockDefense` (rollback detection) before allowing offline access (`<= 72h` offline cap).
- [ ] Enforce `FROZEN` read-only transition automatically if local verified time passes ticket `freezeAt` / `expiresAt` while offline.

### 6. Device Registration, Live Status & Remote Support (`POST /client/ack`, `GET/POST /client/support`)
- [ ] Generate and persist a stable per-install `deviceId` (never generic/hardcoded defaults like `"android-unknown"`).
- [ ] Send real device hardware fields (`manufacturer`, `model`, `androidVersion`, `androidSdkInt`, `appVersion`, `appVersionCode`) on `GET /client/entitlements`, `POST /client/ticket`, `POST /client/ack`, and `POST /client/notifications/register`.
- [ ] Call `POST /client/ack` immediately after applying entitlements/policy (`acknowledgedPlanId`, `acknowledgedPlanVersion`, `acknowledgedPolicyVersion`, `acknowledgedState`, `acknowledgedBusinessStatus`) so Admin Panel **Connected Devices** shows **Online · Active now** and **Policy synced**.
- [ ] Poll/react on `GET /client/support?businessId=...&deviceId=...` and report execution via `POST /client/support` (`CHECK_CONNECTION`, `REFRESH_ACCESS`, `REGISTER_PUSH`, plus structured `diagnostic` checks `network`, `auth`, `entitlements`, `ticket`, `ack`, `notifications`, `push`, `sync`).
- [ ] Handle `deviceRevoked == true` or `403` (`This device has been revoked`): clear offline ticket, sign out locally, and require re-authentication on an active slot.

### 7. App Policy, Targeted Rollouts & Silent Config (`appPolicy`)
- [ ] Enforce `appPolicy.maintenanceMode` full-screen maintenance lock using `appPolicy.maintenanceMessage`.
- [ ] Enforce `appPolicy.updateMode` (`SILENT_CONFIG`, `OPTIONAL`, `FORCE`), `minSupportedAppVersion`, `latestAppVersion`, `forceUpdate`, `downloadUrl`, and `releaseNotes`:
  - [ ] `FORCE` (or `enforcement.updateRequired && appPolicy.forceUpdate`): block billing and show non-dismissible update prompt linking to `appPolicy.downloadUrl` / Play Store.
  - [ ] `OPTIONAL`: show dismissible update banner when `BuildConfig.VERSION_NAME < appPolicy.latestAppVersion`.
  - [ ] `SILENT_CONFIG`: apply `appPolicy.remoteFlags` silently (e.g., UI feature flags, festive/promo banners, pre-bundled `<activity-alias>` launcher icon switches) with no update dialog.

### 8. Broadcast Notifications & Error Telemetry
- [ ] Register FCM token on sign-in and `onNewToken` via `POST /client/notifications/register` (`{ businessId, deviceId, token, ...deviceMetadata }`). Also verify `markos_sync` and `markos_rollout` recipient `uid` matches the active Firebase user before reacting.
- [ ] Poll `GET /client/notifications?businessId=...&deviceId=...` on launch/resume and on `markos_sync` / broadcast push wakeup.
- [ ] Render urgent/image notices cleanly using `showAsPopup`, `displaySeconds` (`1-300s`), `priority`, and `imageUrl`, and call `POST /client/notifications/{id}/dismiss` when dismissed/timed out (queuing retries if offline).
- [ ] Forward uncaught crashes and sync/API failures via `POST /client/errors` (`businessId`, `deviceId`, `model`, `androidVersion`, `appVersion`, `appVersionCode`, `severity`, `code`, `screen`, `message`, `stackTrace`, `eventId`) so they appear in **Operations -> Errors**.

### 9. Staff Invitations, Granular RBAC & Forced Session Sign-Out
- [ ] Route staff invitation acceptance through `POST /client/invitations/{id}/accept` and owner-initiated staff restoration through `POST /client/businesses/{businessId}/members/{uid}/restore` (so plan seat limits are enforced transactionally).
- [ ] Enforce `enforcement.forceReauthAt`: if `forceReauthAt` is newer than local sign-in timestamp, or `getIdToken(true)` returns `auth/id-token-revoked` / user disabled (`401`/`403`), clear offline ticket and force fresh sign-in immediately.
- [ ] Combine server `plan.capabilities` with member custom `permissions` / `assignedOutletIds` and revoke local access immediately when `members/{uid}.status == "REVOKED"`.
