const admin = require('firebase-admin');

admin.initializeApp({
  projectId: 'pos-development-7fa10'
});

const db = admin.firestore();

async function checkCollections() {
  console.log('Checking Firestore collections...\n');
  
  const collections = ['businesses', 'subscriptions', 'subscriptionPayments', 'subscriptionPaymentCorrections', 'adminAuditLogs', 'admins'];
  
  for (const collectionName of collections) {
    try {
      const snapshot = await db.collection(collectionName).limit(5).get();
      console.log(`${collectionName}: ${snapshot.size} documents (showing up to 5)`);
      if (snapshot.size > 0) {
        snapshot.forEach(doc => {
          console.log(`  - ${doc.id}:`, JSON.stringify(doc.data(), null, 2).substring(0, 200));
        });
      }
      console.log('');
    } catch (error) {
      console.error(`Error checking ${collectionName}:`, error.message);
    }
  }
}

checkCollections().then(() => process.exit(0)).catch(err => {
  console.error('Fatal error:', err);
  process.exit(1);
});
