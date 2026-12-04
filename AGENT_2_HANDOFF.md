# Agent 2 Handoff - Frontend UI Implementation

**Status:** Agent 1 backend deployed successfully ✅  
**Backend URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`  
**Your Task:** Build the React admin panel UI

---

## Backend Status

### Deployed Function
- **URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`
- **Region:** asia-south1
- **Project:** pos-development-7fa10
- **Status:** ✅ Live and responding
- **Health Check:** `{"status":"ok","timestamp":"2026-12-04T07:04:58.426Z"}`

### Available Endpoints (23 total)

#### Public
- `GET /health` - Health check (no auth)

#### Admin Profile
- `GET /me` - Current admin profile (requires auth)

#### Businesses (7 endpoints)
- `GET /businesses` - List all businesses
- `POST /businesses` - Create new business
- `GET /businesses/:id` - Get business details
- `PATCH /businesses/:id` - Update business
- `POST /businesses/:id/suspend` - Suspend business
- `POST /businesses/:id/resume` - Resume business
- `POST /businesses/:id/transfer` - Transfer ownership

#### Accounts (4 endpoints)
- `GET /businesses/:id/account` - Get POS account
- `POST /businesses/:id/account` - Create POS account with Firebase Auth
- `PATCH /businesses/:id/account` - Update account
- `POST /businesses/:id/account/disable` - Disable account

#### Subscriptions (6 endpoints)
- `GET /subscriptions` - List subscriptions
- `GET /subscriptions/:id` - Get subscription
- `POST /subscriptions` - Assign new subscription
- `POST /subscriptions/:id/suspend` - Suspend subscription
- `POST /subscriptions/:id/resume` - Resume subscription
- `POST /subscriptions/:id/renew` - Manual renewal

#### Phone Search (1 endpoint)
- `GET /subscriptions/search/phone?phoneE164=+918072167070` - Search by phone

#### Payments (3 endpoints)
- `GET /payments` - List payments
- `POST /payments` - Record payment
- `POST /payments/:id/reverse` - Reverse payment

#### Audit & Export (2 endpoints)
- `GET /audit` - Query audit logs
- `GET /export` - Export all data as JSON

---

## Your Work Scope - Agent 2

