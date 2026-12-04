# Admin Panel Completion Tasks

This folder contains 4 verification tasks to complete the POS Admin Panel project.

## Task Overview

| Task | Description | Deliverable | Priority |
|------|-------------|-------------|----------|
| **Task 0** | Scope Verification (scope.md compliance) | `task-0-results.md` | ⚠️ **RUN FIRST** |
| **Task 1** | Endpoint Count Audit | `task-1-results.md` | High |
| **Task 2** | E2E Tests (Playwright) | `task-2-results.md` | High |
| **Task 3** | Worker CPU Measurement | `task-3-results.md` | Medium |
| **Task 4** | Acceptance Criteria Verification | `task-4-results.md` | High |

## How to Execute with OpenCode

### Option 1: Run All Tasks (Recommended)
```bash
# Start with scope verification
opencode run tasks/task-0-scope-verification.md

# Then run remaining tasks
opencode run tasks/task-1-endpoint-audit.md
opencode run tasks/task-2-e2e-tests.md
opencode run tasks/task-3-worker-cpu-measurement.md
opencode run tasks/task-4-acceptance-criteria.md
```

### Option 2: Run Tasks Individually
```bash
opencode run tasks/task-0-scope-verification.md  # Run this first
opencode run tasks/task-1-endpoint-audit.md
opencode run tasks/task-2-e2e-tests.md
opencode run tasks/task-3-worker-cpu-measurement.md
opencode run tasks/task-4-acceptance-criteria.md
```

### Option 3: Interactive Mode
```bash
cd c:\Users\user\Desktop\source
opencode
# Then manually queue each task file
```

## Expected Outputs

After all tasks complete, you should have:

```
tasks/
├── README.md                          (this file)
├── task-0-scope-verification.md      (task definition) ⚠️ RUN FIRST
├── task-0-results.md                 (✅ deliverable)
├── task-1-endpoint-audit.md          (task definition)
├── task-1-results.md                 (✅ deliverable)
├── task-2-e2e-tests.md               (task definition)
├── task-2-results.md                 (✅ deliverable)
├── task-3-worker-cpu-measurement.md  (task definition)
├── task-3-results.md                 (✅ deliverable)
├── task-4-acceptance-criteria.md     (task definition)
└── task-4-results.md                 (✅ deliverable)
```

## Task Dependencies

- **Task 0**: MUST run first - verifies scope.md compliance
- **Task 1-2**: Can run in parallel (independent) after Task 0
- **Task 3**: Independent, but may require Cloudflare credentials
- **Task 4**: Should run last (references Task 3 results)

## Success Criteria

All tasks complete when:
- ✅ Task 0: Scope verified (all OUT OF SCOPE items removed/ignored)
- ✅ All 5 result files exist
- ✅ All 11 screens verified (scope.md Section 3)
- ✅ 30 endpoints verified (scope.md Section 4)
- ✅ Endpoint discrepancy resolved (Task 1)
- ✅ E2E tests passing or issues documented (Task 2)
- ✅ Worker CPU p99 measured and documented (Task 3)
- ✅ All 15 acceptance criteria verified (Task 4)

## Final Deliverable

After all tasks complete, create:
```
ADMIN_PANEL_FINAL_REPORT.md
```

Combining results from all 5 tasks into one comprehensive completion report per `scope.md` Section 5 "Definition of complete".

## Notes

- Each task file has detailed steps and success criteria
- OpenCode will execute tasks as sub-agents
- Results will be committed to the repository
- Blueprint reference: `MASTER_BLUEPRINT_FINAL.md` V4.2
- **Scope (2 Dec 2026)**: Admin Panel Website ONLY per `scope.md`
  - IN SCOPE: Admin web (pos-admin/admin-web), API (apps/api), Firestore in pos-control
  - OUT OF SCOPE: Android POS app, android-kit, functions/, phone auth, payment gateway

## Repository
https://github.com/Thiru-Selvam-06/pos-admin-panel
