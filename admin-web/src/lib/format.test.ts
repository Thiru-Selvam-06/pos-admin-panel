import { describe, expect, it } from 'vitest';
import { formatDate, formatMinor, formatPercent } from './format';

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
  });
});
