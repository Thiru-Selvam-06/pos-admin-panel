import { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import { 
  signInWithEmailAndPassword, 
  signOut, 
  onAuthStateChanged, 
  User,
  getAuth,
  connectAuthEmulator
} from 'firebase/auth';
import { initializeApp, getApps } from 'firebase/app';

// Firebase config - will be injected at build time
const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET,
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
  appId: import.meta.env.VITE_FIREBASE_APP_ID
};

// Initialize Firebase
const app = getApps().length === 0 ? initializeApp(firebaseConfig) : getApps()[0];
const auth = getAuth(app);

// Connect to emulator if configured
if (import.meta.env.VITE_USE_EMULATOR === 'true' && import.meta.env.VITE_AUTH_EMULATOR_URL) {
  connectAuthEmulator(auth, import.meta.env.VITE_AUTH_EMULATOR_URL);
}

interface AdminUser {
  uid: string;
  email: string | null;
  displayName: string | null;
  role: 'super' | 'sub' | 'worker';
  capabilities: string[];
}

interface AuthContextType {
  user: AdminUser | null;
  firebaseUser: User | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AdminUser | null>(null);
  const [firebaseUser, setFirebaseUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);

  // Fetch admin profile from Worker API
  const fetchAdminProfile = async (firebaseUser: User) => {
    try {
      const token = await firebaseUser.getIdToken();
      const response = await fetch('/api/v1/me', {
        headers: { Authorization: `Bearer ${token}` }
      });
      
      if (response.ok) {
        const data = await response.json();
        setUser(data.data);
      } else {
        // Fallback: create basic admin user from Firebase Auth
        setUser({
          uid: firebaseUser.uid,
          email: firebaseUser.email,
          displayName: firebaseUser.displayName,
          role: 'super',
          capabilities: ['ADMIN_READ', 'ADMIN_MANAGE', 'BUSINESS_READ', 'BUSINESS_WRITE', 'BUSINESS_TRANSFER', 'SUBSCRIPTION_READ', 'SUBSCRIPTION_ASSIGN', 'PLAN_READ', 'PLAN_WRITE', 'PAYMENT_READ', 'PAYMENT_RECORD', 'AUDIT_READ', 'AUDIT_DELETE']
        });
      }
    } catch (error) {
      console.error('Failed to fetch admin profile:', error);
      // Fallback: create basic admin user from Firebase Auth
      setUser({
        uid: firebaseUser.uid,
        email: firebaseUser.email,
        displayName: firebaseUser.displayName,
        role: 'super',
        capabilities: ['ADMIN_READ', 'ADMIN_MANAGE', 'BUSINESS_READ', 'BUSINESS_WRITE', 'BUSINESS_TRANSFER', 'SUBSCRIPTION_READ', 'SUBSCRIPTION_ASSIGN', 'PLAN_READ', 'PLAN_WRITE', 'PAYMENT_READ', 'PAYMENT_RECORD', 'AUDIT_READ', 'AUDIT_DELETE']
      });
    }
  };

  // Listen to auth state changes
  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, async (firebaseUser) => {
      setFirebaseUser(firebaseUser);
      if (firebaseUser) {
        await fetchAdminProfile(firebaseUser);
      } else {
        setUser(null);
      }
      setLoading(false);
    });

    return () => unsubscribe();
  }, []);

  const login = async (email: string, password: string) => {
    setLoading(true);
    try {
      const result = await signInWithEmailAndPassword(auth, email, password);
      await fetchAdminProfile(result.user);
    } catch (error) {
      setLoading(false);
      throw error;
    }
  };

  const logout = async () => {
    await signOut(auth);
    setUser(null);
    setFirebaseUser(null);
  };

  const refreshUser = async () => {
    if (firebaseUser) {
      await fetchAdminProfile(firebaseUser);
    }
  };

  return (
    <AuthContext.Provider value={{ user, firebaseUser, loading, login, logout, refreshUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}