import { describe, expect, it, vi } from 'vitest';

const firestoreMocks = vi.hoisted(() => ({
  getFirestore: vi.fn(() => ({ type: 'stub-firestore' })),
  connectFirestoreEmulator: vi.fn(),
}));

const authMocks = vi.hoisted(() => ({
  getAuth: vi.fn(() => ({ type: 'stub-auth' })),
  connectAuthEmulator: vi.fn(),
}));

vi.mock('firebase/firestore', () => firestoreMocks);
vi.mock('firebase/auth', () => authMocks);
vi.mock('firebase/app', () => ({
  getApps: vi.fn(() => []),
  initializeApp: vi.fn(),
}));

import { FUNCTIONS_REGION, firestore, auth, isConfigured, reportingTimeZone } from './firebase';

describe('Firebase client', () => {
  it('initializes Firestore for direct SDK access', () => {
    expect(firestoreMocks.getFirestore).toHaveBeenCalled();
    expect(firestore).toEqual({ type: 'stub-firestore' });
  });

  it('initializes Auth for direct SDK access', () => {
    expect(authMocks.getAuth).toHaveBeenCalled();
    expect(auth).toEqual({ type: 'stub-auth' });
  });

  it('keeps FUNCTIONS_REGION for backward compatibility', () => {
    expect(FUNCTIONS_REGION).toBe('asia-south1');
  });

  it('reads public env config without secrets', () => {
    expect(isConfigured).toBe(true);
    expect(reportingTimeZone).toBe('Asia/Kolkata');
  });
});
