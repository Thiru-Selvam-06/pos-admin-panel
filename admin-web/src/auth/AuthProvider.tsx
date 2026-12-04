import {
  GoogleAuthProvider,
  getIdTokenResult,
  onAuthStateChanged,
  signInWithEmailAndPassword,
  signInWithPopup,
  signOut,
  type User,
} from 'firebase/auth';
import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { auth } from '../lib/firebase';
import { ApiHttpError, getMe, setUnauthorizedHandler, type AdminProfile } from '../lib/api-client';
import type { Admin } from '@pos-admin/shared';

type AuthStatus = 'loading' | 'signed-out' | 'denied' | 'ready';

interface AuthContextValue {
  status: AuthStatus;
  email: string;
  isAdmin: boolean;
  admin: Admin | null;
  adminProfile: AdminProfile | null;
  idToken: string | null;
  error: string | null;
  signIn: (email: string, password: string) => Promise<void>;
  signInWithGoogle: () => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function authError(error: unknown): string {
  if (error instanceof ApiHttpError) {
    return error.message;
  }
  if (error instanceof Error) {
    if (error.message.includes('auth/invalid-credential') || error.message.includes('auth/wrong-password')) {
      return 'Invalid email or password.';
    }
    if (error.message.includes('auth/user-not-found')) {
      return 'No account found with this email.';
    }
    if (error.message.includes('auth/too-many-requests')) {
      return 'Too many failed attempts. Please wait a moment and try again.';
    }
    return error.message;
  }
  return 'Sign-in failed. Please try again.';
}

function toSharedAdmin(profile: AdminProfile): Admin {
  return {
    uid: profile.id,
    email: profile.email,
    role: profile.role,
    capabilities: profile.capabilities,
    status: profile.status,
    createdAt: profile.createdAt,
    version: profile.version,
  };
}

export function AuthProvider({ children }: { children: ReactNode }): React.JSX.Element {
  const [user, setUser] = useState<User | null>(null);
  const [isAdmin, setIsAdmin] = useState(false);
  const [admin, setAdmin] = useState<Admin | null>(null);
  const [adminProfile, setAdminProfile] = useState<AdminProfile | null>(null);
  const [idToken, setIdToken] = useState<string | null>(null);
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [error, setError] = useState<string | null>(null);

  const verifyUser = useCallback(async (current: User | null): Promise<boolean> => {
    if (!current) {
      setIsAdmin(false);
      setAdmin(null);
      setAdminProfile(null);
      setIdToken(null);
      setStatus('signed-out');
      return false;
    }

    try {
      const tokenResult = await getIdTokenResult(current, true);
      const hasAdminClaim = tokenResult.claims['admin'] === true;

      if (!hasAdminClaim) {
        setIsAdmin(false);
        setAdmin(null);
        setAdminProfile(null);
        setIdToken(null);
        setStatus('denied');
        setError('Access denied: This account does not have administrator privileges (missing admin claim).');
        return false;
      }

      setIdToken(tokenResult.token);

      // Verify against backend GET /me and load Firestore admin profile
      const profile = await getMe();
      setIsAdmin(true);
      setAdminProfile(profile);
      setAdmin(toSharedAdmin(profile));
      setError(null);
      setStatus('ready');
      return true;
    } catch (err) {
      console.error('[Auth] Error verifying admin access:', err);
      setIsAdmin(false);
      setAdmin(null);
      setAdminProfile(null);
      setIdToken(null);
      if (err instanceof ApiHttpError && err.status === 401) {
        setStatus('signed-out');
      } else {
        setStatus('denied');
      }
      setError(authError(err));
      return false;
    }
  }, []);

  const signOutUser = useCallback(async () => {
    await signOut(auth);
    setUser(null);
    setIsAdmin(false);
    setAdmin(null);
    setAdminProfile(null);
    setIdToken(null);
    setError(null);
    setStatus('signed-out');
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      void signOutUser();
    });
    return () => setUnauthorizedHandler(null);
  }, [signOutUser]);

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, (current) => {
      setUser(current);
      if (current) {
        setStatus('loading');
      }
      void verifyUser(current);
    });
    return () => unsubscribe();
  }, [verifyUser]);

  const signIn = useCallback(async (emailInput: string, password: string) => {
    setError(null);
    setStatus('loading');
    try {
      const cred = await signInWithEmailAndPassword(auth, emailInput.trim(), password);
      const allowed = await verifyUser(cred.user);
      if (!allowed) {
        throw new Error('Access denied: This account is not an authorized administrator.');
      }
    } catch (signInError) {
      const msg = authError(signInError);
      setError(msg);
      throw signInError;
    }
  }, [verifyUser]);

  const signInWithGoogle = useCallback(async () => {
    setError(null);
    setStatus('loading');
    try {
      const cred = await signInWithPopup(auth, new GoogleAuthProvider());
      const allowed = await verifyUser(cred.user);
      if (!allowed) {
        throw new Error('Access denied: This account is not an authorized administrator.');
      }
    } catch (signInError) {
      const msg = authError(signInError);
      setError(msg);
      throw signInError;
    }
  }, [verifyUser]);

  const email = useMemo(
    () => adminProfile?.email ?? user?.email ?? user?.phoneNumber ?? '',
    [adminProfile?.email, user?.email, user?.phoneNumber],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      status,
      email,
      isAdmin,
      admin,
      adminProfile,
      idToken,
      error,
      signIn,
      signInWithGoogle,
      signOut: signOutUser,
    }),
    [status, email, isAdmin, admin, adminProfile, idToken, error, signIn, signInWithGoogle, signOutUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used within AuthProvider');
  return value;
}
