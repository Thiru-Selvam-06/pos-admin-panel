import { type Transaction } from 'firebase-admin/firestore';
import type { TxReader } from './tx';
/** Bridges the tested transaction interface to the real Admin SDK transaction. */
export declare function adaptTransaction(tx: Transaction): TxReader;
