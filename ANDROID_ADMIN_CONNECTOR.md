# MarkOS Android User App ↔ Admin Panel Integration Contract

**Firebase Project:** `pos-development-7fa10`  
**Admin Console:** `https://pos-development-7fa10.web.app`  
**Cloud Functions Base URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`  
**Ready-to-Use Kotlin Helper:** [AdminPanelConnector.kt](apps/android-kit/src/main/kotlin/com/example/androidkit/sync/AdminPanelConnector.kt)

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
| **User-Wide Broadcast Notification** | Writes `userBroadcastNotifications/{id}` (immediate or scheduled delivery for `ALL` / `TRIAL` / `PAID` audiences) | Poll `GET /client/notifications?businessId=...` or watch `userBroadcastNotifications`; show popup when `showAsPopup = true` and call `POST /client/notifications/{id}/dismiss` when user dismisses it. |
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
Returns the user's UID, email, and every business they own or actively belong to along with current status and plan name.

### C. `GET /client/entitlements?businessId=<businessId>&appVersion=<semver>&deviceId=<deviceId>` *(Auth Required — Main Boot & Sync Endpoint)*
Call on app launch, foreground resume, login, and whenever a Firestore snapshot fires. Optional `appVersion` and `deviceId` enable remote force-update checks and per-device revocation enforcement.

Response `data`:
- `business`: `{ id, name, displayName, phone, status, planTier, updatedAt }`
- `membership`: `{ uid, role, status }`
- `subscription`: `{ businessId, planId, planName, planVersion, status, isUnassignedTrial, startsAt, expiresAt, trialEndsAt, updatedAt }`
- `plan`: `{ planId, name, currentVersion, visibility, capabilities, limits, hasCustomOverrides }`
  > **Important:** `plan.capabilities` & `plan.limits` already include per-business admin overrides (`accessOverrides`) merged on top of the assigned plan defaults. Always gate features like billing, reports, multi-outlet, or offline mode from `plan.capabilities`!
- `enforcement`: `{ accessMode: "FULL" | "EXPIRING_WARNING" | "READ_ONLY" | "BLOCKED", canRead, canWrite, blockReason, daysUntilExpiry, updateRequired, deviceRevoked, forceReauthAt }`
- `appPolicy`: `{ minSupportedAppVersion, latestAppVersion, forceUpdate, maintenanceMode, maintenanceMessage }`
- `ticket`: `{ ticket, expiresAt, mustSyncBefore, businessId, planId, planVersion, state, capabilities, limits }`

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

### F. `GET /client/notifications?businessId=<businessId>` *(Auth Required — Active User Popups)*
Returns active broadcast notifications where `status != 'CANCELLED'`, `scheduledFor <= now`, not yet expired (`expiresAt`), matching the business subscription audience (`ALL`, `TRIAL`, or `PAID`), and not dismissed by this user (`users/{uid}/dismissedNotifications`).
Response `data`: `{ notifications: [{ id, title, message, imageUrl, priority, targetAudience, sendMode, scheduledFor, expiresAt, showAsPopup, createdAt }] }`
> Note: `imageUrl` (optional) may be an `https://` URL or a compressed `data:image/*` base64 URI ready to render inside the POS app's full-screen popup viewer.

### G. `POST /client/notifications/{notificationId}/dismiss` *(Auth Required)*
Marks `notificationId` dismissed for the authenticated Firebase Auth user so the popup does not appear again on subsequent syncs.

### H. `POST /client/errors` *(Auth Required — POS Crash & Sync Telemetry)*
Body:
```json
{
  "businessId": "biz_2afad86e91d64b72",
  "deviceId": "android-pixel7-01",
  "appVersion": "1.4.0",
  "severity": "ERROR",
  "code": "SYNC_TIMEOUT",
  "screen": "BillingActivity",
  "message": "Failed to upload queued invoice batch",
  "stackTrace": "..."
}
```
Stores POS app/sync/crash diagnostics directly in the Admin Panel (**Business Details -> Business Error & Crash Logs** and **Activity -> Business Errors**) so admins can triage issues per business.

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
   - Watch `maintenanceMode`, `forceUpdate`, `minSupportedAppVersion`, `maintenanceMessage`.
