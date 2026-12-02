# Runbook: Handle Rate Limiting

> **Project:** POS Admin Panel
> **Trigger:** Users receive `429 Too Many Requests` or `RATE_LIMITED` errors
> **Owner:** Admin or on-call engineer
> **Estimated time:** 15–30 minutes

---

## 1. Trigger Conditions

- Admin Web app shows `RATE_LIMITED` errors
- API returns HTTP 429 responses
- Worker logs show rate limit throttling
- Firebase REST API returns quota exceeded errors

---

## 2. Understand the Limits

| Layer | Limit | Scope |
|---|---|---|
| Cloudflare Workers | 100,000 requests/day | All Worker invocations |
| Cloudflare Workers | 10ms CPU per request | Per-request CPU time |
| Firestore (Spark) | 50,000 reads/day | All Firestore reads |
| Firestore (Spark) | 20,000 writes/day | All Firestore writes |
| Firebase Auth | 10,000 requests/day | ID token verification (via Google public keys, cached) |

> **Note:** The Worker caches Google's public keys for 1 hour (`cf: { cacheTtl: 3600 }`), so token verification does not hit Firebase Auth on every request.

---

## 3. Diagnosis

### Step 1: Identify the Source

Check Worker logs:

```bash
wrangler tail --env production
```

Look for:
- `429` responses
- `RATE_LIMITED` error codes
- High CPU usage warnings

### Step 2: Check Firestore Quotas

In the Firebase Console, go to **Usage > Firestore** and check:
- Reads today vs. 50,000 limit
- Writes today vs. 20,000 limit

### Step 3: Identify the Endpoint

Check which endpoint is being called excessively:

```bash
# Check access logs (via wrangler tail or your logging solution)
# Look for patterns: repeated calls to the same endpoint from the same IP
```

---

## 4. Resolution

### Immediate Mitigation

1. **Block abusive IPs** (if using a custom domain with Cloudflare firewall):
   - Go to Cloudflare Dashboard > Security > WAF
   - Create a rule to block or challenge the offending IP

2. **Throttle at the Worker level**:
   - The Worker middleware can be enhanced to rate-limit per admin UID.
   - Currently, rate limiting is not enforced in the Worker code (Durable Objects are commented out in `wrangler.toml`).

3. **Reduce Firestore reads**:
   - Cache frequently read data (businesses, subscriptions) in memory for the request duration.
   - Avoid listing large collections repeatedly.

### Short-Term Fix

1. Optimize the most-heavily-used endpoints:
   - `GET /admins` — list with pagination
   - `GET /businesses` — list with pagination
   - `GET /me` — cached per session

2. Add client-side caching in the Admin Web app:
   - Cache responses for 5–10 minutes
   - Avoid polling; use event-driven updates

### Long-Term Fix

1. Enable Durable Objects for rate limiting (uncomment in `wrangler.toml`):
   ```toml
   [[durable_objects.bindings]]
   name = "RATE_LIMITER"
   class_name = "RateLimiter"
   script_name = "pos-admin-api"
   ```

2. Implement per-admin rate limiting in the Worker middleware.

3. Upgrade to Cloudflare Workers Paid plan if consistently near 100K requests/day.

---

## 5. Verification

1. After applying fixes, retry the failing endpoint:
   ```bash
   curl -H "Authorization: Bearer <token>" \
     "https://pos-admin-api.<subdomain>.workers.dev/api/v1/me"
   ```
2. Confirm HTTP 200 (not 429).
3. Monitor `wrangler tail` for 5–10 minutes to confirm no new rate limit errors.
4. Check Firestore usage in Firebase Console to confirm reads/writes are trending down.

---

## 6. Related Documents

- [quota-exceeded.md](./quota-exceeded.md) — Handle Firebase quota limits
- [monitoring-setup.md](./monitoring-setup.md) — Set up monitoring and alerts
