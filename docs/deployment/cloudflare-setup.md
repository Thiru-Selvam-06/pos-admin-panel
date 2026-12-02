# Cloudflare Workers Deployment — pos-admin-api

> **Project:** POS Admin Panel
> **Tier:** Cloudflare Workers Free ($0/month)
> **Framework:** Hono (TypeScript)
> **Entry:** `apps/api/src/index.ts`

This guide walks through deploying the POS Admin Panel API to Cloudflare Workers and connecting it to Firebase.

---

## Prerequisites

- Wrangler CLI installed: `npm install -g wrangler`
- Cloudflare account
- Firebase project `pos-control` set up (see [firebase-setup.md](firebase-setup.md))
- ES256 key pair generated (see [keys-generation.md](keys-generation.md))

---

## Step 1: Authenticate with Cloudflare

```bash
wrangler login
```

This opens a browser to authenticate. After success, Wrangler stores your API token locally.

---

## Step 2: Review `wrangler.toml`

Located at `apps/api/wrangler.toml`. Key sections:

```toml
name = "pos-admin-api"
main = "src/index.ts"
compatibility_date = "2024-01-01"
compatibility_flags = ["nodejs_compat"]

workers_dev = true
route = ""
zone_id = ""

# Account details (replace with your Cloudflare account)
# account_id = "your-account-id"

[env.dev]
name = "pos-admin-api-dev"
vars = { ENVIRONMENT = "development" }

[env.production]
name = "pos-admin-api"
vars = { ENVIRONMENT = "production" }

# Secrets (set via: wrangler secret put SECRET_NAME)
# - FIREBASE_SERVICE_ACCOUNT_JSON
# - TICKET_SIGNING_PRIVATE_KEY_JWK
# - FIREBASE_PROJECT_ID
# - FIREBASE_IDENTITY_PROJECT_ID
```

The Worker code (`src/index.ts`) expects these environment bindings:

| Binding | Type | Source | Example |
|---|---|---|---|
| `ENVIRONMENT` | Var | `development` or `production` | `production` |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Secret | Service account JSON string | Full JSON |
| `FIREBASE_PROJECT_ID` | Secret | Control project ID | `pos-control` |
| `FIREBASE_IDENTITY_PROJECT_ID` | Secret | Identity project ID | `pos-development-7fa10` |
| `TICKET_SIGNING_PRIVATE_KEY_JWK` | Secret | ES256 private key JWK | `{"kty":"EC",...}` |

---

## Step 3: Configure Environment Variables

### Plain-text variables (non-secret)

```bash
# From apps/api/
wrangler variable put ENVIRONMENT
# Value: production
```

### Secrets (encrypted at rest)

```bash
# From apps/api/
wrangler secret put FIREBASE_SERVICE_ACCOUNT_JSON
# Paste the full service account JSON when prompted

wrangler secret put FIREBASE_PROJECT_ID
# Value: pos-control

wrangler secret put FIREBASE_IDENTITY_PROJECT_ID
# Value: pos-development-7fa10

wrangler secret put TICKET_SIGNING_PRIVATE_KEY_JWK
# Paste the private key JWK from scripts/generate-keys.sh output
```

> **Security:** Secrets are encrypted and never exposed in `wrangler.toml` or version control. Only set them once per environment.

---

## Step 4: Deploy to Cloudflare Workers

### Development deployment

```bash
# From apps/api/
wrangler deploy --env dev
```

### Production deployment

```bash
# From apps/api/
wrangler deploy --env production
```

The Worker will be available at:
- Dev: `https://pos-admin-api-dev.<your-subdomain>.workers.dev`
- Prod: `https://pos-admin-api.<your-subdomain>.workers.dev`

---

## Step 5: Configure Custom Domain (Optional)

To use a custom domain (e.g., `api.pos-admin.example.com`):

1. Add your domain to Cloudflare.
2. In `wrangler.toml`, uncomment and set:

```toml
route = "api.pos-admin.example.com/*"
zone_id = "your-zone-id"
```

3. Redeploy:

```bash
wrangler deploy --env production
```

---

## Step 6: Verify Deployment

```bash
# Health check
curl https://pos-admin-api.<your-subdomain>.workers.dev/health

# Expected response:
# {"status":"ok","timestamp":"...","environment":"production"}
```

---

## Free Tier Limits (Workers Free)

| Resource | Limit | Notes |
|---|---|---|
| Requests | 100,000/day | Estimated usage: ~6,000/day |
| CPU time | 10ms per request | Target: < 8ms p99 |
| Subrequests | 50 per request | Firestore calls count |
| KV storage | Not configured | Optional caching |

> **Monitoring:** Use `wrangler tail` to view live logs:
> ```bash
> wrangler tail --env production
> ```

---

## Troubleshooting

| Issue | Fix |
|---|---|
| `401 Unauthorized` from Firestore | Check `FIREBASE_SERVICE_ACCOUNT_JSON` secret is valid JSON |
| `403 Forbidden` on Firestore | Grant service account `roles/datastore.user` |
| Token verification fails | Check `FIREBASE_IDENTITY_PROJECT_ID` matches the token's `aud` |
| Worker CPU too high | Minimize Firestore reads; batch writes; cache where possible |
| Deploy fails | Run `wrangler deploy --dry-run` to validate config first |
