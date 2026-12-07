Live Demo : https://pos-development-7fa10.web.app/


# POS Admin Panel

**Production-ready admin control panel for POS system management.**

Free-tier architecture ($0/month at launch) with upgrade path to paid plans.

---

## 🎯 Overview

Complete admin panel system with:
- **Backend API:** Cloudflare Worker (free tier, <10ms CPU)
- **Admin Web:** React + TypeScript UI
- **Offline Tickets:** 72-hour entitlement system for Android POS
- **Free Tier:** Firestore Spark + Worker Free = $0/month

### Key Features

- ✅ Multi-level admin hierarchy (Super Admin, Sub Admin, Worker)
- ✅ Capability-based access control (14 capabilities)
- ✅ Business & subscription management
- ✅ Payment ledger with reversals
- ✅ Versioned plan catalog
- ✅ Atomic audit logging
- ✅ Offline entitlement tickets (ES256 signed, 72-hour window)
- ✅ Clock-rollback detection for Android
- ✅ Derived subscription states (no cron needed)
- ✅ Optimistic concurrency control
- ✅ Client-generated IDs for idempotency

---

## 📁 Repository Structure

```
pos-admin-panel/
├── contract/              # API contract (Orchestrator owns)
│   ├── openapi.yaml      # Complete API specification
│   ├── capabilities.json # Admin & plan capabilities
│   └── vectors/          # Test vectors (22 test cases)
│
├── packages/shared/       # Shared types (Orchestrator owns)
│   ├── src/
│   │   ├── types.ts       # TypeScript definitions
│   │   ├── state.ts       # State computation
│   │   ├── capabilities.ts # Capability utilities
│   │   └── constants.ts   # System constants
│   └── dist/             # Compiled package
│
├── apps/api/             # Cloudflare Worker (Agent A)
│   ├── src/
│   │   ├── index.ts       # Main Hono app
│   │   ├── middleware/    # Auth, errors, tracing
│   │   ├── routes/        # 28 endpoint handlers
│   │   ├── services/      # Token verifier, Firestore, ticket signer
│   │   └── utils/         # Validation, ID generation
│   ├── test/             # Unit & integration tests
│   └── wrangler.toml     # Worker configuration
│
├── apps/admin-web/       # React admin UI (Agent B)
│   ├── src/
│   │   ├── pages/         # Dashboard, businesses, etc.
│   │   ├── components/    # UI components
│   │   ├── lib/          # API client, utilities
│   │   └── auth/         # Auth provider
│   └── dist/             # Build output (served by Worker)
│
├── apps/android-kit/     # Android ticket verifier (Agent B)
│   └── src/              # ES256 verification, offline logic
│
├── tests/e2e/            # Playwright tests
│   └── specs/            # Critical flow tests
│
└── docs/                 # Documentation
    ├── MASTER_BLUEPRINT_FINAL.md   # Complete design (V4.2)
    ├── PROJECT_STATUS.md           # Current progress
    └── API_REFERENCE.md            # API documentation
```

---

## 🚀 Quick Start

### Prerequisites

- Node.js 20+
- npm or pnpm
- Cloudflare account (free tier)
- Firebase account (Spark plan)
- Wrangler CLI (`npm install -g wrangler`)

### 1. Install Dependencies

```bash
# Install all packages
npm install

# Install shared types
cd packages/shared
npm install
npm run build

# Install API dependencies
cd ../apps/api
npm install

# Install web app dependencies
cd ../apps/admin-web
npm install
```

### 2. Configure Firebase

Create two Firebase projects:

#### Identity Project (existing or new)
- Firebase Auth enabled
- Used by: Admin web + POS app + staff

#### Control Project (new: `pos-control`)
```bash
firebase projects:create pos-control
```

Set Firestore security rules (deny all):
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{db}/documents {
    match /{document=**} { allow read, write: if false; }
  }
}
```

Create service account:
1. Go to Project Settings → Service Accounts
2. Generate new private key
3. Save JSON file (keep secure!)

### 3. Configure Cloudflare Worker

```bash
cd apps/api

# Set secrets
wrangler secret put FIREBASE_SERVICE_ACCOUNT_JSON
# Paste the entire JSON content

wrangler secret put FIREBASE_PROJECT_ID
# Enter: pos-control

wrangler secret put FIREBASE_IDENTITY_PROJECT_ID  
# Enter: your-identity-project-id

# Generate ES256 key pair for ticket signing
node scripts/generate-signing-key.js

wrangler secret put TICKET_SIGNING_PRIVATE_KEY_JWK
# Paste the private key JWK
```

### 4. Deploy

#### Development
```bash
# API (dev mode)
cd apps/api
npm run dev

# Admin web (dev mode)
cd apps/admin-web
npm run dev
```

#### Production
```bash
# Build admin web
cd apps/admin-web
npm run build

# Deploy Worker (includes static assets)
cd ../api
npm run deploy
```

### 5. Bootstrap First Super Admin

```bash
# Run bootstrap script
node scripts/bootstrap-admin.js --uid="user-uid-from-firebase-auth" --email="admin@example.com"
```

---

## 🧪 Testing

### Unit Tests
```bash
cd apps/api
npm test

