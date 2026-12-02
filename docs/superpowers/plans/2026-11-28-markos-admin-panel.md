# Mark OS Admin Panel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a fully functional Mark OS Admin Panel with 5 pages (Dashboard, Businesses, Subscriptions, Payments, Activity) that connects to the existing Firebase project, implements phone-number-based subscription assignment, and matches the provided designs pixel-accurately.

**Architecture:** React 19 + TypeScript + Vite frontend with Firebase SDK for client reads; Firebase Cloud Functions (Node.js/TypeScript) with Admin SDK for privileged writes (subscription creation, payment recording, activity logging). The admin panel uses the same Firestore database as the Android app, adding minimal new collections: `subscriptions` (top-level) and `payments` (top-level). Authentication uses Firebase Auth with custom claims for admin role verification.

**Tech Stack:** React 19, TypeScript, Vite, Firebase SDK v11, Firebase Admin SDK, Firebase Functions v6, Vitest for testing, CSS Modules or plain CSS matching the design spec.

**Spec:** `goal.md`, `MarkOS_Admin_Design_Kit/MarkOS_Admin_Design_Kit/index.html`, `MarkOS_Admin_Design_Kit/MarkOS_Admin_Design_Kit/DESIGN_SPEC.md`, `darkzhop_extracted/firestore.rules`, `darkzhop_extracted/firebase-blueprint.json`

## Global Constraints

- Dark navy sidebar (`#1E2340`), canvas `#F6F8FC`, surface `#FFFFFF`, primary purple `#6757E8`, success green `#25A879`, info blue `#4988E8`, warning amber `#DC9D37`
- Typography: Manrope 700-800 for headings, DM Sans 400-700 for body
- Five sections only: Dashboard, Businesses, Subscriptions, Payments, Activity
- No synthetic data — all metrics from real Firebase data; empty states when no data
- Platform revenue = confirmed Mark OS subscription collections only (not POS sales)
- Preserve existing Android app: no changes to POS, auth, business logic, or Firestore rules
- Use minimum additional collections and Cloud Functions
- Phone normalization: E.164 format, India default (+91)
- Subscription statuses: PENDING_CLAIM, PENDING_BUSINESS, TRIAL, ACTIVE, EXPIRED, SUSPENDED, CANCELLED
- Plan tiers: FREE, TRIAL, PRO, ENTERPRISE

## Review Focus

1. **Admin authentication bypass** — Unauthorized users must not access any admin page or call privileged functions; verify custom claim check on every protected route and function.
2. **Phone number collision** — Same phone linked to multiple Firebase Auth accounts (Google + phone); subscription claim must match verified phone token, not UID; test with multiple accounts sharing a phone.
3. **Subscription expiry edge cases** — Midnight boundary in Asia/Kolkata; subscription active until `expiresAtMs` (exclusive); test renewal on expiry day.
4. **Payment recording idempotency** — Duplicate payment records for same subscription period must be prevented; test concurrent admin saves.
5. **Business planTier sync** — Business document `planTier` must reflect active subscription; test when subscription expires/suspends.

---

### Task 1: Project Setup & Firebase Configuration

**Files:**
- Create: `admin-web/src/firebase/config.ts`
- Create: `admin-web/src/firebase/auth.ts`
- Create: `admin-web/src/types/index.ts`
- Modify: `admin-web/vite.config.ts` (add environment variable handling)
- Test: `admin-web/src/firebase/config.test.ts`

**Interfaces:**
- Consumes: —
- Produces: `firebaseConfig`, `adminAuth`, `adminDb`, `UserRole` type, `AdminUser` type

- [ ] **Step 1: Write failing test for Firebase config initialization**

```typescript
// admin-web/src/firebase/config.test.ts
import { describe, expect, it, vi } from 'vitest';
vi.mock('firebase/app', () => ({ initializeApp: vi.fn(), getApps: vi.fn(() => []) }));
vi.mock('firebase/firestore', () => ({ getFirestore: vi.fn() }));
vi.mock('firebase/auth', () => ({ getAuth: vi.fn() }));

import { getFirebaseConfig } from './config';

describe('Firebase config', () => {
  it('initializes app with correct config from env', () => {
    const config = getFirebaseConfig();
    expect(config.projectId).toBeDefined();
    expect(config.apiKey).toBeDefined();
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/firebase/config.test.ts`
Expected: FAIL with "getFirebaseConfig not defined"

