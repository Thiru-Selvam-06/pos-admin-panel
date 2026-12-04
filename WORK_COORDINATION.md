# Multi-Agent Work Coordination Plan

## Overview

Three agents working in parallel on POS Admin Panel, with clear boundaries and dependencies.

---

## Agent Assignments

### 🔴 Agent 1: Critical Backend (Firebase Functions)
**File:** `AGENT_WORK_DIVISION.md`
**Responsibility:** Build secure API layer with Cloud Functions
**Working Directory:** `functions/`
**Timeline:** Start immediately, 2-3 days

### 🟡 Agent 2: High Priority Frontend
**File:** `AGENT_2_HIGH_PRIORITY.md`
**Responsibility:** Build UI features that connect to backend API
**Working Directory:** `admin-web/`
**Timeline:** Start after Agent 1 deploys first endpoints, 2-3 days

### 🟢 Agent 3: Nice to Have Polish
**File:** `AGENT_3_NICE_TO_HAVE.md`
**Responsibility:** Add polish, charts, shortcuts, enhancements
**Working Directory:** `admin-web/`
**Timeline:** Start after Agent 2 completes, 1-2 days

---

## Work Dependencies

```
Agent 1 (Backend)
  ├─ Auth middleware
  ├─ Business API
  ├─ Account API
  ├─ Subscription API
  ├─ Payment API
  ├─ Phone Search API
  ├─ Audit API
  └─ Export API
     ↓
Agent 2 (Frontend)
  ├─ Update API client
  ├─ Business CRUD UI
  ├─ Account Management UI
  ├─ Subscription Operations UI
  ├─ Payment Reversal UI
  ├─ Plan Management UI
  ├─ Phone Search UI
  └─ Export UI
     ↓
Agent 3 (Polish)
  ├─ Toast notifications
  ├─ Table sorting
  ├─ Advanced filters
  ├─ Bulk actions
  ├─ Charts
  ├─ Keyboard shortcuts
  ├─ Dark mode
  ├─ Offline tickets
  └─ Activity timeline
```

---

## File Boundaries (Don't Conflict!)

### Agent 1 ONLY touches:
```
functions/
  ├── package.json
  ├── tsconfig.json
  ├── src/
  │   ├── index.ts
  │   ├── middleware/
  │   ├── routes/
  │   ├── lib/
  │   └── types/
  └── test/

firestore.rules (may add indexes)
```

### Agent 2 ONLY touches:
```
admin-web/
  ├── src/
  │   ├── lib/
  │   │   └── api-client.ts        ← MAIN FILE TO UPDATE
  │   ├── pages/
  │   │   ├── Businesses.tsx       ← ADD CRUD
  │   │   ├── Subscriptions.tsx    ← ADD OPERATIONS
  │   │   ├── Payments.tsx         ← ADD REVERSAL
  │   │   └── PlanEditor.tsx       ← FIX & COMPLETE
  │   ├── data/
  │   │   └── useAdminData.ts      ← UPDATE HOOKS
  │   └── components/
  │       └── (new modals)
```

### Agent 3 ONLY touches:
```
admin-web/
  ├── src/
  │   ├── components/
  │   │   ├── Toast.tsx            ← NEW
  │   │   ├── FilterPanel.tsx      ← NEW
  │   │   └── ui.tsx               ← ENHANCE
  │   ├── hooks/
  │   │   ├── useToast.ts          ← NEW
  │   │   ├── useTheme.ts          ← NEW
  │   │   └── useKeyboardShortcuts.ts ← NEW
  │   ├── pages/
  │   │   ├── Dashboard.tsx        ← ADD CHARTS
  │   │   ├── Activity.tsx         ← TIMELINE VIEW
  │   │   └── Tickets.tsx          ← NEW
  │   └── styles/
  │       ├── toast.css            ← NEW
  │       └── dark-mode.css        ← NEW
```

### SHARED (coordinate changes):
```
admin-web/src/lib/firebase.ts       ← Don't change
admin-web/src/auth/AuthProvider.tsx ← Don't change (already fixed)
firestore.rules                     ← Agent 1 may add, don't remove
```

---

## Communication Protocol

### Agent 1 → Agent 2
When you deploy an endpoint:
1. Update `FUNCTIONS_API.md` with:
   - Endpoint URL
   - Request/response format
   - Capability requirement
   - Example curl command
2. Post in shared channel: "✅ `/businesses` endpoints deployed"
3. Agent 2 can now build that UI feature

### Agent 2 → Agent 1
If you find API issues:
1. Document exact error in `API_ISSUES.md`:
   - Endpoint URL
   - Request sent
   - Expected response
   - Actual response
   - Error message
2. Post in shared channel: "⚠️ `/businesses/:id/suspend` returns 500"
3. Agent 1 fixes and redeploys

### Agent 2 → Agent 3
When you complete high-priority work:
1. Update `UI_COMPLETE.md` with screenshot of each feature
2. Post in shared channel: "✅ All high-priority UI features done"
3. Agent 3 can now start polish work

### Everyone → User
Daily standup format:
```
Agent X Progress:
✅ Completed: [list tasks done]
🚧 In Progress: [current task]
⏳ Blocked: [waiting on what]
📅 Next: [next task to start]
```

---

## Conflict Resolution

### If two agents need to modify the same file:

**Scenario 1:** Agent 2 and Agent 3 both need to update `admin-web/src/pages/Dashboard.tsx`

**Solution:**
- Agent 2 adds Export button (high priority)
- Agent 2 commits and pushes
- Agent 3 pulls latest changes
- Agent 3 adds Charts (nice to have)
- Agent 3 commits on top of Agent 2's changes

