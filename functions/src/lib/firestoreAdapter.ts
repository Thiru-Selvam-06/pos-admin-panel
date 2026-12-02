import { getFirestore, type Transaction } from 'firebase-admin/firestore';
import type { TxQuery, TxReader } from './tx';

/** Bridges the tested transaction interface to the real Admin SDK transaction. */
export function adaptTransaction(tx: Transaction): TxReader {
  const db = getFirestore();
  return {
    async getDoc(path) {
      const snapshot = await tx.get(db.doc(path));
      return snapshot.exists ? { id: snapshot.id, data: snapshot.data() as Record<string, unknown> } : null;
    },
    async getDocs(query: TxQuery) {
      let ref = db.collection(query.collection) as ReturnType<typeof db.collection>;
      for (const condition of query.where) {
        ref = ref.where(condition.field, condition.op as '==' | 'in' | '>=' | '<', condition.value) as typeof ref;
      }
      if (query.orderBy) ref = ref.orderBy(query.orderBy.field, query.orderBy.direction) as typeof ref;
      const snapshot = await tx.get(ref.limit(query.limit));
      return snapshot.docs.map((doc) => ({ id: doc.id, data: doc.data() as Record<string, unknown> }));
    },
    setDoc(path, data) {
      tx.set(db.doc(path), data);
    },
    updateDoc(path, data) {
      tx.update(db.doc(path), data);
    },
  };
}
