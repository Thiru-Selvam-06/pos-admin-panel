# MarkOS Android integration handoff

Give this file to the developer working in the separate MarkOS Android repository. The admin panel controls access through Firebase Auth, Firestore, and the POS client API. When an administrator changes a setting, the app must receive the new state, enforce it wherever it applies, and acknowledge it after applying it. Implement any missing behavior in the Android project using its existing auth, entitlement, notification, and sync components. Raise a matching backend task when the API is missing a field or guarantee. Keep existing billing, local storage, and offline sync behavior intact.

The [client routes](functions/src/routes/client.ts) describe what the admin checkout accepts. Android integration and physical-device delivery must be verified in the Android developer's checkout. New Firestore indexes must be ready in the chosen Firebase project before rolling out the updated Functions.

## 1. Connection and lifecycle

- Send the current POS user's Firebase ID token in `Authorization: Bearer <token>`. Send `X-Firebase-AppCheck` when required by the backend. Use the Firebase project configured for that environment. Keep admin credentials and admin API routes out of the app.
- On sign-in or workspace selection, use `GET /client/me` to find accessible businesses, then fetch `GET /client/entitlements` with `businessId`, `deviceId`, `appVersion`, and `reportPolicySchema=1`. Recheck on foreground resume, when connectivity returns, and on relevant business, membership, device, subscription, and client-policy changes. Subscribe only for the active workspace and close old listeners and work when the account or workspace changes. Coalesce refreshes and ignore acknowledgment writes as refresh triggers.
- Apply the response to the current workspace and validate the returned offline ticket before storing it. Then send `POST /client/ack` with `businessId`, `deviceId`, `appVersion`, `acknowledgedPlanId`, `acknowledgedPlanVersion`, `acknowledgedState`, `acknowledgedBusinessStatus`, and `acknowledgedPolicyVersion` when present. A fetched response alone does not prove Android applied it.
- Use `POST /client/ticket` with `businessId`, `deviceId`, `appVersion`, and numeric `reportPolicySchema: 1` when a separate ticket refresh is needed. Use the public `GET /pos/jwks` for ES256 signature verification. Keep tickets scoped to the correct business and session, and enforce their signed expiry, `mustSyncBefore`, and existing clock checks. A disconnected device cannot receive new admin actions until it reconnects. It can operate only within the limits of a still-valid ticket.
- Distinguish temporary connection failures from confirmed denial. Refresh an expired token once. For a confirmed disabled account or revoked session, sign out and invalidate its cached grants. For a denied membership or device, lock the affected workspace and clear its ticket. For capacity denial, explain the plan limit and retry after access changes. After a confirmed business deletion, remove its cached access and return to workspace selection. Preserve pending business records under the app's existing data retention and sync rules.

## 2. Admin controls Android must support

