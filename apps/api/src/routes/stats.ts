/**
 * Stats Routes
 * Dashboard statistics
 */

import { Hono } from 'hono';
import type { Env } from '../index';
import type { AuthContext } from '../middleware/auth';
import { requireCapability } from '../middleware/require-capability';
import { CAPABILITIES, computeSubscriptionState } from '@pos-admin/shared';
import type { Stats, Subscription } from '@pos-admin/shared';
import { getFirestoreDoc } from '../services/firestore';

export const statsRoutes = new Hono<{
  Bindings: Env;
  Variables: { auth: AuthContext; requestId: string };
}>();

/**
 * GET /stats
 * Get dashboard statistics
 */
statsRoutes.get('/', requireCapability(CAPABILITIES.BUSINESS_READ), async (c) => {
  // Read stats/subIndex
  const subIndex = await getFirestoreDoc<Record<string, any>>(c.env, 'stats/subIndex') || {};
  
  // Read stats/revenue
  const revenue = await getFirestoreDoc<Record<string, number>>(c.env, 'stats/revenue') || {};
  
  // Compute subscription counts by state
  const now = new Date();
  const counts = {
    TRIAL: 0,
    PAID: 0,
    EXPIRING: 0,
    FROZEN: 0,
    FREE: 0,
    total: 0,
  };
  
  // Iterate through subIndex and compute state for each
  for (const businessId in subIndex) {
    const entry = subIndex[businessId];
    const state = computeSubscriptionState(
      now,
      entry.trialEndsAt,
      entry.paidUntil,
      entry.adminOverride
    );
    
    counts[state]++;
    counts.total++;
  }
  
  const stats: Stats = {
    subscriptionCounts: counts,
    revenue,
    computedAt: now.toISOString(),
  };
  
  return c.json(stats);
});
