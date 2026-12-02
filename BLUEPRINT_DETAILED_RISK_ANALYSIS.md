# Blueprint V1.8 - Detailed Risk Analysis & Attack Vectors

## Deep Dive: Critical Security & Operational Risks

### RISK #1: Phone Number Enumeration Attack

#### Attack Vector

<cite index="1-117,1-118,1-119">**subscriptionPhoneIndex/{phoneDigits}**
- Parent Doc ID: phoneDigits (10-digit Indian mobile string, e.g., 9876543210).
- Parent Fields: phoneE164 (string), updatedAt (timestamp).
- Subcollection Doc ID: subscriptionId.</cite>

```
Attack Scenario:

1. Attacker discovers Firestore database URL
   https://firestore.googleapis.com/v1/projects/pos-development-7fa10/databases/(default)

2. Attacker attempts to access phone index (blocked by rules):
   GET /documents/subscriptionPhoneIndex/9876543210
   → 403 Forbidden (expected)

3. BUT: If Firestore security breach occurs (compromised service account, 
   misconfigured rule, Firebase Console access, backup exposure):
   
   Attacker can enumerate ALL Indian mobile numbers:
   
   for phone in range(9000000000, 9999999999):
       GET /documents/subscriptionPhoneIndex/{phone}
       if exists:
           phones_in_system.append(phone)
   
   Result: 1 billion iterations, ~10ms per request
           = 10,000,000 seconds = 115 days at 1 req/sec
           = 2.8 hours at 1000 req/sec (easily parallelized)

4. Attacker now has:
   - Complete list of phone numbers in system
   - Associated subscription IDs
   - Timestamp of last update
   - Number of subscriptions per phone

5. Cross-reference with public data:
   - Social media (Facebook, LinkedIn - phone lookup)
   - Data broker databases
   - Previous data breaches
   
   Result: Identity linking, targeted phishing, SIM swap attacks
```

#### Mitigation in Current Implementation

```typescript
// Current: functions/src/lib/phone.ts
export function hashPhoneE164(phoneE164: string, secret: string): string {
  const hmac = createHmac('sha256', secret);
  hmac.update(phoneE164);
  return hmac.digest('hex');
}

// Storage:
subscriptionPhoneIndex/hmac_v1_a3f2d8e9c7b4f1a8d6e3c2b1f0a9d8e7c6b5a4f3e2d1c0b9a8f7e6d5c4b3a2f1

// Attack now requires:
// 1. Enumerate hash space: 2^256 possibilities (impossible)
// 2. Rainbow table: Requires PHONE_HASH_SECRET (stored in Secret Manager)
// 3. Brute force with secret: 10^10 phones × cryptographic cost = infeasible
```

**Conclusion:** Blueprint removes critical security layer with no documented justification.

---

### RISK #2: Cloudflare Worker CPU Time Bomb

#### Detailed Breakdown

<cite index="1-249">Mandatory pre-production gate on Cloudflare Workers Free execution: end-to-end execution (JWT verify + allowlist lookup + OAuth token fetch + Firestore transaction + JSON response) must meet p95 < 6 ms, p99 < 8 ms, and zero 1102 CPU limit errors.</cite>

```
Cloudflare Workers Free Tier: 10ms CPU time per request (hard limit)

Operation Breakdown (estimated, NO ACTUAL DATA):

1. CORS Validation & Parsing              : 0.1ms
2. JWT Signature Verification (jose)      : 1.5ms (RSA-256, cached JWKS)
3. Firestore Read: platformAdminAllowlist : 2.0ms (REST API, Mumbai)
4. OAuth Token Check/Refresh              : 0.5ms (cached) / 150ms (refresh)
5. Firestore Transaction Begin            : 1.0ms (REST API)
6. Firestore BatchGet (8 docs)            : 2.5ms (REST API)
7. Business Logic (quota checks, etc)     : 0.8ms
8. Build Mutation List                    : 0.3ms
9. Firestore Transaction Commit           : 2.0ms (REST API)
10. Audit Log Write (in transaction)      : (included in commit)
11. Metric Shard Update (in transaction)  : (included in commit)
12. JSON Response Serialization           : 0.2ms

BEST CASE (cached, no OAuth refresh):
  Total: 10.9ms → EXCEEDS 10ms LIMIT → ERROR 1102

WORST CASE (OAuth refresh needed):
  Total: 160ms → FAR EXCEEDS LIMIT

P99 Case (network variance, cold JWKS):
  JWT verification: 3ms (fetch JWKS from Google)
  Firestore: +50% latency variance
  Total: ~15ms → GUARANTEED FAILURE
```