| Where in admin | Required Android response | Acceptance check |
| --- | --- | --- |
| **Plans**, **Subscriptions**, and **Payments** | Read the effective plan, limits, and dates through entitlements. Refresh after assignment, renewal, a plan-version rollout, or a payment that changes the subscription. Reflect free trial, scheduled activation, expiry warning, and read-only status. In read-only mode block new sales and inventory writes. Keep legitimate pre-expiry work queued until the server authorizes sync. | Assign, change, expire, and renew a plan. Verify the plan badge, dates, billing gate, offline status, and acknowledgment at each step. |
| **Businesses → Report access** and other feature overrides | Apply the resolved `plan.capabilities` and `plan.limits`. Hide or disable restricted functionality and enforce it at navigation, report data, export/share, and background entry points. Intersect grants with staff permissions and assigned outlets. | Restrict Finance & Accounting while Sales & Customers remains usable. Deny a saved finance link and export. Restore inheritance and verify access resolves to the plan defaults. |
| **Businesses → Account and ownership** | Sign in using the Firebase identity linked to the business. Refresh workspace discovery when a login is created or ownership changes. Use server-confirmed membership and role, including owner revocation. Follow the existing password-reset flow when required. | The new owner can open the business. The previous owner loses owner access and retains only any separate access explicitly granted by the server. A revoked owner cannot keep using a cached ticket after the denial reaches the app. |
| **Users → Staff access** and **Businesses → Team access** | Reflect identity, role, customized permissions, and outlet assignments. An empty assignment from the existing admin flow means all outlets. For restricted staff, verify the active outlet on every read/write path and stop old workspace work when it becomes inaccessible. Accept an invitation through `POST /client/invitations/:id/accept`. Use `POST /client/businesses/:businessId/members/:uid/restore` for permitted owner-initiated restoration. Respect server seat limits and admin revocations. | Invite and accept, edit role and outlets, revoke, and restore. Test attempted access through an already-open screen, an outlet switch, and a queued job. Verify a full plan rejects the next seat. |
| **Users → Block, Unblock, Force user sign-out** | Treat account disablement and revoked Firebase sessions as terminal for that login. Close protected screens, stop protected background jobs, and require authentication before access resumes. Unblocking allows a new sign-in. | Sign in as two users. Force one to sign out and verify the other stays signed in. Block, unblock, and sign back in as the affected user. |
| **Businesses → Force logout, Suspend, Archive, Terminate** | Honor the business status and `forceReauthAt`. Compare the cutoff with the token's authentication time and require fresh sign-in when appropriate. Close a blocked workspace, pause its mutations, and refresh the list of available businesses. The current business logout also revokes Firebase sessions for the affected users. | Test business-wide sign-out and blocking from an open POS screen. Verify lock, fresh sign-in, resume, and deletion behavior. |
| **Businesses → Connected devices** | Use a stable device ID across entitlement, ticket, acknowledgment, and push requests. Respect device revoke and restore from the API. When restored, revalidate the same device ID. Handle device-limit denial and show a clear reason. | Register up to the plan limit, reject the next device, revoke one, and verify its ticket refresh fails. Restore it when a slot is available and verify the existing row resumes reporting. |
| **Dashboard → Client App Policy** | Apply minimum supported version, forced update, maintenance status, and the maintenance message. Provide an update screen and a working action using the supported distribution channel. See section 4. | Run an old and a supported APK. Force the older build to update and verify the supported build still opens the POS. Check maintenance and recovery separately. |
| **Notifications** | Register for push in the active workspace, fetch the authorized notification, and display it according to priority, image, and timeout. See section 5. | Send text Info, text Warning, Urgent, and an image notice. Check foreground and background on a physical phone. |
| **Error Logs** and **Businesses → Business Error & Crash Logs** | Route actionable errors and captured crashes to the existing business telemetry endpoint. See section 6. | Trigger a test sync failure and a test crash. The log shows the correct business name, description, severity, device, and app version. |

Admin-only actions such as searching, audit review, managing administrators, and resolving error records stay in the panel. For the Users view, the server derives last login from Firebase Auth and records device activity from accepted requests. If POS activity needs additional events, agree on a scoped, authenticated event contract with the backend owner. Keep audit events out of the error log.

### Report switches and capability keys

| Admin switch | Capability |
| --- | --- |
| Reports | `pos.reports` |
| Key reports | `pos.reports.overview.key_reports` |
| Sales & Customers | `pos.reports.sales_customers` |
| Finance & Accounting | `pos.reports.finance_accounting` |
| Inventory & Purchases | `pos.reports.inventory_purchases` |
| Business Operations | `pos.reports.business_operations` |

Use the [report policy catalog](functions/src/lib/report-policy.ts) for component keys, including GST summary, GSTR-1, GSTR-3B, GST analytics, and export. Apply parent restrictions to descendants even when a child is allowed. For offline checks, use capabilities from the verified ticket. Acknowledge the version from the signed `reportPolicy.v1.<version>` capability after the local policy takes effect. A business with explicit report controls can require a compatible app even when the global forced update switch is off.

## 3. Device identity, hardware, and connection status

| Field | What Android sends | Admin contract |
| --- | --- | --- |
| `deviceId` | The same stable, app-scoped device identifier on each request. Reuse and preserve existing IDs across app updates. | Required on entitlements, ticket, and acknowledgment. Also send it for notification fetch, push registration, and errors. Changing it can create a second row and consume a plan slot. |
| `appVersion` | Installed `BuildConfig.VERSION_NAME`, as a numeric version such as `1.4.0`. | In entitlements, ticket, acknowledgment, notification fetch, and error reports. The comparison for the current minimum version uses this value. |
| `model`, `androidVersion` | Android model and OS release from `Build.MODEL` and `Build.VERSION.RELEASE`. | Send with entitlements, acknowledgment, and notification fetch. Send these fields even if push permission is off. |
| `manufacturer`, `androidSdkInt`, `appVersionCode` | `Build.MANUFACTURER`, `Build.VERSION.SDK_INT`, and installed build number. | The same three endpoints accept these fields. Include `model`, `androidVersion`, and `appVersionCode` in error reports too. |

