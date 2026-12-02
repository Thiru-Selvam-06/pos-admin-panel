import { Context, Next } from 'hono';
import { getFirebaseAuth } from '../services/firebase';
import { getAdmin } from '../services/firestore';
import { AdminDoc } from '../services/firestore';

export interface AuthVariables {
  admin: AdminDoc;
  adminUid: string;
  capabilities: string[];
}

export async function authMiddleware(c: Context<{ Variables: AuthVariables }>, next: Next) {
  const authHeader = c.req.header('Authorization');
  
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    return c.json({ error: 'Unauthorized: Missing or invalid Authorization header' }, 401);
  }
  
  const idToken = authHeader.slice(7); // Remove 'Bearer '
  
  try {
    // Verify Firebase ID token
    const auth = getFirebaseAuth();
    const decodedToken = await auth.verifyIdToken(idToken);
    const adminUid = decodedToken.uid;
    
    // Fetch admin document from pos-control
    const admin = await getAdmin(adminUid);
    
    if (!admin) {
      return c.json({ error: 'Forbidden: Admin not found' }, 403);
    }
    
    if (admin.status !== 'active') {
      return c.json({ error: 'Forbidden: Admin account disabled' }, 403);
    }
    
    // Set auth variables for downstream handlers
    c.set('admin', admin);
    c.set('adminUid', adminUid);
    c.set('capabilities', admin.capabilities);
    
    await next();
  } catch (error) {
    if (error instanceof Error && error.message.includes('auth/')) {
      return c.json({ error: 'Unauthorized: Invalid token' }, 401);
    }
    console.error('Auth middleware error:', error);
    return c.json({ error: 'Internal server error' }, 500);
  }
}

export function requireCapability(capability: string) {
  return async function capabilityMiddleware(c: Context<{ Variables: AuthVariables }>, next: Next) {
    const capabilities = c.get('capabilities');
    
    if (!capabilities.includes(capability)) {
      return c.json({ 
        error: `Forbidden: Missing capability '${capability}'`,
        required: capability,
        available: capabilities
      }, 403);
    }
    
    await next();
  };
}