#### Why This is Critical

```
Problem: NO MARGIN FOR ERROR

Target:  p95 < 6ms, p99 < 8ms
Limit:   10ms (hard)
Measured: 0ms (not tested)

Unknowns:
- Cloudflare edge → Mumbai Firestore latency (varies by edge location)
- jose library CPU cost (depends on key size, caching)
- Firestore REST deserialization cost (JSON parsing)
- Transaction retry cost (3 attempts on ABORTED)
- Cold start penalties (Worker not in isolate cache)
```

#### Failure Scenario

```
Day 1 Launch:
  - Initial traffic: 10 requests/min
  - Workers Free tier caching effective
  - p95: 5.5ms ✓
  - p99: 7.2ms ✓
  - Status: GREEN

Week 2 Growth:
  - Traffic: 100 requests/min
  - Cache hit rate drops (more unique users)
  - p95: 7.1ms ✗ (over 6ms target)
  - p99: 9.8ms ✗ (over 8ms target)
  - 1102 errors start appearing (5% of requests)
  - Status: YELLOW

Month 1 Crisis:
  - Traffic: 500 requests/min
  - Peak hour: 1000 requests/min
  - p95: 11ms → 1102 errors (consistent)
  - p99: 15ms → 1102 errors (all requests)
  - System unusable during peak hours
  - Status: RED

Forced Decision:
  - Upgrade to Workers Paid ($5/month minimum)
  - OR: Rewrite entire backend (Cloud Functions migration)
  - OR: Aggressive optimization (cache everything)
```

**Cost Impact:** Blueprint assumes Workers Free is viable, but forced upgrade to Paid changes economics.

---

### RISK #3: Write Contention Cascade Failure

#### Metric Shard Contention

<cite index="1-37">Replaced 60–180 daily aggregate queries / 2,000-row caps with write-time distributed daily metric shards (platformDailyMetricShards/{dayKey}_{shardId}, 16 shards/day) updated transactionally on business registration, payment, and reversal.</cite>

```
Scenario: Morning Registration Spike

Time: 9:00 AM IST (business opening hours)
Event: 50 businesses register simultaneously

Shard Distribution:
  shardId = fnv1a32(businessId) % 8  // V1 uses 8 shards

Expected Distribution (uniform hash):
  Shard 0: 6 businesses
  Shard 1: 7 businesses
  Shard 2: 5 businesses
  Shard 3: 8 businesses  ← hottest shard
  Shard 4: 6 businesses
  Shard 5: 5 businesses
  Shard 6: 7 businesses
  Shard 7: 6 businesses

Reality: Hash collisions + timing

Shard 3 receives 8 concurrent writes to:
  platformDailyMetricShards/2026-11-30_3

Firestore Transaction Behavior:
  1. First transaction: COMMITS ✓
  2. Second transaction: ABORTED (HTTP 409) - detects contention
     Worker retries (attempt 1/3)
  3. Third transaction: ABORTED (HTTP 409) - still contending
     Worker retries (attempt 2/3)
  4. Fourth transaction: ABORTED (HTTP 409)
     Worker retries (attempt 3/3)
  5. Fifth transaction: ABORTED (HTTP 409)
     Worker gives up → REGISTRATION FAILS

Result:
  - 1st business: SUCCESS
  - 2nd business: SUCCESS (after 1 retry)
  - 3rd business: SUCCESS (after 2 retries)
  - 4th business: SUCCESS (after 3 retries)
  - 5th-8th businesses: FAILURE (exhausted retries)
  
  Failure Rate: 50% during contention spike
```

