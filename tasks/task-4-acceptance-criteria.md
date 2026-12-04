# Task 4: Verify Section 17 Acceptance Criteria (Admin Panel Subset)

## Goal
Verify all Section 17 acceptance criteria from MASTER_BLUEPRINT_FINAL.md that apply to the admin panel (excluding Android app features).

## Work Directory
`c:\Users\user\Desktop\source`

## Reference
Read `MASTER_BLUEPRINT_FINAL.md` Section 17 (starting at line ~365)

## Steps

For each criterion below, provide evidence of compliance or document what needs to be fixed.

### Admin Panel Relevant Criteria:

1. **First Super Admin Bootstrap**
   - [ ] Documented procedure exists for creating first Super Admin
   - Evidence: Check if documentation exists in README/docs
   - Test: Can you create a Super Admin through documented process?

2. **Last Super Admin Protection**
   - [ ] Last Super Admin cannot be deleted or demoted
   - Evidence: Check API route logic in `apps/api/src/routes/settings.ts` or similar
   - Test: Try to delete/demote the only Super Admin (should fail)

3. **Sub Admin Capability Restrictions**
   - [ ] Sub Admin cannot exceed their capabilities via any API call
   - Evidence: Check authorization middleware in backend
   - Test: Make requests as Sub Admin to restricted endpoints (should return 403)

4. **Business Subscription Uniqueness**
   - [ ] A business can have only one subscription
   - Evidence: Check data model constraints in Firestore rules or API validation
   - Test: Try to create second subscription for same business (should fail)

5. **Business Transfer Validation**
   - [ ] Business transfer keeps both account counters correct
   - Evidence: Check transfer endpoint implementation
   - Test: Transfer business between accounts, verify counts

6. **Dashboard Counts Accuracy**
   - [ ] Dashboard counts by state match recount from subscription documents
   - Evidence: Check dashboard data fetching logic
   - Test: Manually count subscriptions by state, compare to dashboard

7. **Effective Business Limit Calculation**
   - [ ] Correct after: subscription expires, plan assigned, businessLimitOverride set
   - Evidence: Check limit calculation logic
   - Test: Verify limit updates properly in all three scenarios

8. **Plan Rollout Checkpoint/Resume**
   - [ ] Failed plan rollout resumes from checkpoint without double-processing
   - Evidence: Check plan rollout implementation
   - Test: Simulate failure mid-rollout, verify resume

9. **Audit Deletion Batching**
   - [ ] Audit deletion works in batches of 500
   - [ ] Writes one summary audit entry
   - Evidence: Check audit cleanup implementation
   - Test: Run audit deletion, verify batch size and summary

10. **State Transitions**
    - [ ] TRIAL, PAID, EXPIRING, FROZEN transitions correct at boundary timestamps
    - Evidence: Check subscription state calculation logic
    - Test: Create test subscriptions with specific dates, verify states

11. **Payment Atomicity**
    - [ ] Payment and paidUntil change are atomic
    - [ ] Reversal restores correct date
    - Evidence: Check payment recording implementation
    - Test: Record payment, verify atomicity; reverse payment, verify restoration

12. **Mutation Audit Entries**
    - [ ] Every mutation produces an audit entry in the same commit
    - Evidence: Check all mutation endpoints for audit logging
    - Test: Make various changes, verify audit entries created

13. **Worker CPU Performance**
    - [ ] Worker CPU p99 < 8ms
    - Evidence: Results from Task 3
    - Cross-reference: `tasks/task-3-results.md`

14. **Manual Export/Restore**
    - [ ] Tested end to end
    - Evidence: Check if export/restore functionality exists
    - Test: Export data, restore to clean project, verify integrity

15. **Paid Tier Upgrade**
    - [ ] Switching to Workers Paid or Firebase Blaze requires no code change
    - Evidence: Check configuration is environment-based, not hardcoded
    - Review: Wrangler.toml, Firebase config, environment variables

### Android App Criteria (OUT OF SCOPE per scope.md):
- Ticket verification offline for 72 hours - SKIP (no Android app)
- FROZEN blocks new records - SKIP (POS feature, no Android app)
- Clock rollback detection - SKIP (device-side, no Android app)
- Only owner + 20 members can request ticket - SKIP (no Android app)

**Note:** Per `scope.md` (2 Dec 2026), we only build the admin panel website. Android POS app is out of scope.

## Documentation Format

Create `tasks/task-4-results.md`:

```markdown
# Section 17 Acceptance Criteria Verification

## Summary
- ✅ Verified: X criteria
- ⚠️ Needs Work: Y criteria  
- ⏭️ Skipped (Android only): Z criteria

## Detailed Results

### 1. First Super Admin Bootstrap
- **Status**: ✅ Pass / ⚠️ Needs Work / ❌ Fail
- **Evidence**: [file path, line numbers, or test result]
- **Notes**: [explanation]

### 2. Last Super Admin Protection
- **Status**: ✅ Pass / ⚠️ Needs Work / ❌ Fail
- **Evidence**: [code reference or test result]
- **Notes**: [explanation]

[Continue for all 15 criteria...]

## Critical Gaps (if any)
[List any failing criteria that MUST be fixed before launch]

## Minor Gaps (if any)
[List any criteria that need work but aren't blocking]

## Recommendations
[Next steps to achieve 100% compliance]
```

## Success Criteria
- All 15 admin panel criteria verified with evidence
- Any gaps documented with remediation plan
- Blueprint compliance confirmed

## Deliverable
`tasks/task-4-results.md` with complete verification checklist
