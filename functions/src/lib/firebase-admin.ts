/**
 * Shared Firebase Admin SDK initialization
 * 
 * This module ensures Firebase Admin is initialized exactly once
 * and provides safe exports for Firestore and Auth that other
 * services can import without initialization race conditions.
 */

import { getApps, initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
import { getAuth } from 'firebase-admin/auth';
import { getStorage } from 'firebase-admin/storage';

// Initialize app if not already initialized
const app = getApps()[0] ?? initializeApp();

// Export safe, pre-initialized instances
export const db = getFirestore(app);
try {
  db.settings({ ignoreUndefinedProperties: true });
} catch {
  // Ignore if settings were already applied on this Firestore instance
}
export const auth = getAuth(app);
export const storage = getStorage(app);