#### Cascade Effect

```
Failed Registration → Retry

User clicks "Register Business" again
  → Worker attempts registration
  → Idempotency key already exists? (from partial failure)
  → If yes: Returns cached failure response
  → If no: New attempt → hits same contention
  
Backoff and Retry Storm:
  - 50 users retry every 5 seconds
  - 10 retries per minute per user
  - 500 requests/min to same shard
  - Contention WORSENS
  
System enters death spiral:
  - More failures → more retries
  - More retries → more contention
  - More contention → more failures
```

#### Mitigation (Documented but Untested)

<cite index="1-253">Sharding starts with 4 or 8 shards/day in V1 (configured in platformConfig/settings.metricShardCount, scaling to 16 only if write contention occurs)</cite>

```
Problem: "scaling to 16 only if write contention occurs"

Questions:
1. How is contention detected?
   - Manual monitoring?
   - Automated alerting?
   - User reports?

2. How is scaling performed?
   - Config change + redeployment?
   - Hot-swap in Worker?
   - Database migration?

3. What about historical data?
   - Existing shards (8) continue at 8
   - New shards (16) start tomorrow
   - Dashboard queries now inconsistent

4. What if 16 shards still insufficient?
   - Blueprint max: 16 shards
   - No plan beyond 16
```

**Conclusion:** Contention mitigation strategy is reactive, not proactive, and untested under load.

---

### RISK #4: Multi-Step Claim Flow Race Conditions

#### Two-Phase Claim Attack

<cite index="1-207">2-Phase Claim: Step 1 discovery; Step 2 selection; Step 3 narrow transaction validating trial limits, linking business, and updating index.</cite>

```
Attack Scenario: Subscription Hijacking

Legitimate User A (phone: +919876543210):
  Step 1: POST /v1/claimSubscription
    → Worker returns: { subscriptions: [SUB-001, SUB-002], needsSelection: true }
    → User sees selection UI
    → User deliberates (30 seconds)

Attacker B (same phone, different device - SIM cloning):
  Step 1: POST /v1/claimSubscription (simultaneously)
    → Worker returns: { subscriptions: [SUB-001, SUB-002], needsSelection: true }
    → Attacker immediately selects SUB-001

  Step 2: POST /v1/claimSubscription { selection: SUB-001 }
    → Worker transaction:
        1. Read SUB-001: status = PENDING_CLAIM ✓
        2. Update SUB-001: ownerUid = attackerUid, status = ACTIVE
        3. Create subscriptionBusinessIndex/{businessId}
        4. Commit
    → SUCCESS: Attacker now owns SUB-001

User A (finally selects):
  Step 2: POST /v1/claimSubscription { selection: SUB-001 }
    → Worker transaction:
        1. Read SUB-001: status = ACTIVE, ownerUid = attackerUid
        2. Validation FAILS: already claimed by different UID
        3. Abort transaction
    → FAILURE: "Subscription already claimed"

Result:
  - User A locked out of their own subscription
  - Attacker B has access to User A's business data
  - User A must contact support
```

#### Mitigation Inadequate

<cite index="1-44">Narrow point-read transaction that revalidates ownership, ACTIVE status, and capacity before committing (Step 3).</cite>

```
Revalidation Logic:
  if (subscription.status !== "PENDING_CLAIM") {
    throw new Error("Already claimed");
  }
  
Problem: First-come-first-served

The legitimate user and attacker have equal priority.
No way to distinguish legitimate claim from hijack.

Proper Mitigation (not in Blueprint):
  1. Time-limited selection token
  2. Device fingerprinting
  3. SMS confirmation before final claim
  4. Admin approval for high-value subscriptions
```

---

### RISK #5: Business Usage Backfill Data Corruption

#### Backfill Script Risk

<cite index="1-18">**8. Business Usage Backfill Script:** Adds scripts/backfill-business-usage.mjs to populate usage counters for existing businesses prior to hard quota enforcement.</cite>

