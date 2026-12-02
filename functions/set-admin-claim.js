const admin = require('firebase-admin');

// Initialize with the project ID from google-services.json
admin.initializeApp({
  projectId: 'pos-development-7fa10',
});

const uid = 'Ll8mn6xeeCgS0VeFB3WxdazXFdC2';

async function setAdminClaim() {
  try {
    await admin.auth().setCustomUserClaims(uid, { admin: true });
    console.log(`✅ Successfully set admin: true claim on user ${uid}`);
    
    // Verify the claim was set
    const user = await admin.auth().getUser(uid);
    console.log('User custom claims:', user.customClaims);
  } catch (error) {
    console.error('❌ Error setting admin claim:', error.message);
    if (error.code === 'auth/user-not-found') {
      console.error('User not found. Make sure the UID is correct and the user exists in Firebase Auth.');
    }
    if (error.code === 'auth/project-not-found') {
      console.error('Project not found. Check the project ID and ensure you have permission.');
    }
  } finally {
    process.exit(0);
  }
}

setAdminClaim();