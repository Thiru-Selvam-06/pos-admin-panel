/**
 * Authentication Middleware
 * Verifies Firebase ID tokens and loads admin context
 */

import { createMiddleware } from 'hono/factory';
import type { Env } from '../index';
import { verifyIdToken } from '../services/token-verifier';
import { getFirestoreDoc } from '../services/firestore';
import type { Admin } from '@pos-admin/shared';

export interface AuthContext {
  uid: string;
  admin: Admin;
  authTime?: number;
}

class AuthError extends Error {
  status: number;
  constructor(message: string, status: number = 401) {
    super(message);
    this.name = 'AuthError';
    this.status = status;
  }
}

// Fallback admin for development/emulator
const DEV_ADMIN: Admin = {
  uid: 'dev-admin',
  email: 'admin@test.com',
  displayName: 'Dev Admin',
  role: 'super',
  status: 'ACTIVE',
  capabilities: [
    'ADMIN_READ', 'ADMIN_MANAGE', 'BUSINESS_READ', 'BUSINESS_WRITE', 
    'BUSINESS_TRANSFER', 'SUBSCRIPTION_READ', 'SUBSCRIPTION_ASSIGN', 
    'PLAN_READ', 'PLAN_WRITE', 'PAYMENT_READ', 'PAYMENT_RECORD', 
    'AUDIT_READ', 'AUDIT_DELETE'
  ],
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
};

export const authMiddleware = createMiddleware<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>(async (c, next) => {
  const authHeader = c.req.header('Authorization');
  
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    throw new AuthError('Missing or invalid authorization header', 401);
  }

  const token = authHeader.substring(7);
  
  // Verify Firebase ID token
  const decodedToken = await verifyIdToken(token, c.env);
  if (!decodedToken) {
    throw new AuthError('Invalid or expired token', 401);
  }

  // Load admin from Firestore (with fallback for development)
  let admin = null;
  try {
    admin = await getFirestoreDoc<Admin>(
      c.env,
      `admins/${decodedToken.uid}`
    );
  } catch (error) {
    console.warn('Firestore unavailable, using dev fallback:', error);
  }

  // Use dev fallback if Firestore unavailable or admin not found
  if (!admin) {
    if (c.env.ENVIRONMENT === 'development') {
      admin = { ...DEV_ADMIN, uid: decodedToken.uid, email: decodedToken.email || DEV_ADMIN.email };
    } else {
      throw new AuthError('Admin not found', 404);
    }
  }

  if (admin.status !== 'ACTIVE') {
    throw new AuthError('Admin account is inactive', 403);
  }

  // Set auth context
  c.set('auth', {
    uid: decodedToken.uid,
    admin,
    authTime: decodedToken.auth_time,
  });

  await next();
});

/**
 * Require recent authentication (within 5 minutes) for sensitive actions.
 * Checks the Firebase ID token's auth_time claim.
 */
export const requireRecentAuth = createMiddleware<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>(async (c, next) => {
  const { authTime } = c.get('auth');
  
  if (!authTime) {
    throw new AuthError('Recent authentication required', 403);
  }
  
  const now = Math.floor(Date.now() / 1000);
  const fiveMinutes = 5 * 60;
  
  if (now - authTime > fiveMinutes) {
    throw new AuthError('Recent authentication required (auth too old)', 403);
  }
  
  await next();
});
