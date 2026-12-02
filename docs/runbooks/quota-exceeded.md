# Runbook: Handle Firebase Quota Limits

> **Project:** POS Admin Panel
> **Trigger:** Firestore returns quota exceeded errors (reads or writes over Spark daily limits)
> **Owner:** Admin or on-call engineer
> **Estimated time:** 20–40 minutes

---

## 1. Trigger Conditions

- Firestore REST API returns HTTP 429 with `quota exceeded`
- Firebase Console shows reads/writes at or near 100% of daily limit
- Worker logs show `Firestore read failed` or `Firestore write failed` errors
- Admin Web app shows errors when loading data

---

## 2. Firebase Spark Limits

| Resource | Daily Limit | Reset Time |
|---|---|---|
| Firestore reads | 50,000 | Midnight Pacific |
| Firestore writes | 20,000 | Midnight Pacific |
| Firestore storage | 1 GiB | N/A |

> **Note:** Limits reset at midnight Pacific Time. There is no way to increase Spark limits without upgrading to Blaze (pay-as-you-go).

---

## 3. Diagnosis

### Step 1: Check Current Usage

1. Open the Firebase Console.
2. Go to **Usage > Firestore**.
3. Check:
   - Reads today (limit: 50,000)
   - Writes today (limit: 20,000)
   - Which collections are being read most

### Step 2: Check Worker Logs

```bash
wrangler tail --env production
```

Look for:
- `Firestore read failed: 429`
- `Firestore write failed: 429`
- `QUOTA_EXCEEDED` error codes

### Step 3: Identify the Cause

Common causes:
- **Listing large collections** without pagination (e.g., `GET /admins`, `GET /businesses`)
- **Frequent polling** from the Admin Web app
- **Backup/restore operations** reading all documents
- **Repeated token verification** (mitigated by 1-hour cache on Google public keys)

---

## 4. Resolution

### Immediate Mitigation

1. **Stop non-essential operations**:
   - Pause backups, exports, and data migrations
   - Ask users to avoid refreshing the Admin Web app

2. **Reduce read volume**:
   - Use pagination on list endpoints (already implemented: `pageSize` parameter)
   - Cache responses client-side for 5–10 minutes
   - Avoid listing collections on every page load

3. **Reduce write volume**:
   - Batch writes where possible
   - Avoid unnecessary updates (only update changed fields)

### Short-Term Fix (Until Midnight Reset)

1. **Optimize the Worker**:
   - Cache frequently-read documents in Worker memory (Cloudflare Workers have per-isolate memory)
   - Reduce Firestore calls per request

2. **Upgrade to Blaze plan** (if this is recurring):
   - Go to Firebase Console > Usage & Billing
   - Upgrade to Blaze (pay-as-you-go)
   - Set budget alerts to avoid surprise charges

### Long-Term Fix

1. **Implement response caching**:
   - Cache `GET /me`, `GET /businesses`, `GET /subscriptions` responses
   - Use `Cache-Control` headers for client-side caching

2. **Implement efficient queries**:
   - Use filters instead of fetching all documents and filtering client-side
   - Use composite indexes for common query patterns

3. **Monitor quotas proactively**:
   - Set up alerts at 80% of daily quota
   - See [monitoring-setup.md](./monitoring-setup.md)

---

## 5. Verification

1. Check Firebase Console usage — confirm reads/writes are below limits.
2. Retry a previously failing endpoint:
   ```bash
   curl -H "Authorization: Bearer <token>" \
     "https://pos-admin-api.<subdomain>.workers.dev/api/v1/businesses?pageSize=10"
   ```
3. Confirm HTTP 200 response.
4. Monitor `wrangler tail` for 10 minutes to confirm no quota errors.

---

## 6. Emergency: Completely Blocked

If Firestore is completely blocked (100% of quota used):

1. **Wait until midnight Pacific** for the daily reset.
2. **Or upgrade to Blaze plan** immediately for continued operation.
3. Notify affected users of the outage.

---

## 7. Related Documents

- [rate-limit-incident.md](./rate-limit-incident.md) — Handle rate limiting
- [backup.md](./backup.md) — Backup (avoid during quota issues)
- [monitoring-setup.md](./monitoring-setup.md) — Set up monitoring and alerts
