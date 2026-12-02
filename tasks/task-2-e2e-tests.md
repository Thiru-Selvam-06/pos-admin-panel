# Task 2: Fix and Run E2E Tests

## Goal
Configure Firebase Auth for E2E tests and run the full Playwright test suite for the admin panel.

## Work Directory
`c:\Users\user\Desktop\source\pos-admin/admin-web`

## Context
- E2E tests currently fail due to Firebase Auth configuration issues
- Admin panel is at: `pos-admin/admin-web/`
- Test user: admin@test.com / admin123
- Firebase Auth emulator runs on port 9099

## Steps

1. **Locate E2E test files**:
   - Find all Playwright test files (likely in `e2e/`, `tests/`, or `__tests__/`)
   - Check `playwright.config.ts` or similar config

2. **Fix Firebase Auth configuration for tests**:
   - Ensure tests use emulator: `connectAuthEmulator(auth, 'http://127.0.0.1:9099')`
   - Create test user setup/teardown if needed
   - Configure environment variables for test mode

3. **Run E2E tests**:
   ```bash
   cd pos-admin/admin-web
   npm run test:e2e
   # or
   npx playwright test
   ```

4. **If tests don't exist**, create basic E2E tests for:
   - Login flow
   - Dashboard loads
   - Navigation between pages
   - Basic CRUD operations

5. **Document results** in `tasks/task-2-results.md`:
   ```markdown
   # E2E Test Results
   
   ## Test Configuration
   - Framework: Playwright
   - Test files location: [path]
   - Total tests: X
   
   ## Test Run Output
   [Paste full test output]
   
   ## Results Summary
   - ✅ Passing: X tests
   - ❌ Failing: Y tests
   - ⏭️ Skipped: Z tests
   
   ## Failures (if any)
   [List each failure with explanation]
   
   ## Fixes Applied
   [List configuration changes made]
   
   ## Screenshots/Videos
   [If Playwright generated any, note their location]
   ```

## Success Criteria
- E2E tests run successfully
- All critical admin panel flows tested
- Test results documented with evidence

## Deliverable
`tasks/task-2-results.md` with complete test run output
