# POS Admin Panel

A modern admin panel for managing POS businesses, subscriptions, and payments. Built with React, TypeScript, Cloudflare Workers, and Firebase.

## Architecture

```
┌─────────────────┐     HTTPS      ┌──────────────────┐     gRPC/REST     ┌──────────────────┐
│  Admin Web App  │ ◀────────────▶ │ Cloudflare Worker│ ◀──────────────▶ │  Firebase Auth   │
│  (React + TS)   │  /api/v1/*     │  (API Gateway)   │  (Admin SDK)     │  (Existing Proj) │
│  Served by Worker│                │                  │                  │                  │
└─────────────────┘                └────────┬─────────┘                  └──────────────────┘
                                            │
                                   ┌────────┴────────┐
                                   │                 │
                           ┌────────▼────────┐ ┌───────▼────────┐
                           │  pos-control    │ │  Existing POS  │
                           │  (New Project)  │ │  Project       │
                           │  Firestore Only │ │  (Unchanged)   │
                           │  Worker Access  │ │                │
                           └─────────────────┘ └────────────────┘
```

## Tech Stack

| Layer | Technology |
|-------|------------|
| **Admin Web** | React 18 + TypeScript + Vite |
| **API Gateway** | Cloudflare Workers (Hono framework) |
| **Authentication** | Firebase Auth (existing project) |
| **Admin Database** | Firebase Firestore (new project `pos-control`) |
| **POS Database** | Existing Firebase project (unchanged) |

## Features

- **Admin Management**: Three-tier hierarchy (Super Admin, Sub Admin, Worker) with capability-based permissions
- **Business Management**: Create, edit, suspend, resume, transfer businesses
- **Account Management**: POS account creation linked to Firebase Auth
- **Plan Management**: Versioned plans with pricing, billing cycles, and features
- **Subscription Management**: Assign, suspend, resume, renew subscriptions with computed status (TRIAL/PAID/EXPIRING/FROZEN)
- **Payment Management**: Record payments, reverse with audit trail
- **Audit Logging**: Complete audit trail of all administrative actions
- **POS Offline Tickets**: ES256 signed JWT tickets for 72-hour offline POS access
- **Data Export**: JSON export of all admin data

## Project Structure

```
pos-admin/
├── worker/                 # Cloudflare Worker (API)
│   ├── src/
│   │   ├── index.ts        # Entry point & routing
│   │   ├── middleware/     # Auth, capabilities, audit
│   │   ├── routes/         # API route handlers
│   │   ├── services/       # Firebase, Firestore, tickets, subscriptions
│   │   └── utils/          # Validation, crypto
│   ├── package.json
│   ├── tsconfig.json
│   └── wrangler.toml
│
├── admin-web/              # React Admin App
│   ├── src/
│   │   ├── components/     # Layout, UI components
│   │   ├── context/        # Auth context
│   │   ├── pages/          # Dashboard, Admins, Businesses, Plans, Subscriptions, Payments, Audit, Settings
│   │   ├── services/       # API client
│   │   ├── styles/         # CSS (Tailwind)
│   │   ├── main.tsx
│   │   └── App.tsx
│   ├── package.json
│   ├── tsconfig.json
│   └── vite.config.ts
│
├── scripts/
│   └── bootstrap-super-admin.ts
│
├── package.json            # Root workspace
└── MASTER_BLUEPRINT_V4.2_FREE.md
```

## Getting Started

### Prerequisites

- Node.js 20+
- Firebase project (`pos-development-7fa10` for auth)
- New Firebase project `pos-control` for admin data
- Cloudflare account (Free tier works for development)

### 1. Create Firebase Project `pos-control`

1. Go to Firebase Console
2. Create new project: `pos-control`
3. Enable Firestore (Spark plan)
4. Set Firestore rules to deny all client access:
   ```javascript
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /{document=**} {
         allow read, write: if false;
       }
     }
   }
   ```
5. Create Service Account key (Project Settings → Service Accounts → Generate New Private Key)

### 2. Configure Environment Variables

**Worker (`.dev.vars` or Cloudflare Dashboard):**
```bash
FIREBASE_SERVICE_ACCOUNT_KEY={"type":"service_account",...}
FIREBASE_PROJECT_ID=pos-control
FIREBASE_AUTH_PROJECT_ID=pos-development-7fa10
ES256_PRIVATE_KEY=-----BEGIN PRIVATE KEY-----\n...\n-----END PRIVATE KEY-----
```

