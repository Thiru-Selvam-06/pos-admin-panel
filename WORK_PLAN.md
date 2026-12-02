# Work Plan — Closing the Review Gaps

Source of truth: `MASTER_BLUEPRINT_V4.2_FREE.md` (+ Section 17 of `MASTER_BLUEPRINT_FINAL.md`).
Reviewer punch list mapped to concrete tasks. Evidence required for every "done".

## 1. Baseline verification (what the old report claimed)
- [ ] Run `apps/api` unit tests (claimed 167 pass)
- [ ] Run `admin-web` unit tests (claimed 46 pass)

## 2. Structure fixes
- [ ] Delete `functions/` (12 Cloud Functions) — evidence: no caller in apps/api, admin-web, android-kit;
      V4.2 locked decisions: no phone auth, no cron, Worker-only Firestore. Remove `functions` block
      from `firebase.json`.
- [ ] Resolve two-Worker / two-web duplication:
      - Canonical Worker = `apps/api` (tested, review findings fixed). Port missing endpoints from
        `pos-admin/worker` (export, accounts, business suspend/resume, renew, plan get/version patch).
      - Canonical Web = root `admin-web` (46 tests, Playwright wiring, firebase.json hosting target).
      - Delete `pos-admin/` after porting. Shared utilities live in `packages/shared`.
- [ ] Update `contract/openapi.yaml` to cover all blueprint V4.2 endpoints; publish endpoint diff table.

## 3. Reviewer action list (in order)
- [ ] A. Start Firebase emulators (auth 9099, firestore 8080) + seed admin user; fix login 400
      (root cause: app ran without `VITE_USE_EMULATOR=true` → SDK hit real identitytoolkit with demo key).
- [ ] A. Run Playwright e2e (chromium), record every failure, fix what is fixable locally.
- [ ] B. CPU: local workerd benchmark p50/p95/p99 for `/me` + `/pos/ticket` (target p99 < 8 ms locally);
      document production measurement via `wrangler tail` cpuTime (needs Cloudflare account — manual gate).
- [ ] C. Android kit: add Gradle build files, run JUnit tests against `contract/vectors/ticket.json`
      on JVM; document the device reboot/clock-rollback test (needs device — manual gate).
- [ ] D. Security: no `.dev.vars`/keys/service accounts in tree or git index (verified); wire
      `firestore.pos-control.rules` into `firebase.json` (deny-all currently NOT referenced by any deploy);
      add `.dev.vars`, coverage/, playwright-report/, test-results/ to `.gitignore`.
- [ ] E. Acceptance matrix: `ACCEPTANCE_EVIDENCE.md` — Section 17 (18 items) + V4.2 Section 11,
      one line each with evidence or explicit NOT VERIFIED + why.

## 4. Honest re-report
- [ ] Rewrite `COMPLETION_REPORT.md` to state code-written vs verified, with test output evidence.
- [ ] Initial git commit (repo currently has zero commits) so this state is reproducible.
