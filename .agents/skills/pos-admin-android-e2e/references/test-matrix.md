# Admin <-> Android E2E Verification Matrix & Reference Commands

Use this reference alongside [`SKILL.md`](../SKILL.md) to verify full Admin Panel <-> Android coverage.

## 1. Quick ADB Inspection Commands (PowerShell 5.1)

```powershell
# Inspect installed package, versionCode, versionName, and runtime permissions
adb -s <SERIAL> shell dumpsys package <PKG> | Select-String -Pattern "versionCode|versionName|POST_NOTIFICATIONS"

# Inspect FCM auto_init & active business preference files
adb -s <SERIAL> shell "run-as <PKG> cat shared_prefs/com.google.firebase.messaging.xml 2>/dev/null"
adb -s <SERIAL> shell "run-as <PKG> cat shared_prefs/mark_os_session_gate_prefs.xml 2>/dev/null"

# Capture non-empty screen text nodes
adb -s <SERIAL> shell uiautomator dump /sdcard/ui.xml
$xml = [xml](adb -s <SERIAL> shell cat /sdcard/ui.xml)
$xml.SelectNodes('//node[@text!=""]') | ForEach-Object { "$($_.text) | $($_.bounds)" }

# Filtered app logs (never use reserved $pid in PowerShell)
$appPid = (adb -s <SERIAL> shell pidof <PKG>).Trim()
adb -s <SERIAL> logcat -d --pid=$appPid | Select-Object -Last 60

# Cold restart app cleanly
adb -s <SERIAL> shell am force-stop <PKG>; Start-Sleep -Seconds 1
adb -s <SERIAL> shell monkey -p <PKG> -c android.intent.category.LAUNCHER 1
```

## 2. Full Admin Function Coverage Checklist

### A. Business & Access Lifecycle (`businesses.ts`, `client.ts`)
| Feature | Admin Endpoint | Android Client Contract | Expected Verification |
|---|---|---|---|
| **Name / Profile Edit** | `PATCH /businesses/:id` | `businesses/{id}` listener -> `/client/entitlements` | UI updates name cleanly; never triggers `Limited Workspace Access` |
| **Feature & Report Overrides** | `PATCH /businesses/:id/access` | `capabilities.*` + `policyVersion` + `/client/ack` | Restricted sections blocked for **both `OWNER` and `STAFF`** |
| **Suspend / Resume** | `POST /businesses/:id/suspend`, `/resume` | `enforcement.accessMode = BLOCKED` -> `FULL` | Locks live (`<= 5s`) and auto-unlocks live on Resume |
| **Archive / Unarchive** | `POST /businesses/:id/archive`, `/unarchive` | `ARCHIVED` + `forceReauthAt` (`forceReauthSource='archive'`) | Locks live; Unarchive + Resume clears `forceReauthAt` unless manual logout |
| **Trash / Restore / Purge** | `POST .../trash`, `.../restore`, `DELETE .../purge?force=true` | `TRASHED` -> `404 BUSINESS_NOT_FOUND` | Throwaway biz only; purge clears local active workspace cache safely |
| **Force Logout** | `POST /businesses/:id/force-logout` | `401 FORCE_REAUTH_REQUIRED` (`forceReauthSource='manual_logout'`) | Forces token refresh / fresh sign-in even after restart |
| **Owner Transfer & Restore** | `POST .../transfer`, `.../restore-previous-owner` | `ownerUserId` & role demotion/promotion via `/client/me` | Previous owner demoted cleanly; new owner gets `OWNER` |
| **Hierarchy Repair & Sync Push** | `POST .../repair-links`, `POST .../sync-push` | `users/{uid}/businessMemberships` + FCM `markos_sync` | Fixes missing member/outlet links and wakes devices |

