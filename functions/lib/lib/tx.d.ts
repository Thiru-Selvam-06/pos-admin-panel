/** Minimal transaction surface so lifecycle/business logic can be tested with injected fakes. */
export interface TxDocSnapshot {
    id: string;
    data: Record<string, unknown>;
}
export interface TxQuery {
    collection: string;
    where: {
        field: string;
        op: '==' | 'in' | '>=' | '<';
        value: unknown;
    }[];
    orderBy?: {
        field: string;
        direction: 'asc' | 'desc';
    };
    limit: number;
}
export interface TxWrite {
    kind: 'set' | 'update';
    path: string;
    data: Record<string, unknown>;
}
export interface TxReader {
    getDoc(path: string): Promise<TxDocSnapshot | null>;
    getDocs(query: TxQuery): Promise<TxDocSnapshot[]>;
    setDoc(path: string, data: Record<string, unknown>): void;
    updateDoc(path: string, data: Record<string, unknown>): void;
}
export interface TxDeps {
    nowMs: number;
    newId(): string;
}
