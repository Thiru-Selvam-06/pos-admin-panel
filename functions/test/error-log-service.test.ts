import { expect } from 'chai';
import { db } from '../src/lib/firebase-admin';
import { reportBusinessError } from '../src/lib/error-log-service';

describe('Android error reports', () => {
  it('deduplicates a retry by business, device, and event ID even after the log is cleared', async () => {
    type Row = Record<string, unknown>;
    type Ref = { id: string; path: string; set: (row: Row) => Promise<void>; collection: (child: string) => Collection };
    type Collection = { doc: (id?: string) => Ref };
    const rows = new Map<string, Row>();
    let seq = 0;
    const collection = (path: string): Collection => ({
      doc: (id = `auto_${++seq}`) => ({
        id,
        path: `${path}/${id}`,
        set: async (row: Row) => {
          rows.set(`${path}/${id}`, row);
        },
        collection: child => collection(`${path}/${id}/${child}`),
      }),
    });
    const transaction = {
      get: async ({ path }: Ref) => ({
        exists: rows.has(path),
        get: (field: string) => rows.get(path)?.[field],
        data: () => rows.get(path),
      }),
      create: ({ path }: Ref, row: Row) => {
        if (rows.has(path)) throw new Error(`Duplicate receipt at ${path}`);
        rows.set(path, row);
      },
      set: ({ path }: Ref, row: Row) => rows.set(path, row),
    };
    const originalCollection = db.collection;
    const originalRunTransaction = db.runTransaction;
    db.collection = collection as unknown as typeof db.collection;
    db.runTransaction = (async run => run(transaction as unknown as FirebaseFirestore.Transaction)) as typeof db.runTransaction;

    try {
      const report = {
        businessId: 'business-1', deviceId: 'device-1', uid: 'user-1', clientEventId: 'event-id-1',
        code: 'SYNC_TIMEOUT', message: 'Sync timed out', appVersion: '1.4.0', appVersionCode: 10400,
        manufacturer: 'Test manufacturer', androidSdkInt: 35, occurredAtMs: Date.parse('2025-12-11T08:30:00.000Z'),
      };
      const first = await reportBusinessError(report);
      if (!('entry' in first)) throw new Error('Expected a newly accepted error');
      const path = `businessErrors/${first.entry.id}`;
      expect(rows.get(path)).to.include({
        occurredAtMs: report.occurredAtMs, manufacturer: report.manufacturer, androidSdkInt: 35,
        appVersionCode: 10400, occurrences: 1,
      });

      const retry = { ...report, uid: 'user-2', code: 'RETRY_TIMEOUT', appVersion: '1.4.1' };
      expect(await reportBusinessError(retry)).to.deep.equal({ duplicate: true, id: first.entry.id });
      expect(rows.get(path)?.occurrences).to.equal(1);

      const otherDevice = await reportBusinessError({ ...report, deviceId: 'device-2' });
      expect(otherDevice).to.have.nested.property('entry.occurrences', 2);
      const otherBusiness = await reportBusinessError({ ...report, businessId: 'business-2' });
      expect(otherBusiness).to.have.nested.property('entry.occurrences', 1);

      rows.delete(path);
      expect(await reportBusinessError(report)).to.deep.equal({ duplicate: true, id: first.entry.id });
      expect(rows.has(path)).to.equal(false);

      const bugReport = await reportBusinessError({
        businessId: 'business-1',
        deviceId: 'device-3',
        uid: 'user-1',
        module: 'BILLING',
        severity: 'WARN',
        code: 'USER_BUG_REPORT',
        message: 'Receipt printer did not open drawer [Screenshot attached locally on device]',
        diagnosticsJson: JSON.stringify({
          databaseSchemaVersion: 28,
          appVersion: '1.4.2',
          appVersionCode: 10402,
          screenshotAttached: true,
          screenshotFilename: 'receipt_bug.png',
          screenshotSizeBytes: 245760,
        }),
        screenshotUrl: 'https://firebasestorage.googleapis.com/v0/b/pos-development-7fa10.firebasestorage.app/o/errorScreenshots%2Fbusiness-1%2Fabc.png?alt=media&token=tok',
        screenshotKey: 'errorScreenshots/business-1/abc.png',
        metadata: { correlationId: 'corr_42', source: 'support-center', retryCount: 2 },
      });
      if (!('entry' in bugReport)) throw new Error('Expected bug report entry');
      expect(bugReport.entry).to.include({
        screen: 'BILLING',
        module: 'BILLING',
        databaseSchemaVersion: 28,
        screenshotAttached: true,
        screenshotFilename: 'receipt_bug.png',
        screenshotSizeBytes: 245760,
        screenshotKey: 'errorScreenshots/business-1/abc.png',
      });
      expect(bugReport.entry.metadata).to.deep.equal({
        correlationId: 'corr_42',
        source: 'support-center',
        retryCount: 2,
      });
    } finally {
      db.collection = originalCollection;
      db.runTransaction = originalRunTransaction;
    }
  });
});