- [ ] **Step 3: Implement Firebase config with env validation**

Create `admin-web/src/firebase/config.ts` with `initializeApp`, `getFirestore`, `getAuth` exports; read from `import.meta.env.VITE_FIREBASE_*`; throw if missing.

- [ ] **Step 4: Implement admin auth helpers**

Create `admin-web/src/firebase/auth.ts` with `getAdminUser()`, `requireAdminRole()`, `signOutAdmin()` using Firebase Auth `onAuthStateChanged` and custom claim `admin: true`.

- [ ] **Step 5: Create shared types**

Create `admin-web/src/types/index.ts` with interfaces matching Firestore schema: `Business`, `Subscription`, `Payment`, `ActivityRecord`, `DashboardMetrics`, `SubscriptionFormData`.

- [ ] **Step 6: Run tests to verify pass**

Run: `cd admin-web && npm test`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
git add admin-web/src/firebase admin-web/src/types
git commit -m "feat: Firebase config, auth helpers, and shared types"
```

---

### Task 2: Design System & CSS Implementation

**Files:**
- Create: `admin-web/src/styles/design-tokens.css`
- Create: `admin-web/src/styles/global.css`
- Create: `admin-web/src/styles/components.css`
- Modify: `admin-web/index.html` (ensure font preconnect)
- Test: `admin-web/src/styles/design-tokens.test.ts` (optional visual regression)

**Interfaces:**
- Consumes: `DESIGN_SPEC.md` color tokens, typography, spacing
- Produces: CSS custom properties, utility classes, component styles

- [ ] **Step 1: Write design token CSS with exact values from DESIGN_SPEC.md**

Create `design-tokens.css` with `:root` variables for all colors, spacing scale, border radius, shadows, typography scale matching spec exactly.

- [ ] **Step 2: Implement global styles**

Create `global.css` with reset, font loading (Manrope, DM Sans), body background `#F6F8FC`, scrollbar styling.

- [ ] **Step 3: Implement component styles**

Create `components.css` with classes for: `.sidebar`, `.nav-item`, `.metric-card`, `.panel`, `.table-wrap`, `.button`, `.button-primary`, `.button-secondary`, `.form-field`, `.phone-input`, `.modal`, `.status-badge`, `.empty-state`, `.loading-skeleton`, responsive breakpoints.

- [ ] **Step 4: Import styles in main entry**

Modify `admin-web/src/main.tsx` to import all three CSS files.

- [ ] **Step 5: Verify visual match**

Run: `cd admin-web && npm run dev` — manually compare with `index.html` design preview.

- [ ] **Step 6: Commit**

```bash
git add admin-web/src/styles admin-web/src/main.tsx
git commit -m "feat: design system CSS matching Mark OS Admin spec"
```

---

### Task 3: Layout & Navigation Components

**Files:**
- Create: `admin-web/src/components/Layout.tsx`
- Create: `admin-web/src/components/Sidebar.tsx`
- Create: `admin-web/src/components/Topbar.tsx`
- Create: `admin-web/src/components/Breadcrumb.tsx`
- Create: `admin-web/src/hooks/useAdminAuth.ts`
- Create: `admin-web/src/pages/PageShell.tsx`
- Test: `admin-web/src/components/Sidebar.test.tsx`

**Interfaces:**
- Consumes: `useAdminAuth` hook, `AdminUser` type
- Produces: `Layout` component with sidebar + main area, `Sidebar` with 5 nav items, `Topbar` with breadcrumb + avatar

- [ ] **Step 1: Write failing test for Sidebar navigation**

```typescript
// admin-web/src/components/Sidebar.test.tsx
import { describe, expect, it } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { Sidebar } from './Sidebar';

describe('Sidebar', () => {
  it('renders 5 navigation items with correct labels', () => {
    render(<Sidebar activePage="dashboard" onNavigate={vi.fn()} />);
    expect(screen.getByText('Dashboard')).toBeInTheDocument();
    expect(screen.getByText('Businesses')).toBeInTheDocument();
    expect(screen.getByText('Subscriptions')).toBeInTheDocument();
    expect(screen.getByText('Payments')).toBeInTheDocument();
    expect(screen.getByText('Activity')).toBeInTheDocument();
  });

  it('highlights active page', () => {
    render(<Sidebar activePage="subscriptions" onNavigate={vi.fn()} />);
    expect(screen.getByText('Subscriptions').closest('.nav-item')).toHaveClass('active');
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/components/Sidebar.test.tsx`
Expected: FAIL

