# @pos-admin/shared

Shared TypeScript types and schemas generated from `/contract`.

## Usage

```typescript
import type { Admin, Business, Subscription, SubscriptionState } from '@pos-admin/shared';
import { computeSubscriptionState, ErrorCodes } from '@pos-admin/shared';
```

## Generation

Types are auto-generated from:
- `openapi.yaml` → API types
- `capabilities.json` → Capability enums
- `vectors/subscription-state.json` → State function

## Ownership

**Orchestrator owns this package.** Generated output only - agents use it read-only.

## Development

```bash
npm install
npm run generate  # Generate types from contract
npm run build     # Compile TypeScript
```