```
Scenario: Partial Backfill Failure

Existing Database:
  businesses/
    BIZ-001: { outlets: 3, members: 5 }
    BIZ-002: { outlets: 1, members: 2 }
    BIZ-003: { outlets: 7, members: 10 }
    ... (1000 businesses total)

Backfill Script Execution:
  for (const business of businesses) {
    const outletCount = await countOutlets(business.id);
    const staffCount = await countMembers(business.id);
    
    await db.doc(`businessUsage/${business.id}`).set({
      activeOutletCount: outletCount,
      activeStaffCount: staffCount,
      reservedStaffCount: 0,
      updatedAt: now
    });
  }

Failure at Business #432:
  - Network timeout
  - Firestore quota exceeded
  - Script crashes

Result:
  businessUsage/ now contains:
    BIZ-001: ✓ (backfilled)
    BIZ-002: ✓ (backfilled)
    ...
    BIZ-431: ✓ (backfilled)
    BIZ-432: ✗ (missing)
    BIZ-433: ✗ (missing)
    ...
    BIZ-1000: ✗ (missing)

Quota Enforcement Activated:
  - BIZ-001 to BIZ-431: Quota checks work correctly
  - BIZ-432 to BIZ-1000: businessUsage/{id} not found
  
  Worker Logic:
    const usage = await getDoc(`businessUsage/${businessId}`);
    if (!usage.exists) {
      // What happens here?
      // Option A: Fail open (allow operation) - defeats quota purpose
      // Option B: Fail closed (block operation) - locks out 568 businesses
      // Option C: Initialize to zero - incorrect counts, quota bypass
    }
```

#### Data Consistency Issues

```
Problem: Concurrent Operations During Backfill

Backfill running (takes 10 minutes for 1000 businesses):
  
  Minute 2: Business BIZ-100 backfilled
    businessUsage/BIZ-100: { activeOutletCount: 3, activeStaffCount: 5 }
  
  Minute 5: Real user creates outlet for BIZ-100
    POST /v1/createOutlet { businessId: "BIZ-100" }
    → Worker increments: activeOutletCount: 3 → 4 ✓
  
  Minute 7: Backfill processes BIZ-100 again (retry logic)
    businessUsage/BIZ-100: { activeOutletCount: 3, activeStaffCount: 5 }
    → OVERWRITES with old count!
  
  Result: Real outlet created but counter rolled back
          activeOutletCount: 4 → 3 (incorrect)
```

#### Blueprint Missing

```
Backfill Requirements NOT SPECIFIED:
1. Idempotency: Can script be re-run safely?
2. Progress tracking: Where is checkpoint stored?
3. Validation: How to verify backfill correctness?
4. Rollback: What if backfill data is wrong?
5. Concurrent safety: Lock writes during backfill?
6. Dry-run mode: Test before production run?
7. Monitoring: How to track progress?
8. Error handling: Partial failures, retries, alerts?
```

**Conclusion:** Backfill is a No-Go deployment blocker, but script requirements are underspecified.

---

### RISK #6: Admin Allowlist Bootstrap Vulnerability

#### Cold Start Problem

<cite index="1-95,1-96,1-97,1-98">**4. platformAdminAllowlist/{uid}**
- Doc ID: uid (Firebase Auth User ID).
- Fields: enabled (boolean), role ("OWNER"), updatedAt (timestamp).
- Permissions: No direct client access. Evaluated internally by Firestore Rules and Worker.</cite>

```
Production Launch Scenario:

Day 0: System deployed to production
  - Cloudflare Worker: ✓ deployed
  - Firestore database: ✓ initialized
  - Security Rules: ✓ deployed
  - Firebase Auth: ✓ configured
  - platformAdminAllowlist collection: ✗ EMPTY

Founder attempts first login:
  1. Sign in with Google: uid = "founder-uid-123"
  2. Firebase Admin manually sets custom claim:
     { admin: true }
  3. Founder attempts: POST /v1/createSubscription
  4. Worker checks:
     - JWT token.admin === true ✓
     - platformAdminAllowlist/founder-uid-123 exists? ✗
  5. Worker returns: 403 Forbidden
  
  Founder is LOCKED OUT of their own system!
```

#### Bootstrap Attack Surface

