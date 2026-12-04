# Frontend API Usage Guide

**Base URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api` (overridable via `VITE_CF_API_URL`)  
**Client Modules:**
- `admin-web/src/lib/functions-api-client.ts` — Core HTTP client (`apiGet`, `apiPost`, `apiPatch`, `apiDelete`, `ApiHttpError`, `functionsApiClient`)
- `admin-web/src/lib/api-client.ts` — Domain-typed wrapper functions consumed by React hooks and pages
- `admin-web/src/types/api.ts` — TypeScript request/response contracts matching `functions/src/types/index.ts`

---

## Authentication & Request Headers

Every authenticated endpoint receives:
```http
Authorization: Bearer <Firebase ID Token>
Content-Type: application/json
```

Tokens are retrieved dynamically via `auth.currentUser.getIdToken()`.

### Error Handling (`ApiHttpError`)
- **401 Unauthorized:** Triggers the registered `unauthorizedHandler` in `AuthProvider`, signing the user out and redirecting to `/login`.
- **403 Forbidden:** Surfaces `Permission denied: <server error>`.
- **404 Not Found:** Surfaces `Requested resource was not found.` (or returns `null` for `GET /businesses/:id/account`, `GET /subscriptions/:id`, and `GET /subscriptions/search/phone`).
- **500+ Server Error:** Surfaces `Server error: <server error>`.

---

## Endpoint Mapping

| Feature | Method & Path | Frontend Method | Used In |
| --- | --- | --- | --- |
| Health check | `GET /health` | `checkHealth()` | Diagnostics / smoke test |
| Admin profile | `GET /me` | `getMe()` | `AuthProvider.tsx` |
| List businesses | `GET /businesses?limit&cursor&status` | `listBusinesses()` / `useBusinesses()` | `Dashboard.tsx`, `Businesses.tsx`, `Subscriptions.tsx`, `Payments.tsx`, `AddSubscriptionModal.tsx`, `RecordPaymentModal.tsx` |
| Get business | `GET /businesses/:id` | `getBusiness()` / `useBusiness()` | `BusinessDetails.tsx`, `PhoneSearch.tsx` |
| Create business | `POST /businesses` | `createBusiness()` | `CreateBusinessModal.tsx` (`Dashboard.tsx`, `Businesses.tsx`) |
| Update business | `PATCH /businesses/:id` | `updateBusiness()` | `EditBusinessModal` (`Businesses.tsx`, `BusinessDetails.tsx`) |
| Suspend business | `POST /businesses/:id/suspend` | `suspendBusiness()` | `Businesses.tsx`, `BusinessDetails.tsx` |
| Resume business | `POST /businesses/:id/resume` | `resumeBusiness()` | `Businesses.tsx`, `BusinessDetails.tsx` |
| Transfer business | `POST /businesses/:id/transfer` | `transferBusiness()` | `TransferBusinessModal` (`Businesses.tsx`, `BusinessDetails.tsx`) |
| Get POS account | `GET /businesses/:id/account` | `getAccount()` / `useAccount()` | `BusinessDetails.tsx` |
| Create POS account | `POST /businesses/:id/account` | `createAccount()` | `CreateAccountModal` (`BusinessDetails.tsx`) |
| Update POS account | `PATCH /businesses/:id/account` | `updateAccount()` | `UpdateAccountEmailModal` (`BusinessDetails.tsx`) |
| Disable POS account | `POST /businesses/:id/account/disable` | `disableAccount()` | `BusinessDetails.tsx` |
| List subscriptions | `GET /subscriptions?limit&cursor&status` | `listSubscriptions()` / `useSubscriptions()` | `Dashboard.tsx`, `Subscriptions.tsx` |
| Get subscription | `GET /subscriptions/:id` | `getSubscription()` / `useSubscription()` | `BusinessDetails.tsx` |
| Assign subscription | `POST /subscriptions` | `assignSubscription()` | `AddSubscriptionModal.tsx` (`Dashboard.tsx`, `Subscriptions.tsx`, `BusinessDetails.tsx`) |
| Suspend subscription | `POST /subscriptions/:id/suspend` | `suspendSubscription()` | `Subscriptions.tsx`, `BusinessDetails.tsx` |
| Resume subscription | `POST /subscriptions/:id/resume` | `resumeSubscription()` | `Subscriptions.tsx`, `BusinessDetails.tsx` |
| Renew subscription | `POST /subscriptions/:id/renew` | `renewSubscription()` | `Subscriptions.tsx`, `BusinessDetails.tsx` |
| Phone search | `GET /subscriptions/search/phone?phoneE164=...` | `searchSubscriptionByPhone()` | `PhoneSearch.tsx` |
| List payments | `GET /payments?limit&cursor&businessId&currency&isReversal` | `listPayments()` / `usePayments()` | `Dashboard.tsx`, `Payments.tsx` |
| Record payment | `POST /payments` | `recordPayment()` | `RecordPaymentModal.tsx` (`Dashboard.tsx`, `Payments.tsx`) |
| Reverse payment | `POST /payments/:id/reverse` | `reversePayment()` | `Payments.tsx` |
| Query audit logs | `GET /audit?action&actor&resourceType&resourceId&limit&cursor` | `listAuditLogs()` / `useAuditLogs()` | `Dashboard.tsx`, `AuditLogs.tsx`, `Activity.tsx` |
| Export JSON | `GET /export` | `exportData()` / `useExportData()` | `Dashboard.tsx` |
| Delete old audit logs | `DELETE /audit` | `deleteAuditLogs()` / `useDeleteAuditLogs()` | `AuditLogs.tsx` |
| List / create / update / delete admins | `GET/POST/PATCH/DELETE /admins*` | `listAdmins()`, `createAdmin()`, `updateAdmin()`, `deleteAdmin()` | `AdminManagement.tsx` |
| Dynamic plans & versions | `GET/POST/PATCH /plans*` | `listPlans()`, `createPlan()`, `createPlanVersion()`, `publishPlanVersion()`, `deprecatePlanVersion()` | `PlanEditor.tsx`, `AddSubscriptionModal.tsx` |
| Entitlement catalog | `GET/PUT /config/catalog` | `getEntitlementCatalog()` | `PlanEditor` / `Config` |
| Offline entitlement ticket | `POST /pos/ticket` | `issueTicket()` | `Tickets.tsx` |
| Aggregated stats & health metrics | `GET /stats`, `GET /health/metrics` | `getStats()`, `getHealthMetrics()` | `Dashboard.tsx` / diagnostics |