**Admin Web (`.env.local`):**
```bash
VITE_FIREBASE_API_KEY=...
VITE_FIREBASE_AUTH_DOMAIN=pos-development-7fa10.firebaseapp.com
VITE_FIREBASE_PROJECT_ID=pos-development-7fa10
VITE_FIREBASE_STORAGE_BUCKET=pos-development-7fa10.appspot.com
VITE_FIREBASE_MESSAGING_SENDER_ID=...
VITE_FIREBASE_APP_ID=...
```

### 3. Install Dependencies

```bash
npm install
```

### 4. Bootstrap First Super Admin

```bash
npm run bootstrap:super -- admin@example.com "Super Admin"
```

This creates:
- Firebase Auth user with email/password
- Custom claims: `{ admin: true, role: 'super' }`
- Admin document in `pos-control` with all capabilities

### 5. Development

```bash
# Terminal 1: Start Worker
npm run dev:worker

# Terminal 2: Start Admin Web
npm run dev:web
```

Admin web will be at `http://localhost:5173` with API proxied to `http://localhost:8787`.

### 6. Deploy

```bash
# Deploy Worker
npm run deploy:worker

# Build and deploy Admin Web (to Cloudflare Pages or your hosting)
npm run build:web
```

## API Endpoints

All endpoints require `Authorization: Bearer <Firebase ID Token>` header.

| Method | Endpoint | Capability | Description |
|--------|----------|------------|-------------|
| GET | `/api/v1/me` | any | Current admin profile |
| GET/POST | `/api/v1/admins` | admin.list/admin.create | List/create admins |
| PATCH/DELETE | `/api/v1/admins/:id` | admin.edit/admin.delete | Update/disable admin |
| GET/POST | `/api/v1/businesses` | biz.list/biz.create | List/create businesses |
| GET/PATCH | `/api/v1/businesses/:id` | biz.read/biz.edit | Get/update business |
| POST | `/api/v1/businesses/:id/transfer` | biz.transfer | Transfer ownership |
| POST | `/api/v1/businesses/:id/suspend` | biz.suspend | Suspend business |
| POST | `/api/v1/businesses/:id/resume` | biz.resume | Resume business |
| GET/POST | `/api/v1/plans` | plan.list/plan.create | List/create plans |
| POST | `/api/v1/plans/:id/versions` | plan.version | Add plan version |
| GET/POST | `/api/v1/subscriptions` | sub.list/sub.assign | List/assign subscriptions |
| POST | `/api/v1/subscriptions/:id/suspend` | sub.suspend | Suspend subscription |
| POST | `/api/v1/subscriptions/:id/resume` | sub.resume | Resume subscription |
| POST | `/api/v1/subscriptions/:id/renew` | sub.renew | Renew subscription |
| GET/POST | `/api/v1/payments` | payment.list/payment.record | List/record payments |
| POST | `/api/v1/payments/:id/reverse` | payment.reverse | Reverse payment |
| GET | `/api/v1/audit` | audit.read | List audit logs |
| POST | `/api/v1/pos/ticket` | internal | Generate POS ticket |
| GET | `/api/v1/export` | export.all | Export all data |

## Capability System

| Role | Capabilities |
|------|--------------|
| **Super Admin** | ALL capabilities |
| **Sub Admin** | Business, Account, Plan (read), Subscription, Payment, Audit |
| **Worker** | Read-only: Business, Account, Plan, Subscription, Payment |

## Subscription Status Machine

```
TRIAL ──(trialEndsAt passed)──▶ EXPIRING ──(expiresAt passed)──▶ FROZEN
  │                                                         ▲
  │                                                         │
  └────(payment recorded)──▶ PAID ──(expiresAt passed)──────┘
        ▲                                                  │
        │                                                  │
        └────(payment recorded before expiry)──────────────┘
```

Status is COMPUTED from dates and payment history - no cron jobs needed.

## Offline POS Tickets

- Worker signs ES256 JWT tickets
- Max validity: 72 hours
- Android verifies signature + checks `Settings.Global.BOOT_COUNT` for tampering
- Ticket payload: businessId, subscriptionId, planId, planVersion, features, expiresAt

## Free Tier Limits

| Resource | Free Limit | Upgrade |
|----------|------------|---------|
| Worker Requests | 100,000/day | Workers Paid ($5/mo) |
| Worker CPU | 10ms/request | Workers Paid (50ms) |
| Firestore Reads | 50,000/day | Blaze plan |
| Firestore Writes | 20,000/day | Blaze plan |

POS project will hit limits first (~80 busy shops).

## License

MIT