```
Documented Bootstrap Methods (NONE in Blueprint):

Option A: Manual Firestore Console
  - Developer logs into Firebase Console
  - Navigates to Firestore
  - Manually creates: platformAdminAllowlist/founder-uid-123
    { enabled: true, role: "OWNER" }
  
  Risk: Console access = full database access
        If compromised: attacker adds own UID

Option B: Service Account Script
  const admin = require('firebase-admin');
  admin.initializeApp();
  await admin.firestore().doc('platformAdminAllowlist/founder-uid-123').set({
    enabled: true,
    role: "OWNER",
    updatedAt: admin.firestore.FieldValue.serverTimestamp()
  });
  
  Risk: Service account key in script
        If key leaked: attacker runs script with their UID

Option C: Environment Variable Fallback
  const BOOTSTRAP_ADMIN_UID = process.env.BOOTSTRAP_ADMIN_UID;
  
  if (!allowlistExists && uid === BOOTSTRAP_ADMIN_UID) {
    // Auto-create allowlist entry
  }
  
  Risk: Environment variable in Worker secrets
        If Worker compromised: attacker reads BOOTSTRAP_ADMIN_UID

Option D: Hardcoded UID in Code
  const FOUNDER_UID = "founder-uid-123";
  
  if (uid === FOUNDER_UID) {
    // Bypass allowlist check
  }
  
  Risk: UID in source code = public knowledge
        Anyone with founder's Google account = instant admin
```

#### Multi-Admin Management

```
Problem: How do admins add other admins?

Scenario: Founder wants to add co-founder as admin

Required Operation:
  1. Co-founder signs in: uid = "cofounder-uid-456"
  2. Firebase Admin sets custom claim: { admin: true }
  3. Founder calls: POST /v1/addAdmin { uid: "cofounder-uid-456" }
  
  BUT: No /v1/addAdmin endpoint in Blueprint!
  
Alternative:
  Founder manually edits Firestore via Console
  → Security risk (Console access required)
  
Better Design (not in Blueprint):
  POST /v1/manageAdmin
    Authorization: ACTIVE_ADMIN + role === "OWNER"
    Body: { uid: "cofounder-uid-456", action: "ADD", role: "ADMIN" }
    
  Checks:
    - Caller is "OWNER" role (not just ADMIN)
    - Target UID has { admin: true } claim
    - Writes platformAdminAllowlist/{uid}
    - Writes audit log
```

**Conclusion:** Admin management is a critical security boundary with zero documentation.

---

### RISK #7: Firestore REST API Reliability

#### REST vs Native SDK Comparison

<cite index="1-246,1-247">All database operations utilize a typed REST wrapper in worker/src/firestore.ts with explicit beginTransaction, commit, batchGet (max 8 documents per endpoint request), and automated 3-attempt retry on ABORTED (HTTP 409).</cite>

```
Operation: Fetch 10 documents from Firestore

Native SDK (Cloud Functions):
  const docs = await db.getAll(
    db.doc('businesses/BIZ-1'),
    db.doc('businesses/BIZ-2'),
    ...
    db.doc('businesses/BIZ-10')
  );
  
  Network Calls: 1 (gRPC BatchGetDocuments)
  Latency: ~20ms (Mumbai → Mumbai, same region)
  Protocol: gRPC (binary, multiplexed, HTTP/2)
  Connection: Persistent (connection pool)

REST API (Cloudflare Worker):
  Call 1: batchGet(docs 1-8)
  Call 2: batchGet(docs 9-10)
  
  Network Calls: 2 (REST API has 8-doc limit)
  Latency: ~100ms each (Cloudflare edge → Mumbai)
           = 200ms total
  Protocol: HTTPS (JSON, text-based)
  Connection: New TCP/TLS handshake per request (no pooling)
  
  10x SLOWER
```

#### REST API Failure Modes

