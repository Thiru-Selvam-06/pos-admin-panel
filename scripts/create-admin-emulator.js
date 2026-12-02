const { initializeApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');

// Set emulator environment
process.env.FIREBASE_AUTH_EMULATOR_HOST = '127.0.0.1:9099';

initializeApp({ projectId: 'demo-mark-os-test' });

async function createAdmin() {
  const auth = getAuth();
  
  // Create a test admin user
  const email = 'admin@test.com';
  const password = 'TestPassword123!';
  
  try {
    // Try to get existing user first
    let userRecord;
    try {
      userRecord = await auth.getUserByEmail(email);
      console.log('User already exists:', userRecord.uid);
    } catch (e) {
      // Create new user
      userRecord = await auth.createUser({
        email,
        password,
        emailVerified: true
      });
      console.log('Created user:', userRecord.uid);
    }
    
    // Set admin custom claim
    await auth.setCustomUserClaims(userRecord.uid, { admin: true });
    console.log('Set admin claim for:', userRecord.uid);
    
    // Verify claim
    const result = await auth.getUser(userRecord.uid);
    console.log('Custom claims:', result.customClaims);
    
    console.log('\nAdmin credentials:');
    console.log('Email:', email);
    console.log('Password:', password);
    console.log('UID:', userRecord.uid);
  } catch (error) {
    console.error('Error:', error);
  }
}

createAdmin().then(() => process.exit(0)).catch(e => { console.error(e); process.exit(1); });