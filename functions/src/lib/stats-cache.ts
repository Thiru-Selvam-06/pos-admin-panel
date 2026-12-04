export interface CachedStatsPayload {
  subscriptionCounts: {
    TRIAL: number;
    PAID: number;
    EXPIRING: number;
    FROZEN: number;
    total: number;
  };
  revenue: Record<string, number>;
  computedAt: string;
}

const STATS_CACHE_TTL_MS = 30_000;

let statsCache: {
  expiresAtMs: number;
  data: CachedStatsPayload;
} | null = null;

export function getCachedStats(nowMs = Date.now()): CachedStatsPayload | null {
  if (statsCache && nowMs < statsCache.expiresAtMs) {
    return statsCache.data;
  }
  return null;
}

export function setCachedStats(data: CachedStatsPayload, nowMs = Date.now()): void {
  statsCache = {
    expiresAtMs: nowMs + STATS_CACHE_TTL_MS,
    data,
  };
}

export function invalidateStatsCache(): void {
  statsCache = null;
}