Use only the device metadata needed for support. Omit hardware serial numbers, IMEI, phone numbers, network addresses, and similar identifiers from device telemetry. The server records `lastSeenAt` and endpoint timestamps from accepted requests. `lastSyncAt` represents an acknowledgment. A device listed as recently connected has made a recent accepted request. The label does not imply a persistent connection. Use normal refresh traffic to report presence.

## 4. App updates and maintenance

- Read `appPolicy.minSupportedAppVersion`, `latestAppVersion`, `forceUpdate`, `maintenanceMode`, and `maintenanceMessage`. Check `enforcement.updateRequired`, `accessMode`, and `blockReason`. A below-minimum build can prompt for an update with forced updates off. When the server blocks for an update, disable POS access, including cached navigation and new background writes. Handle a report-policy compatibility block or `426` from ticket refresh as an update path too.
- Use a trusted Play Store listing or approved distribution link configured for the app. The current API has no `updateUrl` or minimum `versionCode` field. If the panel needs to manage either, add the field to the admin settings, backend validation, response contract, and Android parser together.
- After an upgrade or a maintenance change, fetch fresh entitlements before unlocking. Advance `versionName` for every release that must be enforceable under the current minimum-version policy. Verify that upgrading keeps the same device row and updates its displayed version.

## 5. Notification delivery

- Register with `POST /client/notifications/register` using `businessId`, `deviceId`, and the current Firebase Cloud Messaging token. Repeat when a token rotates or the active workspace changes. Process a push only for the matching signed-in user and workspace. Fetch its contents from `GET /client/notifications` with the same identity. Keep the existing authenticated polling fallback in the foreground.
- Text **Info** and **Warning** reminders and alerts use native Android notifications, with Warning given higher priority. If notification permission is unavailable, provide a compact in-app message when the app is open.
- **Urgent** and **any notice with an image** use an expanded Android notification. When MarkOS is open, show a centered card with a countdown from `displaySeconds`. The absolute `expiresAt` is the delivery cutoff. Start the countdown after the image loads or its bounded loading window ends. Show the text if the image cannot load. Send `POST /client/notifications/:id/dismiss` when the card closes or expires, and deduplicate delivery across push and polling.
- Verify scheduled delivery, audience targeting, cancellation, expired messages, notification permission disabled, and sign-out between receipt and display. Native notification presentation depends on Android and the user's channel settings.
- A notice may target one business or one device and its assigned signed-in user. Always include both the business and stable device IDs when fetching the content. Test with a second business, device, and user to confirm each targeted notice goes to the intended recipient.

## 6. Automatic errors and crash reporting

Use the existing authenticated **`POST /client/errors`** route. The server verifies the user's access and looks up the business name using `businessId`. The Android `message` is the description shown in the panel. A sync timeout could send this body.

```json
{
  "businessId": "test-business-id",
  "deviceId": "test-app-device-id",
  "appVersion": "1.4.0",
  "appVersionCode": 10400,
  "model": "Android device model",
  "androidVersion": "15",
  "eventId": "de305d54-75b4-431b-adb2-eb6b9e546014",
  "occurredAt": "2026-12-11T08:30:00.000Z",
  "severity": "ERROR",
  "code": "SYNC_TIMEOUT",
  "screen": "Billing",
  "message": "Invoice sync timed out. The records are still queued for upload.",
  "stackTrace": "Optional sanitized app stack frames"
}
```

