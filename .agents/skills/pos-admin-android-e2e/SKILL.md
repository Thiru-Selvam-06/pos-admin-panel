---
name: pos-admin-android-e2e
description: >-
  Run live end-to-end verification between the MarkOS Admin Console web app and
  a physical Android POS device over ADB + Chrome DevTools. Use when the user asks
  to test admin-to-Android controls, verify notifications/rollouts/restrictions/billing
  on a connected phone, diagnose Account-only fallback or sync bugs, or re-verify
  a new Android APK build against pos-admin-panel.
---

# MarkOS Admin <-> Android Live End-to-End Verification

Verify every Admin Panel action from `https://pos-development-7fa10.web.app` -> Firebase (`asia-south1`, codebase `admin-panel`) -> connected physical Android POS device via `adb` + `browser` subagent, measuring both **live reaction (`<= 5s`)** and **cold-restart persistence**.

## Rules Before Starting

1. **Test Workspace Isolation:** Ask or confirm which test business to use (and use a **disposable throwaway business** for `Trash`, `Purge`, `Transfer`, `Force Logout`, or `Disable Account`). Never mutate paying merchants accidentally.
2. **Observe Before Restarting:** For every Admin action, check the unlocked phone UI **live (~5-10s)** *before* running `am force-stop` + relaunch, so you distinguish real-time listeners/FCM wakeups from restart-only polling.
3. **Know Platform Quirks Verified on `I2304` (Android 16):**
   - `admitDevice` throttles per-endpoint `endpointActivity` writes to once every `60s`; rely on network logs (`chrome`), `logcat`, and `lastSeenAt` if repeating hits within 60s.
   - Gboard soft keyboards cover bottom buttons in `uiautomator dump` coordinates (`Send to Admin`); dismiss IME (`input keyevent 4`, confirm `dumpsys input_method` has `mInputShown=false`) before tapping bottom controls.
   - Always relaunch with `monkey -p <package> -c android.intent.category.LAUNCHER 1` (do not assume `.MainActivity`).
   - Do **not** run `firebase deploy --force`; always deploy only `functions:admin-panel` (or `functions:admin-panel,hosting`).
4. **Mandatory Cleanup:** Before finishing, remove all temporary test broadcasts, deactivate/delete test rollouts, delete test error logs, restore name/overrides/device/suspension, ensure `maintenanceMode: false`, and return the phone to `Home`.

## Execution Workflow

### Phase 0: Pre-Flight Baseline
1. Run `adb devices -l`, identify `<serial>`, `<package>` (e.g., `com.aistudio.posterminal.fomkcu`), `<versionCode>`, `<versionName>`, and device model/Android version via `dumpsys package <package>`.
2. Capture baseline phone state via `uiautomator dump` (`Home`, `Account` plan badge, `Sync & Devices` -> `Businesses: N`, role, device ID) and check `shared_prefs` (`com.google.firebase.messaging.xml`, `mark_os_session_gate_prefs.xml`) plus `dumpsys package <package>` permissions (`POST_NOTIFICATIONS`).
3. Delegate Admin UI inspection/actions to a `browser` subagent at `https://pos-development-7fa10.web.app/businesses/<businessId>/operations` to record initial `endpointActivity`, `acknowledgedPolicyVersion`, active plan, and team hierarchy (`OWNER` + staff).

### Phase 1: Workspace Discovery & Account-Only Fallback Check
1. Check `logcat` (`FirestoreError`, `MarkOsEntitlementRepo`, `MarkOsAuth`, `OkHttp`) while refreshing `Sync & Devices` and reopening the app.
2. Confirm whether transient `FirestoreError` (`operationType: "list"`) causes fallback to **`Businesses: 0` / `My POS Store` / `Staff` / `Limited Workspace Access` (`Account` only)** or if `GET /client/me` keeps operational tabs visible.

