# Runbook: Set Up Monitoring and Alerts

> **Project:** POS Admin Panel
> **Trigger:** Production deployment or operational readiness review
> **Owner:** Admin or infrastructure lead
> **Estimated time:** 30 minutes

---

## 1. What to Monitor

| Metric | Source | Alert Threshold |
|---|---|---|
| Worker requests/day | Cloudflare Workers | > 80,000 (80% of 100K limit) |
| Worker CPU time | Cloudflare Workers | > 8ms p99 |
| Worker errors | Cloudflare Workers | > 1% error rate |
| Firestore reads/day | Firebase Console | > 40,000 (80% of 50K limit) |
| Firestore writes/day | Firebase Console | > 16,000 (80% of 20K limit) |
| Admin sign-in failures | Worker logs | > 5 failures in 10 minutes |
| Rate limited responses | Worker logs | Any HTTP 429 |

---

## 2. Cloudflare Workers Monitoring

### View Live Logs

```bash
wrangler tail --env production
```

### View Analytics

1. Go to Cloudflare Dashboard > Workers & Pages > `pos-admin-api`.
2. Click **Analytics** to view:
   - Requests over time
   - Errors by status code
   - CPU time distribution
   - Geographic distribution

### Set Up Alerts (Cloudflare)

Cloudflare offers alerts on paid plans. For the free tier:
- Check the dashboard daily during the first week.
- Use `wrangler tail` during active operations.
- Consider upgrading to Cloudflare Workers Paid for alerting.

---

## 3. Firebase Monitoring

### Firestore Usage

1. Go to Firebase Console > **Usage > Firestore**.
2. Monitor reads and writes against daily limits.
3. The dashboard shows percentage of daily quota used.

### Set Up Billing Alerts (Google Cloud)

1. Go to Google Cloud Console > **Billing > Budgets & alerts**.
2. Create a budget for the `pos-control` project.
3. Set alerts at 50%, 80%, and 100% of budget.
4. Even on Spark (free), set up alerts to monitor usage trends.

---

## 4. Worker-Level Health Checks

### Health Endpoint

The Worker exposes `GET /health`:

```bash
curl https://pos-admin-api.<subdomain>.workers.dev/health
```

Expected response:
```json
{
  "status": "ok",
  "timestamp": "2026-12-01T17:35:00.000Z",
  "environment": "production"
}
```

### Automated Health Check (Cron)

Set up a cron job to poll the health endpoint every 5 minutes:

```bash
# Example crontab entry (Linux/macOS)
*/5 * * * * curl -sf https://pos-admin-api.<subdomain>.workers.dev/health > /dev/null || \
  curl -X POST <alert-webhook-url> -d '{"text":"POS Admin API health check failed"}'
```

### Uptime Monitoring (Free Options)

- **UptimeRobot** (free tier): Monitor `GET /health` every 5 minutes.
- **Cron-job.org** (free): HTTP monitoring with email alerts.
- **GitHub Actions**: Scheduled workflow to check health.

---

## 5. Log Analysis

### Common Log Patterns

| Pattern | Meaning | Action |
|---|---|---|
| `401 Unauthorized` | Invalid/missing token | Check client auth |
| `403 Forbidden` | Missing capability | Review admin role |
| `429 RATE_LIMITED` | Rate limit hit | See [rate-limit-incident.md](./rate-limit-incident.md) |
| `Firestore read failed: 429` | Quota exceeded | See [quota-exceeded.md](./quota-exceeded.md) |
| `500 Internal Error` | Worker crash | Check `wrangler tail` for stack trace |

### Search Logs

```bash
# Search for errors
wrangler tail --env production | grep -i error

# Search for 429 responses
wrangler tail --env production | grep 429

# Search for specific admin
wrangler tail --env production | grep <admin-uid>
```

---

## 6. Alerting Setup (Recommended)

### Free Tier Stack

| Component | Tool | Cost |
|---|---|---|
| Uptime monitoring | UptimeRobot | Free |
| Log aggregation | Cloudflare dashboard | Free |
| Quota alerts | Firebase Console | Free |
| Budget alerts | Google Cloud Billing | Free |

### Paid Tier Upgrade Path

If monitoring needs grow:
- Cloudflare Workers Paid: Alerting, logpush, analytics
- Firebase Blaze: Higher quotas, Cloud Monitoring

---

## 7. Verification

1. Trigger a test error:
   ```bash
   curl -H "Authorization: Bearer invalid-token" \
     "https://pos-admin-api.<subdomain>.workers.dev/api/v1/me"
   ```
2. Confirm the error appears in `wrangler tail`.
3. Confirm the health endpoint returns 200.
4. Check Firebase Console to confirm project is accessible.

---

## 8. Related Documents

- [rate-limit-incident.md](./rate-limit-incident.md) — Handle rate limiting
- [quota-exceeded.md](./quota-exceeded.md) — Handle Firebase quota limits
