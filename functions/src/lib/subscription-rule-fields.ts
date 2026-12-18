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

/** Keep explicit denials: flattening a map to positive keys lets wildcards restore denied features. */
export function subscriptionRuleCapabilities(value: unknown): string[] | Record<string, boolean> | undefined {
  if (Array.isArray(value)) return value.filter((key): key is string => typeof key === 'string');
  if (!value || typeof value !== 'object') return undefined;
  return Object.fromEntries(Object.entries(value).filter(([, allowed]) => typeof allowed === 'boolean'));
}
