import { Request, Response, NextFunction } from 'express';
import { AuthenticatedRequest } from '../types';

interface RateBucket {
  timestamps: number[];
}

const buckets = new Map<string, RateBucket>();

/**
 * In-memory sliding-window rate limiter per admin UID / IP and route group.
 */
export function rateLimit(options: {
  windowMs?: number;
  maxRequests: number;
  keyPrefix: string;
}) {
  const windowMs = options.windowMs ?? 60_000;
  const maxRequests = options.maxRequests;
  const keyPrefix = options.keyPrefix;

  return (req: Request, res: Response, next: NextFunction): void => {
    const authReq = req as AuthenticatedRequest & { userUid?: string };
    const identity = authReq.adminUid || authReq.userUid || req.ip || 'anonymous';
    const key = `${keyPrefix}:${identity}`;
    const now = Date.now();
    const cutoff = now - windowMs;

    const bucket = buckets.get(key) ?? { timestamps: [] };
    bucket.timestamps = bucket.timestamps.filter((ts) => ts > cutoff);

    res.setHeader('X-RateLimit-Limit', String(maxRequests));
    res.setHeader('X-RateLimit-Remaining', String(Math.max(0, maxRequests - bucket.timestamps.length)));

    if (bucket.timestamps.length >= maxRequests) {
      const oldest = bucket.timestamps[0] ?? now;
      const retryAfterSec = Math.max(1, Math.ceil((oldest + windowMs - now) / 1000));
      res.setHeader('Retry-After', String(retryAfterSec));
      res.status(429).json({
        success: false,
        error: `Rate limit exceeded. Try again in ${retryAfterSec}s.`,
      });
      return;
    }

    bucket.timestamps.push(now);
    buckets.set(key, bucket);

    // Occasional cleanup to avoid unbounded map growth across warm instances
    if (buckets.size > 2000) {
      for (const [entryKey, entry] of buckets.entries()) {
        if (entry.timestamps.every((ts) => ts <= cutoff)) {
          buckets.delete(entryKey);
        }
      }
    }

    next();
  };
}

export function resetRateLimiterForTests(): void {
  buckets.clear();
}
