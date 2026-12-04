# Conflict Detection Report

**Generated:** 2025-01-10  
**Based on:** `WORK_COORDINATION.md` file boundaries vs actual git modifications

---

## 📋 File Boundaries from WORK_COORDINATION.md

### Agent 1 ONLY (Backend - `functions/`)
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

### Agent 2 ONLY (Frontend - High Priority)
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

### Agent 3 ONLY (Frontend - Polish)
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

### SHARED (Coordinate Changes)
```
admin-web/src/lib/firebase.ts       ← Don't change
admin-web/src/auth/AuthProvider.tsx ← Don't change (already fixed)
firestore.rules                     ← Agent 1 may add, don't remove
```

---

## ⚠️ CONFLICTS DETECTED

### 1. CRITICAL: Agent 3 work in Agent 2's files

| File | Agent Assigned | Actual Owner | Issue |
|------|----------------|--------------|-------|
| `admin-web/src/components/Toast.tsx` | Agent 3 ✓ | **Agent 2 modified** | Toast component created but modified by Agent 2 (uses `useToast` in Subscriptions.tsx, Payments.tsx) |
| `admin-web/src/styles/toast.css` | Agent 3 ✓ | **Agent 2 modified** | Imported in main.tsx (Agent 2 file) |
| `admin-web/src/main.tsx` | Shared/None | **Agent 2 modified** | Added ToastProvider import - this is Agent 3 integration work |

### 2. SHARED FILES MODIFIED (Should Coordinate)

