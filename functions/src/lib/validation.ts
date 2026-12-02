import { HttpsError } from 'firebase-functions/v2/https';

export type PlanTier = 'FREE' | 'TRIAL' | 'PRO' | 'ENTERPRISE';
export type PaidPlanTier = 'PRO' | 'ENTERPRISE' | 'TRIAL';

export const DAY_MS = 86_400_000;
const MAX_DURATION_DAYS = 3650;

function invalid(message: string): never {
  throw new HttpsError('invalid-argument', message);
}

export function parsePlanTier(input: unknown): PlanTier {
  if (typeof input !== 'string') invalid('planTier is required');
  const normalized = input.trim().toUpperCase();
  if (normalized === 'FREE' || normalized === 'TRIAL' || normalized === 'PRO' || normalized === 'ENTERPRISE') {
    return normalized;
  }
  invalid('planTier must be FREE, TRIAL, PRO or ENTERPRISE');
}

/** Admin subscription creation: PRO/ENTERPRISE, or a trial entitlement via `isTrial`. */
export function parsePaidPlan(input: { planTier?: unknown; isTrial?: unknown }): PaidPlanTier {
  const requestedTier = input.planTier === undefined || input.planTier === null ? undefined : parsePlanTier(input.planTier);
  if (input.isTrial === true) {
    if (requestedTier && requestedTier !== 'TRIAL') invalid('isTrial conflicts with a paid planTier');
    return 'TRIAL';
  }
  if (input.isTrial !== undefined && input.isTrial !== false && input.isTrial !== null) {
    invalid('isTrial must be a boolean');
  }
  if (!requestedTier) invalid('planTier is required');
  if (requestedTier === 'FREE') invalid('FREE is the default tier and cannot be assigned as a paid subscription');
  return requestedTier;
}

export function validateMinorAmount(input: unknown, field = 'amount'): number {
  if (typeof input !== 'number' || !Number.isSafeInteger(input) || input < 0) {
    invalid(`${field} must be a non-negative integer in minor units`);
  }
  return input;
}

export function parseCurrencyCode(input: unknown, defaultCode = 'INR'): string {
  if (input === undefined || input === null) return defaultCode;
  if (typeof input !== 'string') invalid('currencyCode must be a three-letter code');
  const code = input.trim().toUpperCase();
  if (!/^[A-Z]{3}$/.test(code)) invalid('currencyCode must be a three-letter code');
  return code;
}

export function parseDurationDays(input: unknown): number {
  if (typeof input !== 'number' || !Number.isSafeInteger(input) || input < 1 || input > MAX_DURATION_DAYS) {
    invalid(`durationDays must be a whole number between 1 and ${MAX_DURATION_DAYS}`);
  }
  return input;
}

export function parseTimestampMs(input: unknown, field: string): number {
  if (typeof input === 'number' && Number.isSafeInteger(input)) return input;
  if (typeof input === 'string') {
    const parsed = Date.parse(input);
    if (!Number.isNaN(parsed)) return parsed;
  }
  invalid(`${field} must be an ISO date string or epoch milliseconds`);
}

export function resolveTerm(
  input: { startsAt?: unknown; durationDays?: unknown; expiresAt?: unknown },
  nowMs: number,
): { startsAtMs: number; expiresAtMs: number } {
  const startsAtMs = input.startsAt === undefined || input.startsAt === null ? nowMs : parseTimestampMs(input.startsAt, 'startsAt');
  const hasDuration = input.durationDays !== undefined && input.durationDays !== null;
  const hasExpiry = input.expiresAt !== undefined && input.expiresAt !== null;
  if (hasDuration === hasExpiry) invalid('provide exactly one of durationDays or expiresAt');

  const expiresAtMs = hasDuration ? startsAtMs + parseDurationDays(input.durationDays) * DAY_MS : parseTimestampMs(input.expiresAt, 'expiresAt');
  if (!Number.isSafeInteger(expiresAtMs) || expiresAtMs <= startsAtMs) invalid('expiresAt must be after startsAt');
  return { startsAtMs, expiresAtMs };
}