1. Connect existing crash capture and actionable non-fatal error handlers to one reporter. Cover uncaught application crashes, persistent sync failures, and errors that interrupt billing or another key workflow. Keep regular validation and transient offline retries out of the error feed. Use `FATAL`, `ERROR`, or `WARN` and a stable code with a short description. Preserve the normal crash handler.
2. For a fatal crash, persist a small sanitized record locally and upload on relaunch or when the matching authenticated workspace reconnects. Never wait for the network in the crash handler. Capture the original account, business, device, app version, and event time before a workspace switch. Upload only under authorization for that same account and business. Crashes before a business can be identified can use the app's general crash diagnostics.
3. Use durable, bounded storage and background delivery. Generate an `eventId` once per occurrence, retain it across every retry, and keep queued events until accepted. Back off on network failures, `429`, and server errors. Handle expired credentials through the existing refresh flow. Discard or quarantine permanently invalid or unauthorized events. The panel groups matching errors per business and version when `eventId` is supplied. It tracks the latest 100 accepted event IDs per group to deduplicate retries.
4. Sanitize before persistence and upload. Omit auth tokens, passcodes, customer details, order contents, payment data, and raw request bodies. The API caps `message` at 1,000 characters and `stackTrace` at 4,000. Use `occurredAt` for the device event time and keep `metadata.correlationId` short. The server records receipt separately.
5. Confirm that accepted events appear in **Error Logs** and **Business Details → Business Error & Crash Logs**. Test offline capture followed by reconnect and relaunch. Verify that a queued error from Business A never appears under Business B. Keep crash capture and delivery failures from recursively reporting themselves.

## 7. Diagnostics and device support actions

Add **Run diagnostics** to the Android support area. Collect only safe results, using the actual workspace and the device's ordinary authorization. Run read-only checks and harmless refreshes. Skip checks that cannot safely run in the current state. Generate a stable support reference for each run and show it to the user, including when the report is waiting to upload.

- Poll `GET /client/support?businessId=...&deviceId=...` on foreground resume and normal workspace refresh. The response contains a pending command only when the current signed-in user matches the registered device. Stop polling for that workspace after sign-out, revocation, or switching business.
- Recognize only `CHECK_CONNECTION`, `REFRESH_ACCESS`, and `REGISTER_PUSH`. Persist completed command IDs until confirmation so a signal retried after an interrupted connection does not run twice. Never execute an expired command. For access refresh, confirm only after applying entitlements and sending the normal `POST /client/ack`.
- Submit `POST /client/support` with `businessId`, `deviceId`, and `diagnostic` for a manual diagnostic run. For an admin request, add `commandId` and `status` (`APPLIED` or `FAILED`). A completed `CHECK_CONNECTION` also needs the report. An optional `detail` explains a command failure. Work that the device has not confirmed remains **Pending** until the 15-minute command expires.
- The diagnostic contains `referenceId`, ISO `occurredAt`, and up to eight unique `checks`. Each check has an `id` (`network`, `auth`, `entitlements`, `ticket`, `ack`, `notifications`, `push`, or `sync`), `status` (`PASSED`, `FAILED`, or `SKIPPED`), optional HTTP `httpStatus`, and a sanitized `detail` up to 240 characters. A skipped optional check is a valid outcome. Capture connection failures locally so they can be reported once the device can reach the API.
- Support can search by reference under **Business Details → Connected devices** and open recent reports. Verify command expiry with the phone offline, successful confirmation after a real refresh, notification registration retry, and account changes between queueing and execution.

## 8. Integration sign-off

- [ ] Compare the Android checkout against every row above. Mark each row implemented, missing Android work, or blocked by a named backend change. Implement missing Android paths before sign-off and link the corresponding changes or test evidence.
- [ ] Test with a physical Android phone and a dedicated test business. Use the [localhost setup](README.md#localhost-with-live-firebase) with Firebase emulators off. The localhost web panel can call the hosted API. To verify new local Functions, point both clients to the same reachable test API and Firebase project. The existing APK may still point to the hosted API. On a phone, its own `localhost` is not the development computer.
- [ ] Record evidence for each admin action and the Android response. Include applied report policy acknowledgments, device model and upgraded app version, per-user logout, an offline ticket denial after reconnect, foreground and background image delivery, and an automatically reported crash with its business name and description.
- [ ] Test a timed override across its expiry boundary. Refresh entitlement when the signed ticket expires, even if the Firestore business document has not changed.
- [ ] Test Trash, restore, unarchive, and ownership recovery with disposable test records. Verify that a trashed business disappears from workspace discovery and that restoring it or its previous owner refreshes Android access without recreating the Firebase login.
