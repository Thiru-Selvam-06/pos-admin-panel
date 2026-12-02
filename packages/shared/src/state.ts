/**
 * Subscription state computation
 * Based on /contract/vectors/subscription-state.json
 * 
 * This function MUST pass all test vectors in both backend and frontend.
 */

import type { SubscriptionState } from './types';

export interface StateConfig {
  EXPIRING_DAYS: number;
}

export const DEFAULT_STATE_CONFIG: StateConfig = {
  EXPIRING_DAYS: 7,
};

/**
 * Compute subscription state from timestamps
 * 
 * @param now - Current timestamp
 * @param trialEndsAt - Trial end timestamp (nullable)
 * @param paidUntil - Paid until timestamp (nullable)
 * @param adminOverride - Admin override status (nullable, 'SUSPENDED')
 * @param config - Configuration (defaults to 7-day expiring window)
 * @returns Subscription state
 */
export function computeSubscriptionState(
  now: Date | string,
  trialEndsAt: Date | string | null | undefined,
  paidUntil: Date | string | null | undefined,
  adminOverride: 'SUSPENDED' | null | undefined,
  config: StateConfig = DEFAULT_STATE_CONFIG
): SubscriptionState {
  const nowMs = typeof now === 'string' ? new Date(now).getTime() : now.getTime();
  
  // Admin override always wins
  if (adminOverride === 'SUSPENDED') {
    return 'FROZEN';
  }
  
  // Check paid subscription first
  if (paidUntil) {
    const paidUntilMs = typeof paidUntil === 'string' ? new Date(paidUntil).getTime() : paidUntil.getTime();
    const expiringThresholdMs = paidUntilMs - (config.EXPIRING_DAYS * 24 * 60 * 60 * 1000);
    
    if (nowMs < expiringThresholdMs) {
      return 'PAID';
    } else if (nowMs < paidUntilMs) {
      return 'EXPIRING';
    } else {
      return 'FROZEN';
    }
  }
  
  // Check trial
  if (trialEndsAt) {
    const trialEndsAtMs = typeof trialEndsAt === 'string' ? new Date(trialEndsAt).getTime() : trialEndsAt.getTime();
    
    if (nowMs < trialEndsAtMs) {
      return 'TRIAL';
    } else {
      return 'FROZEN';
    }
  }
  
  // No trial, no payment = frozen
  return 'FROZEN';
}

/**
 * Compute effective business limit from account's subscriptions
 * Returns the highest businessLimit among non-FROZEN subscriptions
 * 
 * @param subscriptions - Array of subscriptions with computed states
 * @param now - Current timestamp
 * @param override - Account-level business limit override
 * @returns Effective business limit (minimum 1)
 */
export function computeEffectiveBusinessLimit(
  subscriptions: Array<{
    planVersion: { limits: { businessLimit: number } };
    trialEndsAt?: string | null;
    paidUntil?: string | null;
    adminOverride?: 'SUSPENDED' | null;
  }>,
  now: Date | string,
  override?: number | null
): number {
  if (override) {
    return override;
  }
  
  const limits = subscriptions
    .filter(sub => {
      const state = computeSubscriptionState(
        now,
        sub.trialEndsAt,
        sub.paidUntil,
        sub.adminOverride
      );
      return state !== 'FROZEN';
    })
    .map(sub => sub.planVersion.limits.businessLimit);
  
  return limits.length > 0 ? Math.max(...limits) : 1;
}
