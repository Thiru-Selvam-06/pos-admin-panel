import { db } from './firebase-admin';
import { toIsoString } from './business-service';

export type ReportType = 'full' | 'sales30d';
export type ReportFormat = 'csv' | 'json';

function parsePayload(rawJson: unknown): Record<string, any> {
  if (typeof rawJson !== 'string' || !rawJson.trim()) return {};
  try {
    const parsed = JSON.parse(rawJson);
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch {
    return {};
  }
}

function csvCell(val: unknown): string {
  return `"${String(val ?? '').replace(/"/g, '""')}"`;
}

function toCsv(headers: string[], rows: unknown[][]): string {
  return [headers, ...rows].map((row) => row.map(csvCell).join(',')).join('\n');
}

function extractAmount(payload: Record<string, any>): number {
  for (const key of [
    'totalAmount',
    'grandTotal',
    'netAmount',
    'total',
    'amount',
    'billAmount',
    'paidAmount',
  ]) {
    const num = Number(payload[key]);
    if (Number.isFinite(num)) return num;
  }
  const minor = Number(payload.totalMinor ?? payload.amountMinor);
  if (Number.isFinite(minor)) return minor / 100;
  return 0;
}

const EXCLUDED_SALE_STATUSES = new Set(['VOIDED', 'CANCELLED', 'DELETED', 'REFUNDED', 'DRAFT']);

function isSaleEntity(entityType: string): boolean {
  const t = entityType.toLowerCase();
  if (t.includes('return') || t.includes('refund') || t.includes('payment')) return false;
  return (
    t === 'sale' ||
    t.includes('sale') ||
    t.includes('invoice') ||
    t.includes('bill') ||
    t.includes('order') ||
    t.includes('receipt')
  );
}

function resolveSaleStatus(rec: Record<string, any>, payload: Record<string, any>): string {
  if (rec.deletedFlag === true) return 'DELETED';
  const raw = String(payload.status || rec.status || 'COMPLETED').trim().toUpperCase();
  return raw || 'COMPLETED';
}

export function isEligibleSaleForTotals(rec: Record<string, any>, payload: Record<string, any>): boolean {
  return !EXCLUDED_SALE_STATUSES.has(resolveSaleStatus(rec, payload));
}

function isInventoryEntity(entityType: string): boolean {
  const t = entityType.toLowerCase();
  return (
    t.includes('item') ||
    t.includes('product') ||
    t.includes('inventory') ||
    t.includes('stock') ||
    t.includes('catalog')
  );
}

/**
 * Generates an on-demand business report (inventory, outlets, members, and last 30 days sales)
 * directly in memory without storing any report document or file in Firebase.
 */
export async function generateBusinessReport(
  businessId: string,
  type: ReportType,
  format: ReportFormat,
): Promise<{ filename: string; contentType: string; content: string }> {
  const trimmedId = businessId.trim();
  const bizDoc = await db.collection('businesses').doc(trimmedId).get();
  if (!bizDoc.exists) {
    throw new Error('Business not found');
  }

  const bizRaw = bizDoc.data() as any;
  const bizName = String(bizRaw.displayName || bizRaw.name || trimmedId);
  const safeSlug = bizName.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || trimmedId;
  const nowMs = Date.now();
  const thirtyDaysAgoMs = nowMs - 30 * 24 * 60 * 60 * 1000;

  const [subDoc, outletsSnap, membersSnap] = await Promise.all([
    db.collection('subscriptions').doc(trimmedId).get(),
    db.collection('businesses').doc(trimmedId).collection('outlets').get(),
    db.collection('businesses').doc(trimmedId).collection('members').get(),
  ]);

  const inventoryItems: Array<Record<string, any>> = [];
  const salesLast30Days: Array<Record<string, any>> = [];
  const stockMovements30d: Array<Record<string, any>> = [];
  const otherRecordsSummary: Record<string, number> = {};

  for (const outletDoc of outletsSnap.docs) {
    const outlet = outletDoc.data() as any;
    const outletName = String(outlet.name || outletDoc.id);

    const [recordsSnap, ledgerSnap] = await Promise.all([
      outletDoc.ref.collection('records').get(),
      type === 'full' ? outletDoc.ref.collection('stockLedger').get() : Promise.resolve(null),
    ]);

    for (const recDoc of recordsSnap.docs) {
      const rec = recDoc.data() as any;
      if (rec.deletedFlag === true) continue;

      const entityType = String(rec.entityType || 'RECORD');
      const createdAtIso = toIsoString(rec.createdAt, rec.clientUpdatedAtMs);
      const updatedAtIso = toIsoString(rec.updatedAt ?? rec.createdAt, rec.clientUpdatedAtMs);
      const createdMs = new Date(createdAtIso).getTime();
      const payload = parsePayload(rec.payloadJson);

      if (isSaleEntity(entityType)) {
        if (!Number.isFinite(createdMs) || createdMs >= thirtyDaysAgoMs) {
          const saleStatus = resolveSaleStatus(rec, payload);
          const validForTotals = !EXCLUDED_SALE_STATUSES.has(saleStatus);
          salesLast30Days.push({
            outletId: outletDoc.id,
            outletName,
            recordId: recDoc.id,
            entityType,
            status: saleStatus,
            validForTotals,
            invoiceNumber: payload.invoiceNumber || payload.billNumber || payload.orderNumber || rec.localRecordKey || recDoc.id,
            customerName: payload.customerName || payload.partyName || '',
            billedBy: payload.billedBy || payload.cashierName || payload.createdByName || '',
            deletedBy: payload.deletedBy || payload.cancelledBy || '',
            paymentMode: payload.paymentMode || payload.paymentMethod || '',
            amount: extractAmount(payload),
            createdAt: createdAtIso,
          });
        }
      } else if (type === 'full' && isInventoryEntity(entityType)) {
        inventoryItems.push({
          outletId: outletDoc.id,
          outletName,
          recordId: recDoc.id,
          entityType,
          name: payload.name || payload.itemName || payload.title || rec.localRecordKey || recDoc.id,
          sku: payload.sku || payload.barcode || payload.code || '',
          category: payload.category || payload.categoryName || '',
          stockQty: payload.quantity ?? payload.stockQty ?? payload.currentStock ?? payload.qty ?? '',
          unitPrice: payload.sellingPrice ?? payload.price ?? payload.mrp ?? '',
          purchasePrice: payload.purchasePrice ?? payload.costPrice ?? '',
          updatedAt: updatedAtIso,
        });
      } else {
        otherRecordsSummary[entityType] = (otherRecordsSummary[entityType] || 0) + 1;
      }
    }

    if (ledgerSnap) {
      for (const ledDoc of ledgerSnap.docs) {
        const l = ledDoc.data() as any;
        const tsIso = toIsoString(l.createdAt, l.clientTimestampMs);
        const tsMs = new Date(tsIso).getTime();
        if (!Number.isFinite(tsMs) || tsMs >= thirtyDaysAgoMs) {
          stockMovements30d.push({
            outletId: outletDoc.id,
            outletName,
            operationId: ledDoc.id,
            itemId: l.itemId || l.productId || l.localRecordKey || '',
            delta: l.delta ?? l.quantityDelta ?? '',
            reason: l.reason || l.operationType || '',
            createdAt: tsIso,
          });
        }
      }
    }
  }

  const eligibleSales30d = salesLast30Days.filter((s) => s.validForTotals);
  const excludedSales30d = salesLast30Days.filter((s) => !s.validForTotals);
  const totalSales30d = eligibleSales30d.reduce((acc, s) => acc + (Number(s.amount) || 0), 0);
  const excludedAmount30d = excludedSales30d.reduce((acc, s) => acc + (Number(s.amount) || 0), 0);
  const dateTag = new Date(nowMs).toISOString().slice(0, 10);

  if (format === 'json') {
    const payload =
      type === 'sales30d'
        ? {
            generatedAt: new Date(nowMs).toISOString(),
            ephemeral: true,
            windowDays: 30,
            businessId: trimmedId,
            businessName: bizName,
            currencyCode: bizRaw.currencyCode || 'INR',
            totalSalesCount: eligibleSales30d.length,
            totalSalesAmount: Number(totalSales30d.toFixed(2)),
            excludedNonActiveCount: excludedSales30d.length,
            excludedNonActiveAmount: Number(excludedAmount30d.toFixed(2)),
            sales: salesLast30Days,
          }
        : {
            generatedAt: new Date(nowMs).toISOString(),
            ephemeral: true,
            business: {
              id: trimmedId,
              name: bizName,
              phone: bizRaw.businessPhone || bizRaw.phone || '',
              status: bizRaw.status || 'ACTIVE',
              currencyCode: bizRaw.currencyCode || 'INR',
              planTier: bizRaw.planTier || 'FREE',
              accessOverrides: bizRaw.accessOverrides || null,
            },
            subscription: subDoc.exists ? subDoc.data() : null,
            outlets: outletsSnap.docs.map((d) => ({ id: d.id, ...d.data() })),
            members: membersSnap.docs.map((d) => ({ id: d.id, ...d.data() })),
            inventoryCount: inventoryItems.length,
            inventory: inventoryItems,
            salesLast30DaysSummary: {
              count: eligibleSales30d.length,
              totalAmount: Number(totalSales30d.toFixed(2)),
              excludedNonActiveCount: excludedSales30d.length,
              excludedNonActiveAmount: Number(excludedAmount30d.toFixed(2)),
            },
            salesLast30Days,
            stockMovementsLast30Days: stockMovements30d,
            otherRecordCounts: otherRecordsSummary,
          };

    return {
      filename: `${safeSlug}-${type}-${dateTag}.json`,
      contentType: 'application/json; charset=utf-8',
      content: JSON.stringify(payload, null, 2),
    };
  }

  // CSV format
  if (type === 'sales30d') {
    const csv = toCsv(
      ['Business', 'Outlet', 'Record ID', 'Type', 'Status', 'Counted In Totals', 'Invoice / Ref', 'Customer', 'Billed By', 'Deleted By', 'Payment Mode', 'Amount', 'Date'],
      salesLast30Days.map((s) => [
        bizName,
        s.outletName,
        s.recordId,
        s.entityType,
        s.status,
        s.validForTotals ? 'YES' : 'NO',
        s.invoiceNumber,
        s.customerName,
        s.billedBy,
        s.deletedBy,
        s.paymentMode,
        s.amount,
        s.createdAt,
      ]),
    );
    return {
      filename: `${safeSlug}-sales-30d-${dateTag}.csv`,
      contentType: 'text/csv; charset=utf-8',
      content: csv,
    };
  }

  // Full report CSV combines Inventory + Last 30d Sales sections cleanly
  const rows: unknown[][] = [
    ['SUMMARY', 'Business', bizName, 'Status', bizRaw.status || 'ACTIVE', 'Outlets', outletsSnap.size, 'Members', membersSnap.size],
    ['SUMMARY', 'Valid 30d Sales Count', eligibleSales30d.length, 'Valid 30d Sales Total', Number(totalSales30d.toFixed(2)), 'Inventory Items', inventoryItems.length, 'Currency', bizRaw.currencyCode || 'INR'],
    ...inventoryItems.map((item) => [
      'INVENTORY',
      item.outletName,
      item.name,
      item.sku,
      item.category,
      item.stockQty,
      item.unitPrice,
      item.purchasePrice,
      item.updatedAt,
    ]),
    ...salesLast30Days.map((sale) => [
      'SALE_30D',
      sale.outletName,
      sale.invoiceNumber,
      sale.customerName,
      sale.paymentMode,
      sale.amount,
      sale.entityType,
      sale.recordId,
      sale.createdAt,
    ]),
    ...stockMovements30d.map((mv) => [
      'STOCK_LEDGER_30D',
      mv.outletName,
      mv.itemId,
      mv.reason,
      '',
      mv.delta,
      mv.operationId,
      '',
      mv.createdAt,
    ]),
  ];

  const fullCsv = toCsv(
    ['Section', 'Outlet / Key', 'Name / Ref', 'SKU / Customer', 'Category / Mode', 'Qty / Amount', 'Price / Type', 'Cost / ID', 'Timestamp'],
    rows,
  );

  return {
    filename: `${safeSlug}-full-report-${dateTag}.csv`,
    contentType: 'text/csv; charset=utf-8',
    content: fullCsv,
  };
}
