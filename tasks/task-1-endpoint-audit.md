# Task 1: Endpoint Count Audit

## Goal
Audit all backend API routes and resolve the endpoint count discrepancy (OpenAPI shows 24, but there's mention of 27/28).

## Work Directory
`c:\Users\user\Desktop\source`

## Steps

1. **Read OpenAPI spec** at `contract/openapi.yaml`
   - Count all paths and methods
   - List every endpoint with method + path

2. **Audit backend route files** in `apps/api/src/routes/`:
   - auth.ts
   - businesses.ts
   - subscriptions.ts
   - payments.ts
   - reports.ts
   - media.ts
   - settings.ts
   - activity.ts
   
3. **Compare implementation vs spec**:
   - Which endpoints are in code but not in OpenAPI?
   - Which endpoints are in OpenAPI but not in code?
   - Are all admin panel features covered?

4. **Document findings** in `tasks/task-1-results.md`:
   ```markdown
   # Endpoint Audit Results
   
   ## OpenAPI Spec Count
   - Total paths: X
   - Total method+path combinations: Y
   - List all endpoints
   
   ## Backend Implementation Count
   - Total routes implemented: Z
   - List all routes
   
   ## Discrepancy Analysis
   - Missing from spec: [list]
   - Missing from implementation: [list]
   - Explanation of 24 vs 27/28 discrepancy
   
   ## Recommendation
   - Update OpenAPI spec? YES/NO
   - Update implementation? YES/NO
   ```

## Success Criteria
- Complete endpoint inventory documented
- Discrepancy explained
- OpenAPI spec matches implementation (or update plan documented)

## Deliverable
`tasks/task-1-results.md`
