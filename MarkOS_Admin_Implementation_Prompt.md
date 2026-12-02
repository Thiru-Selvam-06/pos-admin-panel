# MARK OS ADMIN PANEL — DESIGN-LED IMPLEMENTATION PROMPT

You are working on the existing Mark OS Android POS repository. Implement a separate, responsive web-based administration panel using the visual direction in this design kit.

**Design references to follow:** Open `index.html` first and inspect all five navigation screens: Dashboard, Businesses, Subscriptions, Payments and Activity. The `design-references/` folder contains screen captures of those views. Match the layout, spacing, typography hierarchy, sidebar, cards, tables, form treatment, colors and responsive behavior. Treat this as the visual target, not as an instruction to copy preview-only placeholder content into production.

**Critical data rule:** The design preview intentionally contains em dashes and empty states. It is not connected to Firebase and contains no customer, subscription, revenue or business sample records. The real implementation must show only information obtained from the existing Mark OS Firebase project. Never seed production with synthetic records, hardcode KPI values, fabricate charts, or display illustrative sample users as actual customers.

---

## 1. Start by understanding the existing repository

Inspect the repository and confirm the actual Firebase project configuration, Firestore collections, model fields, authentication behavior, security rules, Cloud Functions setup (if any), and Android business-registration flow before coding.

Existing project context found in the supplied repository includes Kotlin/Jetpack Compose, Firebase Authentication, Cloud Firestore, Firebase Storage, Room/offline POS operations, and cloud repositories such as `CloudAuthManager`, `CloudBusinessRegistrationRepository`, `CloudConnectionModels`, `CloudTenantSchema`, `CloudTeamAccessRepository`, `CloudUserProfileRepository`, and the existing synchronization foundation. Verify the current source before relying on any field or path named here.

A prior repository review identified these existing concepts and paths, which must be rechecked against source:

- `/users/{uid}`
- `/users/{uid}/private/contact`
- `/users/{uid}/businessMemberships/{businessId}`
- `/businesses/{businessId}`
- `/businesses/{businessId}/members/{uid}`
- `/businesses/{businessId}/outlets/{outletId}`
- `/businesses/{businessId}/outlets/{outletId}/records/{recordId}`
- `/businessInvitations/{invitationId}`
- Business plan tiers observed: `FREE`, `PRO`, `ENTERPRISE`

Do not assume that these paths or fields are complete or current. Read the real models and rules. Do not create a replacement data model for existing POS/business functionality.

## 2. Deliverables and repository structure

Create a separate admin website, preferably under `admin-web/`, and a trusted backend under `functions/` only if compatible with the repository's existing Firebase setup.

Preferred stack:

- React + TypeScript + Vite for the frontend.
- Existing Firebase project and Firestore as the data source.
- Firebase Authentication for admin sign-in.
- Firebase Cloud Functions + Firebase Admin SDK for privileged operations.
- Firebase Hosting or an equivalent static hosting target for the frontend.

Before adding `functions/`, check whether a Functions codebase already exists. Extend it if it does. Do not overwrite an existing Firebase configuration or introduce a second database.

The design kit is a reference package, not a production frontend implementation. Use its screen structure and visual system when building the actual React application.

## 3. Visual implementation — follow the design kit

Build these five pages, matching the provided references:

### A. Dashboard

- Fixed dark navy sidebar with Mark OS branding and five simple navigation items.
- Light grey application canvas and white bordered content panels.
- Compact top bar with breadcrumb and administrator identity.
- Four primary KPI cards: registered businesses, new businesses today, active subscriptions, subscription revenue.
- Business growth chart with selectable 7-day/30-day range.
- Subscription distribution for FREE / TRIAL / PRO / ENTERPRISE.
- Recent businesses and upcoming expirations sections.
- Clear loading, empty, permission-denied and data-fetch-error states.

### B. Businesses