- [ ] **Step 3: Implement Sidebar component**

Create `Sidebar.tsx` with fixed positioning, dark navy background, brand mark, 5 nav buttons with icons (▦, ♙, ◈, ▤, ◷), active state styling, support card, admin mini avatar.

- [ ] **Step 4: Implement Topbar and Breadcrumb**

Create `Topbar.tsx` with breadcrumb (Mark OS / Page Title), notification icon, admin avatar. Create `Breadcrumb.tsx` for reusable breadcrumb.

- [ ] **Step 5: Implement Layout and PageShell**

Create `Layout.tsx` composing Sidebar + Main area. Create `PageShell.tsx` wrapper for page content with heading + actions.

- [ ] **Step 6: Implement useAdminAuth hook**

Create `useAdminAuth.ts` using `onAuthStateChanged`, checking custom claim `admin === true`, redirecting to login if not admin.

- [ ] **Step 7: Run tests to verify pass**

Run: `cd admin-web && npm test -- src/components/Sidebar.test.tsx`
Expected: PASS

- [ ] **Step 8: Commit**

```bash
git add admin-web/src/components admin-web/src/hooks admin-web/src/pages
git commit -m "feat: layout, sidebar, topbar, and admin auth hook"
```

---

### Task 4: Dashboard Page with Real Data

**Files:**
- Create: `admin-web/src/pages/Dashboard.tsx`
- Create: `admin-web/src/components/MetricCard.tsx`
- Create: `admin-web/src/components/BusinessGrowthChart.tsx`
- Create: `admin-web/src/components/SubscriptionMixChart.tsx`
- Create: `admin-web/src/components/RecentBusinessesTable.tsx`
- Create: `admin-web/src/components/UpcomingExpirations.tsx`
- Create: `admin-web/src/services/dashboardService.ts`
- Test: `admin-web/src/services/dashboardService.test.ts`, `admin-web/src/pages/Dashboard.test.tsx`

**Interfaces:**
- Consumes: `dashboardService.fetchDashboardData()`, `buildDashboardMetrics()` from `src/lib/metrics.ts`
- Produces: Dashboard page with 4 KPI cards, growth chart, subscription mix, recent businesses, upcoming expirations

- [ ] **Step 1: Write failing test for dashboard service**

```typescript
// admin-web/src/services/dashboardService.test.ts
import { describe, expect, it, vi } from 'vitest';
import { fetchDashboardData } from './dashboardService';

vi.mock('../firebase/config', () => ({ adminDb: { collection: vi.fn() } }));

describe('dashboardService', () => {
  it('fetches businesses, subscriptions, payments and builds metrics', async () => {
    // Mock Firestore queries
    const result = await fetchDashboardData();
    expect(result.registeredBusinesses).toBeTypeOf('number');
    expect(result.revenueMinor).toBeTypeOf('number');
    expect(result.distribution).toBeInstanceOf(Array);
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/services/dashboardService.test.ts`
Expected: FAIL

- [ ] **Step 3: Implement dashboard service**

Create `dashboardService.ts` with `fetchDashboardData()` that:
- Queries `businesses` collection (all)
- Queries `subscriptions` collection (all)
- Queries `payments` collection (all)
- Calls `buildDashboardMetrics()` with `nowMs: Date.now()`, `timeZone: 'Asia/Kolkata'`
- Returns `DashboardMetrics`

- [ ] **Step 4: Implement MetricCard, charts, and table components**

Create `MetricCard.tsx` with icon, value, footnote, trend/mini-tag. Create `BusinessGrowthChart.tsx` using simple SVG line chart (7-day). Create `SubscriptionMixChart.tsx` using SVG donut chart. Create `RecentBusinessesTable.tsx` with 5-row limit. Create `UpcomingExpirations.tsx` with 5-row limit.

- [ ] **Step 5: Implement Dashboard page**

Create `Dashboard.tsx` using `PageShell`, fetching data with `useEffect`, showing loading skeletons, error state, empty states.

- [ ] **Step 6: Run tests to verify pass**

