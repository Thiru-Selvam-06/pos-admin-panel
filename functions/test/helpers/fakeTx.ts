import { expect } from 'vitest';
import type { TxDocSnapshot, TxQuery, TxReader, TxWrite } from '../../src/lib/tx';

/** In-memory fake transaction used to exercise real transaction logic without Firebase. */
export class FakeTx implements TxReader {
  readonly docs = new Map<string, Record<string, unknown>>();
  readonly writes: TxWrite[] = [];
  readonly reads: string[] = [];
  nextId = 1;

  seed(path: string, data: Record<string, unknown>): void {
    this.docs.set(path, data);
  }

  async getDoc(path: string): Promise<TxDocSnapshot | null> {
    this.reads.push(path);
    const data = this.docs.get(path);
    return data ? { id: path.split('/').pop() ?? '', data: { ...data } } : null;
  }

  async getDocs(query: TxQuery): Promise<TxDocSnapshot[]> {
    const prefix = `${query.collection}/`;
    let docs = [...this.docs.entries()]
      .filter(([path]) => path.startsWith(prefix) && !path.slice(prefix.length).includes('/'))
      .map(([path, data]) => ({ id: path.slice(prefix.length), data: { ...data } }));

    for (const condition of query.where) {
      docs = docs.filter((doc) => {
        const value = doc.data[condition.field];
        if (condition.op === '==') return value === condition.value;
        if (condition.op === 'in') return Array.isArray(condition.value) && condition.value.includes(value);
        if (condition.op === '>=') return typeof value === 'number' && value >= (condition.value as number);
        if (condition.op === '<') return typeof value === 'number' && value < (condition.value as number);
        return false;
      });
    }

    if (query.orderBy) {
      docs.sort((a, b) => {
        const left = a.data[query.orderBy!.field];
        const right = b.data[query.orderBy!.field];
        const order = (left as number) < (right as number) ? -1 : (left as number) > (right as number) ? 1 : 0;
        return query.orderBy!.direction === 'desc' ? -order : order;
      });
    }
    return docs.slice(0, query.limit);
  }

  setDoc(path: string, data: Record<string, unknown>): void {
    this.writes.push({ kind: 'set', path, data });
  }

  updateDoc(path: string, data: Record<string, unknown>): void {
    this.writes.push({ kind: 'update', path, data });
  }

  writeTo(path: string): TxWrite | undefined {
    return this.writes.find((write) => write.path === path);
  }

  deps(nowMs: number) {
    return { nowMs, newId: () => `generated-${this.nextId++}` };
  }
}

export function expectCode(fn: () => unknown, code: string): void {
  try {
    fn();
    throw new Error('should have thrown');
  } catch (error) {
    expect((error as { code?: string }).code).toBe(code);
  }
}