### Working Directory
`c:\Users\user\Desktop\source\admin-web\`

**DO NOT:**
- Modify `functions/` directory (Agent 1's work)
- Change backend code
- Redeploy Cloud Functions
- Touch Firebase security rules (unless UI requires new read permissions)

**DO:**
- Build React UI components in `admin-web/src/`
- Connect to the deployed backend API
- Use Firebase Auth for login
- Create pages for all 8 features below

---

## Features to Implement (Priority Order)

### 1. Authentication & Login ⭐ CRITICAL
**Location:** `admin-web/src/pages/Login.tsx` (may already exist, update if needed)

**Requirements:**
- Firebase Auth email/password login
- Check for `admin: true` custom claim
- Store Firebase ID token
- Redirect to dashboard after login
- Show error if user is not an admin

**API Integration:**
- Use Firebase SDK for authentication
- Call `GET /me` to verify admin status and load profile

### 2. Dashboard Overview
**Location:** `admin-web/src/pages/Dashboard.tsx`

**Requirements:**
- Summary cards: Total businesses, Active subscriptions, Recent payments
- Recent activity list (last 10 audit logs)
- Quick actions: Create business, Assign subscription, Record payment

**API Integration:**
- `GET /businesses?limit=1` - Count total businesses
- `GET /subscriptions?status=ACTIVE&limit=1` - Count active subscriptions
- `GET /payments?limit=10` - Recent payments
- `GET /audit?limit=10` - Recent audit logs

### 3. Business Management ⭐ CRITICAL
**Location:** `admin-web/src/pages/Businesses.tsx`

**Requirements:**
- **List View:**
  - Table with columns: Name, Owner Email, Status, Created At, Actions
  - Pagination support (50 per page)
  - Filter by status: ALL, ACTIVE, SUSPENDED, ARCHIVED
  - Search by name (client-side filter for now)

- **Create Business Modal:**
  - Fields: Business Name, Owner Email
  - Validation: Name 1-100 chars, valid email
  - Call `POST /businesses`

- **Edit Business Modal:**
  - Fields: Business Name, Owner Email
  - Call `PATCH /businesses/:id`

- **Business Details Page:**
  - Show business info
  - Show linked POS account (if exists)
  - Show active subscription (if exists)
  - Actions: Suspend, Resume, Transfer Ownership

**API Integration:**
- `GET /businesses` - List businesses
- `POST /businesses` - Create business
- `GET /businesses/:id` - Get business details
- `PATCH /businesses/:id` - Update business
- `POST /businesses/:id/suspend` - Suspend business
- `POST /businesses/:id/resume` - Resume business
- `POST /businesses/:id/transfer` - Transfer ownership

### 4. Account Management ⭐ CRITICAL
**Location:** `admin-web/src/pages/Accounts.tsx` or within Business Details page

**Requirements:**
- **Create POS Account (from Business Details):**
  - Button: "Create POS Account"
  - Fields: Email, Password (min 6 chars)
  - Call `POST /businesses/:id/account`
  - Show Firebase UID after creation

- **View Account Details:**
  - Email, Firebase UID, Status, Created At
  - Action: Disable Account

- **Update Account Email:**
  - Modal with new email field
  - Call `PATCH /businesses/:id/account`

**API Integration:**
- `GET /businesses/:id/account` - Get account
- `POST /businesses/:id/account` - Create account
- `PATCH /businesses/:id/account` - Update account
- `POST /businesses/:id/account/disable` - Disable account

### 5. Subscription Management ⭐ CRITICAL
**Location:** `admin-web/src/pages/Subscriptions.tsx`

**Requirements:**
- **List View:**
  - Table with columns: Business Name, Plan, Status, Start Date, End Date, Actions
  - Pagination support (50 per page)
  - Filter by status: ALL, ACTIVE, SUSPENDED, EXPIRED, CANCELLED
  - Computed status badges: ACTIVE (green), EXPIRED (red), SUSPENDED (yellow)

- **Assign Subscription Modal:**
  - Business selector (dropdown or search)
  - Plan selector: MONTHLY, QUARTERLY, YEARLY
  - Start date picker
  - Duration in days (default: 30 for MONTHLY, 90 for QUARTERLY, 365 for YEARLY)
  - Call `POST /subscriptions`

- **Subscription Actions:**
  - Suspend: `POST /subscriptions/:id/suspend`
  - Resume: `POST /subscriptions/:id/resume`
  - Renew: Modal with new duration → `POST /subscriptions/:id/renew`

**API Integration:**
- `GET /subscriptions` - List subscriptions
- `GET /subscriptions/:id` - Get subscription
- `POST /subscriptions` - Assign subscription
- `POST /subscriptions/:id/suspend` - Suspend subscription
- `POST /subscriptions/:id/resume` - Resume subscription
- `POST /subscriptions/:id/renew` - Manual renewal

### 6. Phone Search
**Location:** `admin-web/src/pages/PhoneSearch.tsx`

**Requirements:**
- Input field: Phone number in E.164 format (`+918072167070`)
- Validation: Must start with `+` and contain 10-15 digits
- Search button
- Results: Show matching subscription(s) with business details
- Note: "Phone numbers are hashed server-side for privacy"

**API Integration:**
- `GET /subscriptions/search/phone?phoneE164=+918072167070` - Search by phone

### 7. Payment Recording
**Location:** `admin-web/src/pages/Payments.tsx`

**Requirements:**
- **List View:**
  - Table with columns: Business Name, Amount, Currency, Method, Status, Date, Actions
  - Pagination support (50 per page)
  - Filter by status: ALL, PENDING, COMPLETED, FAILED, REVERSED

- **Record Payment Modal:**
  - Business selector (dropdown or search)
  - Amount (number input, min 0.01)
  - Currency (default: INR)
  - Payment method: CASH, UPI, CARD, BANK_TRANSFER, OTHER
  - Reference ID (optional)
  - Notes (optional)
  - Call `POST /payments`

- **Reverse Payment:**
  - Button on COMPLETED payments
  - Confirmation dialog: "Are you sure? This cannot be undone."
  - Reason field (required)
  - Call `POST /payments/:id/reverse`

**API Integration:**
- `GET /payments` - List payments
- `POST /payments` - Record payment
- `POST /payments/:id/reverse` - Reverse payment

### 8. Audit Log Viewer
**Location:** `admin-web/src/pages/AuditLogs.tsx`

**Requirements:**
- **List View:**
  - Table with columns: Timestamp, Admin Email, Action, Resource Type, Resource ID
  - Pagination support (50 per page)
  - Filters:
    - Action (dropdown): ALL, biz.create, biz.update, biz.suspend, etc.
    - Actor (admin email input)
    - Resource Type (dropdown): ALL, business, account, subscription, payment
    - Resource ID (input)

- **Log Details Modal:**
  - Full log entry with before/after JSON diff (if available)
  - Metadata display

**API Integration:**
- `GET /audit?action=&actor=&resourceType=&resourceId=&limit=50&cursor=` - Query audit logs

---

## Technical Requirements

### Authentication
- Use Firebase Auth SDK (`firebase/auth`)
- Get ID token: `await user.getIdToken()`
- Include in all API requests: `Authorization: Bearer <token>`

### API Client
Create a shared API client module: `admin-web/src/lib/api-client.ts`

```typescript
import { getAuth } from 'firebase/auth';

