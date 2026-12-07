import { Response, NextFunction } from 'express';
import { AuthenticatedRequest, AdminDoc } from '../types';
import { db, auth } from '../lib/firebase-admin';

/**
 * Authentication Middleware
 * Verifies Firebase ID token and loads admin from Firestore
 */
export async function authenticate(
  req: AuthenticatedRequest,
  res: Response,
  next: NextFunction
): Promise<void> {
  try {
    // Extract Bearer token
    const authHeader = req.headers.authorization;
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      res.status(401).json({ success: false, error: 'Missing or invalid Authorization header' });
      return;
    }

    const token = authHeader.substring(7);

    // Verify Firebase ID token and check revocation
    const decodedToken = await auth.verifyIdToken(token, true);
    const uid = decodedToken.uid;

    // Check admin custom claim
    if (!decodedToken.admin) {
      res.status(403).json({ success: false, error: 'Admin access required' });
      return;
    }

    // Load admin document from Firestore
    const adminRef = db.collection('admins').doc(uid);
    let adminDoc = await adminRef.get();

    // First-time bootstrap: if caller already holds the Firebase Auth `admin: true` claim
    // and the `admins` collection is completely empty, initialize the first SUPER_ADMIN record.
    if (!adminDoc.exists) {
      const anyAdminSnap = await db.collection('admins').limit(1).get();
      if (anyAdminSnap.empty) {
        const now = new Date().toISOString();
        const bootstrapAdmin: AdminDoc = {
          id: uid,
          email: decodedToken.email || '',
          role: 'SUPER_ADMIN',
          capabilities: ['*'],
          status: 'ACTIVE',
          isDefaultSuperAdmin: true,
          createdAt: now,
          updatedAt: now,
          createdBy: uid,
          version: 1,
        };

        await db.runTransaction(async (tx) => {
          const recheck = await tx.get(db.collection('admins').limit(1));
          if (!recheck.empty) return;
          tx.set(adminRef, bootstrapAdmin);
          tx.set(
            db.collection('platformConfig').doc('adminMetadata'),
            { superAdminCount: 1, updatedAt: now },
            { merge: true }
          );
          const auditId = `${Date.now()}_${uid}_admin.bootstrap`;
          tx.set(db.collection('adminAuditLogs').doc(auditId), {
            id: auditId,
            timestamp: now,
            adminUid: uid,
            adminEmail: bootstrapAdmin.email,
            action: 'admin.bootstrap',
            resourceType: 'admin',
            resourceId: uid,
            after: bootstrapAdmin,
          });
        });

        adminDoc = await adminRef.get();
      }
    }

    if (!adminDoc.exists) {
      res.status(403).json({ success: false, error: 'Admin document not found' });
      return;
    }

    const adminData = { id: adminDoc.id, ...adminDoc.data() } as AdminDoc;

    // Check if admin is active
    if (adminData.status !== 'ACTIVE') {
      res.status(403).json({ success: false, error: 'Admin account is disabled' });
      return;
    }

    // Attach admin to request
    req.admin = adminData;
    req.adminUid = uid;

    next();
  } catch (error: any) {
    const code = error?.code || '';
    if (code === 'auth/id-token-revoked' || code === 'auth/user-disabled') {
      res.status(403).json({ success: false, error: 'Admin session revoked or disabled' });
      return;
    }
    console.error('Authentication error:', error);
    res.status(401).json({ success: false, error: 'Invalid or expired token' });
  }
}

/**
 * Capability Checker Middleware Factory
 * Returns middleware that checks if admin has required capability
 */
export function requireCapability(capability: string) {
  return (req: AuthenticatedRequest, res: Response, next: NextFunction): void => {
    if (!req.admin) {
      res.status(401).json({ success: false, error: 'Not authenticated' });
      return;
    }

    // Check if admin has the capability
    const hasCapability = req.admin.capabilities.includes(capability) || 
                         req.admin.capabilities.includes('*');

    if (!hasCapability) {
      res.status(403).json({ 
        success: false, 
        error: `Missing required capability: ${capability}` 
      });
      return;
    }

    next();
  };
}

/**
 * Requires SUPER_ADMIN role for sensitive platform actions (admin lifecycle, audit deletion, catalog updates).
 */
export function requireSuperAdmin(
  req: AuthenticatedRequest,
  res: Response,
  next: NextFunction
): void {
  if (!req.admin) {
    res.status(401).json({ success: false, error: 'Not authenticated' });
    return;
  }

  if (req.admin.role !== 'SUPER_ADMIN') {
    res.status(403).json({
      success: false,
      error: 'Super Admin access is required for this action',
    });
    return;
  }

  next();
}

/**
 * Optional Authentication Middleware
 * Loads admin if token present, but doesn't fail if missing
 */
export async function optionalAuth(
  req: AuthenticatedRequest,
  res: Response,
  next: NextFunction
): Promise<void> {
  const authHeader = req.headers.authorization;
  
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    next();
    return;
  }

  try {
    const token = authHeader.substring(7);
    const decodedToken = await auth.verifyIdToken(token);
    const uid = decodedToken.uid;

    if (decodedToken.admin) {
      const adminDoc = await db.collection('admins').doc(uid).get();
      if (adminDoc.exists) {
        const adminData = adminDoc.data() as AdminDoc;
        if (adminData.status === 'ACTIVE') {
          req.admin = adminData;
          req.adminUid = uid;
        }
      }
    }
  } catch (error) {
    // Ignore errors in optional auth
    console.warn('Optional auth failed:', error);
  }

  next();
}
