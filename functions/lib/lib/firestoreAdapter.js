"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.adaptTransaction = adaptTransaction;
const firestore_1 = require("firebase-admin/firestore");
/** Bridges the tested transaction interface to the real Admin SDK transaction. */
function adaptTransaction(tx) {
    const db = (0, firestore_1.getFirestore)();
    return {
        async getDoc(path) {
            const snapshot = await tx.get(db.doc(path));
            return snapshot.exists ? { id: snapshot.id, data: snapshot.data() } : null;
        },
        async getDocs(query) {
            let ref = db.collection(query.collection);
            for (const condition of query.where) {
                ref = ref.where(condition.field, condition.op, condition.value);
            }
            if (query.orderBy)
                ref = ref.orderBy(query.orderBy.field, query.orderBy.direction);
            const snapshot = await tx.get(ref.limit(query.limit));
            return snapshot.docs.map((doc) => ({ id: doc.id, data: doc.data() }));
        },
        setDoc(path, data) {
            tx.set(db.doc(path), data);
        },
        updateDoc(path, data) {
            tx.update(db.doc(path), data);
        },
    };
}
//# sourceMappingURL=firestoreAdapter.js.map