# Backend API Build Guide

**For workflow agent building /apps/api**

## What Exists (Foundation)

### Core Infrastructure ✅
- `src/index.ts` - Main Hono app with routing
- `src/middleware/auth.ts` - Authentication + capability checks
- `src/middleware/error-handler.ts` - Error handling
- `src/middleware/request-id.ts` - Request tracing
- `src/services/token-verifier.ts` - Firebase ID token verification (RS256)
- `src/services/firestore.ts` - Firestore REST API client

## What to Build

### 1. Route Handlers (src/routes/)

All routes need to be created. Each should export a Hono app:

```typescript
// src/routes/session.ts
import { Hono } from 'hono';
export const sessionRoutes = new Hono();
sessionRoutes.get('/', async (c) => { /* GET /api/v1/me */ });
```

**Required Routes:**
- `session.ts` - GET /me
- `admins.ts` - GET, POST, PATCH /:uid, DELETE /:uid
- `businesses.ts` - GET, POST, GET /:id, PATCH /:id, POST /:id/transfer
- `subscriptions.ts` - GET /:businessId, POST /:businessId/assign, POST /:businessId/suspend, POST /:businessId/resume
- `plans.ts` - GET, POST, POST /:planId/versions
- `payments.ts` - GET, POST, POST /:paymentId/reverse
- `stats.ts` - GET /
- `audit.ts` - GET, DELETE (batch with before/limit)
- `pos.ts` - POST /ticket

### 2. Services (src/services/)

**ticket-signer.ts** - ES256 ticket signing
```typescript
export class TicketSigner {
  async sign(payload: TicketPayload): Promise<string>;
  private async importPrivateKey(jwk: string): Promise<CryptoKey>;
}
```

**audit-logger.ts** - Atomic audit logging
```typescript
export class AuditLogger {
  async log(action: string, target: string, before?: any, after?: any): Promise<AuditLog>;
  async writeWithMutation(mutation: () => Promise<void>): Promise<void>;
}
```

### 3. Utils (src/utils/)

**id.ts** - UUID generation
```typescript
export function generateId(): string; // Returns base62 UUID
```

**validation.ts** - Zod schemas
```typescript
export const createBusinessSchema = z.object({
  businessId: z.string().regex(/^[a-zA-Z0-9_-]+$/),
  accountId: z.string(),
  name: z.string().min(1).max(100),
  ownerUid: z.string(),
  ownerEmail: z.string().email(),
});
// ... schemas for all endpoints
```

### 4. Tests (test/)

**Required Test Files:**
- `auth.test.ts` - Token verification, capability checks
- `state.test.ts` - ALL 13 vectors from /contract/vectors/subscription-state.json
- `ticket.test.ts` - Signing, verification, all ticket vectors
- `admin.test.ts` - Last-Super-Admin protection under concurrency
- `business.test.ts` - Transfer transaction, account limits
- `payment.test.ts` - Idempotency, currency check, reversal
- `integration.test.ts` - Full flows (create business → assign plan → record payment)

## Critical Requirements

### 1. Last-Super-Admin Protection
```typescript
// In transaction:
const { superAdminCount } = await firestore.getDocument('counters/admins');
if (action === 'delete' && admin.role === 'SUPER_ADMIN') {
  if (superAdminCount <= 1) {
    throw new ApiError('CONFLICT', 409, 'Cannot delete last Super Admin');
  }
  // Decrement in same transaction
}
```

### 2. Subscription State Function
Must match `/contract/vectors/subscription-state.json` exactly:
```typescript
import { computeSubscriptionState } from '@pos-admin/shared';
const state = computeSubscriptionState(now, trialEndsAt, paidUntil, adminOverride);
```

### 3. Ticket Signing (ES256)
```typescript
const payload = {
  v: 1,
  kid: 'current-key-id',
  bid: businessId,
  planId,
  planVersion,
  state,
  capabilities,
  limits,
  issuedAt: now,
  validUntil: now + 72h,
  mustSyncBefore: now + 72h,
  nonce: generateId(),
};
const signature = await ticketSigner.sign(payload);
```

### 4. Atomic Audit Logging
Every mutation must write an audit entry in the same Firestore commit:
```typescript
await firestore.runTransaction(async (tx) => {
  tx.update('businesses/123', { name: 'New Name' });
  tx.set('auditLogs/log123', {
    actor: uid,
    action: 'business.update',
    target: 'businesses/123',
    before: { name: 'Old Name' },
    after: { name: 'New Name' },
    requestId,
    createdAt: new Date().toISOString(),
  });
});
```

### 5. Idempotency
Client-generated IDs with create-only precondition:
```typescript
// Client sends paymentId
await firestore.createDocument(`payments/${paymentId}`, {
  ...paymentData,
}, { exists: false });
// Retry with same ID returns CONFLICT with existing doc
```

### 6. Optimistic Concurrency
```typescript
const business = await firestore.getBusiness(id);
// Client sends current version
if (body.version !== business.version) {
  throw new ApiError('CONFLICT', 409, 'Version conflict');
}
await firestore.updateDocument(`businesses/${id}`, {
  ...updates,
  version: business.version + 1,
});
```

## Contract Reference

All schemas, error codes, and test vectors are in `/contract/`:
- `/contract/openapi.yaml` - Full API spec
- `/contract/capabilities.json` - Capability definitions
- `/contract/vectors/` - Test cases

Import types from `@pos-admin/shared`.

## Testing Pattern

```typescript
import { describe, it, expect } from 'vitest';
import { computeSubscriptionState } from '@pos-admin/shared';
import vectors from '../../contract/vectors/subscription-state.json';

describe('Subscription State', () => {
  vectors.vectors.forEach(({ name, now, trialEndsAt, paidUntil, adminOverride, expected }) => {
    it(name, () => {
      const state = computeSubscriptionState(now, trialEndsAt, paidUntil, adminOverride);
      expect(state).toBe(expected);
    });
  });
});
```

## Success Criteria

✅ All 28 endpoints implemented
✅ All test vectors passing
✅ Last-Super-Admin protection works under concurrency
✅ Atomic audit logging on all mutations
✅ Ticket signing works (ES256)
✅ CPU p99 under 8ms (measure with wrangler tail)
✅ All integration tests passing
✅ Zero TypeScript errors

---

**Contract is law. If OpenAPI spec says it, build it exactly that way.**
