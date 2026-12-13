# MarkOS Android App & POS Backend — Updated Integration Handoff & Checklist

**Admin Panel Repo Revision:** `Thiru-Selvam-06/pos-admin-panel@master` (`18ca753` — deployed live)  
**Android Reference Revision:** `Thiru-Selvam-06/MarkOS@main` (`d4fc766`)  
**Firebase Project:** `pos-development-7fa10`  
**Admin Console:** `https://pos-development-7fa10.web.app`  
**Admin API Base URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`  
**Reference Contract:** [`ANDROID_ADMIN_CONNECTOR.md`](./ANDROID_ADMIN_CONNECTOR.md)

---

## Copy-Paste Prompt for Android & POS-Backend Developer

```text
We acknowledged both review documents — `ANDROID_ADMIN_INTEGRATION_REPORT.md` ("Android and Admin
Panel integration report") and `ADMIN_BACKEND_DEPENDENCIES.md` ("Admin backend dependencies") —
and implemented & deployed the Admin backend fixes on `Thiru-Selvam-06/pos-admin-panel` (live at
https://asia-south1-pos-development-7fa10.cloudfunctions.net/api, commit `7ae0f59`).

Please pull the latest Admin contract details in `ANDROID_HANDOFF_CHECKLIST.md` and
`ANDROID_ADMIN_CONNECTOR.md`, restore `MarkOsExcelExporter.kt` in `Thiru-Selvam-06/MarkOS`,
redeploy the deleted POS OTP/checkout functions in the POS backend repo under codebase `default`,
enable FCM + `POST_NOTIFICATIONS` + proper push/auto-dismiss notification behavior (and fix the
top bar staying pinned too long and `Limited Workspace Access` blocking operational tabs on paid
owner workspaces), complete the remaining Android wiring checkboxes below (`GET /client/me`,
notifications/rollouts, `/client/errors`, `/client/support`, invite/restore parity, and
physical-device QA), and report each file path + verification output.
```

---

## Acknowledgment & Implementation Status of the Two Review Files

We formally acknowledge **both** documents from the Android integration review (`MarkOS@d4fc766` vs `pos-admin-panel@f343c72`):
1. **`ANDROID_ADMIN_INTEGRATION_REPORT.md`** *(Android and Admin Panel integration report)*
2. **`ADMIN_BACKEND_DEPENDENCIES.md`** *(Admin backend dependencies)*

### What We Implemented & Deployed Live in `pos-admin-panel` (`bc665df` -> `7ae0f59`)

| Review Item / Gap | Implemented & Deployed Change on Admin Panel + Cloud Functions | Current Status |
|---|---|---|
| **`GET /client/me` & `GET /client/entitlements` role, owner & scope (`client.ts`)** | `verifyPosBusinessAccess` now normalizes member roles against the authoritative `businesses` owner (`OWNER` cannot be claimed by a stale member row). `GET /client/me` returns `ownerUserId`, `role`, `memberStatus`, `outletScope`, `assignedOutletIds`, `permissions`, `permissionsCustomized`, and `memberUpdatedAt` plus auto-links unclaimed verified-email businesses. `GET /client/entitlements` returns `business.ownerUserId` and `membership.{ displayName, outletScope, assignedOutletIds, permissions, permissionsCustomized, updatedAt }`. | **Implemented & Deployed** |
| **`forceReauthAt` cutoff & machine-readable error `code`s (`client.ts`, `pos-user-auth.ts`)** | `hasStaleForceReauth(bizData, userAuthTime)` now blocks stale tokens (`auth_time < forceReauthAt`) across `/client/ticket`, `/client/ack`, `/client/notifications`, `/client/notifications/register`, and `/client/support` (`401`, `code: "FORCE_REAUTH_REQUIRED"`) and marks `/client/entitlements` as `BLOCKED` (`ticket: null`). Structured `code` fields added for App Check, auth revocation, membership revocation, device revocation, device cap, maintenance, and forced updates. | **Implemented & Deployed** |
| **Firestore `Timestamp` integrity & Gmail business recovery (`business-service.ts`, `subscription-service.ts`, `client.ts`)** | All business/membership updates preserve Firestore `FieldValue.serverTimestamp()` instead of ISO strings (preventing Android fallback to default store name / limited Account-only screen). `GET /client/me` and `GET /client/entitlements` auto-repair any legacy string timestamps across `businesses`, `businessMemberships`, and `members/{uid}`, and backfill missing `ownerUserId` / `members` / `businessMemberships` links. | **Implemented & Deployed** |
| **`POST /client/ack` policy version check (`client.ts`)** | Validates optional `acknowledgedPolicyVersion` against the current resolved `signedTicket.policyVersion` and returns `policyVersionMatched` and `expectedPolicyVersion` so stale acknowledgments are distinguishable. | **Implemented & Deployed** |
| **`markos_sync` & `markos_rollout` recipient `uid` & 50-device limit (`broadcast-push-service.ts`, `app-rollout-service.ts`)** | Removed the 50-device cap in `sendBusinessSyncPush` (now batches up to 500 per FCM call across all business devices) and added recipient `uid` binding in `markos_sync` and `markos_rollout` FCM `data` payloads. | **Implemented & Deployed** |
| **`POST /client/errors` device attestation (`client.ts`)** | Rejects `REVOKED` devices (`403`, `code: "DEVICE_REVOKED"`) via read-only lookup without allocating a new device admission slot, while permitting pre-admission bootstrap crash logs. | **Implemented & Deployed** |
| **Archived / Trash visibility & Permanent Delete (`Businesses.tsx`, `BusinessDetails.tsx`, `business-service.ts`)** | Added **All / Active / Suspended / Archived / Trash** tabs on **Businesses** with one-click **Unarchive**, **Restore**, and Super Admin **Delete permanently** (`DELETE /businesses/:id/purge?force=true`, confirmed by typing `DELETE`). | **Implemented & Deployed** |
| **`reportPolicySchema` `426` gate & `appPolicy.downloadUrl` (`client.ts`, `app-rollout-service.ts`)** | `GET /client/entitlements` now returns `plan.requiresReportPolicy` and `plan.reportPolicyCompatible`, and `appPolicy` returns `downloadUrl`, `updateMode`, `releaseNotes`, and `remoteFlags` from targeted App Rollouts. *(Note: `reportPolicySchema=1` hard blocking is intentionally kept soft via `reportPolicyCompatible` so legacy APKs are not locked out until you bump `minSupportedAppVersion` via App Rollouts / Client App Policy.)* | **Safe Rollout Ready** |

### Open Items Still Requiring POS Backend / Android Repo Action (Confirmed Live)

1. **POS Backend Repo (`default` codebase) — Missing Functions:** `firebase functions:list` on `pos-development-7fa10` shows `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, and `reviewAtomicCheckout` are still missing (causing `"Could not send a code"` on Phone OTP). Admin Panel is isolated under `"codebase": "admin-panel"` (`--only functions:admin-panel`, no `--force`). Redeploy those 4 functions from the POS backend repo under `--only functions:default`.
2. **Android Repo (`Thiru-Selvam-06/MarkOS`) — Missing File & Firebase JSONs:** `MarkOsExcelExporter.kt` is missing from `app/src/main/java/com/example/utils/` (breaking `MarkOsReportPdfExporter.kt` & `ProductSalesReportScreen.kt`), and Firebase client JSONs must be committed/configured before running Gradle `./gradlew ... :app:assembleDebug`.

---

## Android App & POS Backend Implementation Checklist

### 1. POS Backend Recovery & Build Unblock (`default` Codebase + `MarkOS`)
- [ ] **Admin Panel (`pos-admin-panel`) isolated under `"codebase": "admin-panel"`** *(Done — commit `ff2e89f` onward).*
- [ ] In the separate Android POS backend repo, configure `firebase.json` with `"codebase": "default"` (or `"pos-app"`, never `"admin-panel"`) and redeploy `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, and `reviewAtomicCheckout` without `--force`.
- [ ] Verify Phone OTP login works end-to-end on a physical device (`"Could not send a code"` resolved).
- [ ] Restore `app/src/main/java/com/example/utils/MarkOsExcelExporter.kt` and Firebase `google-services.json` configs in `Thiru-Selvam-06/MarkOS`, then run:
  `./gradlew :app:testDebugUnitTest --tests '*AdminPanelEntitlementTest' --tests '*StaffAuthorizationIdentityAndUiStabilizationTest' --tests '*GranularAccessPermissionsAcceptanceTest' --tests '*CloudPhase4BWorkspaceAndInviteTest' --tests '*CloudPhase5SyncEngineTest' :app:assembleDebug`

### 2. Sign-In Discovery, Gmail Duplicate Prevention & Recovery (`CloudConnectionViewModel.kt`)
- [ ] **Backend `GET /client/me` returns normalized `role`, `memberStatus`, `ownerUserId`, `outletScope`, `assignedOutletIds`, `permissions`, `permissionsCustomized`, and auto-claims unclaimed email businesses** *(Done — commit `7ae0f59`).*
- [ ] Integrate `GET /client/me` directly into Android's Google/Phone/Email login & workspace discovery **before** triggering new-business creation.
- [ ] If `GET /client/me` returns an `ARCHIVED` or `SUSPENDED` business and zero `ACTIVE` businesses, display the workspace locked/archived screen rather than silently creating a duplicate business.
- [ ] If Phone OTP and Google Sign-In are both used for the same owner account, link providers via Firebase Auth `linkWithCredential` so both resolve to the same `uid`.
- [ ] When `GET /client/entitlements` returns `404` (`code == "BUSINESS_NOT_FOUND"` — business permanently deleted via Admin **Delete permanently**), wipe local workspace/ticket cache (retaining unsynced offline records safely per policy) and route back to workspace selection/login.

### 3. Real-Time Admin Order Listeners (`<= 5s` Sync & Acknowledgment)
- [ ] **Backend bumps `businesses.updatedAt` (`Timestamp`), enforces explicit `false` overrides over `pos.*`, and emits `markos_sync` / `markos_rollout` pushes with recipient `uid`** *(Done — commits `f343c72`, `bc665df`, `7ae0f59`).*
- [ ] Maintain immediate Firestore `addSnapshotListener` streams on `businesses/{businessId}`, `subscriptions/{businessId}`, `businesses/{businessId}/members/{uid}`, `businesses/{businessId}/devices/{deviceId}`, and `platformConfig/clientPolicy`.
- [ ] Call `GET /client/entitlements` (`reportPolicySchema=1` + real `deviceId`, `appVersion`, hardware fields) on app launch, `onResume`, workspace switch, Firestore change, and FCM wakeup (`markos_sync` / `markos_rollout` matching current `uid` + `businessId`).
- [ ] Send `POST /client/ack` **only after** applying entitlements/policy locally, including `acknowledgedPlanId`, `acknowledgedPlanVersion`, `acknowledgedPolicyVersion` (signed `policyVersion` from `/entitlements` / ticket), `acknowledgedState`, `acknowledgedBusinessStatus`, `appVersion`, and hardware metadata; confirm `data.acknowledged == true`.

### 4. Capabilities, Granular Report Tree & Enforcement States
- [ ] **Backend normalizes owner vs staff roles (`OWNER` cannot be spoofed by member index), respects explicit `false` overrides, and returns structured error `code`s** *(Done — commit `7ae0f59`).*
- [ ] Enforce explicit `false` capability denials before `"pos.*"` wildcard across navigation, Home shortcuts, report drill-downs (`pos.reports.*` + `pos.reports.gst.*`), exports/PDF/Excel shares, and background jobs.
- [ ] Enforce `enforcement.accessMode`:
  - `FULL` (`TRIAL` / `PAID`) -> Read + Write
  - `EXPIRING_WARNING` (`EXPIRING`) -> Read + Write + show `daysUntilExpiry` banner
  - `READ_ONLY` (`FROZEN`) -> Read + queued pre-expiry upload; block new billing/writes
  - `BLOCKED` (`SUSPENDED`, `ARCHIVED`, `deviceRevoked`, `FORCE_REAUTH_REQUIRED`, `maintenanceMode`, `forceUpdate && updateRequired`) -> Lock operational workspace & show `enforcement.blockReason`.
- [ ] Handle HTTP `401` (`code == "FORCE_REAUTH_REQUIRED"`) or `403` (`code == "SESSION_REVOKED"`) across `/entitlements`, `/ticket`, `/ack`, `/notifications`, `/support` by calling `getIdToken(true)`, clearing offline tickets, and prompting fresh login.

### 5. App Updates, Maintenance & Silent Config Rollouts (`appPolicy`)
- [ ] **Backend resolves targeted rollouts (`SILENT_CONFIG`, `OPTIONAL`, `FORCE` across `ALL`, `TRIAL`, `PAID`, `SPECIFIC_BUSINESS`, `SPECIFIC_DEVICE`) and returns `downloadUrl`, `releaseNotes`, `remoteFlags`** *(Done — commit `5040c46`).*
- [ ] Handle `appPolicy.maintenanceMode` full-screen maintenance lock using `appPolicy.maintenanceMessage`.
- [ ] Handle `appPolicy.updateMode` + `appPolicy.downloadUrl` + `appPolicy.minSupportedAppVersion`:
  - `FORCE` or `updateRequired && forceUpdate` -> Non-dismissible update dialog pointing to trusted `downloadUrl` / Play Store.
  - `OPTIONAL` -> Dismissible update banner comparing `BuildConfig.VERSION_NAME` vs `latestAppVersion`.
  - `SILENT_CONFIG` -> Apply `appPolicy.remoteFlags` silently (feature toggles, banners, pre-bundled `<activity-alias>` launcher icon variants) with no dialog.

### 6. Broadcast Notifications & Push Delivery (`AdminPanelConnector.kt`, `MarkOsCloudFoundation.kt`, `PosMainContainer.kt`)

> **Live ADB Diagnostic Findings (Dec 13, 2026 — Physical Device `10BE3C1T530006H` / `I2304` / Android 16 / `com.aistudio.posterminal.fomkcu` `versionCode=5`):**
> - **FCM auto-init is disabled on device:** `shared_prefs/com.google.firebase.messaging.xml` has `<boolean name="auto_init" value="false" />`, `com.google.android.gms.appid.xml` is empty, `AndroidManifest.xml` only declares the default SDK `FirebaseMessagingService` (no custom MarkOS subclass), and `POST /client/notifications/register` was never called (`endpointActivity.push` missing on Business `"X"` `biz_15c2ad50a7f0489e`).
> - **`POST_NOTIFICATIONS` runtime permission is `granted=false`** on Android 16 (`targetSdk=36`), causing Android OS to block system tray / heads-up push notifications.
> - **Top-bar notification stays pinned too long & doesn't behave like a push notification:** Instead of posting a proper system push / heads-up notification or auto-dismissing cleanly after `displaySeconds`, the in-app top bar stays on screen for too long after appearing.
> - **Paid workspace (`biz_15c2ad50a7f0489e`, Quarterly Plan, `PAID`) stuck on `"Limited Workspace Access"`:** On the phone, Business `"X"` showed `"No operational sections (Home, Billing, Catalogue, or Reports) are enabled for your account yet"` (`Account` tab only) even after `POST /client/ack` confirmed `QUARTERLY` (`pos.billing`, `pos.offline`, `pos.reports`), and stopped calling `GET /client/notifications` after `19:58 IST` even on foreground resume.
> *(Note: Admin Panel side also removed the 15s cross-instance broadcast cache in `18ca753`, added `updateRequired`/`policyVersion`/`forceReauthAtMs` in `GET /client/entitlements`, accepted metadata-only `/client/notifications/register`, added `/client/errors/screenshot*` + `module`/`diagnosticsJson`, and fixed Connected Devices ISO timestamps.)*

- [ ] **Backend `/client/notifications/register`, `/client/notifications`, `/client/notifications/:id/dismiss`, `sendPublishedPosBroadcast`, and `sendScheduledPosBroadcasts` live with zero cross-instance cache delay** *(Done — commit `18ca753`).*
- [ ] **Enable FCM & Custom `FirebaseMessagingService`:** Remove `isAutoInitEnabled = false` in `MarkOsCloudFoundation.kt:532` (enable FCM `auto_init = true`), register a custom `MarkOsFirebaseMessagingService` in `AndroidManifest.xml`, and send the real FCM token via `POST /client/notifications/register` on workspace open and `onNewToken`.
- [ ] **Request Runtime `POST_NOTIFICATIONS` Permission & Use Real Android Push Channels:** Prompt for `android.permission.POST_NOTIFICATIONS` on Android 13+ (API 33+) and create high-importance notification channels (`IMPORTANCE_HIGH` with `setAutoCancel(true)`) so admin alerts arrive as real Android push / heads-up notifications rather than staying only as a static bar inside the app.
- [ ] **Fix Top-Bar Banner Staying Stuck / Persistent Too Long:** Ensure the foreground in-app notification banner/card strictly honors `displaySeconds` (auto-dismiss timer starts immediately when shown / image finishes loading, defaults cleanly e.g. `10s`, never stays pinned indefinitely in the top bar), immediately dismisses on tap/close, and calls `POST /client/notifications/{id}/dismiss` (with offline retry queue) so dismissed notices do not keep reappearing in the top bar.
- [ ] **Render Centered `URGENT` / Image Popup Dialog in `PosMainContainer`:** Display centered countdown overlays (`displaySeconds`, `expiresAt`, `imageUrl`) for `URGENT` / `showAsPopup = true` / image notices while keeping standard text notices concise and auto-dismissing.
- [ ] **Keep Notification Polling Active & Unlock Paid Operational Sections (`biz_15c2ad50a7f0489e`):** Verify why `versionCode=5` fell back to `"Limited Workspace Access"` on `Quarterly Plan` (`PAID`, `OWNER`) and ensure `GET /client/notifications?businessId=...&deviceId=...` continues firing on launch, `onResume`, every 15s in foreground, and on `markos_broadcast` / `markos_sync` FCM wakeups.

### 7. Actionable Crash/Error Telemetry & Device Support (`POST /client/errors`, `GET/POST /client/support`)
- [ ] **Backend `/client/errors` (rejects `REVOKED` devices without allocating slots) and `/client/support` (`CHECK_CONNECTION`, `REFRESH_ACCESS`, `REGISTER_PUSH`) live** *(Done — commit `7ae0f59`).*
- [ ] Wire `MarkOsCrashRecorder.kt` / `BackendDiagnostics.kt` to a bounded durable queue sending sanitized error events (`eventId`, original `uid`, `businessId`, `deviceId`, `severity`, `code`, `screen`, `message`, `stackTrace`) to `POST /client/errors` without crossing workspaces on retry.
- [ ] Wire `SyncAndDevicesScreen.kt` + `AdminPanelConnector.kt` to `GET /client/support` & `POST /client/support` so admins can trigger remote `CHECK_CONNECTION`, `REFRESH_ACCESS`, and `REGISTER_PUSH` commands and receive structured diagnostics (`network`, `auth`, `entitlements`, `ticket`, `ack`, `notifications`, `push`, `sync`).

### 8. Team Access & Invitations Parity (`CloudTeamAccessRepository.kt`)
- [ ] Verify rules parity and wire `POST /client/invitations/{id}/accept` and owner-only `POST /client/businesses/{businessId}/members/{uid}/restore` so plan seat limits (`userLimit`) apply transactionally.
- [ ] Add last-moment outlet/member authorization checks on long-lived editor screens and queued worker tasks.

### 9. Physical-Device QA Sign-Off (Before Merchant Rollout)
- [ ] **Auth & Role Isolation:** Test Owner, Cashier A, Cashier B (same role, different custom permissions), Google login, Phone OTP login, and workspace switching — verify no Home shortcut leaks or Owner badge escalation.
- [ ] **Real-Time Plan & Report Toggles:** Switch Trial -> Monthly, toggle `pos.inventory` / `pos.reports.finance_accounting` while leaving `pos.reports.sales_customers` enabled, verify `< 5s` update + GST tab & PDF/Excel export enforcement + `POST /client/ack` `policyVersionMatched == true` without loops.
- [ ] **Offline Ticket & Clock Defense:** Test `< 72h` offline billing, timed `accessOverrides` expiry, clock rollback block, and reconnect refresh before writes resume.
- [ ] **Admin Controls Lifecycle:** Test **Block / Unblock**, **Archive / Unarchive**, **Move to Trash / Restore**, **Delete permanently (`404`)**, **Owner Transfer & Restore Previous Owner**, **Revoke / Restore Device**, **Force Logout All**, **Disable Account**, **Broadcast Popup**, **Silent Config Rollout**, **Remote Support**, and **Crash Log Reporting**.
