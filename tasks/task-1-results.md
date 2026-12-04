# Endpoint Audit Results

## OpenAPI Spec Count
- Total paths: 15
- Total method+path combinations: 24
- List all endpoints:
  1. GET /me
  2. GET /admins
  3. POST /admins
  4. PATCH /admins/{uid}
  5. DELETE /admins/{uid}
  6. GET /businesses
  7. POST /businesses
  8. GET /businesses/{id}
  9. PATCH /businesses/{id}
  10. POST /businesses/{id}/transfer
  11. GET /subscriptions/{businessId}
  12. POST /subscriptions/{businessId}/assign
  13. POST /subscriptions/{businessId}/suspend
  14. POST /subscriptions/{businessId}/resume
  15. GET /plans
  16. POST /plans
  17. POST /plans/{planId}/versions
  18. GET /payments
  19. POST /payments
  20. POST /payments/{paymentId}/reverse
  21. GET /stats
  22. GET /audit
  23. DELETE /audit
  24. POST /pos/ticket

## Backend Implementation Count
- Total routes implemented: 24
- List all routes (with full paths under /api/v1):
  1. GET /api/v1/me
  2. GET /api/v1/admins
  3. POST /api/v1/admins
  4. PATCH /api/v1/admins/:uid
  5. DELETE /api/v1/admins/:uid
  6. GET /api/v1/businesses
  7. GET /api/v1/businesses/:id
  8. POST /api/v1/businesses
  9. PATCH /api/v1/businesses/:id
  10. POST /api/v1/businesses/:id/transfer
  11. GET /api/v1/subscriptions/:businessId
  12. POST /api/v1/subscriptions/:businessId/assign
  13. POST /api/v1/subscriptions/:businessId/suspend
  14. POST /api/v1/subscriptions/:businessId/resume
  15. GET /api/v1/plans
  16. POST /api/v1/plans
  17. POST /api/v1/plans/:planId/versions
  18. GET /api/v1/payments
  19. POST /api/v1/payments
  20. POST /api/v1/payments/:paymentId/reverse
  21. GET /api/v1/stats
  22. GET /api/v1/audit
  23. DELETE /api/v1/audit
  24. POST /api/v1/pos/ticket

## Discrepancy Analysis
- Missing from spec: **None** — every implemented endpoint is documented in the OpenAPI spec
- Missing from implementation: **None** — every endpoint in the OpenAPI spec is implemented in the backend
- Explanation of 24 vs 27/28 discrepancy:

  The "27/28" figure appears to be a historical error in `apps/api/BUILD_GUIDE.md` (line 195: "✅ All 28 endpoints implemented"). The BUILD_GUIDE lists 9 route files with the following endpoint counts:
  - session.ts: 1
  - admins.ts: 4
  - businesses.ts: 5
  - subscriptions.ts: 4
  - plans.ts: 3
  - payments.ts: 3
  - stats.ts: 1
  - audit.ts: 2
  - pos.ts: 1
  **Sum = 24**, not 28. The BUILD_GUIDE's "28" claim is incorrect.

  The task file and QUICK_START.md reference this same historical discrepancy ("OpenAPI shows 24, but there's mention of 27/28"). The actual OpenAPI spec (`contract/openapi.yaml`) defines exactly 24 method+path combinations, and the backend implementation (`apps/api/src/routes/*.ts`) also implements exactly 24 endpoints. They are in perfect alignment.

  Note: The task description mentions route files `auth.ts`, `reports.ts`, `media.ts`, `settings.ts`, `activity.ts` — these do not exist in the codebase and were never part of the implementation or spec.

## Recommendation
- Update OpenAPI spec? **NO** — the spec is complete and matches implementation
- Update implementation? **NO** — the implementation is complete and matches the spec
- Update documentation? **YES** — `apps/api/BUILD_GUIDE.md` line 195 should be corrected from "All 28 endpoints implemented" to "All 24 endpoints implemented"