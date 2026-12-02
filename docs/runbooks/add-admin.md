# Runbook: Add New Admin

> **Project:** POS Admin Panel
> **Trigger:** A new administrator needs access to the Admin Panel
> **Owner:** Super Admin (or any admin with `admin.manage` capability)
> **Estimated time:** 5 minutes

---

## 1. Trigger Conditions

- A new staff member joins the admin team
- An existing admin needs a new account (e.g., after device loss)
- A role-based access request is approved

---

## 2. Prerequisites

- You are logged in to the Admin Web app as an admin with the `admin.manage` capability (SUPER_ADMIN or SUB_ADMIN with admin.manage)
- The new admin has a valid email address
- Firebase Auth is configured in the identity project (`pos-development-7fa10`)

---

## 3. Procedure

### Option A: Via Admin Web App (Recommended)

1. Open the Admin Web app and navigate to **Admin Management**.
2. Click **Add Admin**.
3. Enter the new admin's email address.
4. Select a role:
   - **SUPER_ADMIN** — Full system access (all 14 capabilities)
   - **SUB_ADMIN** — Manage businesses and subscriptions (9 capabilities)
   - **WORKER** — Read-only access (4 capabilities)
5. Click **Create**.
6. The system sends a password reset email to the new admin.
7. The new admin sets their password and signs in.

### Option B: Via API (Automation / Script)

```bash
# Get a valid Firebase ID token for your admin account
TOKEN=$(curl -s -X POST "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=<API_KEY>" \
  -H "Content-Type: application/json" \
  -d '{"email":"<your-email>","password":"<your-password>","returnSecureToken":true}' \
  | jq -r '.idToken')

# Create the new admin
curl -X POST "https://pos-admin-api.<subdomain>.workers.dev/api/v1/admins" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "uid": "<firebase-auth-uid>",
    "email": "new-admin@example.com",
    "role": "SUPER_ADMIN",
    "capabilities": ["business.read", "admin.read", "audit.read"],
    "status": "ACTIVE"
  }'
```

> **Note:** The `uid` must match the Firebase Auth user UID. Create the Firebase Auth user first via the Firebase Console or Admin SDK, then create the admin document via the API.

---

## 4. Capability Rules

- A creator cannot grant capabilities they do not possess.
  - Example: A WORKER cannot create a SUPER_ADMIN.
  - Example: A SUB_ADMIN cannot grant `admin.manage`.
- The `admin.manage` capability is required to create, update, or delete admins.
- The `admin.read` capability is required to list admins.

| Role | Can Create Admin? | Max Role They Can Assign |
|---|---|---|
| SUPER_ADMIN | Yes | SUPER_ADMIN |
| SUB_ADMIN | Yes (if `admin.manage`) | SUB_ADMIN |
| WORKER | No | N/A |

---

## 5. Verification

1. Sign out and sign back in as the new admin.
2. Confirm the new admin can see the expected menu items based on their role.
3. Confirm the new admin appears in the admin list (`GET /admins`).
4. Check the audit log for `admin.created` entry.

---

## 6. Rollback

If the admin was created in error:

1. Sign in as a SUPER_ADMIN.
2. Go to **Admin Management**, find the admin, and set status to `DISABLED`.
3. Or delete via API:

```bash
curl -X DELETE "https://pos-admin-api.<subdomain>.workers.dev/api/v1/admins/<uid>" \
  -H "Authorization: Bearer <super-admin-token>"
```

> **Last-admin protection:** The system prevents disabling or deleting the last active admin with `admin.manage`. If this is the only admin, create a second admin first.

---

## 7. Related Documents

- [keys-generation.md](../deployment/keys-generation.md) — Ticket signing keys
- [rotate-keys.md](./rotate-keys.md) — Key rotation
- [last-admin-lockout.md](./last-admin-lockout.md) — Recover from lockout
