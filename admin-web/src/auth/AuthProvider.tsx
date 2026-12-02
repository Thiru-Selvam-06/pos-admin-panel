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

type AuthStatus = 'loading' | 'signed-out' | 'denied' | 'ready';

interface AuthContextValue {
  status: AuthStatus;
  email: string;
  isAdmin: boolean;
  error: string | null;
  signIn: (email: string, password: string) => Promise<void>;
  signInWithGoogle: () => Promise<void>;
  signOut: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function authError(error: unknown): string {
  return error instanceof Error ? error.message : 'Sign-in failed. Please try again.';
}

export function AuthProvider({ children }: { children: ReactNode }): React.JSX.Element {
  const [user, setUser] = useState<User | null>(null);
  const [isAdmin, setIsAdmin] = useState(false);
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [error, setError] = useState<string | null>(null);

  const refreshClaims = useCallback(async (current: User | null) => {
    if (!current) {
      setIsAdmin(false);
      setStatus('signed-out');
      return;
    }
    try {
      const token = await getIdTokenResult(current, true);
      const allowed = token.claims['admin'] === true;
      setIsAdmin(allowed);
      setStatus(allowed ? 'ready' : 'denied');
    } catch {
      setIsAdmin(false);
      setStatus('denied');
    }
  }, []);

  useEffect(() => onAuthStateChanged(auth, (current) => {
    setUser(current);
    void refreshClaims(current);
  }), [refreshClaims]);

  const signIn = useCallback(async (email: string, password: string) => {
    setError(null);
    try {
      await signInWithEmailAndPassword(auth, email.trim(), password);
    } catch (signInError) {
      setError(authError(signInError));
      throw signInError;
    }
  }, []);

  const signInWithGoogle = useCallback(async () => {
    setError(null);
    try {
      await signInWithPopup(auth, new GoogleAuthProvider());
    } catch (signInError) {
      setError(authError(signInError));
      throw signInError;
    }
  }, []);

  const signOutUser = useCallback(async () => {
    await signOut(auth);
    setUser(null);
    setIsAdmin(false);
    setStatus('signed-out');
  }, []);

  const value = useMemo<AuthContextValue>(() => ({
    status,
    email: user?.email ?? user?.phoneNumber ?? '',
    isAdmin,
    error,
    signIn,
    signInWithGoogle,
    signOut: signOutUser,
  }), [status, user, isAdmin, error, signIn, signInWithGoogle, signOutUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error('useAuth must be used within AuthProvider');
  return value;
}
