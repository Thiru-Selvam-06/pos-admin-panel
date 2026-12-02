#!/usr/bin/env node

/**
 * Bootstrap Super Admin Script
 * 
 * Usage:
 * 1. Set FIREBASE_SERVICE_ACCOUNT_KEY environment variable
 * 2. Run: npx tsx scripts/bootstrap-super-admin.ts <email> <displayName>
 * 
 * This creates the first Super Admin in the pos-control project.
 */

import { initializeApp, cert, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, Timestamp, FieldValue } from 'firebase-admin/firestore';
import { CAPABILITIES } from '../worker/src/middleware/capabilities';

const CAPABILITY_LIST = Object.values(CAPABILITIES);

async function bootstrapSuperAdmin(email: string, displayName: string): Promise<void> {
  console.log('🚀 Bootstrapping Super Admin...');
  console.log(`Email: ${email}`);
  console.log(`Display Name: ${displayName}`);
  
  // Initialize Firebase Admin
  const serviceAccountKey = process.env.FIREBASE_SERVICE_ACCOUNT_KEY;
  if (!serviceAccountKey) {
    throw new Error('FIREBASE_SERVICE_ACCOUNT_KEY environment variable not set');
  }
  
  let credentials;
  try {
    credentials = JSON.parse(serviceAccountKey);
  } catch (e) {
    throw new Error('FIREBASE_SERVICE_ACCOUNT_KEY must be valid JSON');
  }
  
  const app = getApps().length > 0 ? getApps()[0] : initializeApp({
    credential: cert(credentials),
    projectId: process.env.FIREBASE_PROJECT_ID || 'pos-control'
  });
  
  const auth = getAuth(app);
  const db = getFirestore(app);
  
  try {
    // Create or get Firebase Auth user
    let userRecord;
    try {
      userRecord = await auth.createUser({
        email,
        displayName,
        emailVerified: true
      });
      console.log(`✅ Created Firebase Auth user: ${userRecord.uid}`);
    } catch (error: any) {
      if (error.code === 'auth/email-already-exists') {
        userRecord = await auth.getUserByEmail(email);
        console.log(`ℹ️ Using existing Firebase Auth user: ${userRecord.uid}`);
      } else {
        throw error;
      }
    }
    
    // Set custom claims for admin
    await auth.setCustomUserClaims(userRecord.uid, { admin: true, role: 'super' });
    console.log('✅ Set custom claims (admin: true, role: super)');
    
    // Create admin document in pos-control
    const adminRef = db.collection('admins').doc(userRecord.uid);
    const adminDoc = {
      id: userRecord.uid,
      email,
      displayName,
      role: 'super',
      capabilities: CAPABILITY_LIST,
      status: 'active',
      createdAt: Timestamp.now(),
      updatedAt: Timestamp.now(),
      createdBy: 'bootstrap-script',
      lastLoginAt: Timestamp.now()
    };
    
    await adminRef.set(adminDoc);
    console.log('✅ Created admin document in pos-control');
    
    console.log('\n🎉 Super Admin bootstrapped successfully!');
    console.log('\nNext steps:');
    console.log('1. Sign in at your admin web app with:', email);
    console.log('2. The password was set during Firebase Auth user creation');
    console.log('3. You can now create Sub Admins and Workers from the admin panel');
    
  } catch (error) {
    console.error('❌ Bootstrap failed:', error);
    process.exit(1);
  }
}

// CLI
const args = process.argv.slice(2);
if (args.length < 2) {
  console.error('Usage: npx tsx scripts/bootstrap-super-admin.ts <email> <displayName>');
  console.error('Example: npx tsx scripts/bootstrap-super-admin.ts admin@example.com "Super Admin"');
  process.exit(1);
}

const [email, displayName] = args;
bootstrapSuperAdmin(email, displayName).catch(console.error);