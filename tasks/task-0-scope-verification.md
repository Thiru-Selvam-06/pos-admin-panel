# Task 0: Scope Verification (Admin Panel Website Only)

## Goal
Verify the repository matches the scope defined in `scope.md` (2 Dec 2026): Admin Panel Website ONLY.

## Work Directory
`c:\Users\user\Desktop\source`

## Reference
Read `scope.md` - defines what's IN SCOPE and OUT OF SCOPE

## Steps

### 1. Verify IN SCOPE Items Exist

Check each item is present and functional:

- [ ] **Admin web** at `pos-admin/admin-web/` - React + TypeScript site
- [ ] **API** at `apps/api/` - Cloudflare Worker endpoints
- [ ] **Control data** - Firebase project config for `pos-control`
- [ ] **Sign-in** - Firebase Auth integration in identity project
- [ ] **Quality** - Unit tests, emulator tests, Playwright tests
- [ ] **POST /pos/ticket endpoint** - Exists but no Android implementation

### 2. Verify OUT OF SCOPE Items Removed/Ignored

Check these are NOT being developed:

- [ ] **Android POS app** (`darkzhop_extracted/`) - Should be ignored, can be deleted
- [ ] **android-kit** (`apps/android-kit/`) - Should be ignored, can be deleted  
- [ ] **Cloud Functions** (`functions/`) - Already deleted ✅
- [ ] **Phone sign-in** - Not in auth code
- [ ] **Payment gateway** - Not in payments code (manual ledger only)
- [ ] **Plan rollouts** - Not in endpoints
- [ ] **ownership-check endpoint** - Not in routes

### 3. Check All 11 Screens from scope.md Section 3

Verify each screen exists in `pos-admin/admin-web/src/pages/`:

1. [ ] Login page
2. [ ] Dashboard (counts by state, revenue, businesses needing attention)
3. [ ] Businesses (list, create, edit, members, transfer)
4. [ ] Accounts (list, create, edit, business count, effective limit)
5. [ ] Subscriptions (view, assign plan, suspend, resume)
6. [ ] Plans (list, create, add version)
7. [ ] Catalog (Super Admin capabilities)
8. [ ] Payments (ledger, record, reverse)
9. [ ] Admins (list, create, edit, disable, last Super Admin protection)
10. [ ] Audit log (filter, view, archive, delete)
11. [ ] Export (download JSON backup per collection)

### 4. Verify API Endpoints Match scope.md Section 4

Count endpoints in `apps/api/src/routes/`:
- Existing 24 endpoints ✅
- [ ] Accounts (3 new endpoints)
- [ ] Catalog (2 new endpoints)  
- [ ] Export (1 new endpoint)
- Total expected: 30 endpoints

Verify these are MISSING (deferred/dropped):
- [ ] Plan rollouts (2 endpoints) - should NOT exist
- [ ] ownership-check endpoint - should NOT exist

### 5. Clean Repository (scope.md Section 6, Step 0)

Check these cleanup tasks:
- [ ] Repository is private on GitHub
- [ ] `darkzhop.zip` removed (or in .gitignore)
- [ ] Coverage reports removed (or in .gitignore)
- [ ] Old status files moved to `legacy/` or deleted
- [ ] Legacy folders moved to `legacy/` if applicable

## Document Results

Create `tasks/task-0-results.md`:

```markdown
# Scope Verification Results

## IN SCOPE - Present and Functional

### Admin Web (`pos-admin/admin-web/`)
- **Status**: ✅ Present / ⚠️ Incomplete / ❌ Missing
- **Screens**: X/11 implemented
- **Notes**: [details]

### API (`apps/api/`)
- **Status**: ✅ Present / ⚠️ Incomplete / ❌ Missing
- **Endpoints**: X/30 implemented
- **Notes**: [details]

### Quality (Tests)
- **Unit tests**: X passing
- **Emulator tests**: ✅ Exist / ❌ Missing
- **Playwright tests**: ✅ Exist / ❌ Missing

## OUT OF SCOPE - Removed/Ignored

- [ ] ✅ Android POS app (`darkzhop_extracted/`) - Ignored/Deleted
- [ ] ✅ android-kit (`apps/android-kit/`) - Ignored/Deleted
- [ ] ✅ Cloud Functions (`functions/`) - Deleted
- [ ] ✅ Phone sign-in - Not in code
- [ ] ✅ Payment gateway - Not in code
- [ ] ✅ Plan rollouts - Not in endpoints
- [ ] ✅ ownership-check - Not in routes

## Screen Inventory (11 required)

1. Login - ✅ / ❌
2. Dashboard - ✅ / ❌
3. Businesses - ✅ / ❌
4. Accounts - ✅ / ❌
5. Subscriptions - ✅ / ❌
6. Plans - ✅ / ❌
7. Catalog - ✅ / ❌
8. Payments - ✅ / ❌
9. Admins - ✅ / ❌
10. Audit log - ✅ / ❌
11. Export - ✅ / ❌

## Endpoint Inventory (30 required)

**Existing (24):**
[List from contract/openapi.yaml]

**New Required (6):**
- Accounts: [list 3 endpoints]
- Catalog: [list 2 endpoints]
- Export: [list 1 endpoint]

**Correctly Missing (3):**
- Rollout start - ✅ Not present
- Rollout status - ✅ Not present
- ownership-check - ✅ Not present

## Repository Cleanup

- [ ] Private repository: YES / NO
- [ ] darkzhop.zip removed: YES / NO
- [ ] Coverage files cleaned: YES / NO
- [ ] Old status files moved: YES / NO
- [ ] Legacy folders organized: YES / NO

## Gaps (What needs to be built)

**Critical Missing:**
[List any missing screens or endpoints]

**Minor Missing:**
[List any nice-to-have items]

## Recommendation

- ✅ Scope verified, proceed with Tasks 1-4
- ⚠️ Fix gaps first: [list]
- ❌ Major scope violations found: [list]
```

## Success Criteria

- All IN SCOPE items present
- All OUT OF SCOPE items removed/ignored
- All 11 screens exist
- 30 endpoints implemented (or gap documented)
- Repository cleaned per Section 6

## Deliverable

`tasks/task-0-results.md` with complete scope verification
