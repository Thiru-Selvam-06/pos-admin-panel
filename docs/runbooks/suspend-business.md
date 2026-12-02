# Runbook: Suspend a Business

> **Project:** POS Admin Panel
> **Trigger:** A business violates terms of service, fails payment, or requests suspension
> **Owner:** Admin with `business.write` capability (SUPER_ADMIN or SUB_ADMIN)
> **Estimated time:** 5 minutes

---

## 1. Trigger Conditions

- Business requests account suspension
- Payment failure (subscription overdue)
- Terms of service violation
- Suspected fraudulent activity
- Regulatory or legal requirement

---

## 2. Prerequisites

- You are logged in to the Admin Web app as an admin with `business.write` capability
- The business ID to suspend is known
- Alternative: use the API directly

---

## 3. Procedure

### Option A: Via Admin Web App (Recommended)

1. Open the Admin Web app and navigate to **Businesses**.
2. Search for the business by name or ID.
3. Open the business detail page.
4. Click **Suspend Business**.
5. Confirm the suspension (this cannot be undone by the business owner).
6. The business status changes to `SUSPENDED`.
7. All staff members of the business lose access to the POS app immediately.

### Option B: Via API

```bash
# Get a valid Firebase ID token
TOKEN="<super-admin-id-token>"

# Suspend the business
curl -X PATCH "https://pos-admin-api.<subdomain>.workers.dev/api/v1/businesses/<businessId>" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "status": "SUSPENDED",
    "version": <current-version>
  }'
```

> **Note:** You must include the current `version` field to avoid a version conflict error. Get the current version from `GET /businesses/<businessId>` first.

---

## 4. Effects of Suspension

| Area | Effect |
|---|---|
| POS App | Staff cannot sign in; app shows "Business suspended" |
| Web Admin | Business admin cannot access business data |
| Subscriptions | Subscription remains active but business cannot operate |
| Payments | No new payments can be recorded |
| Data | All data is preserved; no deletion occurs |

> **Important:** Suspension is reversible. Archiving (status `ARCHIVED`) is terminal and cannot be reversed via the API.

---

## 5. Verification

1. Confirm the business status shows `SUSPENDED` in the admin dashboard.
2. Confirm staff members cannot sign in to the POS app.
3. Check the audit log for `business.updated` entry with status change to `SUSPENDED`.

---

## 6. Resume a Business

To reactivate a suspended business:

```bash
curl -X PATCH "https://pos-admin-api.<subdomain>.workers.dev/api/v1/businesses/<businessId>" \
  -H "Authorization: Bearer <admin-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "status": "ACTIVE",
    "version": <current-version>
  }'
```

Staff access is restored immediately upon reactivation.

---

## 7. Related Documents

- [add-admin.md](./add-admin.md) — Add new admin
- [backup.md](./backup.md) — Backup before suspension (recommended)
