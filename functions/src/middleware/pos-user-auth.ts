import { Request, Response, NextFunction } from 'express';
import { getApps } from 'firebase-admin/app';
import { getAppCheck } from 'firebase-admin/app-check';
import { auth } from '../lib/firebase-admin';

export interface PosUserRequest extends Request {
  userUid?: string;
  userEmail?: string;
  userAuthTime?: number;
}

/**
 * Verifies a Firebase Auth ID token for regular Android POS app users
 * (business owners & members). Enforces token revocation, disabled accounts,
 * and optional Firebase App Check attestation when ENFORCE_APP_CHECK=true.
 */
export async function authenticatePosUser(
  req: PosUserRequest,
  res: Response,
  next: NextFunction,
): Promise<void> {
  try {
    if (process.env.ENFORCE_APP_CHECK === 'true') {
      const appCheckToken = req.header('X-Firebase-AppCheck');
      if (!appCheckToken) {
        res.status(401).json({ success: false, code: 'APP_CHECK_MISSING', error: 'Missing X-Firebase-AppCheck token' });
        return;
      }
      try {
        await getAppCheck(getApps()[0]).verifyToken(appCheckToken);
      } catch {
        res.status(401).json({ success: false, code: 'APP_CHECK_INVALID', error: 'Invalid or expired App Check token' });
        return;
      }
    }

    const authHeader = req.headers.authorization;
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      res.status(401).json({ success: false, code: 'AUTH_MISSING', error: 'Missing or invalid Authorization header' });
      return;
    }

    const token = authHeader.substring(7);
    const decodedToken = await auth.verifyIdToken(token, true);

    req.userUid = decodedToken.uid;
    req.userEmail = decodedToken.email || '';
    req.userAuthTime = decodedToken.auth_time;
    next();
  } catch (error: any) {
    const code = error?.code || '';
    if (code === 'auth/id-token-revoked' || code === 'auth/user-disabled') {
      res.status(403).json({ success: false, code: 'SESSION_REVOKED', error: 'Session revoked or account disabled' });
      return;
    }
    res.status(401).json({ success: false, code: 'AUTH_INVALID', error: 'Invalid or expired authentication token' });
  }
}
