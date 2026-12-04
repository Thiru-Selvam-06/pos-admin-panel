import { chromium, FullConfig } from '@playwright/test';
import { initializeApp } from 'firebase/app';
import { getAuth, connectAuthEmulator, createUserWithEmailAndPassword } from 'firebase/auth';

const firebaseConfig = {
  apiKey: 'demo-api-key',
  authDomain: 'demo-project.firebaseapp.com',
  projectId: 'demo-project',
  storageBucket: 'demo-project.appspot.com',
  messagingSenderId: '123456789',
  appId: '1:123456789:web:abcdef'
};

async function globalSetup(config: FullConfig) {
  // Set environment variables for Firebase emulator
  process.env.VITE_USE_EMULATOR = 'true';
  process.env.VITE_AUTH_EMULATOR_URL = 'http://127.0.0.1:9099';
  process.env.VITE_FIREBASE_API_KEY = 'demo-api-key';
  process.env.VITE_FIREBASE_AUTH_DOMAIN = 'demo-project.firebaseapp.com';
  process.env.VITE_FIREBASE_PROJECT_ID = 'demo-project';
  process.env.VITE_FIREBASE_STORAGE_BUCKET = 'demo-project.appspot.com';
  process.env.VITE_FIREBASE_MESSAGING_SENDER_ID = '123456789';
  process.env.VITE_FIREBASE_APP_ID = '1:123456789:web:abcdef';
  
  // Initialize Firebase Admin to create test user
  const app = initializeApp(firebaseConfig);
  const auth = getAuth(app);
  connectAuthEmulator(auth, 'http://127.0.0.1:9099');
  
  // Create test user if not exists
  try {
    await createUserWithEmailAndPassword(auth, 'admin@test.com', 'admin123');
    console.log('Test user created: admin@test.com');
  } catch (error: any) {
    if (error.code === 'auth/email-already-in-use') {
      console.log('Test user already exists: admin@test.com');
    } else {
      console.warn('Could not create test user:', error.message);
    }
  }
  
  // Verify the auth emulator is running
  const browser = await chromium.launch();
  const page = await browser.newPage();
  
  try {
    // Try to reach the auth emulator
    const response = await page.goto('http://127.0.0.1:9099', { 
      waitUntil: 'networkidle',
      timeout: 5000 
    });
    console.log('Firebase Auth emulator is running on port 9099');
  } catch (error) {
    console.warn('Firebase Auth emulator may not be running on port 9099');
    console.warn('Please start it with: firebase emulators:start --only auth');
  } finally {
    await browser.close();
  }
}

export default globalSetup;