| File | Status | Modified By | Coordination Needed |
|------|--------|-------------|---------------------|
| `firestore.rules` | Shared | **Agent 1 should own** | Agent 1 may add indexes for Cloud Functions collections |
| `admin-web/src/auth/AuthProvider.tsx` | Shared (Don't change) | **Agent 2 modified** | Rule says "Don't change" but file was modified |

### 3. API CONTRACT MISALIGNMENT (Agent 1 vs Agent 2)

**Agent 1 (Cloud Functions) expects:**
```typescript
// Business creation
POST /businesses
{ name: string, ownerEmail: string }

// Business update
PATCH /businesses/:id
{ name?: string, ownerEmail?: string }

// Subscription assign
POST /subscriptions
{ businessId: string, planId: string, planVersion: number, ... }
```

**Agent 2 (api-client.ts) sends (Cloudflare Worker format):**
```typescript
// Business creation
POST /businesses
{ businessId: string, accountId: string, name: string, ownerUid: string, ownerEmail: string }

// Subscription assign
POST /subscriptions/:businessId/assign
{ planId: string, planVersion: number }
```

**Impact:** Frontend will **fail completely** when switched to Cloud Functions.

### 4. Agent 2 Using Wrong Data Layer

**Current:** `useAdminData.ts` imports from `firestore-api.ts` (direct Firestore)
**Required:** `useAdminData.ts` should use `api-client.ts` (Cloud Functions)

Files using direct Firestore (should use API):
- `admin-web/src/data/useAdminData.ts` ✅ (modified by Agent 2)
- `admin-web/src/lib/firestore-api.ts` ✅ (modified by Agent 2)
- `admin-web/src/pages/Businesses.tsx` ✅ (uses `useBusinesses` from useAdminData)
- `admin-web/src/pages/Subscriptions.tsx` ✅ (uses `useStats` from useAdminData)
- `admin-web/src/pages/Payments.tsx` ✅ (uses `usePayments` from useAdminData)

### 5. Untracked Agent Work Files (Potential Confusion)

| File | Likely Owner | Status |
|------|--------------|--------|
| `admin-web/src/components/Toast.tsx` | Agent 3 | Created but Agent 2 integrated it |
| `admin-web/src/styles/toast.css` | Agent 3 | Created but imported in main.tsx by Agent 2 |
| `AGENT3_TODO.md` | Agent 3 | Planning doc |
| `functions/` | Agent 1 | Partial implementation |

---

## 🎯 AGENT WORK STATUS

### Agent 1 (Backend) - ~40% Complete
| Task | Status |
|------|--------|
| Infrastructure (package.json, tsconfig) | ✅ Done |
| Auth middleware | ✅ Done |
| Types | ✅ Done |
| Business service (CRUD) | ✅ Done |
| Audit service | ✅ Done |
| **Main entry point (index.ts)** | ❌ Missing |
| **Routes (businesses, accounts, subscriptions, payments, phone-search, audit, export)** | ❌ Missing |
| **Account service** | ❌ Missing |
| **Subscription service** | ❌ Missing |
| **Payment service** | ❌ Missing |
| **Phone search service** | ❌ Missing |
| **Export service** | ❌ Missing |
| **Deployed endpoints** | ❌ None |

### Agent 2 (Frontend) - ~30% Complete (but misaligned)
| Task | Status |
|------|--------|
| Update api-client.ts to Cloud Functions | ❌ Not started (points to Cloudflare) |
| Business CRUD UI | ⚠️ Partial (wrong payload format) |
| Account Management UI | ❌ Not started |
| Subscription Operations UI | ⚠️ Partial (uses useStats, not API) |
| Payment Reversal UI | ✅ Done (but uses wrong API) |
| Plan Management UI | ❌ Not started (usePlans disabled) |
| Phone Search UI | ❌ Not started |
| Export UI | ❌ Not started |
| Toast integration | ✅ Done (early Agent 3 work) |

### Agent 3 (Polish) - Started Early
| Task | Status |
|------|--------|
| Toast notification system | ✅ Created, partially integrated |
| Table column sorting | ❌ Not started |
| Advanced filters | ❌ Not started |
| Bulk actions | ❌ Not started |
| Pagination improvements | ❌ Not started |
| Dashboard charts | ❌ Not started |
| Keyboard shortcuts | ❌ Not started |
| Dark mode | ❌ Not started |
| Offline ticket system | ❌ Not started |
| Activity timeline | ❌ Not started |

---

## 🔧 RECOMMENDED ACTIONS

### Immediate (Blockers)
1. **Agent 1**: Create `functions/src/index.ts` with Express app and all routes
2. **Agent 1**: Deploy at least `/health` and `/me` endpoints for Agent 2 to test
3. **Agent 2**: STOP current UI work until Agent 1 provides API contract
4. **Agent 2**: Rewrite `api-client.ts` to match Agent 1's Cloud Functions API
5. **Agent 2**: Rewrite `useAdminData.ts` to use `api-client.ts` instead of `firestore-api.ts`

### Coordination Required
1. **Agent 3**: Pause - wait for Agents 1 & 2 to complete core features
2. **Agent 2**: Remove Toast integration from main.tsx until Agent 3 officially delivers
3. **All**: Agree on API contract document (`FUNCTIONS_API.md`) before proceeding

### File Ownership Corrections
| File | Current Owner | Should Be | Action |
|------|---------------|-----------|--------|
| `admin-web/src/main.tsx` | Agent 2 | Shared | Agent 3 should own ToastProvider integration |
| `admin-web/src/components/Toast.tsx` | Agent 2 | Agent 3 | Agent 2 should not modify |
| `admin-web/src/styles/toast.css` | Agent 2 | Agent 3 | Agent 2 should not modify |
| `firestore.rules` | Modified | Agent 1 only | Agent 1 owns, others request changes |

---

## 📝 NEXT STEPS

1. **Agent 1** completes and deploys first endpoints → documents in `FUNCTIONS_API.md`
2. **Agent 2** reads `FUNCTIONS_API.md` → rewrites `api-client.ts` and `useAdminData.ts`
3. **Agent 2** builds UI features against real API
4. **Agent 3** starts after Agent 2 completes → takes over Toast, adds polish

---

*Report generated by coordination review. Share with all agents.*