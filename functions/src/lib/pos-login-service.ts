import { auth, db } from './firebase-admin';

export async function updatePosLogin(uid: string, action: 'block' | 'unblock' | 'logout'): Promise<void> {
  if (action !== 'logout') await auth.updateUser(uid, { disabled: action === 'block' });
  if (action !== 'unblock') await auth.revokeRefreshTokens(uid);
  const updatedUser = await auth.getUser(uid);
  const authValidSince = Math.floor(new Date(updatedUser.tokensValidAfterTime || 0).getTime() / 1000);
  const control = db.collection('posLoginControls').doc(uid);
  const batch = db.batch();
  batch.set(control, { disabled: updatedUser.disabled, authValidSince });
  if (action !== 'logout') {
    const accounts = await db.collection('accounts').where('firebaseUid', '==', uid).get();
    for (const account of accounts.docs) {
      batch.update(account.ref, {
        status: updatedUser.disabled ? 'DISABLED' : 'ACTIVE',
        updatedAt: new Date().toISOString(),
      });
    }
  }
  await batch.commit();
}
