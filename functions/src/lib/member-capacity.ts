import { DocumentReference, DocumentSnapshot, Transaction } from 'firebase-admin/firestore';
import { db } from './firebase-admin';
import { activeAccessOverrides } from './access-overrides';

export async function getAdmissionLimit(
  tx: Transaction, business: DocumentSnapshot, key: 'deviceLimit' | 'userLimit',
): Promise<number> {
  const subscription = await tx.get(db.collection('subscriptions').doc(business.id));
  const planId = subscription.get('planId');
  const version = subscription.get('planVersion') ?? 1;
  const plan = planId ? await tx.get(db.collection('plans').doc(planId)) : null;
  const versions = plan?.get('versions') || [];
  const planLimit = (versions.find((v: { version: number }) => v.version === version) || versions[0])?.limits?.[key];
  const defaultLimit = key === 'userLimit' ? 5 : 3;
  const configured = Number(activeAccessOverrides(business.get('accessOverrides'))?.limits?.[key] ?? planLimit ?? defaultLimit);
  return Number.isSafeInteger(configured) && configured > 0 ? configured : defaultLimit;
}

// Reading and writing the business document serializes member admissions.
export async function checkMemberCapacity(tx: Transaction, business: DocumentReference): Promise<void> {
  const [biz, members] = await Promise.all([
    tx.get(business), tx.get(business.collection('members').where('status', '==', 'ACTIVE')),
  ]);
  const limit = await getAdmissionLimit(tx, biz, 'userLimit');
  const activeUids = new Set(members.docs.map(doc => doc.id));
  const owner = biz.get('ownerUserId') || biz.get('ownerUid');
  if (owner && !(await tx.get(business.collection('members').doc(owner))).exists) activeUids.add(owner);
  if (activeUids.size >= limit) throw new Error('Plan user limit reached');
}
