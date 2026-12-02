# Runbook: Recover from Last Admin Lockout

> **Project:** POS Admin Panel
> **Trigger:** The only admin with `admin.manage` is disabled, deleted, or locked out
> **Owner:** SUPER_ADMIN (emergency recovery via Firebase Console)
> **Estimated time:** 20–30 minutes

---

## 1. Trigger Conditions

- No active admin with `admin.manage` capability exists
- The last admin was accidentally disabled or deleted
- All admins are locked out (e.g., Firebase Auth issue)
- Emergency access is required

---

## 2. Why This Happens

The system has **last-admin protection**:
- You cannot disable or delete the last active admin with `admin.manage` via the API.
- However, lockout can still occur if:
  - The admin's Firebase Auth account is disabled directly in Firebase Console
  - The admin document in Firestore is modified directly (bypassing the API)
  - All admins lose access to their email/password

---

## 3. Recovery Procedure

### Step 1: Access Firebase Console

1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Select the identity project (`pos-development-7fa10`).
3. Navigate to **Authentication > Users**.

### Step 2: Create or Reactivate an Admin User

**Option A: Re-enable an existing disabled user**
1. Find the disabled admin user.
2. Click the three-dot menu > **Disable/Enable** to re-enable.
3. Reset the password if needed: **Reset password**.

**Option B: Create a new admin user**
1. Click **Add user**.
2. Enter email and password.
3. Enable email verification.
4. Note the user's UID.

### Step 3: Set the Admin Custom Claim

1. Select the user.
2. In **Custom claims**, add:
   ```json
   { "admin": true }
   ```
3. Save.

> **Note:** The custom claim is required for the Worker's auth middleware to recognize the user as an admin.

### Step 4: Create the Admin Document in Firestore

1. Go to **Firestore Database** in the `pos-control` project.
2. Navigate to the `admins` collection.
3. Click **Add document**.
4. Document ID = the Firebase Auth UID from Step 2.
5. Add the following fields:

| Field | Value |
|---|---|
| `uid` | `<firebase-auth-uid>` |
| `email` | `<admin-email>` |
| `role` | `SUPER_ADMIN` |
| `capabilities` | `["business.read", "business.write", "business.transfer", "subscription.read", "subscription.assign", "plan.read", "plan.write", "payment.read", "payment.record", "admin.read", "admin.manage", "audit.read", "audit.delete", "export.run"]` |
| `status` | `ACTIVE` |
| `parentAdminId` | `null` |
| `createdAt` | `<current-timestamp>` |
| `version` | `1` |

6. Click **Save**.

### Step 5: Verify Access

1. Open the Admin Web app.
2. Sign in with the recovered credentials.
3. Confirm you can access **Admin Management** and other admin features.
4. Create at least one more admin with `admin.manage` to prevent future lockout.

---

## 4. Alternative: Via Firebase Admin SDK (Script)

If you have service account access:

```bash
node -e "
const admin = require('firebase-admin');
const serviceAccount = require('./path/to/service-account.json');

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount),
  projectId: 'pos-development-7fa10',
});

async function recover() {
  // Create or update user
  let user;
  try {
    user = await admin.auth().getUserByEmail('emergency-admin@example.com');
  } catch {
    user = await admin.auth().createUser({
      email: 'emergency-admin@example.com',
      password: 'EmergencyPass123!',
      emailVerified: true,
    });
  }

  await admin.auth().setCustomUserClaims(user.uid, { admin: true });
  console.log('User:', user.uid, 'with admin claim');

  // Create admin doc in control project
  const controlApp = admin.initializeApp({
    credential: admin.credential.cert(serviceAccount),
    projectId: 'pos-control',
  }, 'control');

  const db = controlApp.firestore();
  await db.doc('admins/' + user.uid).set({
    uid: user.uid,
    email: 'emergency-admin@example.com',
    role: 'SUPER_ADMIN',
    capabilities: ['*'], // or full list
    status: 'ACTIVE',
    parentAdminId: null,
    createdAt: new Date().toISOString(),
    version: 1,
  });
  console.log('Admin document created');
}

recover().catch(console.error);
"
```

---

## 5. Prevention

1. **Always maintain at least 2 active admins** with `admin.manage` capability.
2. **Never disable the last admin** — the API prevents this, but direct Firebase Console changes can bypass it.
3. **Document admin credentials** in a secure password manager.
4. **Set up monitoring** to alert if the number of active admins with `admin.manage` drops to 1.
5. **Use break-glass accounts** — keep an emergency admin account credentials in a sealed envelope / secure vault.

---

## 6. Verification

1. Sign in as the recovered admin.
2. Confirm `admin.manage` capability is present.
3. Create a second admin with `admin.manage`.
4. Confirm the second admin can also manage admins.

---

## 7. Related Documents

- [add-admin.md](./add-admin.md) — Add new admin (for creating the second admin)
- [monitoring-setup.md](./monitoring-setup.md) — Set up alerts for admin count