- Registered business list.
- Search by business name, owner verified phone, and business ID.
- Filters for plan and business status.
- Columns for business, owner/phone, plan, registration date, status and subscription.
- Pagination and a business details view.
- Clearly distinguish the business contact number from the owner's Firebase-authenticated phone number.

### C. Subscriptions

- Four summary cards: active, trial, expiring in seven days and pending claim.
- Status filters: all, active, trial, pending claim, expired and suspended.
- Search by phone or business.
- Prominent `Add subscription` action.
- Details and action menu for each subscription.

### D. Payments

- Summary cards for confirmed collections this month/week, recorded outstanding balances and payment record count.
- Payment ledger table.
- Explicit notice that only Mark OS subscription payments are platform revenue. Merchant POS transactions must never be added to platform revenue.
- Do not present an amount as collected unless a confirmed payment ledger record exists.

### E. Activity

- Append-only administrative activity history.
- Search and filters for action/admin/date.
- Show actor, target, time and change summary.
- Activity records are created by trusted backend operations, never by direct browser writes.

### Shared style rules

- Match the light SaaS design in `index.html` and `design-references/`.
- Use the dark navy sidebar, restrained purple primary action, pale grey canvas, white panels, thin cool-grey borders and subtle shadows.
- Use compact but readable text and consistent spacing.
- Keep icon use restrained and consistent.
- Provide responsive tablet/mobile layouts; do not let tables or modals overflow the viewport.
- Implement real navigation, search, filters, pagination, dialogs, loading states and error handling. Do not leave decorative or inert controls.
- Do not introduce unrelated sections, dense analytics, elaborate role systems or complex charting infrastructure.

## 4. Admin authentication and authorization

- No public admin sign-up.
- Use Firebase Authentication.
- Grant administrator access through a trusted provisioning script or secured one-time administrative process that assigns a Firebase custom claim such as `admin: true`.
- All privileged backend functions must verify `context.auth` and the admin custom claim.
- A frontend route guard is for user experience only and is not security.
- Never check only an email string in the browser to authorize administrators.
- Never ship service-account JSON, Admin SDK credentials or private keys in frontend files, environment variables exposed to Vite, source control, or documentation.
- Provide a secure, documented first-admin provisioning process.

## 5. Subscription assignment by mobile number — primary business requirement

The administrator must be able to assign a subscription by entering a customer's mobile number, even before the customer has created an account in the mobile app.

### Admin create-subscription form

Required:

- Mobile number, normalized to E.164.
- Plan: PRO or ENTERPRISE; also support a trial entitlement.
- Start date.
- Duration or explicit expiry date.

Optional:

- Amount charged.
- Amount received.
- Currency (use the application's configured currency; do not infer a payment amount).
- Payment method/reference.
- Internal note.

Validate phone format and prevent conflicting active entitlements. Do not silently overwrite or merge an existing subscription. Define and test the expected renewal/extension behavior.

### Pending claim flow

1. Admin enters a normalized phone number and assigns a plan.
2. A trusted backend function writes the subscription and a private phone lookup index transactionally.
3. If no matching registered owner exists, the subscription remains `PENDING_CLAIM`.
4. The customer signs in to the mobile app and verifies that exact phone number using Firebase Authentication.
5. The mobile app calls a trusted callable function with the authenticated Firebase context.
6. The backend reads the verified `phone_number` claim from the Firebase ID token / Admin SDK user record. Never trust a phone number passed in the request body or merely entered in a profile field.
7. The backend securely claims the pending subscription for that UID, with transaction/locking protection against two accounts racing to claim it.
8. If the owner has no business yet, retain the entitlement in a pending-business state.
9. Once an eligible business is created, link the subscription to the correct business and update the authoritative business plan using Admin SDK after validating owner UID and business ownership.
10. The app refreshes entitlement state from the backend.

Never automatically merge different Firebase UIDs. If a phone number is already associated with another UID, reject the claim and require a safe manual resolution process.

### Existing authentication compatibility

The Android app supports Google Sign-In as well as phone OTP. Preserve both. For a Google-authenticated account without a verified phone, use Firebase's account phone-linking process while preserving the same UID. Do not force account recreation or silently create a duplicate user. If a user cannot link a phone because it belongs to a different account, stop and show a clear recovery path rather than merging accounts.

### Multiple businesses

The existing app supports multiple businesses per user and appears to store `planTier` on a business. Verify this in source. An entitlement must be assigned to one intended business:

- If the account has exactly one eligible business, link only when the business owner matches the claimed UID.
- If there are multiple eligible businesses, require an explicit business selection.
- If there are no businesses, retain the subscription until business registration.
- Do not spread a single subscription to every business owned by the user.
- Staff/member accounts must not claim an owner's subscription for a business they do not own.

### Subscription lifecycle

Support these statuses (adjust naming only if existing conventions require it):

- `PENDING_CLAIM`
- `PENDING_BUSINESS`
- `TRIAL`
- `ACTIVE`
- `EXPIRED`
- `SUSPENDED`
- `CANCELLED`

FREE is the default business plan without a paid entitlement. Trial is a subscription state, not necessarily an extra business plan tier.

Admin actions:

- Create.
- Extend/renew.
- Change plan.
- Suspend.
- Reactivate.
- Cancel.
- Inspect history.
- View linked account and business.

Do not permanently delete subscriptions or their history.

Backend access decisions must check the actual expiry timestamp and status using server time. Do not trust a status cached only in the browser.

## 6. Data model and privileged operations

Propose the smallest additional Firestore schema after inspecting existing documents and conventions. The following is a suggested model, not permission to duplicate an existing source of truth:

`subscriptions/{subscriptionId}`

- subscriptionId
- phoneE164
- phoneHash (if needed for private lookup)
- ownerUid (nullable before claim)
- businessId (nullable before business binding)
- planTier
- status
- startsAt
- expiresAt
- amountChargedMinor
- currencyCode
- createdAt
- updatedAt
- createdByAdminUid

A private index such as `subscriptionPhoneIndex/{phoneHash}` may be used for lookup. It must not be readable by normal clients. Hash the normalized phone server-side (for example SHA-256); never use a client-supplied hash as proof of identity. Keep index updates transactionally consistent with subscription changes.

`subscriptionPayments/{paymentId}`

- paymentId
- subscriptionId
- amountReceivedMinor
- currencyCode
- paymentMethod
- paymentReference
- receivedAt
- recordedByAdminUid
- createdAt

`adminAuditLogs/{logId}`

- action
- targetSubscriptionId
- targetBusinessId
- actorAdminUid
- timestamp
- relevant before/after status and change metadata

Use integer minor units for currency arithmetic and an explicit currency code. Do not invent pricing. Preserve payment history on renewals and plan changes.

Create all sensitive data through trusted Cloud Functions using Firebase Admin SDK. Do not let the browser directly write subscription documents, phone indexes, payments or audit logs. Use server timestamps and Firestore transactions/batches where appropriate. Prevent concurrent duplicate assignment and race conditions.

## 7. Revenue and dashboard data definitions

All metrics must be based on real Firestore records and documented definitions:

- Registered businesses: count real business documents using the repository's actual business lifecycle rules.
- Registered app accounts: count real Firebase users or a supported trusted aggregate, not business documents.
- New businesses today: business creation timestamp within the user's configured reporting timezone/day.
- Yesterday comparison: previous calendar day, same timezone.
- Weekly comparison: current seven-day period versus the immediately preceding seven-day period, with clear labels.
- Paid subscriptions: currently entitled PRO/ENTERPRISE subscriptions that are valid according to status and timestamps.
- Trial: valid trial entitlements.
- Free: businesses actually on the FREE tier.
- Expiring soon: valid subscriptions whose expiry is within the defined seven-day or thirty-day window.
- Platform revenue: sum of confirmed records in `subscriptionPayments` only.
- Outstanding balance: only if charged amount and received amount are both explicitly recorded and the business rule for partial payments is defined.

Merchant sales, POS bills, customer collections, cashbook data, stock purchases or merchant-level revenue are not platform subscription revenue. Do not mix these data sources.

Handle empty collections and zero previous-period values without `NaN`, `Infinity` or misleading percentages. Distinguish a legitimate zero from a data-fetch failure. Show a clear error state when data cannot be retrieved.

Use bounded queries and appropriate Firestore indexes. Avoid scanning every POS record for dashboard analytics. If a trusted aggregate is required for scale, define how it is updated from real source records and how it is reconciled; do not seed or fabricate it.

## 8. Firestore security and tenant isolation

Read the existing Firestore rules before editing. Preserve current authorization behavior and multi-tenant isolation.

- Normal clients cannot upgrade their own business plan.
- Normal clients cannot create PRO/ENTERPRISE businesses directly.
- Normal clients cannot create or edit subscription documents.
- Normal clients cannot access the global phone lookup index.
- Normal clients cannot read or write admin payment records.
- Normal clients cannot create or modify admin audit logs.
- Do not add a global `/users` list permission.
- Do not weaken business owner/member access rules.
- Do not grant staff access to owner-only subscription administration.
- Do not make the admin frontend a direct Firestore superuser.

Admin SDK operations bypass Firestore rules, so every function must independently validate administrator claims and every mobile callable must validate authenticated ownership and verified phone identity.

Add tests for rules and callable-function authorization.

## 9. Android integration — only the smallest necessary changes

Integrate subscription claiming and entitlement refresh into the existing app without disturbing POS functionality.

Reuse existing authentication, cloud repositories, models, registration flow and callable Functions setup after inspecting the actual code. Add only the minimum new entitlement model/repository and Cloud Function operations required.

Expected sequence:

1. User authenticates as today.
2. App determines whether Firebase Authentication has a verified phone number.
3. App requests subscription status from the backend.
4. Backend uses the verified Firebase phone claim to locate/claim a matching entitlement.
5. If there is no subscription, preserve the current FREE behavior.
6. If a valid subscription is pending claim, associate it securely with the UID.
7. If no business exists, store pending business association.
8. On business registration, link only after backend ownership validation.
9. Backend updates the authoritative plan tier and returns current entitlement status/expiry.
10. App refreshes entitlement when online and applies an appropriate cached state while offline.

Preserve local-only mode, Google Sign-In, Phone OTP, existing Firebase sessions, business registration, multiple businesses, staff memberships, Room database, sync behavior, POS operations and existing UI flows. Do not change sales, stock, accounting, customer or transaction calculations. Do not introduce payment processing in the mobile app.

Before editing Android code, identify the exact integration points and state why each file must change. Do not broadly refactor existing repositories.

## 10. Payments — manual ledger only

There is no subscription payment gateway in scope. Do not add or simulate one.

Allow an admin to record confirmed payments manually. Record amount, currency, method, reference, date, subscription, business/phone where relevant and the recording admin. Record partial collections correctly. Revenue counts only confirmed collections. Do not count amount charged as revenue until an actual received-payment record is saved.

Do not allow editing/deleting historical payment records without an explicit audited correction/void flow. Do not silently overwrite old payments during renewals.

## 11. Tests and verification

Use Firebase Emulator Suite for isolated tests. Never seed test users, businesses, subscriptions or payment records into the live Firebase project.

Backend/security test cases:

- Unauthenticated admin request is rejected.
- Normal authenticated user cannot access admin functions.
- Admin claim can create a subscription.
- Invalid phone is rejected.
- Duplicate/conflicting active assignment is rejected.
- Subscription can be created before account registration.
- Only a verified matching Firebase phone can claim.
- Request-body phone cannot override token phone claim.
- Wrong or unverified phone cannot claim.
- One phone cannot be silently claimed by two UIDs.
- Already-linked phone/UID conflict is rejected safely.
- Staff cannot attach subscription to an unrelated business.
- Business owner UID is validated.
- Multiple business selection is handled explicitly.
- A pending-business entitlement remains pending until business creation.
- Expired/cancelled/suspended subscriptions do not grant access.
- Renewal preserves historical payment records.
- Concurrent create/claim requests do not create duplicate entitlement state.
- Client cannot modify `planTier` or write protected collections.
- Each admin operation generates an audit log.

Dashboard tests:

- Today and yesterday counts use the correct timezone/day boundaries.
- Weekly comparison uses equal-length periods.
- Empty datasets display an honest empty/zero state.
- Zero previous-period value never produces Infinity/NaN.
- Revenue aggregates confirmed platform subscription payments only.
- Merchant POS transactions never enter platform revenue.
- Expiry windows and timezone boundaries are correct.
- Data-fetch failure is not rendered as zero.

Frontend tests:

- Navigation between five pages.
- Loading, empty, error and permission-denied states.
- Search, filters and pagination.
- Add-subscription validation and confirmation.
- Cancel/suspend/reactivate/renew confirmations.
- Responsive layout and modal behavior.

Android regression:

- Google authentication unchanged.
- Phone OTP unchanged.
- Verified phone claim works.
- Existing business owner receives correct entitlement.
- New business receives pending entitlement after secure linking.
- Multiple businesses do not receive accidental shared entitlement.
- Expiry is enforced on refresh.
- Local-only mode and offline operations still work.
- Existing sync and tenant isolation still work.

Run a finite set of focused tests and report exact commands and results. Never claim tests passed unless they were run successfully. Document any Firebase Console setup or deployment action that requires a human with project access.

## 12. Documentation

Create `ADMIN_PANEL_SETUP.md` with:

1. Architecture and data flow.
2. Frontend prerequisites and local setup.
3. Functions prerequisites and setup.
4. Environment/configuration values, with no secrets.
5. Secure first-admin provisioning.
6. Firestore rules and indexes deployment.
7. Functions deployment.
8. Frontend build/deployment.
9. Adding a subscription by phone number.
10. Customer verified-phone claim flow.
11. Business linking and multi-business behavior.
12. Renewal, suspension, cancellation and expiry.
13. Manual payment recording and revenue definitions.
14. Emulator test instructions.
15. Troubleshooting and rollback considerations.

Update the root README with a concise link to the admin setup guide; do not remove existing Android instructions.

## 13. Scope discipline

- Do not rebuild the Android app.
- Do not replace Firebase or introduce another database.
- Do not add fabricated or synthetic production data.
- Do not modify unrelated POS workflows.
- Do not weaken Firestore rules.
- Do not add a payment gateway.
- Do not add unnecessary analytics pipelines, billing frameworks, complex RBAC, or extra pages.
- Do not silently change existing schemas.
- Do not repeatedly run broad audits without implementing.
- First perform one focused repository/impact review, then implement, test and document.
- If an existing source model conflicts with a suggestion in this prompt, preserve the actual repository contract and explain the adjustment in the handoff notes.

## 14. Acceptance criteria

The work is complete when:

1. The five real admin pages visually match this design kit.
2. Admin login is protected by server-verified admin authorization.
3. Every visible metric and table is backed by actual Firebase data.
4. The admin can grant a subscription to a phone number before app registration.
5. Only the same verified Firebase phone can claim it.
6. Business linking validates ownership and handles multiple businesses safely.
7. Renewal, expiry, suspension and cancellation are functional and audited.
8. Only confirmed platform subscription payment records count as platform revenue.
9. Existing Android POS, authentication, offline mode and sync remain intact.
10. Relevant automated tests pass, with actual command output summarized.
11. `ADMIN_PANEL_SETUP.md` enables another developer to set up the system.

Implement the smallest secure and maintainable system that meets the above. Prioritize data correctness, access control, and the subscription phone-claim flow over optional UI embellishments.