cd ../admin-web
npm test
```

### Integration Tests
```bash
cd apps/api
npm run test:integration
```

### E2E Tests (Playwright)
```bash
cd tests/e2e
npx playwright install
npx playwright test
```

### Performance Test
```bash
cd apps/api
npm run deploy

# Monitor CPU usage
wrangler tail --format=pretty
```

---

## 📚 Documentation

### API Reference
See [/contract/openapi.yaml](/contract/openapi.yaml) or visit `/api/v1/docs` when deployed.

### Design Document
Complete architecture in [MASTER_BLUEPRINT_FINAL.md](/docs/MASTER_BLUEPRINT_FINAL.md)

### Project Status
Current progress in [PROJECT_STATUS.md](/PROJECT_STATUS.md)

---

## 🏗️ Architecture

### Free-Tier Stack

```
Admin Web (React)
        ↓ Bearer token
Cloudflare Worker (Free)
  - Verify Firebase token
  - Check capabilities
  - Rate limiting
  - Sign tickets (ES256)
        ↓ Service account
Firebase "pos-control" (Spark)
  - Admins, businesses
  - Subscriptions, plans
  - Payments, audit logs

Firebase "identity" (Spark)
  - Firebase Auth
  - POS app data

Android POS App
  - Offline tickets (72h)
  - Clock-rollback detection
```

### Key Concepts

#### Subscription States
Computed from timestamps (no cron):
- **TRIAL:** Within 7-day trial period
- **PAID:** More than 7 days before expiry
- **EXPIRING:** Within 7 days of expiry (warning)
- **FROZEN:** Expired or admin-suspended (read-only POS)

#### Offline Tickets
- ES256-signed entitlement payloads
- Valid for 72 hours max
- Clock-rollback detection (boot count + high-water mark)
- FROZEN state = read-only POS (can upload pre-freeze records)

#### Admin Capabilities
14 fine-grained capabilities:
- `business.read`, `business.write`, `business.transfer`
- `subscription.read`, `subscription.assign`
- `plan.read`, `plan.write`
- `payment.read`, `payment.record`
- `admin.read`, `admin.manage`
- `audit.read`, `audit.delete`
- `export.run`

#### Last-Super-Admin Protection
Transaction-based counter prevents deleting the last Super Admin.

#### Atomic Audit Logging
Every mutation writes an audit entry in the same Firestore commit.

---

## 📊 Quotas & Limits (Free Tier)

### Cloudflare Worker Free
- 100,000 requests/day
- 10ms CPU per request
- 128MB memory
- 50 subrequests per invocation

**Estimated capacity:** 500 businesses, 6,000 ticket requests/day

### Firebase Spark
- 50,000 reads/day
- 20,000 writes/day
- 1 GiB storage

**Estimated capacity:** 500 businesses, mixed admin + POS activity

### Upgrade Path
When limits are reached:
- **Workers Paid:** $5/month base
- **Firebase Blaze:** Pay-as-you-go (set budget alerts)

---

## 🔒 Security

- Firebase ID token verification (RS256)
- Capability-based authorization
- Recent auth requirement for sensitive actions (<5 min)
- Rate limiting (60/min reads, 20/min writes)
- Strict CSP headers
- No CORS (same origin)
- Input validation (Zod schemas)
- Audit logging (append-only)
- Service account authentication (Firestore)
- ES256 ticket signing (private key in Worker secret)

---

## 🛠️ Development

### Code Style
- TypeScript strict mode
- ESLint + Prettier
- Conventional commits

### Git Workflow
- `main` branch protected
- Feature branches: `agent-a/<feature>` or `agent-b/<feature>`
- Pull requests required (reviewed by orchestrator)
- CODEOWNERS enforced

### Testing Requirements
- 80% unit test coverage
- 100% coverage of critical flows
- All contract test vectors passing
- Performance: CPU p99 < 8ms

---

## 📈 Monitoring

### Cloudflare Dashboard
- Request volume
- CPU time (p50, p95, p99)
- Error rates
- Geographic distribution

### Firebase Console
- Firestore usage (reads/writes/storage)
- Auth activity
- Quota consumption

### Custom Monitoring
- `/health` endpoint (uptime)
- Audit log review
- Manual quota checks

---

## 📝 License

MIT License - see LICENSE file

---

## 🤝 Contributing

This project follows a structured two-agent build process:

- **Agent A (Backend):** Owns `/apps/api`
- **Agent B (Frontend+Android):** Owns `/apps/admin-web` and `/apps/android-kit`
- **Orchestrator:** Owns `/contract`, `/packages/shared`, and `/docs`

See [CODEOWNERS](/CODEOWNERS) for details.

---

## 📞 Support

For issues or questions:
1. Check [PROJECT_STATUS.md](/PROJECT_STATUS.md) for current state
2. Review [MASTER_BLUEPRINT_FINAL.md](/docs/MASTER_BLUEPRINT_FINAL.md) for design decisions
3. Open an issue with logs and context

---

**Built with:** Cloudflare Workers, Hono, Firebase, React, TypeScript, Vite, Playwright

**Status:** Backend in progress (40%), Web pending, Android pending

**Next:** Complete backend API, integrate admin web, test end-to-end