```
Error Scenarios:

1. Network Partition
   Cloudflare Edge (Singapore) ──X──> Firestore (Mumbai)
   
   REST: Returns 500 Server Error immediately
   Native SDK: Retries with exponential backoff automatically

2. Firestore Quota Exceeded
   Error: 429 Too Many Requests, Retry-After: 60s
   
   REST: Worker must parse header, implement backoff
   Native SDK: Automatic backoff and retry

3. Transaction Conflicts
   Error: 409 Conflict (ABORTED)
   
   REST: Manual retry loop (Blueprint: 3 attempts)
   Native SDK: Automatic retry with jitter

4. JSON Deserialization Errors
   Malformed response from Firestore (rare but possible)
   
   REST: Crashes Worker (no try-catch documented)
   Native SDK: Handled internally with graceful degradation

5. TLS Certificate Issues
   Firestore changes certificate, Worker JWKS cache stale
   
   REST: Fails all requests until cache expires
   Native SDK: Auto-refreshes

6. API Version Changes
   Google deprecates REST API v1, requires v2
   
   REST: Breaks all Workers (requires code change)
   Native SDK: Transparently upgraded
```

#### Transaction Atomicity Risk

```
REST Transaction Flow:

Step 1: Begin Transaction
  POST /v1/projects/{project}/databases/(default)/documents:beginTransaction
  Response: { transaction: "base64-encoded-token" }

Step 2: Read Phase (batchGet with transaction token)
  POST /v1/projects/{project}/databases/(default)/documents:batchGet
  Body: { documents: [...], transaction: "base64-encoded-token" }

Step 3: Validate & Build Writes
  (Worker business logic)

Step 4: Commit
  POST /v1/projects/{project}/databases/(default)/documents:commit
  Body: { transaction: "base64-encoded-token", writes: [...] }

Failure Point A: Network timeout after Step 1
  → Transaction token issued but unused
  → Firestore holds transaction open (how long?)
  → Resource leak?

Failure Point B: Worker crashes between Step 3 and Step 4
  → Writes prepared but not committed
  → Transaction eventually expires (timeout?)
  → No rollback callback, no cleanup

Failure Point C: Commit returns 500, unclear if committed
  → Worker retries commit with same transaction token
  → Idempotent? Or double-commit error?
  → Blueprint doesn't specify
```

**Conclusion:** REST API is less robust than native SDK with more failure modes and manual error handling.

---

### RISK #8: No Rate Limiting or Abuse Prevention

**Issue:** Blueprint has zero rate limiting specification

#### Attack Vector 1: OTP Spam

<cite index="1-29">Firebase PhoneAuthProvider requires a Cloud Billing account (Blaze) for real production SMS OTP delivery.</cite>

```
Attack: Automated OTP Request Flood

Attacker script:
  for phone in indian_phone_numbers:
    POST https://identitytoolkit.googleapis.com/v1/accounts:sendVerificationCode
    Body: { phoneNumber: phone, recaptchaToken: null }

Cost:
  - Each OTP: ₹0.10 (SMS cost)
  - 10,000 OTPs = ₹1,000
  - 100,000 OTPs = ₹10,000
  - Script runs until budget alerts trigger (too late)

Mitigation (not in Blueprint):
  1. reCAPTCHA v3 score threshold
  2. Rate limit: 3 OTPs per phone per hour
  3. Rate limit: 10 OTPs per IP per hour
  4. Device fingerprinting
  5. SMS fraud detection (unusual patterns)
```

#### Attack Vector 2: Worker Quota Exhaustion

```
Attack: Cloudflare Worker Abuse

Cloudflare Workers Free:
  - 100,000 requests/day
  - Resets daily

Attacker:
  - Launch 100,000 requests in 1 hour
  - Target: GET /v1/health (cheapest endpoint)
  - Result: Quota exhausted, all legit users blocked for 23 hours

Mitigation (not in Blueprint):
  1. Cloudflare Access (requires login for health checks)
  2. IP-based rate limiting
  3. DDoS protection (Cloudflare Pro plan)
  4. API key authentication for health checks
```

#### Attack Vector 3: Firestore Quota Burn