const API_BASE_URL = 'https://asia-south1-pos-development-7fa10.cloudfunctions.net/api';

async function getAuthToken(): Promise<string> {
  const auth = getAuth();
  const user = auth.currentUser;
  if (!user) throw new Error('Not authenticated');
  return await user.getIdToken();
}

export async function apiGet<T>(endpoint: string): Promise<T> {
  const token = await getAuthToken();
  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    method: 'GET',
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
  });
  
  if (!response.ok) {
    const error = await response.json();
    throw new Error(error.error || 'API request failed');
  }
  
  const data = await response.json();
  return data.data || data;
}

export async function apiPost<T>(endpoint: string, body: any): Promise<T> {
  const token = await getAuthToken();
  const response = await fetch(`${API_BASE_URL}${endpoint}`, {
    method: 'POST',
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(body),
  });
  
  if (!response.ok) {
    const error = await response.json();
    throw new Error(error.error || 'API request failed');
  }
  
  const data = await response.json();
  return data.data || data;
}

// Add apiPatch, apiDelete as needed
```

### Error Handling
- Show user-friendly error messages
- Handle 401 (redirect to login)
- Handle 403 (show "Permission denied")
- Handle 404 (show "Not found")
- Handle 500 (show "Server error")

### UI Framework
- **Existing setup:** React + Vite + Tailwind CSS (already in `admin-web/`)
- **Use existing components** from `admin-web/src/components/` if available
- **Create new components** as needed
- **Follow existing styling patterns**

### TypeScript Types
Create shared types: `admin-web/src/types/api.ts`

```typescript
export interface Business {
  id: string;
  name: string;
  ownerEmail: string;
  ownerUid?: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'ARCHIVED';
  accountId?: string;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface Account {
  id: string;
  businessId: string;
  email: string;
  firebaseUid: string;
  status: 'ACTIVE' | 'DISABLED';
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface Subscription {
  id: string;
  businessId: string;
  plan: 'MONTHLY' | 'QUARTERLY' | 'YEARLY';
  status: 'ACTIVE' | 'SUSPENDED' | 'EXPIRED' | 'CANCELLED';
  startDate: string;
  endDate: string;
  phoneE164Hash?: string;
  createdAt: string;
  updatedAt: string;
  createdBy: string;
}

export interface Payment {
  id: string;
  businessId: string;
  amount: number;
  currency: string;
  method: 'CASH' | 'UPI' | 'CARD' | 'BANK_TRANSFER' | 'OTHER';
  status: 'PENDING' | 'COMPLETED' | 'FAILED' | 'REVERSED';
  referenceId?: string;
  notes?: string;
  reversedAt?: string;
  reversedBy?: string;
  reversalReason?: string;
  createdAt: string;
  createdBy: string;
}

export interface AuditLog {
  id: string;
  timestamp: string;
  adminUid: string;
  adminEmail: string;
  action: string;
  resourceType: 'business' | 'account' | 'subscription' | 'payment';
  resourceId: string;
  before?: any;
  after?: any;
  metadata?: Record<string, any>;
}
```

### Navigation
Update `admin-web/src/App.tsx` with routes:
- `/login` - Login page
- `/` or `/dashboard` - Dashboard
- `/businesses` - Business list
- `/businesses/:id` - Business details
- `/subscriptions` - Subscription list
- `/payments` - Payment list
- `/phone-search` - Phone search
- `/audit-logs` - Audit log viewer

### Responsive Design
- Mobile-friendly layouts
- Responsive tables (consider horizontal scroll or card view on mobile)
- Touch-friendly buttons and forms

---

## Testing Checklist

After implementing each feature:

1. ✅ **Authentication:**
   - Can log in with admin user
   - Redirects to dashboard after login
   - Shows error for non-admin users
   - ID token is included in API requests

2. ✅ **Business Management:**
   - Can list businesses
   - Can create a new business
   - Can update business details
   - Can suspend/resume business
   - Can transfer ownership

3. ✅ **Account Management:**
   - Can create POS account for a business
   - Can view account details
   - Can update account email
   - Can disable account

4. ✅ **Subscription Management:**
   - Can list subscriptions
   - Can assign subscription to business
   - Can suspend/resume subscription
   - Can renew subscription
   - Status computed correctly (ACTIVE, EXPIRED)

5. ✅ **Phone Search:**
   - Can search by E.164 phone number
   - Shows matching subscription
   - Shows helpful error if not found

6. ✅ **Payment Recording:**
   - Can list payments
   - Can record new payment
   - Can reverse payment (with confirmation)

7. ✅ **Audit Logs:**
   - Can view audit logs
   - Can filter by action, actor, resource type
   - Can see before/after changes

---

## Firebase Auth Setup Note

**IMPORTANT:** The admin user must exist in Firebase Auth with a custom claim:

```json
{
  "admin": true
}
```

If the admin user doesn't exist yet, create it via Firebase Console:
1. Go to Firebase Console → Authentication → Users
2. Add user: `aidhuntinformatics@gmail.com` (or your admin email)
3. Set custom claim via Firebase CLI or Admin SDK:
   ```javascript
   admin.auth().setCustomUserClaims(uid, { admin: true });
   ```

Also create the Firestore admin document:
```javascript
// In Firestore: admins/{uid}
{
  email: "aidhuntinformatics@gmail.com",
  displayName: "Super Admin",
  status: "ACTIVE",
  capabilities: ["*"], // Wildcard = all permissions
  createdAt: "2025-01-26T...",
}
```

---

## Existing Code

You may find existing components in `admin-web/src/`:
- `AuthProvider.tsx` - Firebase Auth context (already exists, may need updates)
- `useAdminData.ts` - Data fetching hooks (already exists, may need updates)
- Existing components - Reuse where possible

**Check existing code first before creating new files.**

---

## Completion Criteria

Agent 2 is complete when:

1. ✅ All 8 features implemented
2. ✅ All features connect to deployed backend successfully
3. ✅ Authentication works (login + ID token in requests)
4. ✅ All CRUD operations work (create, read, update, delete/suspend)
5. ✅ Error handling implemented (401, 403, 404, 500)
6. ✅ Responsive UI on desktop and mobile
7. ✅ TypeScript compiles with 0 errors
8. ✅ Manual testing completed for each feature

---

## Documentation to Create

After completion, create:
1. `AGENT_2_COMPLETE.md` - Summary of what was built
2. `FRONTEND_API_USAGE.md` - How the frontend uses each backend endpoint
3. `ADMIN_USER_GUIDE.md` - User guide for the admin panel

---

## Handoff to Agent 3

After Agent 2 completes, Agent 3 will add:
- Production hardening (rate limiting, input validation)
- Advanced features (bulk operations, CSV export)
- UI polish (loading states, animations, better mobile UX)
- End-to-end tests

**Agent 2 focuses on core functionality. Agent 3 focuses on polish and production-readiness.**

---

## Questions or Blockers?

If you encounter:
- **Backend API errors:** Check Firebase Functions logs: `firebase functions:log --project pos-development-7fa10`
- **CORS errors:** Backend already has CORS enabled for all origins
- **Authentication errors:** Verify admin user has custom claim `admin: true`
- **Missing endpoints:** All 23 endpoints are deployed (see list above)

---

**Backend URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`  
**Your Directory:** `c:\Users\user\Desktop\source\admin-web\`  
**Estimated Time:** 2-3 days for all 8 features

**Start with Feature 1 (Authentication) and work through the list in order.**

Good luck! 🚀
