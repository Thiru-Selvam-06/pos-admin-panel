# Runbook: Restore from Backup

> **Project:** POS Admin Panel
> **Trigger:** Data loss, corruption, or failed migration requiring data recovery
> **Owner:** SUPER_ADMIN
> **Estimated time:** 15–60 minutes (depending on data size)

---

## 1. Trigger Conditions

- Accidental data deletion or corruption
- Failed migration or deployment
- Ransomware or malicious data modification
- Disaster recovery scenario

---

## 2. Prerequisites

- A valid backup exists (from [backup.md](./backup.md) or gcloud export)
- You are logged in as SUPER_ADMIN
- The `pos-control` Firestore project is accessible
- `gcloud` CLI installed and authenticated (for gcloud-based restore)

---

## 3. Procedure

### Option A: Restore via gcloud Import (Recommended)

If you used gcloud export for the backup:

```bash
# List available export operations (if needed)
gcloud firestore operations list --project=pos-control

# Import from a Cloud Storage bucket
gcloud firestore import gs://your-backup-bucket/pos-backup-20261201 \
  --project=pos-control
```

> **Warning:** `gcloud firestore import` overwrites existing documents with the same IDs. Documents not in the backup are NOT deleted.

### Option B: Restore via API (Document-by-Document)

For targeted restoration of specific documents:

```bash
# Get a valid admin token
TOKEN="<super-admin-id-token>"

# Restore a single admin document
curl -X PATCH "https://pos-admin-api.<subdomain>.workers.dev/api/v1/admins/<uid>" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d @backup-admins-<uid>.json
```

> **Note:** The API uses PATCH (update), not create. If the document doesn't exist, PATCH will still create it in Firestore.

### Option C: Full Restore via Script

Write a script that reads the backup JSON and writes each document:

```bash
#!/usr/bin/env bash
# restore-from-backup.sh
TOKEN="<super-admin-id-token>"
API="https://pos-admin-api.<subdomain>.workers.dev/api/v1"

for collection in admins businesses subscriptions; do
  echo "Restoring ${collection}..."
  cat "backup-${collection}.json" | jq -c '.[]' | while read -r doc; do
    id=$(echo "${doc}" | jq -r '.id')
    curl -s -X PATCH "${API}/${collection}/${id}" \
      -H "Authorization: Bearer ${TOKEN}" \
      -H "Content-Type: application/json" \
      -d "${doc}" > /dev/null
  done
done
echo "Restore complete."
```

---

## 4. Pre-Restore Checklist

- [ ] Confirm the backup is recent and valid
- [ ] Identify the point of data loss (timestamp)
- [ ] Notify affected business owners
- [ ] Take a pre-restore backup of current state (for rollback)
- [ ] Schedule during off-peak hours to minimize user impact

---

## 5. Post-Restore Verification

1. Confirm document counts match the backup.
2. Spot-check key documents (admins, businesses, subscriptions).
3. Confirm admin sign-in works.
4. Confirm business data is accessible.
5. Check the audit log for restore activity.
6. Monitor for errors in `wrangler tail`.

---

## 6. Rollback

If the restore causes issues:

1. Restore from the pre-restore backup (taken in step 4).
2. Or, if using gcloud import, note that import is not reversible — you must have a separate backup to roll back to.

---

## 7. Related Documents

- [backup.md](./backup.md) — Create backups
- [quota-exceeded.md](./quota-exceeded.md) — Handle Firebase quota limits during restore