6. *(Optional)* `plans/{planId}` for `PUBLIC` plan metadata (for `EXCLUSIVE` plans, always read capabilities/limits from `GET /client/entitlements`).

---

## 4. Recommended Android Lifecycle Flow

1. **On Sign-In / App Start:**
   - Ensure JWKS is cached from `GET /pos/jwks`.
   - Call `GET /client/me` (or read `/users/{uid}/businessMemberships`) to resolve `businessId`.
   - Call `GET /client/entitlements?businessId=...&appVersion=<semver>&deviceId=<deviceId>`.
   - Verify the returned JWT with `TicketVerifier` + `ClockDefense`, save to `TicketStorage`, apply `AdminPanelConnector.evaluateAccess(snapshot)` to UI/gates, and call `POST /client/ack` (registers hardware device & turns the Admin Panel connection indicator green **CONNECTED**).
   - Fetch `GET /client/notifications?businessId=...` and show any `showAsPopup = true` announcements (display `imageUrl` if set), then call `POST /client/notifications/{id}/dismiss` on user dismiss.
2. **While Online (Real-Time Monitoring & Crash Telemetry):**
   - Keep Firestore snapshot listeners attached on `businesses/{businessId}`, `businesses/{businessId}/members/{uid}`, `businesses/{businessId}/devices/{deviceId}`, `subscriptions/{businessId}`, and `platformConfig/clientPolicy`.
   - Whenever any snapshot changes (`status`, `accessOverrides`, `forceReauthAt`, `planId`, `planVersion`, `expiresAt`, `updatedAt`), wait `AdminPanelConnector.recommendedJitterDelayMs()` on background triggers (immediate on direct user actions), then:
     1. Re-fetch `GET /client/entitlements?businessId=...&appVersion=...&deviceId=...`
     2. Refresh local UI banner / billing lock / plan badge
     3. Save new offline ticket to `TicketStorage`
     4. Send `POST /client/ack` so the Admin Panel confirms acknowledgment.
   - Report fatal crashes or sync exceptions to `POST /client/errors` so admins can inspect them in **Business Error & Crash Logs**.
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

- [ ] Pass **`appVersion`** & **`deviceId`** in `AdminPanelConnector.fetchEntitlementsJson(idToken, businessId, appVersion, deviceId)`.
- [ ] Always call **`acknowledgeAdminState(...)` (`POST /client/ack`)** right after applying entitlements so devices & sync status appear green in Admin Panel.
- [ ] Read feature gates from **`plan.capabilities`** (already includes per-business admin overrides `accessOverrides`).
- [ ] Enforce **`enforcement.deviceRevoked`**, **`enforcement.updateRequired` + `appPolicy.forceUpdate`**, **`appPolicy.maintenanceMode`**, and **`enforcement.forceReauthAt`** (via `AdminPanelConnector.evaluateAccess(snapshot)`).
- [ ] Poll/display popup announcements from **`fetchActiveBroadcastsJson(...)`** (supporting `imageUrl` HTTPS links and `data:image/*` base64 URIs) and dismiss via **`dismissBroadcastJson(...)`**.
- [ ] Forward uncaught crashes / sync failures with **`reportBusinessErrorJson(...)` (`POST /client/errors`)**.

---

## 6. Included Kotlin Kit Files (`apps/android-kit`)

- `sync/AdminPanelConnector.kt` — `AdminPanelRoutes`, HTTP methods (`/pos/jwks`, `/client/me`, `/client/entitlements`, `/client/ticket`, `/client/ack`, `/client/notifications`, `/client/notifications/{id}/dismiss`, `/client/errors`), and `AdminPanelConnector.evaluateAccess(...)` / `hasCapability(...)`.
- `ticket/TicketVerifier.kt` — Offline `ES256` P-256 JWT verifier (`fromJwks(...)`, replay nonce protection).
- `state/StateEnforcer.kt` — `TRIAL` / `PAID` / `EXPIRING` / `FROZEN` enforcement.
- `clock/ClockDefense.kt` — Clock rollback detection.
- `storage/TicketStorage.kt` — Local offline ticket persistence contract.
