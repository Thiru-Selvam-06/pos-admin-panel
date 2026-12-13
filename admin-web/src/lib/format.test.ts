import { describe, expect, it } from 'vitest';
import { formatBusinessLabel, formatBusinessName, formatDate, formatMinor, formatPercent, toPlanCode } from './format';
import { formatAuditAction } from './audit-labels';

describe('formatMinor', () => {
  it('formats integer minor units with an explicit currency code', () => {
    expect(formatMinor(123456, 'INR')).toContain('1,234.56');
    expect(formatMinor(123456, 'INR')).toContain('INR');
  });

  it('does not turn a missing value into a fabricated amount', () => {
    expect(formatMinor(null, 'INR')).toBe('—');
  });
});

describe('formatPercent', () => {
  it('shows an em dash when there is no comparable previous period', () => {
    expect(formatPercent(null)).toBe('—');
  });

  it('shows a signed percentage', () => {
    expect(formatPercent(12.5)).toBe('+12.5%');
    expect(formatPercent(-4)).toBe('-4%');
  });
});

describe('formatDate', () => {
  it('renders an absent timestamp as an em dash', () => {
    expect(formatDate(0, 'Asia/Kolkata')).toBe('—');
    expect(formatDate('', 'Asia/Kolkata')).toBe('—');
  });

  it('formats ISO timestamp strings and epoch millisecond numbers cleanly', () => {
    const iso = '2026-12-13T14:25:47.142Z';
    expect(formatDate(iso, 'Asia/Kolkata')).not.toBe('—');
    expect(formatDate(Date.parse(iso), 'Asia/Kolkata')).toBe(formatDate(iso, 'Asia/Kolkata'));
  });
});

describe('business display helpers', () => {
  it('shows business name and phone number when both are present', () => {
    expect(
      formatBusinessLabel({
        id: 'biz_1',
        name: 'Fresh Mart',
        phone: '+919876543210',
        ownerEmail: 'owner@freshmart.in',
      }),
    ).toBe('Fresh Mart (+919876543210 · owner@freshmart.in)');
  });

  it('falls back to phone number when business name is empty instead of showing ()', () => {
    const biz = { id: 'biz_2', name: '', phone: '+919876543210', ownerEmail: '' };
    expect(formatBusinessName(biz)).toBe('+919876543210');
    expect(formatBusinessLabel(biz)).toBe('+919876543210');
  });
});

describe('formatAuditAction', () => {
  it('maps raw backend action names into human-readable labels', () => {
    expect(formatAuditAction('account.update')).toBe('Account Updated');
    expect(formatAuditAction('sub.assign')).toBe('Subscription Assigned');
  });
});

describe('toPlanCode', () => {
  it('auto-generates safe uppercase plan codes from human names', () => {
    expect(toPlanCode('Pro Monthly')).toBe('PRO_MONTHLY');
    expect(toPlanCode('  Gold Tier (2026)  ')).toBe('GOLD_TIER_2026');
  });
});