Run: `cd admin-web && npm test -- src/services/dashboardService.test.ts src/pages/Dashboard.test.tsx`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
git add admin-web/src/pages/Dashboard.tsx admin-web/src/components/*Chart* admin-web/src/components/*Table* admin-web/src/services/dashboardService.ts
git commit -m "feat: dashboard page with real Firebase data and charts"
```

---

### Task 5: Businesses Page with Search, Filters, Pagination

**Files:**
- Create: `admin-web/src/pages/Businesses.tsx`
- Create: `admin-web/src/components/BusinessTable.tsx`
- Create: `admin-web/src/components/BusinessFilters.tsx`
- Create: `admin-web/src/components/BusinessSummaryStrip.tsx`
- Create: `admin-web/src/services/businessService.ts`
- Test: `admin-web/src/services/businessService.test.ts`, `admin-web/src/pages/Businesses.test.tsx`

**Interfaces:**
- Consumes: `businessService.fetchBusinesses(filters, page, pageSize)`, `businessService.fetchBusinessSummary()`
- Produces: Businesses page with summary strip, search, plan/status filters, paginated table

- [ ] **Step 1: Write failing test for business service**

```typescript
// admin-web/src/services/businessService.test.ts
import { describe, expect, it, vi } from 'vitest';
import { fetchBusinesses, fetchBusinessSummary } from './businessService';

vi.mock('../firebase/config', () => ({ adminDb: { collection: vi.fn() } }));

describe('businessService', () => {
  it('fetches paginated businesses with search and filters', async () => {
    const result = await fetchBusinesses({ search: '', plan: 'ALL', status: 'ALL' }, 1, 20);
    expect(result.businesses).toBeInstanceOf(Array);
    expect(result.totalCount).toBeTypeOf('number');
  });

  it('fetches summary counts', async () => {
    const summary = await fetchBusinessSummary();
    expect(summary.total).toBeTypeOf('number');
    expect(summary.active).toBeTypeOf('number');
    expect(summary.freePlan).toBeTypeOf('number');
    expect(summary.paidPlans).toBeTypeOf('number');
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/services/businessService.test.ts`
Expected: FAIL

- [ ] **Step 3: Implement business service**

Create `businessService.ts` with:
- `fetchBusinesses(filters, page, pageSize)` — Firestore query with where clauses for planTier, status, and search across business name, owner name, phone
- `fetchBusinessSummary()` — aggregation counts

- [ ] **Step 4: Implement BusinessTable, BusinessFilters, BusinessSummaryStrip**

Create table with columns: Business, Owner/Phone, Plan, Registered, Status, Subscription, Actions. Create filters with dropdown for plan (All, FREE, PRO, ENTERPRISE) and status (All, ACTIVE, SUSPENDED, ARCHIVED). Create summary strip with 4 counts.

- [ ] **Step 5: Implement Businesses page**

Create `Businesses.tsx` with state for filters, pagination, search debounce; loading/error/empty states.

- [ ] **Step 6: Run tests to verify pass**

Run: `cd admin-web && npm test -- src/services/businessService.test.ts src/pages/Businesses.test.tsx`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
git add admin-web/src/pages/Businesses.tsx admin-web/src/components/Business* admin-web/src/services/businessService.ts
git commit -m "feat: businesses page with search, filters, pagination"
```

---

### Task 6: Subscriptions Page with Add Subscription Modal

**Files:**
- Create: `admin-web/src/pages/Subscriptions.tsx`
- Create: `admin-web/src/components/SubscriptionTable.tsx`
- Create: `admin-web/src/components/SubscriptionFilters.tsx`
- Create: `admin-web/src/components/SubscriptionSummaryCards.tsx`
- Create: `admin-web/src/components/AddSubscriptionModal.tsx`
- Create: `admin-web/src/services/subscriptionService.ts`
- Create: `admin-web/src/hooks/useSubscriptions.ts`
- Test: `admin-web/src/services/subscriptionService.test.ts`, `admin-web/src/components/AddSubscriptionModal.test.tsx`

**Interfaces:**
- Consumes: `subscriptionService.fetchSubscriptions()`, `subscriptionService.createSubscription(data)`, `subscriptionService.fetchSummary()`
- Produces: Subscriptions page with 4 summary cards, tab filters, search, paginated table, Add Subscription modal

- [ ] **Step 1: Write failing test for subscription service and modal**

```typescript
// admin-web/src/services/subscriptionService.test.ts
import { describe, expect, it, vi } from 'vitest';
import { fetchSubscriptions, createSubscription, fetchSubscriptionSummary } from './subscriptionService';

vi.mock('../firebase/config', () => ({ adminDb: { collection: vi.fn() } }));

describe('subscriptionService', () => {
  it('fetches subscriptions with tab filter', async () => {
    const result = await fetchSubscriptions({ status: 'ALL' }, 1, 20);
    expect(result.subscriptions).toBeInstanceOf(Array);
    expect(result.totalCount).toBeTypeOf('number');
  });

  it('creates subscription via callable function', async () => {
    const id = await createSubscription({ phoneE164: '+919876543210', planTier: 'PRO', durationDays: 30, startDate: Date.now() });
    expect(id).toBeTypeOf('string');
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/services/subscriptionService.test.ts`
Expected: FAIL

- [ ] **Step 3: Implement subscription service (client)**

Create `subscriptionService.ts` with:
- `fetchSubscriptions(filters, page, pageSize)` — queries `subscriptions` collection
- `fetchSubscriptionSummary()` — counts for Active, Trial, Expiring in 7d, Pending Claim
- `createSubscription(data)` — calls HTTPS callable Cloud Function `createSubscription`

- [ ] **Step 4: Implement AddSubscriptionModal**

Create `AddSubscriptionModal.tsx` with form fields:
- Phone input (+91 prefix, 10 digits)
- Plan select (PRO, ENTERPRISE, TRIAL)
- Duration select (1, 3, 6, 12 months, Custom)
- Start date (date picker)
- Amount charged / received (optional)
- Payment method select
- Internal note (textarea)
- Validation: phone required, plan required, duration required
- Submit calls `createSubscription`, shows toast on success/error

- [ ] **Step 5: Implement SubscriptionSummaryCards, SubscriptionFilters, SubscriptionTable**

Create 4 compact metric cards. Create tab filters (All, Active, Trial, Pending claim, Expired, Suspended). Create table with columns: Mobile Number, Business, Plan, Status, Start Date, Expiry Date, Actions.

- [ ] **Step 6: Implement Subscriptions page**

Create `Subscriptions.tsx` with state for tabs, search, pagination; opens modal on "Add subscription" button.

- [ ] **Step 7: Run tests to verify pass**

Run: `cd admin-web && npm test -- src/services/subscriptionService.test.ts src/components/AddSubscriptionModal.test.tsx`
Expected: PASS

- [ ] **Step 8: Commit**

```bash
git add admin-web/src/pages/Subscriptions.tsx admin-web/src/components/Subscription* admin-web/src/services/subscriptionService.ts admin-web/src/hooks/useSubscriptions.ts
git commit -m "feat: subscriptions page with add subscription modal"
```

---

### Task 7: Cloud Functions for Subscription Management

**Files:**
- Create: `functions/src/index.ts`
- Create: `functions/src/subscriptions.ts`
- Create: `functions/src/payments.ts`
- Create: `functions/src/activity.ts`
- Create: `functions/src/utils/phone.ts`
- Create: `functions/src/utils/auth.ts`
- Create: `functions/package.json`
- Create: `functions/tsconfig.json`
- Test: `functions/test/subscriptions.test.ts`

**Interfaces:**
- Consumes: Firebase Admin SDK, Firestore, Auth
- Produces: HTTPS callable functions: `createSubscription`, `recordPayment`, `claimSubscription` (triggered on phone verify), `getAdminDashboardData`

- [ ] **Step 1: Set up functions project structure**

Create `functions/package.json` with `firebase-functions`, `firebase-admin`, `typescript`, `vitest`. Create `tsconfig.json` targeting Node 20.

- [ ] **Step 2: Write failing test for createSubscription function**

```typescript
// functions/test/subscriptions.test.ts
import { describe, expect, it, vi } from 'vitest';
import { createSubscription } from '../src/subscriptions';

describe('createSubscription', () => {
  it('rejects non-admin callers', async () => {
    const context = { auth: { token: { admin: false } } };
    await expect(createSubscription({ phoneE164: '+919876543210', planTier: 'PRO', durationDays: 30, startDate: Date.now() }, context))
      .rejects.toThrow('admin');
  });

  it('normalizes phone to E.164 and creates PENDING_CLAIM subscription', async () => {
    const context = { auth: { token: { admin: true, uid: 'admin1' } } };
    const result = await createSubscription({ phone: '9876543210', planTier: 'PRO', durationDays: 30, startDate: Date.now() }, context);
    expect(result.subscriptionId).toBeDefined();
    expect(result.status).toBe('PENDING_CLAIM');
  });
});
```

- [ ] **Step 3: Run test to verify it fails**

Run: `cd functions && npm test -- test/subscriptions.test.ts`
Expected: FAIL

- [ ] **Step 4: Implement phone normalization utility**

Create `functions/src/utils/phone.ts` with `normalizeToE164(input: string): string` matching client logic but authoritative.

- [ ] **Step 5: Implement admin auth utility**

Create `functions/src/utils/auth.ts` with `requireAdmin(context)` throwing if `context.auth?.token?.admin !== true`.

- [ ] **Step 6: Implement createSubscription function**

Create `functions/src/subscriptions.ts` with `createSubscription` callable:
- Verify admin
- Normalize phone to E.164
- Check if subscription already exists for phone (active/trial/pending)
- Create document in `subscriptions` collection with:
  - `phoneE164`, `phoneHash` (SHA-256 for privacy), `planTier`, `status: 'PENDING_CLAIM'`
  - `startsAtMs`, `expiresAtMs` (startDate + durationDays)
  - `amountChargedMinor`, `amountReceivedMinor`, `paymentMethod`, `internalNote`
  - `createdByAdminUid`, `createdAt`, `updatedAt`
- Return `{ subscriptionId, status: 'PENDING_CLAIM' }`

- [ ] **Step 7: Implement claimSubscription function (triggered on phone verification)**

Create `claimSubscription(phoneE164, uid)` callable (or Auth trigger):
- Find `PENDING_CLAIM` or `PENDING_BUSINESS` subscription for phoneHash
- Link to user's business (if user has business membership)
- Update status to `TRIAL` or `ACTIVE` based on planTier
- Update business `planTier` if needed

- [ ] **Step 8: Run tests to verify pass**

Run: `cd functions && npm test`
Expected: PASS

- [ ] **Step 9: Commit**

```bash
git add functions
git commit -m "feat: Cloud Functions for subscription creation and claiming"
```

---

### Task 8: Payments Page with Recording

**Files:**
- Create: `admin-web/src/pages/Payments.tsx`
- Create: `admin-web/src/components/PaymentTable.tsx`
- Create: `admin-web/src/components/PaymentFilters.tsx`
- Create: `admin-web/src/components/PaymentSummaryCards.tsx`
- Create: `admin-web/src/components/RecordPaymentModal.tsx`
- Create: `admin-web/src/services/paymentService.ts`
- Test: `admin-web/src/services/paymentService.test.ts`, `admin-web/src/pages/Payments.test.tsx`

**Interfaces:**
- Consumes: `paymentService.fetchPayments()`, `paymentService.recordPayment(data)`, `paymentService.fetchSummary()`
- Produces: Payments page with 4 summary cards, search, date range/method filters, paginated table, Record Payment modal

- [ ] **Step 1: Write failing test for payment service**

```typescript
// admin-web/src/services/paymentService.test.ts
import { describe, expect, it, vi } from 'vitest';
import { fetchPayments, recordPayment, fetchPaymentSummary } from './paymentService';

vi.mock('../firebase/config', () => ({ adminDb: { collection: vi.fn() } }));

describe('paymentService', () => {
  it('fetches payments with filters', async () => {
    const result = await fetchPayments({ search: '', dateRange: 'ALL', method: 'ALL' }, 1, 20);
    expect(result.payments).toBeInstanceOf(Array);
    expect(result.totalCount).toBeTypeOf('number');
  });

  it('records payment via callable function', async () => {
    const id = await recordPayment({ subscriptionId: 'sub1', amountReceivedMinor: 50000, method: 'UPI', reference: 'ref1' });
    expect(id).toBeTypeOf('string');
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/services/paymentService.test.ts`
Expected: FAIL

- [ ] **Step 3: Implement payment service (client)**

Create `paymentService.ts` with:
- `fetchPayments(filters, page, pageSize)` — queries `payments` collection
- `fetchPaymentSummary()` — counts for collected this month/week, outstanding, total records
- `recordPayment(data)` — calls HTTPS callable `recordPayment`

- [ ] **Step 4: Implement RecordPaymentModal**

Create modal with: Subscription select (searchable), Amount received, Payment method, Date, Reference, Notes. Only confirmed payments count toward revenue.

- [ ] **Step 5: Implement PaymentSummaryCards, PaymentFilters, PaymentTable**

Create 4 metric cards. Create filters for date range and payment method. Create table with columns: Payment ID, Customer/Phone, Subscription, Amount Received, Method, Date, Recorded By.

- [ ] **Step 6: Implement Payments page**

Create `Payments.tsx` with state, loading/error/empty states, revenue policy notice.

- [ ] **Step 7: Implement recordPayment Cloud Function**

Add to `functions/src/payments.ts`:
- Verify admin
- Validate subscription exists
- Create payment document with `confirmed: true`
- Update subscription `amountReceivedMinor`
- Log activity

- [ ] **Step 8: Run tests to verify pass**

Run: `cd admin-web && npm test -- src/services/paymentService.test.ts src/pages/Payments.test.tsx`
Expected: PASS

- [ ] **Step 9: Commit**

```bash
git add admin-web/src/pages/Payments.tsx admin-web/src/components/Payment* admin-web/src/services/paymentService.ts functions/src/payments.ts
git commit -m "feat: payments page with recording and Cloud Function"
```

---

### Task 9: Activity Page with Admin Audit Log

**Files:**
- Create: `admin-web/src/pages/Activity.tsx`
- Create: `admin-web/src/components/ActivityTable.tsx`
- Create: `admin-web/src/components/ActivityFilters.tsx`
- Create: `admin-web/src/services/activityService.ts`
- Test: `admin-web/src/services/activityService.test.ts`, `admin-web/src/pages/Activity.test.tsx`

**Interfaces:**
- Consumes: `activityService.fetchActivity(filters, page, pageSize)`
- Produces: Activity page with search, action/admin filters, paginated table

- [ ] **Step 1: Write failing test for activity service**

```typescript
// admin-web/src/services/activityService.test.ts
import { describe, expect, it, vi } from 'vitest';
import { fetchActivity } from './activityService';

vi.mock('../firebase/config', () => ({ adminDb: { collection: vi.fn() } }));

describe('activityService', () => {
  it('fetches activity records with filters', async () => {
    const result = await fetchActivity({ search: '', action: 'ALL', admin: 'ALL' }, 1, 20);
    expect(result.activities).toBeInstanceOf(Array);
    expect(result.totalCount).toBeTypeOf('number');
  });
});
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd admin-web && npm test -- src/services/activityService.test.ts`
Expected: FAIL

- [ ] **Step 3: Implement activity service**

Create `activityService.ts` querying `activity` collection (written by Cloud Functions only).

- [ ] **Step 4: Implement ActivityTable, ActivityFilters**

Create table with columns: Action, Target, Administrator, Date & Time, Details. Create filters for action type and administrator.

- [ ] **Step 5: Implement Activity page**

Create `Activity.tsx` with notice that activity is recorded by backend functions.

- [ ] **Step 6: Implement activity logging in Cloud Functions**

Add `logActivity(action, target, adminUid, details)` helper in `functions/src/activity.ts` called from all admin functions.

- [ ] **Step 7: Run tests to verify pass**

Run: `cd admin-web && npm test -- src/services/activityService.test.ts src/pages/Activity.test.tsx`
Expected: PASS

- [ ] **Step 8: Commit**

```bash
git add admin-web/src/pages/Activity.tsx admin-web/src/components/Activity* admin-web/src/services/activityService.ts functions/src/activity.ts
git commit -m "feat: activity page with admin audit log"
```

---

### Task 10: Firestore Rules Updates for New Collections

**Files:**
- Modify: `darkzhop_extracted/firestore.rules`
- Test: `darkzhop_extracted/firestore.test.js` (add tests for new collections)

**Interfaces:**
- Consumes: Existing rules patterns
- Produces: Rules for `subscriptions`, `payments`, `activity` collections

- [ ] **Step 1: Add subscription collection rules**

Add match `/subscriptions/{subscriptionId}`:
- Admin read/write (custom claim `admin == true`)
- User read own subscription (match by verified phone in auth token)
- No client create/update/delete

- [ ] **Step 2: Add payment collection rules**

Add match `/payments/{paymentId}`:
- Admin read/write only
- No client access

- [ ] **Step 3: Add activity collection rules**

Add match `/activity/{activityId}`:
- Admin read only
- No client write (backend only)

- [ ] **Step 4: Add Firestore tests**

Extend `firestore.test.js` with tests for new collections.

- [ ] **Step 5: Run tests**

Run: `cd darkzhop_extracted && npm test` (or Firebase emulator test suite)
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add darkzhop_extracted/firestore.rules darkzhop_extracted/firestore.test.js
git commit -m "feat: Firestore rules for subscriptions, payments, activity collections"
```

---

### Task 11: Routing & App Assembly

**Files:**
- Create: `admin-web/src/App.tsx`
- Create: `admin-web/src/main.tsx` (modify existing)
- Create: `admin-web/src/routes.tsx`
- Test: `admin-web/src/App.test.tsx`

**Interfaces:**
- Consumes: All page components, `useAdminAuth`, `Layout`
- Produces: Complete routed application

- [ ] **Step 1: Implement routing with React Router v7**

Create `routes.tsx` with routes: `/` (Dashboard), `/businesses`, `/subscriptions`, `/payments`, `/activity`. Protect all with `requireAdmin`.

- [ ] **Step 2: Implement App.tsx**

Compose `BrowserRouter`, `Routes`, `Layout` wrapper.

- [ ] **Step 3: Update main.tsx**

Render `<App />` with React 19 `createRoot`.

- [ ] **Step 4: Test full app**

Run: `cd admin-web && npm run dev` — verify all pages load, navigation works, data fetches.

- [ ] **Step 5: Commit**

```bash
git add admin-web/src/App.tsx admin-web/src/routes.tsx admin-web/src/main.tsx
git commit -m "feat: app routing and assembly"
```

---

### Task 12: Build, Deploy & Documentation

**Files:**
- Create: `ADMIN_PANEL_SETUP.md`
- Modify: `admin-web/package.json` (verify build script)
- Create: `functions/.env.example`
- Create: `admin-web/.env.example`

**Interfaces:**
- Consumes: All implementation
- Produces: Production build, deployment guide, environment templates

- [ ] **Step 1: Build admin web**

Run: `cd admin-web && npm run build`
Expected: Successful build in `dist/`

- [ ] **Step 2: Build functions**

Run: `cd functions && npm run build`
Expected: Successful build in `lib/`

- [ ] **Step 3: Create ADMIN_PANEL_SETUP.md**

Document:
- Project setup (Firebase project, enable Auth, Firestore, Functions)
- Firebase configuration (API keys, project ID)
- Admin authentication (custom claim `admin: true` via Firebase Console or Admin SDK)
- First administrator creation (script or Console)
- Website deployment (Firebase Hosting or Vercel)
- Subscription management workflow
- Mobile subscription claiming (phone verification flow)
- Testing and troubleshooting

- [ ] **Step 4: Create .env.example files**

Document required environment variables for both admin-web and functions.

- [ ] **Step 5: Verify Android app still works**

Run Android app tests: `cd darkzhop_extracted && ./gradlew test`
Expected: All tests pass

- [ ] **Step 6: Commit**

```bash
git add ADMIN_PANEL_SETUP.md admin-web/.env.example functions/.env.example
git commit -m "docs: admin panel setup guide and environment templates"
```

---

### Task 13: End-to-End Testing & Verification

**Files:**
- Create: `admin-web/e2e/admin-panel.test.ts` (Playwright or Cypress)
- Test: All manual verification steps

**Interfaces:**
- Consumes: Deployed admin panel, Firebase project
- Produces: Verified working implementation

- [ ] **Step 1: Test admin authentication**

Verify non-admin users redirected, admin users access all pages.

- [ ] **Step 2: Test Dashboard with real data**

Create test businesses/subscriptions/payments in Firestore; verify metrics match.

- [ ] **Step 3: Test subscription creation workflow**

- Admin creates subscription for phone +919876543210, PRO, 30 days
- Verify `PENDING_CLAIM` subscription appears in table
- Verify subscription in Firestore with correct phoneHash
- User verifies same phone in Android app
- Verify subscription status changes to ACTIVE
- Verify business `planTier` updates to PRO

- [ ] **Step 4: Test payment recording**

- Admin records payment for subscription
- Verify payment appears in Payments page
- Verify revenue updates in Dashboard
- Verify outstanding balance calculates correctly

- [ ] **Step 5: Test activity logging**

- Verify activity records appear for subscription creation, payment recording

- [ ] **Step 6: Test responsive design**

Verify desktop, tablet, mobile layouts match design spec.

- [ ] **Step 7: Commit**

```bash
git commit -m "test: end-to-end verification complete"
```