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
  const ms = typeof epochMs === 'number' ? epochMs : Number(epochMs ?? 0);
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
