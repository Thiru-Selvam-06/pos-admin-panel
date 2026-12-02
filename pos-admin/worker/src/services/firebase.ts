import { initializeApp, getApps, cert, App } from 'firebase-admin/app';
import { getAuth, Auth } from 'firebase-admin/auth';
import { getFirestore, Firestore } from 'firebase-admin/firestore';

let app: App | null = null;
let auth: Auth | null = null;
let db: Firestore | null = null;

export function initializeFirebaseAdmin(): void {
  if (app) return;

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

  app = getApps().length > 0 ? getApps()[0] : initializeApp({
    credential: cert(credentials),
    projectId: process.env.FIREBASE_PROJECT_ID || 'pos-control'
  });

  auth = getAuth(app);
  db = getFirestore(app);
}

export function getFirebaseAuth(): Auth {
  if (!auth) initializeFirebaseAdmin();
  return auth!;
}

export function getFirestoreDb(): Firestore {
  if (!db) initializeFirebaseAdmin();
  return db!;
}

export function getFirebaseApp(): App {
  if (!app) initializeFirebaseAdmin();
  return app!;
}