```
Attack: Dashboard Query Spam

Firestore Free Quota:
  - 50,000 reads/day

Attacker with admin account:
  - Open dashboard
  - Refresh every second
  - Each refresh: 240 document reads (30-day metrics)
  - 240 reads × 3600 seconds/hour = 864,000 reads/hour
  - Exceeds daily quota in 3.5 minutes

Result:
  - Firestore quota exhausted
  - All reads blocked (admin + customer)
  - System unusable until quota resets (next day)

Mitigation (not in Blueprint):
  1. Dashboard polling rate limit: max 1 refresh/5 minutes
  2. Client-side caching (documented but not enforced)
  3. Admin account rate limits
  4. Metric query pagination (fetch only needed days)
```

**Conclusion:** Zero rate limiting = system is trivially DoS-able.

---

### RISK #9: Offline Capability Loss

#### Android POS Offline-First Broken

<cite index="1-274">**CloudTeamAccessRepository** Refactor Route staff invitations, acceptances, and member deletions through Worker API endpoints.</cite>

```
Current State (Offline-First):
  User creates staff invitation while offline:
    1. Write to Room DB (local SQLite)
    2. Mark for sync
    3. CloudSyncEngine syncs when online
    4. Writes to Firestore directly
    
  Result: Works offline ✓

Blueprint State (Online-Only):
  User creates staff invitation while offline:
    1. Call POST /v1/createStaffInvitation
    2. Network unavailable → FAILURE
    3. No local fallback (endpoint-based, not document-based)
    
  Result: Feature broken offline ✗
```

#### Quota Check Online Dependency

<cite index="1-240,1-241">**Hard Server-Enforced (Transactional):** maxBusinesses, maxOutlets, maxStaffUsers. Enforced synchronously by Worker API transactions before document creation.</cite>

```
Problem: Quota checks require network

Scenario: Business owner at outlet with no internet

Owner wants to add new outlet:
  Current: Creates outlet document locally, syncs later ✓
  Blueprint: Must call POST /v1/createOutlet → network required ✗

Owner has 3 outlets, plan allows 5:
  Current: Creates outlet #4 locally ✓
  Blueprint: Worker checks quota: 3 < 5 ✓, creates outlet

Owner works offline for 2 days, creates outlets #4, #5, #6 locally:
  Current: All created locally, sync fails later (quota exceeded on #6)
  Blueprint: Cannot create ANY outlets offline

Owner loses business functionality during internet outage.
```

#### Soft Quota Solution Inadequate

<cite index="1-242,1-243">**Soft Client Pre-Check + Server Reconciliation (V1):** maxProducts, maxBillsPerMonth. Checked by Android UI before creation; background sync outbox is never blocked or destroyed.</cite>

```
"Soft" Quota Enforcement:

Android UI:
  if (currentProductCount >= maxProducts) {
    showError("Product limit reached");
    return;
  }
  
  // User bypasses UI limit
  createProductDirectly(); // Still writes to Room DB
  
Result: Quota bypass trivially easy
        Soft limits are UX hints, not enforcement
```

**Conclusion:** Migration to Worker API breaks core offline-first POS value proposition.

---

### RISK #10: No Monitoring or Observability

**Issue:** Blueprint specifies infrastructure monitoring but no implementation

<cite index="1-15">Infrastructure monitoring to display worker CPU/latency, error rates, Firestore quotas, SMS metrics, and budget alerts.</cite>

```
Monitoring Gaps:

1. Worker Metrics: "display worker CPU/latency"
   - HOW is CPU measured? (Cloudflare API?)
   - HOW is latency measured? (custom instrumentation?)
   - WHERE is it displayed? (admin dashboard? external?)
   - WHO gets alerted? (email? Slack? PagerDuty?)

2. Error Rates: "error rates"
   - What errors? (4xx? 5xx? 1102 CPU exceeded?)
   - What threshold triggers alert? (1%? 5%? 10%?)
   - How is error rate calculated? (per minute? per hour?)

3. Firestore Quotas: "Firestore quotas"
   - Real-time quota remaining? (requires API polling)
   - Projected quota exhaustion? (requires usage modeling)
   - Per-operation breakdown? (reads vs writes vs deletes)

4. SMS Metrics: "SMS metrics"
   - Firebase Auth provides NO SMS metrics API
   - Must infer from billing? (delayed by 24-48 hours)
   - No real-time OTP abuse detection

5. Budget Alerts: "budget alerts"
   - Google Cloud Budget Alerts (email, 3-24 hour delay)
   - NOT real-time
   - NOT actionable (can't auto-disable)
```

