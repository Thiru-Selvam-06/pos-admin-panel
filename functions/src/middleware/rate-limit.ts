import { Request, Response, NextFunction } from 'express';
import { AuthenticatedRequest } from '../types';
import { db } from '../lib/firebase-admin';

interface RateBucket {
  timestamps: number[];
}

const buckets = new Map<string, RateBucket>();

async function checkDistributedBucket(
  key: string,
  windowMs: number,
  maxRequests: number,
): Promise<{ allowed: boolean; remaining: number; retryAfterSec: number } | null> {
  try {
    const windowId = Math.floor(Date.now() / windowMs);
    const docId = `${key}_${windowId}`.replace(/[^a-zA-Z0-9._:-]/g, '_').slice(0, 140);
    const ref = db.collection('rateLimitBuckets').doc(docId);

    return await db.runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      const count = snap.exists ? Number(snap.data()?.count || 0) : 0;
      const now = Date.now();
      const windowEndMs = (windowId + 1) * windowMs;
      const retryAfterSec = Math.max(1, Math.ceil((windowEndMs - now) / 1000));

      if (count >= maxRequests) {
        return { allowed: false, remaining: 0, retryAfterSec };
      }
      tx.set(
        ref,
        {
          key,
          count: count + 1,
          expiresAt: new Date(windowEndMs + 60_000).toISOString(),
          updatedAt: now,
        },
        { merge: true },
      );
      return {
        allowed: true,
        remaining: Math.max(0, maxRequests - (count + 1)),
        retryAfterSec,
      };
    });
  } catch {
    // Graceful fallback to local sliding window when Firestore transaction is unavailable (e.g. unit tests)
    return null;
  }
}

/**
 * Sliding-window rate limiter per admin UID / user UID / forwarded client IP and route group.
 * Supports optional Firestore-backed distributed enforcement (`distributed: true`) for cross-instance protection.
 */
export function rateLimit(options: {
  windowMs?: number;
  maxRequests: number;
  keyPrefix: string;
  distributed?: boolean;
}) {
  const windowMs = options.windowMs ?? 60_000;
  const maxRequests = options.maxRequests;
  const keyPrefix = options.keyPrefix;
  const distributed = options.distributed === true;

  return async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    const authReq = req as AuthenticatedRequest & { userUid?: string };
    const xff = req.headers?.['x-forwarded-for'];
    const forwardedIp =
      typeof xff === 'string' ? xff.split(',')[0].trim() : undefined;
    const identity = authReq.adminUid || authReq.userUid || forwardedIp || req.ip || 'anonymous';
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

    if (buckets.size > 2000) {
      for (const [entryKey, entry] of buckets.entries()) {
        if (entry.timestamps.every((ts) => ts <= cutoff)) {
          buckets.delete(entryKey);
        }
      }
    }

    if (distributed) {
      const dist = await checkDistributedBucket(key, windowMs, maxRequests);
      if (dist) {
        res.setHeader('X-RateLimit-Remaining', String(dist.remaining));
        if (!dist.allowed) {
          res.setHeader('Retry-After', String(dist.retryAfterSec));
          res.status(429).json({
            success: false,
            error: `Rate limit exceeded. Try again in ${dist.retryAfterSec}s.`,
          });
          return;
        }
      }
    }

    next();
  };
}

export function resetRateLimiterForTests(): void {
  buckets.clear();
}
