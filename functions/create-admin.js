const admin = require('firebase-admin');

admin.initializeApp({ projectId: 'pos-development-7fa10' });

const ADMIN_EMAIL = 'admin@markos.com';
const ADMIN_PASSWORD = 'MarkOS@2026!';

async function createAdmin() {
  try {
    // Check if user already exists
    let userRecord;
    try {
      userRecord = await admin.auth().getUserByEmail(ADMIN_EMAIL);
      console.log(`User already exists: ${userRecord.uid}`);
    } catch (e) {
      // Create new user
      userRecord = await admin.auth().createUser({
        email: ADMIN_EMAIL,
        password: ADMIN_PASSWORD,
        emailVerified: true,
        displayName: 'Mark OS Admin',
      });
      console.log(`Created new admin user: ${userRecord.uid}`);
    }

    // Set admin custom claim
    await admin.auth().setCustomUserClaims(userRecord.uid, { admin: true });
    console.log(`✅ Admin claim set on ${userRecord.uid}`);

    // Verify
    const user = await admin.auth().getUser(userRecord.uid);
    console.log('Custom claims:', user.customClaims);

    console.log('\n--- LOGIN CREDENTIALS ---');
    console.log(`Email: ${ADMIN_EMAIL}`);
    console.log(`Password: ${ADMIN_PASSWORD}`);
    console.log(`UID: ${userRecord.uid}`);
  } catch (error) {
    console.error('Error:', error.message);
  } finally {
    process.exit(0);
  }
}

createAdmin();