### B. Subscriptions, Payments & Offline Tickets (`subscriptions.ts`, `payments.ts`, `tickets.ts`)
| Feature | Admin Endpoint | Android Client Contract | Expected Verification |
|---|---|---|---|
| **Assign / Change / Renew Plan** | `POST /subscriptions`, `/change-plan`, `/renew` | `/client/entitlements` + `/client/ack` | Updates plan badge, hides trial banner, clears `READ_ONLY` live |
| **Suspend / Resume Sub** | `POST /subscriptions/:id/suspend`, `/resume` | `enforcement.accessMode = BLOCKED` / `FULL` | Enforces subscription freeze separately from trial/paid |
| **Record Payment & Reversal** | `POST /payments`, `POST /payments/:id/reverse` | Extends `expiresAt` / reverts validity | Amount & validity sync to client entitlement snapshot |
| **Exception & Offline Ticket** | Exception window + `POST /client/ticket` | Signed ES256 JWS (`GET /pos/jwks`) | Allows offline operation until `exp`, capped at exception expiry |

### C. Devices, Support & Error Telemetry (`businesses.ts`, `errors.ts`, `client.ts`)
| Feature | Admin Endpoint | Android Client Contract | Expected Verification |
|---|---|---|---|
| **Device Telemetry** | `GET /businesses/:id/controls` | Sends `deviceModel`, `osVersion`, `androidSdkInt`, `appVersion`, `appVersionCode` | Admin displays separate `Mobile`, `Android OS`, and `App` pills |
| **Device Revoke / Restore** | `DELETE .../devices/:id`, `PATCH .../devices/:id` | `403 DEVICE_REVOKED` + `devices/{id}` listener | Revoke locks live & blocks `/client/errors` (`REVOKED` slot safe); Restore unlocks live |
| **Remote Support Commands** | `POST .../devices/:id/support` | Polls/acks `GET/POST /client/support` | `CHECK_CONNECTION`, `REFRESH_ACCESS`, `REGISTER_PUSH` move `PENDING -> COMPLETED` |
| **Error & Screenshot Logs** | `GET/DELETE /api/errors` | `POST /client/errors` (+ `/screenshot*`) | Captures `errorCode`, `screen`/`module`, `databaseSchemaVersion`, `diagnosticsJson` |

### D. Notifications, Rollouts & Global Policy (`broadcasts.ts`, `config.ts`)
| Feature | Admin Endpoint | Android Client Contract | Expected Verification |
|---|---|---|---|
| **Push Registration** | `GET .../controls` (`endpointActivity.push`) | `POST /client/notifications/register` + `FirebaseMessagingService` | `auto_init = true`, `POST_NOTIFICATIONS` granted, non-empty token sent |
| **Broadcasts & Reminder Popup** | `POST /broadcasts` (`INFO`/`WARNING`/`URGENT`) | `GET /client/notifications` + `POST .../dismiss` | Shows heads-up push + popup (`showAsPopup`), auto-dismisses after `displaySeconds` |
| **App Rollouts** | `POST /config/releases`, `POST /config/rollouts` | `appPolicy.updateMode` (`SILENT_CONFIG`/`OPTIONAL`/`FORCE`) | Live & restart checks: `FORCE` shows `Update App` link; `SILENT_CONFIG` updates `remoteFlags` |
| **Global Maintenance Mode** | `PUT /config/app-policy` (`maintenanceMode`) | `platformConfig/clientPolicy` + `appPolicy.maintenanceMode` | Shows `maintenanceMessage` lock screen; immediately recovers when turned OFF |

### E. Team Users, Accounts & Separate POS Backend (`users.ts`, `accounts.ts`)
| Feature | Admin Endpoint | Android Client Contract | Expected Verification |
|---|---|---|---|
| **Staff Onboarding & Perms** | `POST /users/staff`, `PATCH .../members/:uid`, `PATCH /users/:uid` | `/client/me`, `/invitations/:id/accept`, `/members/:uid/restore` | Staff inherits role defaults + custom denials & `assignedOutletIds` isolation |
| **POS Account Credentials** | `POST .../account`, `/disable`, `/enable`, `/reset-password` | Account suspension / Firebase Auth credential link | Disabled account blocked from sign-in cleanly |
| **Phone OTP & Checkout (POS Backend Repo)** | Separate `default` codebase functions | `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, `reviewAtomicCheckout` | Tested directly in POS backend `default` codebase (never overwritten by `admin-panel`) |
