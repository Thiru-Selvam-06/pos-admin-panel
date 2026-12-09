/** Rules cannot parse ISO strings. Preserve API dates alongside rule-safe mirrors. */
export function subscriptionRuleFields(value: any): Record<string, number | null> {
  const result: Record<string, number | null> = {};
  for (const field of ['startsAt', 'expiresAt', 'trialEndsAt', 'freezeAt']) {
    if (!(field in value)) continue;
    const raw = value[field];
    const milliseconds = raw == null ? null : typeof raw?.toMillis === 'function' ? raw.toMillis() : typeof raw === 'number' ? raw : Date.parse(raw);
    if (milliseconds !== null && !Number.isFinite(milliseconds)) throw new Error('Invalid subscription date');
    result[field + 'Ms'] = milliseconds;
  }
  return result;
}
