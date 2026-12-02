import { HttpsError } from 'firebase-functions/v2/https';
import { DAY_MS, parseDurationDays, parsePlanTier, parseTimestampMs, type PlanTier } from './validation';

export type SubscriptionStatus =
  | 'PENDING_CLAIM'
  | 'PENDING_BUSINESS'
  | 'TRIAL'
  | 'ACTIVE'
  | 'EXPIRED'
  | 'SUSPENDED'
  | 'CANCELLED';

export type LifecycleAction = 'RENEW' | 'EXTEND' | 'CHANGE_PLAN' | 'SUSPEND' | 'REACTIVATE' | 'CANCEL';

export interface EntitlementWindow {
  status: string;
  startsAtMs: number;
  expiresAtMs: number;
}

export interface SubscriptionForLifecycle extends EntitlementWindow {
  id: string;
  planTier: string;
  history?: readonly unknown[];
}

export interface LifecycleInput {
  action: unknown;
  planTier?: unknown;
  durationDays?: unknown;
  expiresAt?: unknown;
  expiresAtMs?: unknown;
  note?: unknown;
}

export interface LifecycleResult {
  planTier: PlanTier;
  status: SubscriptionStatus;
  startsAtMs: number;
  expiresAtMs: number;
  historyEntry: Record<string, unknown>;
}

const ENTITLED_STATUSES = new Set(['ACTIVE', 'TRIAL']);
const ACTIONS = new Set(['RENEW', 'EXTEND', 'CHANGE_PLAN', 'SUSPEND', 'REACTIVATE', 'CANCEL']);

function fail(code: 'invalid-argument' | 'failed-precondition', message: string): never {
  throw new HttpsError(code, message);
}

/** Server time and status both decide access; a browser-cached status never grants it. */
export function isEntitled(subscription: EntitlementWindow, nowMs: number): boolean {
  return ENTITLED_STATUSES.has(subscription.status) && nowMs >= subscription.startsAtMs && nowMs < subscription.expiresAtMs;
}

export function deriveDisplayStatus(subscription: EntitlementWindow, nowMs: number): SubscriptionStatus {
  if (ENTITLED_STATUSES.has(subscription.status) && nowMs >= subscription.expiresAtMs) return 'EXPIRED';
  return subscription.status as SubscriptionStatus;
}

/** Renewal extends the later of now and the existing expiry, so paid time is never lost. */
export function extendExpiry(currentExpiryMs: number, nowMs: number, durationDays: number): number {
  return Math.max(currentExpiryMs, nowMs) + Math.max(0, Math.floor(durationDays)) * DAY_MS;
}

function statusForPlan(planTier: PlanTier, expiresAtMs: number, nowMs: number): SubscriptionStatus {
  if (expiresAtMs <= nowMs) return 'EXPIRED';
  return planTier === 'TRIAL' ? 'TRIAL' : 'ACTIVE';
}

function targetExpiry(subscription: SubscriptionForLifecycle, input: LifecycleInput, nowMs: number): number {
  const hasDuration = input.durationDays !== undefined && input.durationDays !== null;
  const rawExpiry = input.expiresAtMs !== undefined && input.expiresAtMs !== null ? input.expiresAtMs : input.expiresAt;
  const hasExpiry = rawExpiry !== undefined && rawExpiry !== null;
  if (hasDuration === hasExpiry) fail('invalid-argument', 'provide exactly one of durationDays or expiresAtMs');
  const next = hasDuration
    ? extendExpiry(subscription.expiresAtMs, nowMs, parseDurationDays(input.durationDays))
    : parseTimestampMs(rawExpiry, 'expiresAtMs');
  if (next <= Math.max(subscription.expiresAtMs, nowMs)) {
    fail('failed-precondition', 'renewal must not shorten the current paid term');
  }
  return next;
}

export function applyLifecycleAction(
  subscription: SubscriptionForLifecycle,
  input: LifecycleInput,
  nowMs: number,
): LifecycleResult {
  if (typeof input.action !== 'string' || !ACTIONS.has(input.action)) fail('invalid-argument', 'unknown lifecycle action');
  const action = input.action as LifecycleAction;
  const fromStatus = deriveDisplayStatus(subscription, nowMs);
  let planTier: PlanTier = parsePlanTier(subscription.planTier);
  let status: SubscriptionStatus = fromStatus;
  let expiresAtMs = subscription.expiresAtMs;

  switch (action) {
    case 'RENEW':
    case 'EXTEND':
      if (fromStatus === 'CANCELLED') fail('failed-precondition', 'a cancelled subscription cannot be renewed');
      expiresAtMs = targetExpiry(subscription, input, nowMs);
      status = fromStatus === 'SUSPENDED' ? 'SUSPENDED' : statusForPlan(planTier, expiresAtMs, nowMs);
      break;
    case 'CHANGE_PLAN': {
      if (fromStatus === 'CANCELLED') fail('failed-precondition', 'a cancelled subscription cannot be changed');
      const requested = input.planTier === undefined || input.planTier === null ? undefined : parsePlanTier(input.planTier);
      if (!requested || requested === 'FREE') fail('invalid-argument', 'planTier must be TRIAL, PRO or ENTERPRISE');
      planTier = requested;
      const hasDuration = input.durationDays !== undefined && input.durationDays !== null;
      const hasExpiry = input.expiresAtMs !== undefined || input.expiresAt !== undefined;
      if (hasDuration || hasExpiry) expiresAtMs = targetExpiry(subscription, input, nowMs);
      status = fromStatus === 'SUSPENDED' ? 'SUSPENDED' : statusForPlan(planTier, expiresAtMs, nowMs);
      break;
    }
    case 'SUSPEND':
      if (fromStatus !== 'ACTIVE' && fromStatus !== 'TRIAL') fail('failed-precondition', 'only a live entitlement can be suspended');
      status = 'SUSPENDED';
      break;
    case 'REACTIVATE':
      if (fromStatus !== 'SUSPENDED') fail('failed-precondition', 'only a suspended subscription can be reactivated');
      if (expiresAtMs <= nowMs) fail('failed-precondition', 'renew the expired subscription before reactivating');
      status = statusForPlan(planTier, expiresAtMs, nowMs);
      break;
    case 'CANCEL':
      if (fromStatus === 'CANCELLED') fail('failed-precondition', 'subscription is already cancelled');
      status = 'CANCELLED';
      break;
  }

  const note = typeof input.note === 'string' && input.note.trim() ? input.note.trim().slice(0, 500) : undefined;
  return {
    planTier,
    status,
    startsAtMs: subscription.startsAtMs,
    expiresAtMs,
    historyEntry: {
      action,
      atMs: nowMs,
      at: new Date(nowMs).toISOString(),
      fromStatus,
      toStatus: status,
      ...(planTier !== subscription.planTier ? { planTier } : {}),
      ...(expiresAtMs !== subscription.expiresAtMs ? { expiresAtMs } : {}),
      ...(note ? { note } : {}),
    },
  };
}
