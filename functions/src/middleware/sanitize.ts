import { NextFunction, Request, Response } from 'express';

const SAFE_SEGMENT_RE = /^[a-zA-Z0-9._:@+ -]{1,160}$/;
const FORBIDDEN_KEYS = new Set(['__proto__', 'constructor', 'prototype']);

/**
 * Compares two dotted semver strings (e.g., "1.4.2" vs "1.5.0").
 * Returns -1 if a < b, 0 if equal, 1 if a > b. Ignores pre-release suffixes after '-'.
 */
export function compareSemver(a: string, b: string): number {
  const normalize = (v: string) =>
    v
      .trim()
      .replace(/^v/i, '')
      .split('-')[0]
      .split('.')
      .map((part) => {
        const n = Number.parseInt(part, 10);
        return Number.isFinite(n) && n >= 0 ? n : 0;
      });
  const pa = normalize(a);
  const pb = normalize(b);
  const len = Math.max(pa.length, pb.length, 3);
  for (let i = 0; i < len; i++) {
    const va = pa[i] ?? 0;
    const vb = pb[i] ?? 0;
    if (va < vb) return -1;
    if (va > vb) return 1;
  }
  return 0;
}

export function securityHeaders(_req: Request, res: Response, next: NextFunction): void {
  res.setHeader('X-Content-Type-Options', 'nosniff');
  res.setHeader('X-Frame-Options', 'DENY');
  res.setHeader('Referrer-Policy', 'no-referrer');
  res.setHeader('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
  res.setHeader('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
  res.setHeader('Cross-Origin-Resource-Policy', 'same-origin');
  next();
}

function cleanValue(value: unknown, depth = 0): unknown {
  if (depth > 8) return undefined;
  if (value === null || value === undefined) return value;
  if (typeof value === 'string') {
    // Strip null bytes which break C/filesystem boundaries
    return value.replace(/\0/g, '');
  }
  if (Array.isArray(value)) {
    return value.map((item) => cleanValue(item, depth + 1));
  }
  if (typeof value === 'object') {
    const out: Record<string, unknown> = {};
    for (const [k, v] of Object.entries(value as Record<string, unknown>)) {
      if (FORBIDDEN_KEYS.has(k) || k.startsWith('$')) {
        continue;
      }
      out[k] = cleanValue(v, depth + 1);
    }
    return out;
  }
  return value;
}

/**
 * Validates URL path segments (prevents path traversal / malformed Firestore document IDs)
 * and strips prototype-pollution or Mongo-style operator keys from bodies/queries.
 */
export function sanitizeInputs(req: Request, res: Response, next: NextFunction): void {
  const segments = req.path.split('/').filter(Boolean);
  for (const rawSeg of segments) {
    let decoded = rawSeg;
    try {
      decoded = decodeURIComponent(rawSeg);
    } catch {
      res.status(400).json({ success: false, error: 'Malformed URL path encoding' });
      return;
    }
    if (decoded === '..' || decoded.includes('..') || decoded.includes('/') || decoded.includes('\\') || !SAFE_SEGMENT_RE.test(decoded)) {
      res.status(400).json({ success: false, error: 'Invalid path parameter format' });
      return;
    }
  }

  if (req.body && typeof req.body === 'object') {
    req.body = cleanValue(req.body);
  }
  if (req.query && typeof req.query === 'object') {
    for (const [k, v] of Object.entries(req.query)) {
      if (FORBIDDEN_KEYS.has(k) || k.startsWith('$')) {
        delete req.query[k];
      } else {
        req.query[k] = cleanValue(v) as any;
      }
    }
  }

  next();
}
