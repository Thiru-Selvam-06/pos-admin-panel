# Firebase Project Setup — pos-control

> **Project:** POS Admin Panel
> **Tier:** Firebase Spark (free, $0/month)
> **Database:** Firestore (native mode)
> **Access:** Cloudflare Worker via service account + Firestore REST API

This guide walks through provisioning the Firebase project that stores admin, business, subscription, payment, and audit data.

---

## Prerequisites

- A Google account
- Firebase CLI installed: `npm install -g firebase-tools`
- Cloudflare account (for the Worker that accesses Firestore)

---

## Step 1: Create the Firebase Project

1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Click **Add project**.
3. Project name: `pos-control` (or your preferred name).
4. **Disable Google Analytics** (not needed; keeps the project on the free Spark plan).
5. Click **Create project**.

> **Note:** The identity project (Firebase Auth for admin login) is separate and already exists as `pos-development-7fa10`. The `pos-control` project is the **control project** that holds Firestore data accessed by the Worker.

---

## Step 2: Enable Firestore (Native Mode)

1. In the Firebase Console, navigate to **Build > Firestore Database**.
2. Click **Create database**.
3. Choose **Start in test mode** temporarily (we will replace rules immediately).
4. Select a location close to your users (recommended: `asia-south1` / Mumbai for India).
5. Click **Enable**.

---

## Step 3: Deploy Firestore Security Rules

The Worker is the only client that writes to Firestore. All client SDK access is read-only for admins. Deploy the zero-trust rules from the repository:

```bash
# From the repository root
firebase deploy --only firestore:rules
```

This uses `firestore.rules` at the repo root. Key rules:

| Collection | Access | Notes |
|---|---|---|
| `admins` | Admin read/write | Managed by Worker API |
| `businesses` | Admin read; owner write (bootstrap only) | Zero-trust RBAC |
| `subscriptions` | Admin read only | Writes via Cloud Functions |
| `subscriptionPayments` | Admin read only | Writes via Cloud Functions |
| `subscriptionPaymentCorrections` | Admin read only | Writes via Cloud Functions |
| `adminAuditLogs` | Admin read only | Server-written only |
| `subscriptionPhoneIndex` | Blocked completely | Server-side phone hashing |
| `users/{userId}` | Owner read/write only | User profile + membership index |

---

## Step 4: Create Firestore Indexes

Some queries require composite indexes. Deploy indexes from `firestore.indexes.json`:

```bash
# From the repository root
firebase deploy --only firestore:indexes
```

If `firestore.indexes.json` does not exist yet, create it with the indexes needed by the Worker (e.g., admins ordered by `createdAt`, businesses by `status`).

---

## Step 5: Create a Service Account

The Worker authenticates to Firestore using a service account with the `datastore` scope.

1. In the Firebase Console, go to **Project Settings > Service Accounts**.
2. Click **Generate new private key**.
3. Save the downloaded JSON file securely (e.g., `firebase-service-account.json`).
4. **Do not commit this file to git.** It is already covered by `.gitignore`.

The service account JSON contains:
- `client_email` — used as the JWT issuer/subject
- `private_key` — RSA PKCS#8 key used to sign the JWT
- `project_id` — your Firebase project ID

Grant the service account the **Cloud Datastore User** role (required for Firestore REST API access):
- Go to **IAM & Admin > IAM** in Google Cloud Console
- Find the service account and grant `roles/datastore.user`

---

## Step 6: Configure Firebase CLI

```bash
# From the repository root
firebase login
firebase use --add
# Select your pos-control project
```

---

## Free Tier Limits (Spark Plan)

| Resource | Limit | Notes |
|---|---|---|
| Firestore reads | 50,000/day | Monitor closely |
| Firestore writes | 20,000/day | Worker writes are batched |
| Firestore storage | 1 GiB | Sufficient for launch |
| Concurrent connections | 100 | Not relevant for Worker |

> **Warning:** If you exceed Spark limits, Firestore will reject requests. Set up billing alerts in Google Cloud Console.

---

## Verification

After setup, verify the Worker can read from Firestore:

```bash
curl -H "Authorization: Bearer $(gcloud auth print-access-token)" \
  "https://firestore.googleapis.com/v1/projects/pos-control/databases/(default)/documents/admins"
```

Expected: `200 OK` with an empty or populated `documents` array.