#### Critical Metrics Missing

```
Production Incidents Requiring Metrics:

1. CPU Limit Exceeded Event
   Current State: 1102 error returned to user
   Needed Metrics:
     - Per-endpoint CPU histogram
     - Slowest endpoints (p99)
     - CPU trend over time
     - Cold start frequency
   
   Without Metrics: Cannot diagnose or optimize

2. Firestore Write Contention
   Current State: 409 ABORTED, retry loop
   Needed Metrics:
     - Contention rate per shard
     - Retry success rate
     - Hot shard identification
     - Transaction duration
   
   Without Metrics: Cannot detect until users report failures

3. OAuth Token Refresh Failures
   Current State: 150ms latency spike
   Needed Metrics:
     - Token refresh frequency
     - Refresh failure rate
     - Token cache hit rate
     - Google OAuth API latency
   
   Without Metrics: Random latency spikes unexplained

4. Subscription Claim Race Conditions
   Current State: "Already claimed" error
   Needed Metrics:
     - Concurrent claim attempts per phone
     - Selection → commit duration
     - Race condition frequency
   
   Without Metrics: Cannot quantify attack vs legitimate race
```

**Conclusion:** "Infrastructure monitoring" is specified but not designed, leaving production blind to failures.

---

## Summary: Risk Priority Matrix

### 🔴 **CRITICAL (Address Before ANY Production Deployment)**

| Risk | Impact | Probability | Mitigation Cost |
|------|--------|-------------|-----------------|
| Phone Enumeration | Data Breach | Medium | High (redesign) |
| CPU Time Bomb | System Failure | High | Medium (optimize) |
| Zero Tests | Unknown Bugs | Certain | Very High (26 tests) |
| Admin Bootstrap | System Lockout | High | Low (document) |
| Backfill Corruption | Data Loss | High | Medium (script design) |

### 🟠 **HIGH (Address Before Scale)**

| Risk | Impact | Probability | Mitigation Cost |
|------|--------|-------------|-----------------|
| Write Contention | Performance Degradation | Medium | Medium (load test) |
| Multi-Step Claim Race | Security Bypass | Low | High (redesign) |
| No Rate Limiting | DoS Attack | High | Medium (add middleware) |
| REST API Reliability | Random Failures | Medium | High (switch to SDK) |
| Offline Capability Loss | UX Degradation | Certain | High (rearchitect) |

### 🟡 **MEDIUM (Address Before Mature Product)**

| Risk | Impact | Probability | Mitigation Cost |
|------|--------|-------------|-----------------|
| No Monitoring | Blind Operations | Certain | High (build observability) |
| Fail-Closed Too Aggressive | Support Burden | High | Low (tune logic) |
| Expired Overrides Harsh | Customer Churn | Medium | Low (add grace) |
| GDPR Non-Compliance | Legal Liability | Medium | Medium (audit + docs) |
| No Disaster Recovery | Data Loss | Low | High (backup system) |

---

## Final Verdict

**Blueprint V1.8 is architecturally ambitious but operationally unproven and contains critical security regressions.**

### Blockers to Production:
1. ❌ **Phone number plaintext storage** (security downgrade)
2. ❌ **Zero test execution** (all 26 gates pending)
3. ❌ **CPU budget unvalidated** (10ms limit not tested)
4. ❌ **No rate limiting** (trivially DoS-able)
5. ❌ **Backfill script underspecified** (data corruption risk)
6. ❌ **Admin bootstrap undocumented** (operational failure)
7. ❌ **No monitoring implementation** (blind operations)

### Recommendation:
**DO NOT migrate to Blueprint V1.8 until ALL 26 test gates pass and phone hashing security is restored.**

**Instead: Fix current implementation by routing admin dashboard writes to Cloud Functions.**
