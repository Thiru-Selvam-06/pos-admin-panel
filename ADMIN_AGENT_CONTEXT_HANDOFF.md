# MarkOS Admin Panel (`pos-admin-panel`) — Engineering Work Summary & Next-Agent Context

**Repository:** `Thiru-Selvam-06/pos-admin-panel` (`master`)  
**Firebase Project:** `pos-development-7fa10` (`asia-south1`, codebase `admin-panel`)  
**Live Hosting URL:** `https://pos-development-7fa10.web.app`  
**Live Admin & Client API:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`  
**Deploy Command (Critical):** Always deploy ONLY `functions:admin-panel,hosting` (`firebase deploy --only functions:admin-panel,hosting --project pos-development-7fa10 --non-interactive`) — NEVER use `--force` or touch the separate Android POS backend `default` codebase functions.

---

## 1. Summary of Work Completed in Recent Commits (`7ae0f59` -> `5d00ff4`+)

1. **Android `/client/*` Contract & Cloud Synchronization (`7ae0f59`, `a28f34d`, `a4d6a1d`)**
   - `functions/src/routes/client.ts` & `functions/src/middleware/pos-user-auth.ts`: Added `verifyPosBusinessAccess`, `hasStaleForceReauth`, auto-linking for unclaimed Gmail businesses in `GET /client/me`, Firestore `Timestamp` preservation & repair, `POST /client/ack` `policyVersionMatched` verification, `POST /client/invitations/:id/accept`, `POST /client/businesses/:businessId/members/:uid/restore`, and read-only revoked-device rejection on `POST /client/errors`.
   - `functions/src/lib/broadcast-push-service.ts`: Removed the 50-device cap in `sendBusinessSyncPush` (now batches 500 per FCM call) and included recipient `uid` targeting in `markos_sync` and `markos_rollout` pushes.
   - `admin-web/src/pages/Businesses.tsx` & `BusinessDetails.tsx`: Added `Archived` and `Trash` tabs with one-click `Unarchive`, `Restore from Trash`, and permanent delete (`DELETE /businesses/:id/purge?force=true` typed `DELETE` confirmation).

2. **Default-Allow Entitlements & Whole-Business Restrictions (`c3cb159`)**
   - `functions/src/lib/plan-service.ts` & `functions/src/lib/ticket-service.ts`: Set `DEFAULT_CATALOG` capabilities (`pos.billing`, `pos.inventory`, `pos.offline`, `pos.reports`, `pos.multiOutlet`, `pos.loyalty`, `pos.apiAccess`) to default-allow (`true`) for both Owners and Staff on active non-frozen businesses unless explicitly restricted by an admin override (`false`). When any section/report key is blocked (`false`), `pos.*` wildcard is omitted while non-blocked capabilities remain `true` across the entire business (owner + all staff).
   - `admin-web/src/pages/BusinessDetails.tsx`: Fixed `ReportAccessEditor` `onChange` to merge rather than overwrite non-report capability overrides (`pos.inventory`, etc.) and updated `assignedPlanCapabilities` to reflect default-allow states.

3. **Operations Diagnostics UX, Hierarchy Repair & Connected Mobile Telemetry (`c3cb159`, `b008dbc`, `98a10f5`)**
   - `functions/src/lib/business-service.ts` & `functions/src/routes/businesses.ts`: Added `POST /businesses/:id/repair-links` (`repairBusinessHierarchyAndLinks`, which normalizes `ownerUid`/`ownerUserId`, ensures `OWNER` member doc & `users/{uid}/businessMemberships` links, demotes extra stale `OWNER` rows to `MANAGER`, creates `Main Outlet` if missing, and auto-creates/links an `accounts` doc when an active Firebase Auth user exists), `POST /businesses/:id/sync-push`, and `phone` / `ownerPhoneE164` updates on `PATCH /businesses/:id`.
   - `admin-web/src/pages/Operations.tsx`: Replaced `DEGRADED · X/10 OK` labels with clear status text (`All Connected`, `Setup Incomplete`, `Action Required`, `Connected`, `Needs Attention`, `Passed`, `Needs Setup`, `Broken`), added animated progress bar + completion toast on `Re-run check`, added one-click Fix buttons (`Fix Hierarchy & Links`, `Edit Contact Info` modal, `Send Sync Push`, `Assign / Renew Plan`, `Inspect Errors`, `View Devices`, `Configure Rollout`, `Resume Business`), added `Business Ownership & Outlet Hierarchy` cards inside `Team Access`, and made pillar/check cards icon-led and concise.
   - `admin-web/src/components/PosDeviceTable.tsx` & `functions/src/lib/business-service.ts`: Displayed separate `App: vX.Y` and `Mobile: Android X (API Y)` / `Not reported` version pills per device.

4. **Staff Onboarding, BusinessDetails Team Roles & Payment Plan Auto-Fill (`c3cb159`, `b008dbc`, `e4f48db`)**
   - `functions/src/routes/users.ts` & `admin-web/src/pages/Users.tsx`: Added Business dropdown auto-loading outlets & current team, `Invite new staff (no POS account yet)` vs `Add existing POS user` (`existingLookup` email/phone/UID resolution), and dynamic `Android Backend Default Access` preview for `CASHIER`, `ACCOUNTANT`, and `MANAGER`.
   - `admin-web/src/pages/BusinessDetails.tsx`: Added clickable `Owners (X)` & `Staff (Y)` team composition pills inspecting specified roles, clarified `Linked POS Account` scope (single owner workspace login shared across all outlets; staff use personal logins under `Users`), and added `Record payment` CTA in a two-row organized header toolbar.
   - `admin-web/src/components/RecordPaymentModal.tsx`, `functions/src/lib/payment-service.ts`, `functions/src/routes/payments.ts`, `functions/src/lib/subscription-service.ts`: Added **Plan (auto-fills amount & validity)** preset selector (`amountMinor`, `currency`, `extensionDays`, `notes`) supporting atomic subscription activation on unassigned Free Trials as well as renewals.

5. **Dashboard Analytics, Sidebar Collapse, Audit Logs Alignment & Mobile Adaptability (`e4f48db`, `98a10f5`, `5d00ff4`, current task)**
   - `admin-web/src/pages/Dashboard.tsx`: Added `Growth & Revenue Analytics` (`1 Week`, `1 Month`, `Yearly`, `Custom` date range pickers) and `Plan Usage & Conversion Analytics` Recharts panels, plus visual Lucide icons on all panels and table cells.
   - `admin-web/src/components/AppShell.tsx`, `AuditLogs.tsx`, `components.css`, `dark-mode.css`, `global.css`, `design-tokens.css`: Added persistent sidebar collapse/expand button (`64px` <-> `256px`), mobile drawer expansion override, aligned `.audit-filter-bar` CSS Grid with responsive breakpoints, `JetBrains Mono` / `Plus Jakarta Sans` / `Inter` typography & dark/light theme polish, and single-line non-wrapping phone + optional Gmail formatting in Dashboard `Recent activity -> New Businesses`.

---

## 2. Context Acknowledged from Latest Android Dev Documents

The Android developer provided updated reports (`MARKOS_CONSISTENCY_IMPLEMENTATION_REPORT.md`, `MARKOS_BUSINESS_CONSISTENCY_MATRIX.md`, `ADMIN_BACKEND_DEPENDENCIES.md`, and `ANDROID_HANDOFF_CHECKLIST.md`) documenting Room v28, local regression completion (76/76 debug test suites, 607 passing, 6 emulator-dependent skipped), and exact server-side dependencies still relevant to `pos-admin-panel` and the separate POS backend repo:

### Items Already Live in `pos-admin-panel`
- `GET /pos/jwks`, `GET /client/me`, `GET /client/entitlements?reportPolicySchema=1`, `POST /client/ticket`, `POST /client/ack` (including `acknowledgedPolicyVersion` + `policyVersionMatched`), `POST /client/notifications/register`, `GET /client/notifications`, `POST /client/notifications/:id/dismiss`, `POST /client/errors`, `GET/POST /client/support`, `POST /client/invitations/:id/accept`, and `POST /client/businesses/:businessId/members/:uid/restore`.
- `forceReauthAt` server-side cutoff check in `hasStaleForceReauth` (`client.ts`) returning `401` `FORCE_REAUTH_REQUIRED`.

### Implemented & Deployed Live in the Admin Repository (`aa42ab1`, `ca797a6`, `18ca753`, + E2E fix in `functions/src/lib/business-service.ts`)

- `POST /client/errors` now accepts `clientEventId` (with `(businessId, deviceId, clientEventId)` dedup + `errorId`), `module` (alias/fallback for `screen`), `diagnosticsJson` (`databaseSchemaVersion`, screenshot metadata), `occurredAtMs`, `manufacturer`, `androidSdkInt`, and `appVersionCode`; added `POST /client/errors/screenshot-upload-url` and `POST /client/errors/screenshot` with Storage cleanup on delete/clear and rich display in [ErrorLogSupport.tsx](admin-web/src/components/ErrorLogSupport.tsx).
- `GET /client/entitlements` emits top-level `policyVersion`, `forceReauthAtMs` on `business`/`enforcement`, and `updateRequired` on `appPolicy` (`minVersionCode`, `updateUrl`, `downloadUrl`). `POST /client/notifications/register` accepts either `token` or `fcmToken` and supports metadata-only calls.
- `Operations.tsx` adds a **Send Reminder Popup** action alongside **Edit Contact Info** for `contact_directory` issues; `PosDeviceTable.tsx` & `client.ts` capture and display distinct `Mobile`, `Android OS`, and `App` versions; `format.ts` parses ISO timestamp strings cleanly; `broadcast-service.ts` removes the 15s cross-instance broadcast cache; `report-service.ts` aligns Admin business report totals with `TransactionEligibilityPolicy`.
- **Archive/Trash Recovery `forceReauthAt` Fix (`functions/src/lib/business-service.ts`):** Tagged `forceReauthSource` (`'archive'`, `'trash'`, `'manual_logout'`) when setting `forceReauthAt`, and cleared `forceReauthAt` + `forceReauthSource` inside `resumeBusiness`, `unarchive`, and `restore` unless `forceReauthSource === 'manual_logout'`. Verified live on `10BE3C1T530006H` after deploying `functions:admin-panel`: `Archive -> Unarchive + Resume` no longer leaves the phone stuck on `"Fresh sign-in required by administrator."`, and `Suspend -> Resume` auto-unlocks live back to the 5-tab Home screen (`39 passing` unit tests).

### Remaining Cross-Repository & Device Work (Verified via Live ADB + Chrome E2E on `10BE3C1T530006H`)

- Full physical-device E2E audit completed on Business `"G"` (`biz_ce7631178eef4bef`, `pos_126b692b2d5a4746`, `I2304`, Android 16, `com.aistudio.posterminal.fomkcu`, `versionCode=5`, `v1.0`):
  - **Working live (`<= 5s`):** `Suspend`/`Resume`, `Archive -> Unarchive + Resume` (post-fix), `Assign Plan` (`Free Trial` -> `Monthly Plan` `PAID`), and `Device Restore`.
  - **Working on cold restart only:** Business Name edit UI header refresh (`"G"` <-> `"G Store Live"`), `Device Revoke`, Targeted `FORCE` App Rollout (`v1.0.5` build 10; missing `Update App` link button), and Global `Maintenance Mode`.
  - **Bug Reporting (`POST /client/errors`):** Support Center -> `Bug` -> `Send to Admin` arrived in `/errors` & `/operations -> Errors` with full diagnostics (`ERR_PRN_001`, `databaseSchemaVersion: 28`, `vivo I2304`, `Android 16`, `App v1.0 (Code 5)`), though Support Center needs `navigationBarsPadding()` + `imePadding()` so `Send to Admin` does not sit behind Android 16 gesture/keyboard insets.
  - **Still Requiring Android Build Fixes:** Intermittent `"My POS Store"` / `"Limited Workspace Access"` Account-only fallback caused by `E/FirestoreError` (`operationType: "list", code: "UNKNOWN"`) overwriting cloud workspace state to `Businesses: 0`; `OWNER` bypass of explicit `false` overrides (`pos.inventory`, `pos.reports.finance_accounting`); `CHECK_CONNECTION` (`/client/support`) staying `PENDING`; FCM `auto_init = false`, `POST_NOTIFICATIONS: granted=false`, `importance=NONE`, missing popup UI on `WARNING`/`URGENT` & `Send Reminder Popup` (`showAsPopup: true`), and pinned trial-expiry top banner. Full matrix & checkboxes documented in [ANDROID_HANDOFF_CHECKLIST.md](ANDROID_HANDOFF_CHECKLIST.md).
- The separate POS backend repo (`default` codebase) owns `requestTwoFactorSms`, `verifyTwoFactorSms`, `commitAtomicCheckout`, and `reviewAtomicCheckout`, plus cross-repo emulator integration & physical-device soak verification.
