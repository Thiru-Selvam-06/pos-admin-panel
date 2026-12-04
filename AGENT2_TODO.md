# Agent 2 High Priority Tasks - Implementation Tracker

## Current Status Analysis

Based on AGENT_2_HIGH_PRIORITY.md and codebase review:

### ✅ Already Implemented
- [x] API Client with adapter pattern (Firestore Direct + Cloud Functions ready)
- [x] Business CRUD (Create, Edit, Transfer modals)
- [x] Bulk Suspend/Reactivate/Export
- [x] Assign Plan modal
- [x] Suspend/Resume Subscription modals
- [x] Record Payment modal
- [x] Reverse Payment modal
- [x] Create Plan modal
- [x] Create Plan Version modal
- [x] Dashboard with charts (Pie, Line, Bar)
- [x] Toast notifications (replaced alerts)
- [x] Advanced filters on all list pages
- [x] Bulk actions on Businesses and Payments
- [x] Enhanced pagination
- [x] Keyboard shortcuts (Ctrl+K, Ctrl+N, etc.)
- [x] Dark mode toggle
- [x] Offline Tickets page
- [x] Activity timeline view

---

### 🔴 HIGH PRIORITY - NEEDS IMPLEMENTATION

#### 1. Business Management - Individual Actions & Account Management
- [x] **Add individual Suspend/Resume buttons** in business row actions (currently only in bulk actions)
- [x] **Add Account Status column** to business list table
- [x] **Add "Create Account" action** for businesses without accounts
- [x] **Add "View Account" action** for businesses with accounts
- [x] **Create Account modal** with email/password inputs

#### 2. Subscription Operations UI
- [x] **Add subscription list table** (currently shows empty state)
- [x] **Add Suspend/Resume buttons** in subscription row actions
- [x] **Add "Manual Renewal" action** with days input
- [x] **Add Phone Search UI** at top of Subscriptions page

#### 3. Payment Reversal UI
- [x] **Add CapabilityGate** for reverse button (Super Admin only)

#### 4. Plan Management UI
- [x] **Add "Deprecate Version" action** in plan version list

#### 5. Dashboard
- [x] **Add "Export Data" button** (Super Admin only)

#### 6. API Client - Switch to Cloud Functions
- [x] Create `functionsApiClient.ts` using Cloud Functions endpoints
- [x] Update `api-adapter.ts` to use Cloud Functions adapter when available (cloudFunctionsAdapter exported)

---

### 📋 Implementation Order (Priority)
1. Business row actions (Suspend/Resume) + Account Status column
2. Account Management (Create/View Account modals)
3. Subscription list table + row actions (Suspend/Resume/Renew)
4. Phone Search on Subscriptions page
5. Manual Renewal modal
6. Payment reverse CapabilityGate
7. Plan deprecate version action
8. Dashboard export button
9. Cloud Functions API client setup