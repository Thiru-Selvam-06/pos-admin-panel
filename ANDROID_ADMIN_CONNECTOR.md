# MarkOS Android User App ↔ Admin Panel Integration Contract

**Firebase Project:** `pos-development-7fa10`  
**Admin Console:** `https://pos-development-7fa10.web.app`  
**Cloud Functions Base URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`

This document is the single source of truth for connecting the **Android POS user app** to the **MarkOS Admin Panel** so the user app:
1. Understands every monitoring and control function available to admins,
2. Receives real-time updates whenever an admin assigns/changes a plan, extends expiry, suspends/resumes a business or subscription, or disables an account,
3. Enforces limits, capabilities, and offline entitlement tickets locally, and
4. Sends acknowledgments (`POST /client/ack`) back to the Admin Panel so administrators can confirm the user device received and applied their action.

---

## 1. What the Admin Panel Monitors & Controls in Your App

| Admin Panel Action | Backend Effect (Firestore / Auth) | Required Android App Reaction |
|---|---|---|
| **Create / Edit Plan Preset** | Writes `plans/{planId}` (versioned capabilities, device/user/business limits, `PUBLIC` or `EXCLUSIVE`) | Re-fetch `/client/entitlements` on version bump or `planId` change to pick up new capabilities & limits. |
| **Assign Subscription / Change Plan** | Writes `subscriptions/{businessId}` (`planId`, `planName`, `planVersion`, `startsAt`, `expiresAt`, optional `trialEndsAt`) | Real-time Firestore listener on `subscriptions/{businessId}` triggers `GET /client/entitlements` + ticket refresh + `POST /client/ack`. |
| **Trial → Paid / Trial with Plan** | Moves unassigned business (`isUnassignedTrial = true`, `planTier = "FREE"`) to named plan (`planName`) | Update top plan badge in Android settings/header from **Free Trial** to `planName` (`TRIAL` / `PAID`). |
| **Rollout Plan Version** | Updates `subscriptions/{businessId}.planVersion` across active customers | Detect `planVersion` mismatch vs cached ticket → refresh `/client/entitlements` & `POST /client/ack`. |
| **Suspend / Resume Subscription** | Updates `subscriptions/{businessId}.expiresAt` (`FROZEN` or extended `PAID`) | If `FROZEN`: switch app to **Read-Only** (block new sales/inventory edits; allow upload of queued pre-expiry records). On resume: restore full billing. |
| **Extend / Renew Subscription** | Extends `subscriptions/{businessId}.expiresAt` (note: `EXPIRING` warning triggers only within the last **3 days** before expiry, so 7-day weekly plans stay `PAID` on days 1–4) | Refresh entitlement + ticket and clear expiry warning banner. |
| **Per-Business Access Override** | Writes `businesses/{businessId}.accessOverrides` (`capabilities`, `limits`) merged over plan defaults by `/client/entitlements` & `/client/ticket` | Refresh `/client/entitlements` when `businesses/{businessId}` updates so extended or restricted capabilities take effect immediately. |
| **User-Wide Broadcast Notification** | Publishes or schedules an Android push for an `ALL`, `TRIAL`, or `PAID` audience | Register the current workspace for push and fetch active notices through `GET /client/notifications?businessId=...`. |
| **Block / Suspend / Archive / Terminate Business** | `Suspend` sets `status = "SUSPENDED"` (keeps all data); `Archive` sets `status = "ARCHIVED"`; `Remove & Terminate` permanently deletes business, subscription, devices, members, and POS account (`404`) | If `SUSPENDED` / `ARCHIVED`: immediately lock POS workspace (`accessMode = BLOCKED`). If `404 Business not found`: wipe cached business state and route user to login/onboarding. |
| **Disable / Re-enable / Reset Account** | Sets `accounts/{accountId}.status = "DISABLED"` / `"ACTIVE"` and revokes/disables Firebase Auth user (`disabled: true`) or issues password reset link | Force token refresh or `/client/entitlements` returns `403`; sign the user out cleanly and show "Account disabled by administrator". |
| **Team Member Access & Device Revocation** | Sets `businesses/{businessId}/members/{uid}.status = "REVOKED"` or `devices/{deviceId}.status = "REVOKED"` | If `deviceRevoked = true` or `/client/ack` returns `403`, wipe local session/offline ticket and require fresh sign-in on an authorized device. |
| **Force Session Sign-Out** | Sets `businesses/{businessId}.forceReauthAt` and revokes Firebase refresh tokens for all active members/owners | If `forceReauthAt` is newer than local login timestamp or token check returns `403 auth/id-token-revoked`, sign out and prompt fresh authentication. |
| **Client App Policy & Maintenance Gate** | Writes `platformConfig/clientPolicy` (`minSupportedAppVersion`, `latestAppVersion`, `forceUpdate`, `maintenanceMode`, `maintenanceMessage`) | Pass `appVersion` & `deviceId` to `GET /client/entitlements`; if `maintenanceMode` or `updateRequired && forceUpdate` (`accessMode = BLOCKED`), block POS usage and show update/maintenance dialog. |
| **Transfer Business Ownership** | Updates `businesses/{businessId}.ownerEmail` / clears old `ownerUid` | Check `businesses/{businessId}/members/{uid}` + `ownerUserId`; revoked users immediately lose access. |
| **Issue Offline Ticket** | Generates signed `ES256` JWT (max `72h` offline) with `kid`, `capabilities`, `limits`, `freezeAt`, `nonce` | Verify signature locally using `TicketVerifier.fromJwks(...)` from `/pos/jwks` and store encrypted in `TicketStorage`. |

---

## 2. Live API Endpoints for the Android App

All `/client/*` endpoints authenticate **regular signed-in Firebase Auth POS users** (`Authorization: Bearer <firebaseIdToken>`) and check token revocation (`checkRevoked = true`) plus active business membership/ownership.

### A. `GET /pos/jwks` *(Public, Cacheable)*
Returns the ECDSA P-256 (`ES256`) public verification keyset for `TicketVerifier.fromJwks(...)`.
```json
{
  "success": true,
  "keys": {
    "2026-12-v1": {
      "kty": "EC",
      "crv": "P-256",
      "x": "...",
      "y": "...",
      "kid": "2026-12-v1",
      "alg": "ES256",
      "use": "sig"
    }
  },
  "jwks": [ ... ]
}
```

### B. `GET /client/me` *(Auth Required)*
Returns the user's UID, email, and every non-trash business they own or actively belong to along with `ownerUserId`, authoritative `role`, `memberStatus`, `outletScope`, `assignedOutletIds`, `permissions`, `permissionsCustomized`, `memberUpdatedAt`, status, and plan summary.

### C. `GET /client/entitlements?businessId=<businessId>&appVersion=<semver>&deviceId=<deviceId>` *(Auth Required — Main Boot & Sync Endpoint)*
Call on app launch, foreground resume, login, and whenever a Firestore snapshot fires. Optional `appVersion` and `deviceId` enable remote force-update checks and per-device revocation enforcement.

Response `data`:
- `business`: `{ id, name, displayName, phone, ownerUserId, status, planTier, forceReauthAt, forceReauthAtMs, updatedAt }`
- `membership`: `{ uid, role, status, displayName, outletScope, assignedOutletIds, permissions, permissionsCustomized, updatedAt }`
- `subscription`: `{ businessId, planId, planName, planVersion, status, isUnassignedTrial, startsAt, expiresAt, trialEndsAt, updatedAt }`
- `plan`: `{ planId, name, currentVersion, visibility, capabilities, limits, hasCustomOverrides, requiresReportPolicy, reportPolicyCompatible }`
  > **Important:** `plan.capabilities` & `plan.limits` already include per-business admin overrides (`accessOverrides`) merged on top of the assigned plan defaults. Always gate features like billing, reports, multi-outlet, or offline mode from `plan.capabilities`!
- `enforcement`: `{ accessMode: "FULL" | "EXPIRING_WARNING" | "READ_ONLY" | "BLOCKED", canRead, canWrite, blockReason, daysUntilExpiry, updateRequired, deviceRevoked, forceReauthAt, forceReauthAtMs }`
- `appPolicy`: `{ minSupportedAppVersion, minVersionCode, latestAppVersion, forceUpdate, updateRequired, updateUrl, downloadUrl, maintenanceMode, maintenanceMessage, updateMode, rolloutId, releaseNotes, remoteFlags }`
- `policyVersion`: Top-level 16-char policy hash matching `ticket.policyVersion` (present even when `ticket` is `null` if blocked).
- `ticket`: `{ ticket, policyVersion, requiresReportPolicy, expiresAt, mustSyncBefore, businessId, planId, planVersion, state, capabilities, limits }`

### D. `POST /client/ticket` *(Auth Required)*
Body: `{ "businessId": "<businessId>" }`  
Refreshes and returns a signed `ES256` offline entitlement JWT (`validUntil <= min(sub.expiresAt, now + 72h)`).

### E. `POST /client/ack` *(Auth Required — Admin Order Acknowledgment)*
Body:
```json
{
  "businessId": "biz_2afad86e91d64b72",
  "deviceId": "android-pixel7-01",
  "appVersion": "1.4.0",
  "acknowledgedPlanId": "MONTHLY",
  "acknowledgedPlanVersion": 1,
  "acknowledgedState": "PAID",
  "acknowledgedBusinessStatus": "ACTIVE"
}
```
Writes `businesses/{businessId}.lastClientSync` and registers/updates `businesses/{businessId}/devices/{deviceId}` (`status = 'ACTIVE'`, `lastSyncAt`, `appVersion`). If an admin revoked that `deviceId`, `/client/ack` returns `403`.

### F. `GET /client/notifications?businessId=<businessId>` *(Auth Required)*
Returns active broadcast notifications where `status != 'CANCELLED'`, `scheduledFor <= now`, not yet expired (`expiresAt`), matching the business subscription audience (`ALL`, `TRIAL`, or `PAID`), and not dismissed by this user (`users/{uid}/dismissedNotifications`).
Response `data`: `{ notifications: [{ id, kind, title, message, imageUrl, priority, targetAudience, sendMode, scheduledFor, expiresAt, displaySeconds, showAsPopup, createdAt }] }`. Both reminders and alerts use Android notifications when permission is granted. Urgent notices and notices with images use expanded notifications when MarkOS is in the background and centered cards while it is open. MarkOS can show a compact in-app fallback for text when Android notifications are unavailable.

MarkOS registers for Firebase Cloud Messaging through `POST /client/notifications/register` (`{ businessId, deviceId, token?, fcmToken?, model?, androidVersion?, appVersion?, manufacturer?, androidSdkInt?, appVersionCode? }`) after a user opens an authorized workspace (sending device metadata even before FCM auto-init provides a push token is accepted and updates the device record). Immediate and scheduled jobs send a broadcast ID to eligible devices. MarkOS fetches the message with the current user's Firebase token before displaying it. Live delivery requires the broadcast Functions and scheduler in the same Firebase project as the app.

**Businesses → Connected devices** shows recent contact from successful requests. Expand a row to see the latest recorded time for each endpoint. MarkOS sends model and Android version during notification refresh. Legacy devices may only have a sync acknowledgment.

### Report access and staff changes

- Configure defaults in **Plans → Android report access**, then override a business in **Business details → Custom access**. Restrictions on a parent apply to all its descendants. Android combines the resolved grants with the signed-in member's permissions and outlet access.
- Android sends `reportPolicySchema=1` for entitlements and tickets. The API includes resolved `pos.reports.*` capabilities and a signed `reportPolicy.v1.<version>` capability. Android refreshes the policy with its entitlement ticket and reports the applied version in `POST /client/ack`. Business Details shows the acknowledged version per device. While disconnected, a device may use its existing signed access up to the ticket's expiry.
- The API marks online access as blocked and declines offline ticket requests from older builds when a business has explicit report-component settings. Use **Client app policy** to set the general supported version. Roll out the compatible Android build before applying component restrictions.
- Invitation acceptance and owner-initiated restoration use the client API so seat limits can be checked in the same transaction as membership changes. Release the API and compatible Android build before switching Firestore rules to require these paths.
The signed-in Android workspace checks on resume and every 15 seconds in the foreground. Images (HTTPS URLs or inline image data) and urgent notices open in a centered dialog. New info and warning text notices appear as top banners. Previously published notices retain their explicit popup setting.

`displaySeconds` sets the expanded notification timeout (1–300 seconds, default 10). In the foreground, the timer starts when the image loads or finishes its loading window. The optional `expiresAt` is an absolute delivery cutoff. Closing or timing out an in-app card queues a per-user dismissal for retry after connection loss.

### G. `POST /client/notifications/{notificationId}/dismiss` *(Auth Required)*
Marks `notificationId` dismissed for the authenticated Firebase Auth user so the popup does not appear again on subsequent syncs.

### H. `POST /client/errors`, `POST /client/errors/screenshot-upload-url` & `POST /client/errors/screenshot` *(Auth Required — POS Crash & Support Telemetry)*
Body for `POST /client/errors`:
```json
{
  "businessId": "biz_2afad86e91d64b72",
  "deviceId": "android-pixel7-01",
  "clientEventId": "uuid-v4",
  "appVersion": "1.4.0",
  "appVersionCode": 10400,
  "model": "Pixel 7",
  "manufacturer": "Google",
  "androidVersion": "14",
  "androidSdkInt": 34,
  "occurredAtMs": 1797168000000,
  "severity": "ERROR",
  "code": "SYNC_TIMEOUT",
  "module": "BILLING",
  "screen": "BillingActivity",
  "message": "Failed to upload queued invoice batch",
  "diagnosticsJson": "{\"databaseSchemaVersion\":28,\"appVersion\":\"1.4.0\"}",
  "screenshotKey": "errorScreenshots/biz_2afad86e91d64b72/uuid.png",
  "screenshotUrl": "https://...",
  "stackTrace": "..."
}
```
- **Screenshot upload (optional before `/client/errors`):**
  - `POST /client/errors/screenshot-upload-url` (`{ businessId, deviceId?, contentType, filename?, sizeBytes? }`) returns `{ uploadUrl?, screenshotUrl?, screenshotKey, method, contentType, directUploadEndpoint }`.
  - `POST /client/errors/screenshot` (`{ businessId, deviceId?, contentType, filename?, dataBase64 }` up to 5 MB image) uploads via Admin Storage and returns `{ screenshotKey, screenshotUrl, screenshotFilename, screenshotSizeBytes, contentType }`.
- Returns `{ id, errorId, ... }` on creation (HTTP `201`) or `{ duplicate: true, id, errorId }` (HTTP `200`) when retried with the same `(businessId, deviceId, clientEventId)`.
- Stores POS app/sync/crash/support diagnostics directly in the Admin Panel (**Operations / Business Details -> Business Error & Crash Logs** and **Activity -> Business Errors**).

---

## 3. Real-Time Firestore Listeners (Instant Admin Reflection)

Attach these three Firestore `addSnapshotListener` streams as soon as the user opens a business (`firestore.rules` permits read-only access for active owners/members and blocks client tampering):

1. `businesses/{businessId}`
   - Watch `status` (`ACTIVE` / `SUSPENDED` / `ARCHIVED`), `accessOverrides`, and `forceReauthAt`. Also handles deletion (termination).
2. `businesses/{businessId}/members/{currentUserUid}`
   - Watch `status` (`ACTIVE` vs `REVOKED`) and `role` / permissions.
3. `businesses/{businessId}/devices/{deviceId}`
   - Watch `status` (`ACTIVE` vs `REVOKED`). If `REVOKED`, immediately clear offline ticket & prompt fresh login.
4. `subscriptions/{businessId}`
   - Watch `planId`, `planName`, `planVersion`, `expiresAt`, `trialEndsAt`, `updatedAt`.
   - **Note:** If this document does not exist yet, the business is in default **Free Trial (`isUnassignedTrial = true`)**. As soon as an admin assigns a plan in the Admin Panel, this document is created and your listener fires immediately.
5. `platformConfig/clientPolicy` *(Signed-In Read-Only)*
   - Watch `maintenanceMode`, `forceUpdate`, `minSupportedAppVersion`, `maintenanceMessage`, and `updatedAt`. When `updatedAt` changes, re-fetch `GET /client/entitlements` (the server resolves targeted `SILENT_CONFIG`, `OPTIONAL`, and `FORCE` rollout rules per business/subscription tier/device).
6. **Silent Rollout Push (`kind: "markos_rollout"`):**
   - FCM data payload `{ kind: "markos_rollout", rolloutId, versionName, mode, downloadUrl?, remoteFlags? }` wakes up the app silently to re-fetch `GET /client/entitlements` and apply `appPolicy.remoteFlags` (UI/icon switches) or update prompts immediately.
7. *(Optional)* `plans/{planId}` for `PUBLIC` plan metadata (for `EXCLUSIVE` plans, always read capabilities/limits from `GET /client/entitlements`).

---

## 4. Recommended Android Lifecycle Flow

1. **On Sign-In / App Start:**
   - Ensure JWKS is cached from `GET /pos/jwks`.
   - Call `GET /client/me` **before** running new-business onboarding so existing owned businesses, staff memberships, and Admin-created unclaimed businesses matching the verified Google/Gmail address are discovered (including `ARCHIVED` workspaces so the UI can warn/guide recovery instead of silently creating duplicates). If a user switches between Phone OTP and Google Sign-In, Firebase creates separate UIDs unless providers are linked with `linkWithCredential` or transferred in Admin Panel.
   - Call `GET /client/entitlements?businessId=...&appVersion=<semver>&deviceId=<deviceId>`.
   - Verify the returned JWT with `TicketVerifier` + `ClockDefense`, save to `TicketStorage`, apply `AdminPanelConnector.evaluateAccess(snapshot)` to UI/gates, and call `POST /client/ack` (registers hardware device & turns the Admin Panel connection indicator green **CONNECTED**).
   - Fetch `GET /client/notifications?businessId=...` and display the notice using its priority and image. Call `POST /client/notifications/{id}/dismiss` when the in-app card closes.
2. **While Online (< 5 Second Real-Time Sync & Crash Telemetry):**
   - Keep Firestore snapshot listeners attached on `businesses/{businessId}`, `businesses/{businessId}/members/{uid}`, `businesses/{businessId}/devices/{deviceId}`, `subscriptions/{businessId}`, and `platformConfig/clientPolicy`.
   - Whenever any snapshot changes (`name`, `displayName`, `status`, `accessOverrides`, `forceReauthAt`, `planId`, `planVersion`, `expiresAt`, `updatedAt`, `updatedAtMs`) OR an FCM data message with `kind == "markos_sync"` / `"markos_rollout"` arrives, immediately (no 45s wait; 0–1s max):
     1. Re-fetch `GET /client/entitlements?businessId=...&appVersion=...&deviceId=...&manufacturer=...&model=...&androidVersion=...&androidSdkInt=...&appVersionCode=...` (on app launch/foreground resume too!).
     2. Refresh local UI visibility, capability gates, billing lock, business display name, and plan badge in memory & local store.
     3. Save the new ES256 offline ticket to `TicketStorage`.
     4. Send `POST /client/ack` with device hardware metadata so Admin Panel shows **Online · Active now**.
   - **Important Capability Rule:** Evaluate explicit `false` restrictions BEFORE `pos.*` wildcard fallback:
     `if (capabilities[key] == false) return false; if (capabilities[key] == true) return true; return capabilities["pos.*"] == true;`
   - Report fatal crashes or sync exceptions to `POST /client/errors` so admins can inspect them in **Operations -> Errors**.
3. **While Offline (Up to 72 Hours):**
   - Load cached ticket from `TicketStorage`, verify signature + `mustSyncBefore` + `ClockDefense`, and enforce `StateEnforcer`:
     - `TRIAL` / `PAID` → Full POS writes
     - `EXPIRING` → Allow writes + show renewal countdown banner
     - `FROZEN` → Read-only (block new invoices/edits; permit queued upload once back online)
     - `mustSyncBefore` exceeded or `ClockRollback` detected → Require online re-sync via `GET /client/entitlements`.
4. **If Account Disabled / Device Revoked / Force Logout (`401` / `403`):**
   - Force `FirebaseAuth.getInstance().currentUser?.getIdToken(true)`; if revoked/disabled or `/client/ack` returns `403`, clear `TicketStorage`, sign out locally, and route to login with administrator notice.

---

## 5. Android Developer Integration Checklist

- [ ] Pass **`appVersion`** & **`deviceId`** in `GET /client/entitlements`.
- [ ] Always call **`POST /client/ack`** right after applying entitlements so devices & sync status appear green in Admin Panel.
- [ ] Read feature gates from **`plan.capabilities`** (already includes per-business admin overrides `accessOverrides`).
- [ ] Enforce **`enforcement.deviceRevoked`**, **`enforcement.updateRequired` + `appPolicy.forceUpdate`**, **`appPolicy.updateMode`**, **`appPolicy.remoteFlags`**, **`appPolicy.maintenanceMode`**, and **`enforcement.forceReauthAt`**.
- [ ] Register for push, fetch announcements from **`GET /client/notifications`**, and dismiss in-app cards via **`POST /client/notifications/{id}/dismiss`**.
- [ ] Forward uncaught crashes / sync failures with **`POST /client/errors`**.

---

## 6. Endpoint Summary for Android Client Repo

- `GET /pos/jwks` — Public ECDSA P-256 (`ES256`) public keyset for verifying offline tickets locally (`TicketVerifier`).
- `GET /client/me` — Lists active businesses & subscription summary for signed-in user.
- `GET /client/entitlements` — Full business/plan/override capabilities, app policy enforcement, and signed offline ticket.
- `POST /client/ticket` — Refreshes ES256 offline entitlement JWT (`72h` max window).
- `POST /client/ack` — Acknowledges applied plan/status and registers/updates active device record.
- `POST /client/notifications/register`, `GET /client/notifications`, and `POST /client/notifications/{id}/dismiss` — Push registration, active announcements, and dismissal.
- `POST /client/errors` — Crash & sync error telemetry reporting.

---

## 7. Android Connector Prompt & Full Verification Checklist (All Admin Controls)

Copy and paste this prompt directly to the Android POS developer/agent to verify every Admin Panel control is mounted, connected, and updates live (< 5s / on next restart):

```text
Audit our Android MarkOS POS codebase against the MarkOS Admin Panel backend
(Base URL: https://asia-south1-pos-development-7fa10.cloudfunctions.net/api)
and verify every checkbox below. For any missing or broken connection, implement it
and report the file path + verification result for each item.

### A. Real-Time Sync (< 5 Seconds While Open & On App Restart)
- [ ] Call `GET /client/entitlements` immediately on cold app launch, login, workspace switch, and foreground `onResume`.
- [ ] Attach Firestore snapshot listeners (no artificial delay) on:
      1) `businesses/{businessId}` (watch `displayName`, `name`, `status`, `trash`, `accessOverrides`, `forceReauthAt`, `subscriptionStatus`, `subscriptionExpiresAtMs`, `updatedAt`, `updatedAtMs`)
      2) `subscriptions/{businessId}` (watch `planId`, `planVersion`, `expiresAt`, `trialEndsAt`, `updatedAt`)
      3) `businesses/{businessId}/members/{uid}` (watch `status`, `role`, `permissions`, `assignedOutletIds`)
      4) `businesses/{businessId}/devices/{deviceId}` (watch `status`)
      5) `platformConfig/clientPolicy` (watch `maintenanceMode`, `forceUpdate`, `minSupportedAppVersion`, `updatedAt`)
- [ ] In `FirebaseMessagingService.onMessageReceived`: when `data["kind"]` is `"markos_sync"` or `"markos_rollout"`, immediately trigger background entitlement refresh (`GET /client/entitlements` + update UI state + `POST /client/ack`) without blocking on a user tap.
- [ ] When `GET /client/entitlements` returns, replace local cached UI state (business name, subscription tier/dates, capability gates, report controls, limits) cleanly so switching Trial -> Monthly or turning off a section applies in <= 5s and persists across restart.

### B. Feature & Report Capability Gating (Owner & Staff)
- [ ] NEVER treat `"pos.*": true` as overriding an explicit `false` key. Implement helper:
      `hasCapability(key): if (caps[key] == false) return false; if (caps[key] == true) return true; return caps["pos.*"] == true;`
- [ ] Enforce core capability gates in UI & actions:
      - `pos.billing` -> Billing / Checkout / Invoicing
      - `pos.inventory` -> Inventory & Stock Management section
      - `pos.offline` -> Offline Mode & Local Queueing
      - `pos.multiOutlet` -> Multi-Outlet Switcher & Outlet Management
      - `pos.reports` and granular `pos.reports.*` (`overview`, `sales_customers`, `finance_accounting`, `inventory_purchases`, `business_operations` + sub-reports) -> Hide/disable turned-off report sections immediately
      - `pos.loyalty` / `pos.apiAccess` -> Conditional modules
- [ ] Enforce numeric limits from `plan.limits` (`businessLimit`, `deviceLimit`, `userLimit`) returned by `/client/entitlements` and offline ticket.
- [ ] On next major release, include `reportPolicySchema=1` on `GET /client/entitlements` and `reportPolicySchema: 1` in `POST /client/ticket`.

### C. Business & Account Controls (Old + New Admin Controls)
- [ ] **Sign-In Business Discovery (`GET /client/me`):** Always call `GET /client/me` (and check `/users/{uid}/businessMemberships` + `businesses where ownerUserId == uid`) BEFORE running new-business onboarding when signing in with Google/Gmail, so existing businesses load instead of creating duplicates (and link Phone/Google providers via `linkWithCredential` if both login methods are used).
- [ ] Read updated business name from `business.displayName` / `business.name` (from `/client/entitlements` & `businesses/{businessId}` listener + `users/{uid}/businessMemberships/{businessId}.businessDisplayName`).
- [ ] Business `SUSPENDED` / `ARCHIVED` / `Trash` (`enforcement.accessMode == "BLOCKED"` or `canRead == false`): lock POS workspace immediately and display `enforcement.blockReason`.
- [ ] Subscription states (`TRIAL`, `PAID`, `EXPIRING`, `FROZEN`):
      - `PAID` / `TRIAL` -> Full read/write
      - `EXPIRING` -> Allow writes + show renewal warning banner with `daysUntilExpiry`
      - `FROZEN` -> Read-only mode (`canRead = true`, `canWrite = false`, block new invoices/writes)
- [ ] Offline ES256 Tickets: Fetch `GET /pos/jwks`, refresh via `POST /client/ticket` with `{ businessId, deviceId, appVersion, reportPolicySchema: 1 }`, verify signature + `mustSyncBefore` + `deviceId` + `sub` locally, enforce up to 72h offline window with `ClockDefense`.
- [ ] Force Logout & Disabled Account: Watch `enforcement.forceReauthAt` and handle `401`/`403` by calling `currentUser.getIdToken(true)`; if revoked/disabled or `forceReauthAt` > local sign-in timestamp, clear offline ticket and sign out cleanly.
- [ ] Staff & Memberships: Handle `POST /client/invitations/{id}/accept`, outlet scoping (`assignedOutletIds`), custom permissions (`permissionsCustomized`), and `REVOKED` member removal.
- [ ] Owner Login / 2FA & Checkout Callables (if enabled in POS repo): ensure `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, `reviewAtomicCheckout` are deployed in the POS repo under its own Firebase codebase (`default` or `pos-app`, separate from `admin-panel`).

### D. Device Identity, Online Status & Remote Support
- [ ] Send real device hardware metadata on `GET /client/entitlements`, `POST /client/ticket`, `POST /client/ack`, and `POST /client/notifications/register`:
      `deviceId` (stable per install), `manufacturer` (`Build.MANUFACTURER`), `model` (`Build.MODEL`), `androidVersion` (`Build.VERSION.RELEASE`), `androidSdkInt` (`Build.VERSION.SDK_INT`), `appVersion` (`BuildConfig.VERSION_NAME`), `appVersionCode` (`BuildConfig.VERSION_CODE`).
- [ ] Call `POST /client/ack` right after applying entitlements so Operations -> Connected Devices shows live **Online · Active now** status & `Policy synced`.
- [ ] Handle `deviceRevoked` (`status == "REVOKED"` / 403): wipe local ticket and route user back to login.
- [ ] Poll / handle `GET /client/support` & `POST /client/support` when notified to execute remote admin support actions (`CHECK_CONNECTION`, `REFRESH_ACCESS`, `REGISTER_PUSH`).

### E. App Policy, Targeted Rollouts & Silent UI/Icon Flags
- [ ] Enforce `appPolicy.maintenanceMode` (`maintenanceMessage` full-screen gate).
- [ ] Handle `appPolicy.updateMode` (`SILENT_CONFIG`, `OPTIONAL`, `FORCE`), `appPolicy.minSupportedAppVersion`, `appPolicy.latestAppVersion`, `appPolicy.forceUpdate`, `appPolicy.downloadUrl`, `appPolicy.releaseNotes`:
      - `FORCE` or `updateRequired`: block billing until updated via `downloadUrl` / Play Store
      - `OPTIONAL`: show dismissible update banner
      - `SILENT_CONFIG`: apply `appPolicy.remoteFlags` silently (feature toggles, banners, pre-bundled `<activity-alias>` app icons) with no prompt.

### F. Broadcast Popups, Push Notifications & Error Telemetry
- [ ] Register FCM token via `POST /client/notifications/register` after login and on `onNewToken`.
- [ ] Fetch active announcements via `GET /client/notifications?businessId=...&deviceId=...`, render priority + optional `imageUrl`, and call `POST /client/notifications/{id}/dismiss` on close.
- [ ] Forward uncaught crashes and sync/API errors to `POST /client/errors` (include `businessId`, `deviceId`, `model`, `androidVersion`, `appVersion`, `appVersionCode`, `severity`, `code`, `screen`, `message`, `stackTrace`, `eventId`).
```
