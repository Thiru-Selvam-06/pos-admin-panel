# Mark OS Admin Console — User Guide

## 1. Signing In
1. Open the Admin Console and navigate to `/login`.
2. Sign in with your administrator email/password or Google account.
3. Your account must have the Firebase custom claim `{"admin": true}` and an `ACTIVE` document in Firestore `admins/{uid}`.
4. If either requirement is missing, the console displays an access restriction notice and prevents data access.

## 2. Dashboard (`/`, `/dashboard`)
- **Summary Cards:** Shows total businesses, active/expiring/frozen subscriptions, and recent payments.
- **Quick Actions:** Create a business, assign a subscription, record a payment, or export all data as JSON.
- **Recent Activity & Payments:** Displays the latest 10 audit log entries and latest 10 payment records alongside distribution charts.

## 3. Businesses (`/businesses` & `/businesses/:id`)
- **Browse & Filter:** Filter businesses by status (`ALL`, `ACTIVE`, `SUSPENDED`, `ARCHIVED`) or search by name/email/ID. Pages show 50 records with cursor navigation.
- **Create Business:** Click **Create business**, enter Business Name (1–100 chars) and Owner Email.
- **Edit / Suspend / Resume / Transfer:** Available both inline in the table and on the Business Details page (`/businesses/:id`).
- **Business Details (`/businesses/:id`):** Shows business metadata, the linked POS account, and the current subscription in one view.

## 4. POS Account Management (`/businesses/:id`)
- **Create POS Account:** On a business without a linked account, click **Create POS Account**, enter email and password (minimum 6 characters). The newly provisioned **Firebase UID** is shown immediately after creation.
- **Update Email:** Click **Update email** to update both the Firestore account record and Firebase Auth user email.
- **Disable Account:** Click **Disable account** and confirm to disable POS login for that business.

## 5. Subscriptions (`/subscriptions`)
- **Status Tabs:** Filter by `ALL`, `PAID`, `TRIAL`, `EXPIRING`, or `FROZEN`.
- **Assign Subscription:** Click **Assign subscription**, choose a business, select a plan (`MONTHLY` 30d, `QUARTERLY` 90d, `YEARLY` 365d), pick a start date, and adjust duration if needed.
- **Lifecycle Actions:**
  - **Suspend:** Immediately sets expiry to now (`FROZEN`).
  - **Resume:** Extends a frozen subscription by 30 days.
  - **Renew:** Opens a modal to extend expiry by custom days with an optional note.

## 6. Phone Search (`/phone-search`)
- Enter a customer phone number in E.164 format (must start with `+` and contain 10–15 digits, e.g., `+918072167070`).
- Phone numbers are hashed server-side before querying the lookup index.
- Displays the matching subscription status and linked business details with a shortcut to open the Business Details page.

## 7. Payments (`/payments`)
- **Record Payment:** Click **Record payment**, select a business, enter amount (minimum `0.01`), currency (default `INR`), payment method (`CASH`, `UPI`, `CARD`, `BANK_TRANSFER`, `OTHER`), optional reference ID, and notes. Recording a payment atomically extends the business subscription by 30 days.
- **Reverse Payment:** Click **Reverse** on a completed payment, confirm the irreversible action, and provide a required reason. This creates a negative reversal entry and deducts 30 days from the subscription expiry.

## 8. Audit Logs (`/audit-logs`)
- Filter immutable audit logs by **Action**, **Actor** (admin email or UID), **Resource Type** (`business`, `account`, `subscription`, `payment`), and **Resource ID**.
- Click **View diff** on any entry to inspect `metadata`, `before`, and `after` JSON snapshots.