### Phase 2: Live Controls, Billing & Feature Restrictions
Execute each test from Admin Chrome UI -> inspect HTTP status -> wait 5-8s for live UI change -> test cold restart (`am force-stop` + `monkey`) if needed -> revert:
1. **Business Name Edit** (`PATCH /businesses/:id`): confirm no `Limited Workspace Access` lock and check if UI header updates live vs after restart.
2. **Feature & Report Access Overrides** (`PATCH /businesses/:id/access`, e.g., `pos.inventory: false`, `pos.reports.finance_accounting: false`): check `acknowledgedPolicyVersion` in Admin `controls` AND attempt to open restricted screens (`Catalogue`/`Add Product`, `Profit & Loss`) as `OWNER` and as `Staff`.
3. **Suspend & Resume** (`POST /suspend`, `POST /resume`) and **Archive -> Unarchive + Resume** (`POST /archive`, `POST /unarchive`, `POST /resume`): verify `Workspace Restricted` overlay, no stranded `forceReauthAt` after unarchive+resume, and live unlock.
4. **Device Revoke & Restore** (`DELETE .../devices/:id`, `PATCH .../devices/:id`).
5. **Subscription Lifecycle & Exceptions**: test `Assign Plan` / `Change Plan` / `Record Payment` / `Renew` / `FROZEN` (`READ_ONLY` mode) / Exception / `POST /client/ticket` offline grace as applicable (note: `Assign Plan` writes a persistent `subscriptions/{businessId}` history doc, so avoid running it on production businesses).

### Phase 3: Notifications, Popups & Support Telemetry
1. Verify FCM readiness on device (`auto_init`, `POST /client/notifications/register` timestamp in `endpointActivity.push`, `POST_NOTIFICATIONS` permission, notification channel importance).
2. Send an `INFO` banner, an `URGENT` (`showAsPopup: true`, image/countdown), and `Operations -> Send Reminder Popup` (`WARNING`, `showAsPopup: true`); verify system push + foreground popup/top-bar auto-dismiss (`displaySeconds`) + `POST /client/notifications/:id/dismiss`, then delete test broadcasts.
3. Trigger `Operations -> Run diagnostics` (`CHECK_CONNECTION`, `REFRESH_ACCESS`, `REGISTER_PUSH`); verify `/client/support` transitions from `PENDING` to `COMPLETED` with real results.
4. Submit one bug report in the app (`Support Center -> Bug -> Send to Admin`, optionally with screenshot); verify `/errors` & `/operations -> Errors` show full metadata (`databaseSchemaVersion`, device/OS/app build, module), then delete it cleanly.

### Phase 4: Rollouts & Global Client Policy
1. Create a test release + targeted **Rollout** (`OPTIONAL`, `SILENT_CONFIG`, `FORCE` targeting `SPECIFIC_DEVICE` or `TRIAL`/`PAID`); verify dialog/banner/`Update App` CTA/silent flags, then stop & delete test release/rollout.
2. Toggle global **Maintenance Mode** (`PUT /api/config/app-policy`) briefly to confirm block screen (`"System is under scheduled maintenance..."`), then immediately set `maintenanceMode: false` and verify `Refresh Status` unlocks.

### Phase 5: Multi-Role & Destructive Lifecycle (Disposable Test Business Only)
Run these **only** on a dedicated disposable test business:
- Staff onboarding & role isolation (`Users -> Add Staff` -> `CASHIER`/`ACCOUNTANT`/`MANAGER` custom permissions + outlet scope + `Remove / Restore` member).
- `POST /businesses/:id/force-logout`, `POST /businesses/:id/repair-links`, `POST /businesses/:id/sync-push`, `Edit Contact Info`.
- Account disable/enable/password reset (`POST /businesses/:id/account/*`).
- Owner Transfer & Restore Previous Owner (`/transfer`, `/restore-previous-owner`).
- Trash -> Restore -> Permanent Purge (`DELETE /businesses/:id/purge?force=true` -> client `404 BUSINESS_NOT_FOUND` handling).
- Phone OTP (`requestTwoFactorSms` / `verifyTwoFactorSms`) & atomic checkout (`commitAtomicCheckout`) in the POS backend `default` codebase.

### Phase 6: Report Using [Test Matrix Reference](./references/test-matrix.md)
Fill out every checked item honestly into a status table separating **Live (`<= 5s`)**, **Cold-Restart Only**, **Failed / Android Gap**, **Failed / POS Backend Gap**, and **Not Tested**. Update `ANDROID_HANDOFF_CHECKLIST.md` with any newly discovered gaps.
