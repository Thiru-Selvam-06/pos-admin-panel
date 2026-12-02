# Task 3: Worker CPU Performance Measurement

## Goal
Deploy the Cloudflare Worker and measure CPU performance to verify p99 < 8ms (blueprint requirement from Section 3.2).

## Work Directory
`c:\Users\user\Desktop\source\apps/api`

## Blueprint Requirement
> Phase 0 spike (mandatory): deploy a Worker doing verify + one Firestore read + one ticket sign. Read CPU time from `wrangler tail`. **Pass:** p99 below 8 ms.

## Steps

1. **Verify Worker configuration**:
   - Check `apps/api/wrangler.toml`
   - Ensure Firebase service account credentials are configured
   - Verify environment variables

2. **Deploy Worker to Cloudflare**:
   ```bash
   cd apps/api
   npm run deploy
   # or
   npx wrangler deploy
   ```

3. **Generate test traffic**:
   - Make authenticated API requests to deployed Worker
   - Test multiple endpoints (auth, businesses, subscriptions)
   - Generate at least 100 requests to get meaningful p99 statistics
   
   Example test script:
   ```bash
   # Get Firebase ID token
   # Make 100+ requests to various endpoints
   for i in {1..100}; do
     curl -H "Authorization: Bearer $TOKEN" https://your-worker.workers.dev/api/businesses
   done
   ```

4. **Measure CPU time**:
   ```bash
   npx wrangler tail --format pretty
   ```
   
   Watch for CPU time in logs (shown in milliseconds)

5. **Calculate statistics**:
   - Collect CPU times from at least 100 requests
   - Calculate p50, p95, p99 percentiles
   - Identify any outliers

6. **Document results** in `tasks/task-3-results.md`:
   ```markdown
   # Worker CPU Performance Results
   
   ## Deployment Info
   - Worker URL: https://[your-worker].workers.dev
   - Deployment time: [timestamp]
   - Wrangler version: [version]
   
   ## Test Configuration
   - Total requests: X
   - Endpoints tested: [list]
   - Test duration: Y minutes
   
   ## CPU Time Measurements
   
   ### Sample wrangler tail output:
   [Paste representative log entries showing CPU time]
   
   ### Statistics
   - Minimum: X.XX ms
   - p50 (median): X.XX ms
   - p95: X.XX ms
   - **p99: X.XX ms** ← Blueprint requires < 8ms
   - Maximum: X.XX ms
   - Average: X.XX ms
   
   ## Verdict
   - ✅ PASS: p99 < 8ms (stays on Workers Free plan)
   - ❌ FAIL: p99 >= 8ms (need Workers Paid $5/mo)
   
   ## Analysis
   [Explain any high CPU operations, caching effectiveness, etc.]
   
   ## Recommendations
   [Any optimizations needed or confirmed OK]
   ```

## Important Notes
- Blueprint allows Workers Paid ($5/mo) if p99 fails the 8ms target
- CPU time is ONLY your code execution (network waits don't count)
- Cache Firebase public keys and service account tokens (should already be in code)

## Success Criteria
- Worker deployed successfully
- CPU measurements collected from 100+ requests
- p99 documented (pass or fail with plan)

## Deliverable
`tasks/task-3-results.md` with performance measurements and verdict
