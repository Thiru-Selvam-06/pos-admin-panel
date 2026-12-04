/**
 * Seed the Firebase emulators for the root Playwright suite (tests/e2e).
 *
 * - Creates the three admin users with FIXED uids in the Auth emulator
 *   (Admin REST: POST /identitytoolkit.googleapis.com/v1/projects/{pid}/accounts).
 * - Sets `admin: true` custom claim + `role` on each user (required by Worker middleware).
 * - Creates matching admins/{uid} profile docs in the Firestore emulator
 *   (the Worker's auth middleware requires them).
 *
 * Uses firebase-admin for custom claims; plain fetch for everything else.
 * Bearer "owner" is the emulator's admin bypass token.
 * Data lives only in the emulators (nothing touches GCP).
 *
 * Usage:  node scripts/seed-e2e.cjs
 */

const PROJECT_ID = 'demo-no-project';
const AUTH = 'http://127.0.0.1:9099';
const FIRESTORE = 'http://127.0.0.1:8080';

// Initialize firebase-admin against the Auth emulator
process.env.FIREBASE_AUTH_EMULATOR_HOST = '127.0.0.1:9099';
const { initializeApp, getApps } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const adminApp = getApps().length ? getApps()[0] : initializeApp({ projectId: PROJECT_ID });
const adminAuth = getAuth(adminApp);

const USERS = [
  {
    localId: 'test-super-admin-uid',
    email: 'superadmin@test.com',
    password: 'TestPassword123!',
    role: 'SUPER_ADMIN',
    capabilities: [
      'business.read', 'business.write', 'business.transfer',
      'subscription.read', 'subscription.assign', 'plan.read', 'plan.write',
      'payment.read', 'payment.record', 'admin.read', 'admin.manage',
      'audit.read', 'audit.delete', 'export.run',
    ],
  },
  {
    localId: 'test-sub-admin-uid',
    email: 'subadmin@test.com',
    password: 'TestPassword123!',
    role: 'SUB_ADMIN',
    capabilities: [
      'business.read', 'business.write', 'subscription.read', 'subscription.assign',
      'payment.read', 'payment.record', 'admin.read',
    ],
  },
  {
    localId: 'test-worker-uid',
    email: 'worker@test.com',
    password: 'TestPassword123!',
    role: 'WORKER',
    capabilities: ['business.read', 'payment.read', 'subscription.read', 'audit.read'],
  },
];

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function waitFor(url, name, tries = 30) {
  for (let i = 0; i < tries; i++) {
    try {
      const res = await fetch(url);
      if (res.ok || res.status === 404 || res.status === 400) return;
    } catch { /* not up yet */ }
    await sleep(1000);
  }
  throw new Error(`${name} did not come up at ${url}`);
}

function toFirestoreValue(v) {
  if (v === null || v === undefined) return { nullValue: null };
  if (typeof v === 'boolean') return { booleanValue: v };
  if (typeof v === 'number') return Number.isInteger(v) ? { integerValue: String(v) } : { doubleValue: v };
  if (typeof v === 'string') return { stringValue: v };
  if (Array.isArray(v)) return { arrayValue: { values: v.map(toFirestoreValue) } };
  if (typeof v === 'object') {
    const fields = {};
    for (const [k, val] of Object.entries(v)) fields[k] = toFirestoreValue(val);
    return { mapValue: { fields } };
  }
  throw new Error(`Unsupported type: ${typeof v}`);
}

function toFirestoreFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) fields[k] = toFirestoreValue(v);
  return { fields };
}

async function createAuthUser(u) {
  const res = await fetch(
    `${AUTH}/identitytoolkit.googleapis.com/v1/projects/${PROJECT_ID}/accounts`,
    {
      method: 'POST',
      headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
      body: JSON.stringify({
        localId: u.localId,
        email: u.email,
        password: u.password,
        emailVerified: true,
        displayName: u.email.split('@')[0],
      }),
    }
  );
  const body = await res.json();
  if (!res.ok && body.error?.message !== 'EMAIL_EXISTS') {
    throw new Error(`Auth user ${u.email}: ${JSON.stringify(body)}`);
  }
  console.log(`auth user ok: ${u.email} (${u.localId})`);

  // Set custom claims: admin=true + role
  await adminAuth.setCustomUserClaims(u.localId, {
    admin: true,
    role: u.role,
  });
  console.log(`  custom claims set: admin=true, role=${u.role}`);
}

async function upsertDoc(collection, docId, data) {
  const res = await fetch(
    `${FIRESTORE}/v1/projects/${PROJECT_ID}/databases/(default)/documents/${collection}/${docId}`,
    {
      method: 'PATCH',
      headers: { Authorization: 'Bearer owner', 'Content-Type': 'application/json' },
      body: JSON.stringify(toFirestoreFields(data)),
    }
  );
  if (!res.ok) {
    throw new Error(`Firestore ${collection}/${docId}: ${res.status} ${await res.text()}`);
  }
}

async function main() {
  await waitFor(`${AUTH}/`, 'Auth emulator');
  await waitFor(`${FIRESTORE}/`, 'Firestore emulator');

  for (const u of USERS) {
    await createAuthUser(u);
    await upsertDoc('admins', u.localId, {
      uid: u.localId,
      email: u.email,
      role: u.role,
      capabilities: u.capabilities,
      status: 'ACTIVE',
      parentAdminId: null,
      createdAt: new Date().toISOString(),
      revokedAt: null,
      version: 1,
    });
    console.log(`admin doc ok: admins/${u.localId} (${u.role})`);
  }

  console.log('\nSeeded. Login with e.g. superadmin@test.com / TestPassword123!');
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});