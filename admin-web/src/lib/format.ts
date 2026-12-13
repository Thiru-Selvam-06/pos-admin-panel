export function formatMinor(minor: number | null | undefined, currencyCode: string): string {
  if (minor === null || minor === undefined || !Number.isFinite(minor)) return '—';
  const amount = new Intl.NumberFormat('en-IN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(minor / 100);
  return `${currencyCode || 'INR'} ${amount}`;
}

export function formatPercent(value: number | null): string {
  if (value === null || !Number.isFinite(value)) return '—';
  return `${value > 0 ? '+' : ''}${value}%`;
}

export function formatDate(epochMs: unknown, timeZone: string): string {
  let ms: number;
  if (typeof epochMs === 'number') {
    ms = epochMs;
  } else if (typeof epochMs === 'string') {
    const trimmed = epochMs.trim();
    if (!trimmed) return '—';
    ms = /^\d+$/.test(trimmed) ? Number(trimmed) : Date.parse(trimmed);
  } else {
    ms = Number(epochMs ?? 0);
  }
  if (!Number.isFinite(ms) || ms <= 0) return '—';
  return new Intl.DateTimeFormat('en-IN', {
    timeZone,
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(ms));
}

export interface BusinessDisplayFields {
  id: string;
  name?: string;
  displayName?: string;
  legalName?: string;
  phone?: string;
  ownerEmail?: string;
}

export function formatBusinessName(biz: BusinessDisplayFields | null | undefined, fallbackId?: string): string {
  if (!biz) return fallbackId || '—';
  const primary = [biz.displayName, biz.name, biz.legalName]
    .map((v) => (typeof v === 'string' ? v.trim() : ''))
    .find((v) => v.length > 0);
  if (primary) return primary;

  const phone = typeof biz.phone === 'string' ? biz.phone.trim() : '';
  if (phone) return phone;

  const email = typeof biz.ownerEmail === 'string' ? biz.ownerEmail.trim() : '';
  if (email) return email;

  return biz.id || fallbackId || '—';
}

export function formatBusinessContact(biz: BusinessDisplayFields | null | undefined): string {
  if (!biz) return '';
  const phone = typeof biz.phone === 'string' ? biz.phone.trim() : '';
  const email = typeof biz.ownerEmail === 'string' ? biz.ownerEmail.trim() : '';
  return [phone, email].filter(Boolean).join(' · ');
}

export function formatBusinessLabel(biz: BusinessDisplayFields | null | undefined): string {
  if (!biz) return '—';
  const primary = formatBusinessName(biz);
  const phone = typeof biz.phone === 'string' ? biz.phone.trim() : '';
  const email = typeof biz.ownerEmail === 'string' ? biz.ownerEmail.trim() : '';

  const details: string[] = [];
  if (phone && phone !== primary) details.push(phone);
  if (email && email !== primary) details.push(email);

  return details.length > 0 ? `${primary} (${details.join(' · ')})` : primary;
}

export function toPlanCode(name: string): string {
  return name
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9_-]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 40);
}
