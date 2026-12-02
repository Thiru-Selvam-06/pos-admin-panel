# Runbook: Backup Firestore Data

> **Project:** POS Admin Panel
> **Trigger:** Scheduled backup, pre-maintenance, or disaster recovery preparation
> **Owner:** Admin with `export.run` capability (SUPER_ADMIN)
> **Estimated time:** 10–30 minutes (depending on data size)

---

## 1. Trigger Conditions

- Daily/weekly scheduled backup
- Before major maintenance or migration
- Before suspending or archiving a business
- Disaster recovery drill

---

## 2. Prerequisites

- You are logged in to the Admin Web app as SUPER_ADMIN with `export.run` capability
- The `pos-control` Firestore project is accessible
- Sufficient local disk space for the backup export
- `gcloud` CLI installed and authenticated (for scheduled exports)

---

## 3. Procedure

### Option A: On-Demand Export via Admin Web App

1. Open the Admin Web app and navigate to **Settings > Data Export**.
2. Select collections to export:
   - `admins`
   - `businesses`
   - `subscriptions`
   - `subscriptionPayments`
   - `subscriptionPaymentCorrections`
   - `adminAuditLogs`
   - `users`
3. Click **Export**.
4. Download the exported JSON file.
5. Store the backup in encrypted storage.

### Option B: Scheduled Export via gcloud (Recommended for Production)

Firebase/Spark does not support scheduled exports natively. Use Google Cloud Console:

1. Go to **Google Cloud Console > Firestore > Import/Export**.
2. Click **Export**.
3. Select collections (or all).
4. Choose a Cloud Storage bucket as the destination.
5. Click **Export**.
6. Note the export operation ID for tracking.

```bash
# Via gcloud CLI
gcloud firestore export gs://your-backup-bucket/pos-backup-$(date +%Y%m%d) \
  --project=pos-control \
  --collection-ids=admins,businesses,subscriptions,subscriptionPayments,adminAuditLogs
```

### Option C: Manual Export via API (Small Datasets)

```bash
# Get a valid admin token
TOKEN="<super-admin-id-token>"

# Export admins collection
curl "https://pos-admin-api.<subdomain>.workers.dev/api/v1/admins" \
  -H "Authorization: Bearer ${TOKEN}" \
  > backup-admins-$(date +%Y%m%d).json

# Export businesses collection
curl "https://pos-admin-api.<subdomain>.workers.dev/api/v1/businesses" \
  -H "Authorization: Bearer ${TOKEN}" \
  > backup-businesses-$(date +%Y%m%d).json
```

> **Note:** API export is limited by the 100K requests/day Worker free tier. For large datasets, use gcloud export.

---

## 4. Free Tier Considerations

| Resource | Spark Limit | Backup Impact |
|---|---|---|
| Firestore reads | 50,000/day | Each export reads all documents |
| Worker requests | 100,000/day | API-based exports count toward this |

- A full collection export reads every document in that collection.
- Schedule backups during off-peak hours to avoid hitting read quotas.
- Consider exporting only critical collections (`admins`, `businesses`, `subscriptions`) daily.

---

## 5. Verification

1. Confirm the backup file is valid JSON.
2. Confirm the document count matches the expected count (compare with `GET /stats`).
3. Store the backup in at least two locations (e.g., encrypted local storage + Cloud Storage).
4. Record the backup date and collections included.

---

## 6. Backup Schedule (Recommended)

| Frequency | Collections | Method |
|---|---|---|
| Daily | admins, businesses, subscriptions | gcloud export |
| Weekly | All collections + audit logs | gcloud export |
| Before maintenance | All collections | gcloud export |

---

## 7. Related Documents

- [restore.md](./restore.md) — Restore from backup
- [quota-exceeded.md](./quota-exceeded.md) — Handle Firebase quota limits
