# Quick Start: Complete Admin Panel with OpenCode

## What This Does

Completes the POS Admin Panel verification by running 4 tasks through OpenCode sub-agents:

1. **Endpoint Audit** - Resolve 24 vs 27/28 endpoint count discrepancy
2. **E2E Tests** - Fix and run Playwright tests
3. **Worker CPU** - Deploy and measure performance (<8ms requirement)
4. **Acceptance Criteria** - Verify all 15 blueprint requirements

## Prerequisites

- ✅ OpenCode CLI installed
- ✅ All code pushed to GitHub (done: commit fb13b63)
- ✅ Servers can be started locally (admin panel, API, Firebase emulator)
- ✅ Cloudflare account for Worker deployment (Task 3)

## Run All Tasks

### Method 1: PowerShell Script (Easiest)
```powershell
cd c:\Users\user\Desktop\source\tasks
.\run-all-tasks.ps1
```

### Method 2: OpenCode CLI Directly
```bash
cd c:\Users\user\Desktop\source

# Queue all tasks
opencode run tasks/task-1-endpoint-audit.md
opencode run tasks/task-2-e2e-tests.md
opencode run tasks/task-3-worker-cpu-measurement.md
opencode run tasks/task-4-acceptance-criteria.md
```

### Method 3: Interactive OpenCode
```bash
cd c:\Users\user\Desktop\source
opencode

# Then in OpenCode, load each task file
```

## What OpenCode Will Do

Each task file tells OpenCode exactly:
- What to investigate
- What files to read
- What commands to run
- What to document
- Where to save results

OpenCode sub-agents will:
- Read code and documentation
- Run tests and measurements
- Analyze results
- Create detailed result files

## Expected Timeline

- **Task 1** (Endpoint Audit): ~15 minutes
- **Task 2** (E2E Tests): ~30 minutes
- **Task 3** (Worker CPU): ~45 minutes (includes deployment)
- **Task 4** (Acceptance): ~60 minutes (most comprehensive)

**Total**: ~2.5 hours for complete verification

## Results Location

All results saved in `tasks/` folder:
```
tasks/task-1-results.md  ← Endpoint audit findings
tasks/task-2-results.md  ← E2E test results
tasks/task-3-results.md  ← CPU measurements
tasks/task-4-results.md  ← Acceptance criteria checklist
```

## After Completion

1. Review all 4 result files
2. Address any issues found
3. Push final changes to GitHub
4. Admin panel is complete! ✅

## Troubleshooting

**OpenCode not found?**
```bash
npm install -g @inference-labs/opencode
# or
pip install opencode-cli
```

**Task fails?**
- Check the task-X-results.md for error details
- Fix the issue manually
- Re-run just that task: `opencode run tasks/task-X-*.md`

**Need to modify a task?**
- Edit the task-X-*.md file (not the results file)
- Re-run: `opencode run tasks/task-X-*.md`

## Project Context

- **Repository**: https://github.com/Thiru-Selvam-06/pos-admin-panel
- **Blueprint**: MASTER_BLUEPRINT_FINAL.md V4.2
- **Scope**: Web Admin Panel Only (Android handled separately)
- **Tech Stack**: React, TypeScript, Cloudflare Workers, Firebase Auth, Firestore
- **Target**: $0/month free tier (Workers Free + Firebase Spark)

## Questions?

Read the detailed task files:
- `tasks/task-1-endpoint-audit.md`
- `tasks/task-2-e2e-tests.md`
- `tasks/task-3-worker-cpu-measurement.md`
- `tasks/task-4-acceptance-criteria.md`

Each has step-by-step instructions and success criteria.
