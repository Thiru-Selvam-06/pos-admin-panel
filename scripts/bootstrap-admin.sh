#!/usr/bin/env bash
#
# bootstrap-admin.sh
# ------------------
# Bootstrap the first admin user for the POS Admin Panel.
#
# This script:
#   1. Creates a Firebase Auth user (admin) in the IDENTITY project.
#   2. Sets the `admin: true` custom claim on that user.
#   3. Creates an admin document in Firestore (CONTROL project) via REST API.
#
# Prerequisites:
#   - Firebase project pos-control (control project) set up
#   - Firebase project pos-development-7fa10 (identity project) set up
#   - Service account JSON for pos-control (FIREBASE_SERVICE_ACCOUNT_JSON)
#   - Firebase Admin SDK Node.js package (firebase-admin)
#   - Node.js installed
#
# Usage:
#   chmod +x scripts/bootstrap-admin.sh
#   ./scripts/bootstrap-admin.sh
#
# Environment variables (or export before running):
#   FIREBASE_SERVICE_ACCOUNT_JSON  - Full service account JSON (control project)
#   FIREBASE_PROJECT_ID            - Control project ID (default: pos-control)
#   FIREBASE_IDENTITY_PROJECT_ID   - Identity project ID (default: pos-development-7fa10)
#   ADMIN_EMAIL                    - Admin email (prompted if not set)
#   ADMIN_PASSWORD                 - Admin password (prompted if not set)
# ---------------------------------------------------------------------------
set -euo pipefail

# ---------------------------------------------------------------------------
# Defaults
# ---------------------------------------------------------------------------
CONTROL_PROJECT_ID="${FIREBASE_PROJECT_ID:-pos-control}"
IDENTITY_PROJECT_ID="${FIREBASE_IDENTITY_PROJECT_ID:-pos-development-7fa10}"

echo "============================================================"
echo "  POS Admin Panel - Bootstrap First Admin"
echo "============================================================"
echo ""
echo "Control project (Firestore):  ${CONTROL_PROJECT_ID}"
echo "Identity project (Auth):      ${IDENTITY_PROJECT_ID}"
echo ""

# ---------------------------------------------------------------------------
# Check prerequisites
# ---------------------------------------------------------------------------
if ! command -v node >/dev/null 2>&1; then
  echo "ERROR: node is not installed. Please install Node.js and retry."
  exit 1
fi

if [ -z "${FIREBASE_SERVICE_ACCOUNT_JSON:-}" ]; then
  echo "ERROR: FIREBASE_SERVICE_ACCOUNT_JSON environment variable is not set."
  echo ""
  echo "Export the full service account JSON and retry:"
  echo "  export FIREBASE_SERVICE_ACCOUNT_JSON='$(cat /path/to/service-account.json)'"
  exit 1
fi

# ---------------------------------------------------------------------------
# Prompt for admin credentials if not provided
# ---------------------------------------------------------------------------
ADMIN_EMAIL="${ADMIN_EMAIL:-}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-}"

if [ -z "${ADMIN_EMAIL}" ]; then
  read -rp "Admin email: " ADMIN_EMAIL
fi

if [ -z "${ADMIN_PASSWORD}" ]; then
  read -rsp "Admin password: " ADMIN_PASSWORD
  echo ""
fi

if [ -z "${ADMIN_EMAIL}" ] || [ -z "${ADMIN_PASSWORD}" ]; then
  echo "ERROR: Admin email and password are required."
  exit 1
fi

# ---------------------------------------------------------------------------
# Run the bootstrap via Node.js (Firebase Admin SDK)
# ---------------------------------------------------------------------------
echo ""
echo "Creating admin user..."

node -e "
const admin = require('firebase-admin');

const serviceAccount = JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT_JSON);

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount),
  projectId: process.env.FIREBASE_PROJECT_ID || '${CONTROL_PROJECT_ID}',
});

const auth = admin.auth();
const firestore = admin.firestore();

async function bootstrap() {
  let userRecord;

  // 1. Create (or find) the Firebase Auth user in the identity project
  try {
    userRecord = await auth.getUserByEmail(process.env.ADMIN_EMAIL);
    console.log('Auth user already exists:', userRecord.uid);
  } catch (e) {
    userRecord = await auth.createUser({
      email: process.env.ADMIN_EMAIL,
      password: process.env.ADMIN_PASSWORD,
      emailVerified: true,
    });
    console.log('Created auth user:', userRecord.uid);
  }

  const uid = userRecord.uid;

  // 2. Set the admin custom claim
  await auth.setCustomUserClaims(uid, { admin: true });
  console.log('Set admin claim for:', uid);

  // 3. Create the admin document in Firestore (control project)
  const now = new Date().toISOString();
  const adminDoc = {
    uid,
    email: process.env.ADMIN_EMAIL,
    role: 'SUPER_ADMIN',
    capabilities: [
      'business.read', 'business.write', 'business.transfer',
      'subscription.read', 'subscription.assign',
      'plan.read', 'plan.write',
      'payment.read', 'payment.record',
      'admin.read', 'admin.manage',
      'audit.read', 'audit.delete',
      'export.run',
    ],
    status: 'ACTIVE',
    parentAdminId: null,
    createdAt: now,
    version: 1,
  };

  await firestore.doc('admins/' + uid).set(adminDoc);
  console.log('Created Firestore admin document: admins/' + uid);

  console.log('');
  console.log('============================================================');
  echo '  Bootstrap complete'
  echo '============================================================';
  echo ''
  console.log('Admin credentials:');
  console.log('  Email:    ' + process.env.ADMIN_EMAIL);
  console.log('  UID:      ' + uid);
  console.log('  Role:     SUPER_ADMIN');
  console.log('  Status:   ACTIVE');
  console.log('');
  console.log('Next steps:');
  console.log('  1. Sign in to the Admin Web app with these credentials.');
  console.log('  2. Verify you can access GET /admins and other admin endpoints.');
  console.log('  3. Create additional admins as needed (see docs/runbooks/add-admin.md).');
}

bootstrap().catch(err => {
  console.error('Bootstrap failed:', err);
  process.exit(1);
});
" \
  ADMIN_EMAIL="${ADMIN_EMAIL}" \
  ADMIN_PASSWORD="${ADMIN_PASSWORD}" \
  FIREBASE_PROJECT_ID="${CONTROL_PROJECT_ID}"

echo ""
echo "============================================================"
echo "  Bootstrap complete. Save the admin credentials securely."
echo "============================================================"