**Rule:** High priority (Agent 2) goes first, nice to have (Agent 3) merges after

---

**Scenario 2:** Agent 1 updates Firestore rules, Agent 2 also wants to update

**Solution:**
- Agent 1 owns `firestore.rules`
- Agent 2 requests change via comment in shared doc
- Agent 1 adds the rule
- Agent 1 deploys

**Rule:** Agent 1 owns backend files, others request changes

---

## Git Workflow

### Branch Strategy
```
main (production)
  ├── agent1-functions (Agent 1 works here)
  ├── agent2-ui (Agent 2 works here)
  └── agent3-polish (Agent 3 works here)
```

### Merge Order
1. Agent 1 merges to main when endpoints deployed and tested
2. Agent 2 pulls main, then merges when UI features done
3. Agent 3 pulls main, then merges when polish done

### Commands
```bash
# Agent 1
git checkout -b agent1-functions
git add functions/
git commit -m "feat: add business API endpoints"
git push origin agent1-functions

# When ready to merge
git checkout main
git merge agent1-functions
git push origin main

# Agent 2 (after Agent 1 merged)
git checkout main
git pull
git checkout -b agent2-ui
git add admin-web/
git commit -m "feat: add business CRUD UI"
git push origin agent2-ui

# When ready to merge
git checkout main
git merge agent2-ui
git push origin main
```

---

## Testing Protocol

### Agent 1 Tests
```bash
# Start emulators
firebase emulators:start

# Run function tests
cd functions
npm test

# Manual test with curl
export TOKEN=$(firebase auth:print-id-token)
curl -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses
```

### Agent 2 Tests
```bash
# Start dev server
cd admin-web
npm run dev

# Open http://localhost:5173
# Test each UI feature manually
# Check DevTools console for errors
# Check Network tab for API calls
```

### Agent 3 Tests
```bash
# Same as Agent 2
cd admin-web
npm run dev

# Additionally test:
# - Keyboard shortcuts (press keys)
# - Dark mode toggle
# - Charts render correctly
# - Toasts appear and dismiss
```

---

## Deployment Protocol

### Agent 1 Deploys Functions
```bash
cd functions
npm run build
firebase deploy --only functions --project pos-development-7fa10
```

**When to deploy:**
- After each endpoint or group of related endpoints is complete
- After fixing a bug reported by Agent 2
- Don't wait until everything is done - deploy incrementally

---

### Agent 2 Deploys Hosting
```bash
cd admin-web
npm run build
firebase deploy --only hosting --project pos-development-7fa10
```

**When to deploy:**
- After completing a major feature (e.g. Business CRUD)
- After fixing critical UI bugs
- When ready for user testing
- Don't deploy broken features - test locally first

---

### Agent 3 Deploys Hosting
```bash
cd admin-web
npm run build
firebase deploy --only hosting --project pos-development-7fa10
```

**When to deploy:**
- After completing each polish feature
- When user wants to see progress
- Final deploy when all nice-to-have features done

---

## Progress Tracking

### Create These Files As You Go

**Agent 1:**
- `FUNCTIONS_API.md` - Document each endpoint as you build it
- `FUNCTIONS_COMPLETE.md` - Final summary when all done

**Agent 2:**
- `API_ISSUES.md` - Report any API bugs found during development
- `UI_COMPLETE.md` - Screenshots and summary when all done

**Agent 3:**
- `POLISH_COMPLETE.md` - Screenshots and summary when all done

---

## User Interaction

### User Can:
- Check progress anytime by asking "What's the status?"
- Request priority changes: "Skip X, do Y first"
- Report bugs: "X is not working"
- Ask questions: "How do I test Y?"

### Agents Should:
- Post daily standup updates (even if brief)
- Ask user for clarification when requirement is unclear
- Report blockers immediately
- Celebrate wins! Post "✅ Feature X is done!" after each completion

---

## Success Criteria

### Agent 1 Done When:
✅ All 9 endpoint groups deployed
✅ Auth middleware working
✅ Capability checks enforced
✅ Audit logs written
✅ Phone hashing server-side
✅ All endpoints tested with curl
✅ `FUNCTIONS_COMPLETE.md` created

### Agent 2 Done When:
✅ All 8 UI feature groups complete
✅ API client uses Cloud Functions
✅ Business CRUD working
✅ Account management working
✅ Subscription operations working
✅ Payment reversal working
✅ Plan editor fixed and complete
✅ Phone search working
✅ Export working
✅ All features tested in browser
✅ `UI_COMPLETE.md` created

### Agent 3 Done When:
✅ All 10 polish features complete
✅ Toasts replace alerts
✅ Tables sortable
✅ Filters working
✅ Bulk actions working
✅ Pagination enhanced
✅ Charts in dashboard
✅ Keyboard shortcuts working
✅ Dark mode working
✅ Offline tickets working
✅ Activity timeline working
✅ `POLISH_COMPLETE.md` created

---

## Emergency Contacts

If truly stuck:
1. Post detailed issue in shared channel
2. Tag the user
3. Include: what you tried, error message, relevant code
4. Wait for guidance before proceeding

---

## Final Notes

- **Quality over speed**: Better to do it right than fast
- **Test before deploying**: Don't break production
- **Document as you go**: Future you (and others) will thank you
- **Communicate proactively**: Don't wait until standup
- **Ask when unclear**: Better to ask than guess wrong

**Good luck team! Let's build something awesome! 🚀**
