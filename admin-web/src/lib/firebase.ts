import { getApps, initializeApp, type FirebaseApp } from 'firebase/app';
import { connectAuthEmulator, getAuth, type Auth } from 'firebase/auth';
import { connectFirestoreEmulator, getFirestore, type Firestore } from 'firebase/firestore';

/** Region is kept for backward compatibility but Firestore is now used instead of Functions */
export const FUNCTIONS_REGION = 'asia-south1';

const env = import.meta.env;

export const firebaseConfig = {
  apiKey: env.VITE_FIREBASE_API_KEY ?? '',
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN ?? '',
  projectId: env.VITE_FIREBASE_PROJECT_ID ?? '',
  storageBucket: env.VITE_FIREBASE_STORAGE_BUCKET ?? '',
  messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID ?? '',
  appId: env.VITE_FIREBASE_APP_ID ?? '',
};

export const isConfigured = Boolean(
  firebaseConfig.apiKey && firebaseConfig.authDomain && firebaseConfig.projectId && firebaseConfig.appId,
);

const app: FirebaseApp = getApps().length > 0 ? getApps()[0] : initializeApp(firebaseConfig);
export const auth: Auth = getAuth(app);

/** Firestore SDK for direct database access with Security Rules enforcement */
export const firestore: Firestore = getFirestore(app);

if (env.VITE_USE_EMULATOR === 'true') {
  if (env.VITE_AUTH_EMULATOR_URL) {
    connectAuthEmulator(auth, env.VITE_AUTH_EMULATOR_URL, { disableWarnings: true });
  }
  const firestoreHost = env.VITE_FIRESTORE_EMULATOR_HOST ?? 'localhost';
  const firestorePort = Number(env.VITE_FIRESTORE_EMULATOR_PORT ?? 8080);
  connectFirestoreEmulator(firestore, firestoreHost, firestorePort);
}

export const reportingTimeZone = env.VITE_REPORT_TIMEZONE ?? 'Asia/Kolkata';
