# Manual Deployment Instructions

## ⚠️ I Cannot Deploy - You Need To Run This

Your permission rules block `firebase deploy*` commands. Here's what to run:

---

## 🚀 Deployment Steps

### 1. Open PowerShell/Terminal

```powershell
cd c:\Users\user\Desktop\source
```

### 2. Deploy Functions

```bash
firebase deploy --only functions --project pos-development-7fa10
```

**Expected Output:**
```
=== Deploying to 'pos-development-7fa10'...

i  deploying functions
i  functions: ensuring required API cloudfunctions.googleapis.com is enabled...
✔  functions: required API cloudfunctions.googleapis.com is enabled
i  functions: preparing codebase default for deployment
i  functions: ensuring required API cloudbuild.googleapis.com is enabled...
✔  functions: required API cloudbuild.googleapis.com is enabled
i  functions: preparing functions directory for uploading...
i  functions: packaged functions (X MB) for uploading
✔  functions: functions folder uploaded successfully
i  functions: creating Node.js 20 function api(asia-south1)...
✔  functions[api(asia-south1)] Successful create operation.
Function URL (api(asia-south1)): https://asia-south1-pos-development-7fa10.cloudfunctions.net/api

✔  Deploy complete!
```

### 3. Test Health Check

```bash
curl https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/health
```

**Expected:**
```json
{"status":"ok","timestamp":"2025-01-10T..."}
```

### 4. Test Auth Endpoint

```bash
# Get token
firebase login
$TOKEN = firebase auth:print-id-token

# Test /me endpoint
curl -H "Authorization: Bearer $TOKEN" `
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/me
```

**Expected:**
```json
{
  "success": true,
  "data": {
    "id": "xEYZVp3R50eFRjGc4y3SGGIFsKs1",
    "email": "aidhuntinformatics@gmail.com",
    "role": "SUPER_ADMIN",
    "capabilities": ["*"],
    "status": "ACTIVE"
  }
}
```

---

## ✅ After Successful Deployment

### Create Success Marker File

```bash
echo "Deployed at $(Get-Date)" > AGENT1_DEPLOYED.txt
```

### Notify Me

Just say: **"Agent 1 deployed successfully"**

Then I'll know to:
1. Update Agent 2 with the function URL
2. Tell Agent 2 to start work
3. Create handoff documentation

---

## 🐛 If Deployment Fails

### Error: "Failed to create function"

**Cause:** Billing not enabled or quota exceeded

**Fix:**
1. Go to https://console.cloud.google.com/billing
2. Verify Blaze plan is active
3. Check quotas: https://console.cloud.google.com/iam-admin/quotas

### Error: "Permission denied"

**Cause:** Service account missing permissions

**Fix:**
1. Go to https://console.firebase.google.com/project/pos-development-7fa10/settings/serviceaccounts
2. Verify "Firebase Admin SDK" service account exists
3. Check it has "Firebase Admin" role

### Error: "Build failed"

**Cause:** TypeScript compilation error

**Check:**
```bash
cd functions
npm run build
```

If errors, tell me and I'll fix.

### Error: "Region not supported"

**Fix:** Change region in `functions/src/index.ts`:
```typescript
export const api = functions
  .region('us-central1')  // Change this
  .https
  .onRequest(app);
```

Then rebuild:
```bash
cd functions
npm run build
```

---

## 📊 What Gets Deployed

**Function Name:** `api`
**Region:** `asia-south1`
**Runtime:** Node.js 20
**Memory:** 256MB (default)
**Timeout:** 60s (default)

**Endpoints:** 23 total
- Health check: 1
- Auth: 1
- Business: 7
- Account: 4
- Subscription: 6
- Payment: 3
- Phone: 1
- Audit: 1
- Export: 1

**Size:** ~842 KB compiled JavaScript
**Dependencies:** 324 npm packages

---

## 🎯 Success Criteria

After deployment succeeds, verify:

1. ✅ Function URL works
2. ✅ Health check returns 200
3. ✅ `/me` endpoint returns admin data
4. ✅ No errors in Firebase Console logs

Then Agent 2 can start!

---

## 🔥 Firebase Console

Monitor deployment:
https://console.firebase.google.com/project/pos-development-7fa10/functions

View logs:
https://console.firebase.google.com/project/pos-development-7fa10/functions/logs

---

## ⏱️ Deployment Time

**Expected:** 3-5 minutes
**First deployment:** May take longer (up to 10 minutes)

If it takes longer than 15 minutes, something is wrong. Check Firebase Console for errors.

---

## 🚨 Need Help?

If deployment fails:
1. Copy the FULL error message
2. Paste it in chat
3. I'll diagnose and fix

---

**Ready? Run the deploy command now! 🚀**
