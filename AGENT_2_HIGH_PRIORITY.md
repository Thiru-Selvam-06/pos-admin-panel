# Agent 2 Work - High Priority Frontend Features

## 🟡 HIGH PRIORITY WORK - Admin Panel UI

### Your Responsibility
Build the **frontend UI features** that connect to the backend API built by Agent 1. Focus on user-facing admin panel functionality.

### Environment Setup
- **UI Directory:** `c:\Users\user\Desktop\source\admin-web`
- **Framework:** React 18 + TypeScript + Vite
- **UI Library:** Custom components in `src/components/ui.tsx`
- **State Management:** React hooks (useState, useEffect)
- **API Client:** `src/lib/api-client.ts` (you'll update this)

---

## Prerequisites from Agent 1

**Wait for Agent 1 to provide:**
- Deployed Cloud Functions URL: `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`
- API documentation: `FUNCTIONS_API.md`

**Check their completion status:**
- ✅ Auth middleware working
- ✅ `/businesses` endpoints deployed
- ✅ `/accounts` endpoints deployed
- ✅ `/subscriptions` endpoints deployed
- ✅ `/payments` endpoints deployed

---

## High Priority Tasks (In Order)

### 1. Update API Client to Use Cloud Functions

**Goal:** Switch from direct Firestore access to Cloud Functions API

**File to Update:** `admin-web/src/lib/api-client.ts`

**Current State:**
```typescript
// WRONG: Direct Firestore access
import { firestore } from './firebase';
export async function listBusinesses() {
  const snapshot = await getDocs(collection(firestore, 'businesses'));
  // ...
}
```

**What to Change:**
```typescript
// RIGHT: Cloud Functions API
const API_BASE = 'https://asia-south1-pos-development-7fa10.cloudfunctions.net/api';

async function fetchAPI(endpoint: string, options?: RequestInit) {
  const token = await auth.currentUser?.getIdToken();
  const response = await fetch(`${API_BASE}${endpoint}`, {
    ...options,
    headers: {
      'Authorization': `Bearer ${token}`,
      'Content-Type': 'application/json',
      ...options?.headers,
    },
  });
  
  if (!response.ok) {
    const error = await response.json();
    throw new Error(error.message || `HTTP ${response.status}`);
  }
  
  return response.json();
}

export async function listBusinesses(params?: { limit?: number; cursor?: string }) {
  return fetchAPI(`/businesses?limit=${params?.limit || 50}&cursor=${params?.cursor || ''}`);
}
```

**What to Update:**
- Replace ALL Firestore direct access with API calls
- Use `fetchAPI` helper for all requests
- Handle errors properly (400, 401, 403, 404, 500)
- Add loading states
- Add error messages

**Deliverable:**
- `api-client.ts` refactored to use Cloud Functions
- All existing features continue working
- Error handling improved

---

### 2. Business Management UI

**Goal:** Add full CRUD for businesses

**Files to Update:**
- `admin-web/src/pages/Businesses.tsx`
- `admin-web/src/data/useAdminData.ts`

#### 2.1 Add "Create Business" Button & Modal

**What to Add:**

```tsx
// In Businesses.tsx
const [creating, setCreating] = useState(false);

<button className="button button-primary" onClick={() => setCreating(true)}>
  ＋ Create business
</button>

{creating && (
  <Modal title="Create business" onClose={() => setCreating(false)}>
    <form onSubmit={handleCreateBusiness}>
      <input name="name" placeholder="Business name" required />
      <input name="ownerEmail" type="email" placeholder="Owner email" required />
      <button type="submit">Create</button>
    </form>
  </Modal>
)}
```

**API Call:**
```typescript
async function handleCreateBusiness(e: FormEvent) {
  e.preventDefault();
  const formData = new FormData(e.target as HTMLFormElement);
  await apiClient.createBusiness({
    name: formData.get('name') as string,
    ownerEmail: formData.get('ownerEmail') as string,
  });
  setCreating(false);
  businesses.reload();
}
```

**Deliverable:**
- "Create Business" button in page heading
- Modal with form (name, owner email)
- Creates business via API
- Shows success message
- Refreshes list after creation

---

#### 2.2 Add "Edit Business" Action

**What to Add:**

```tsx
// In business list table
<td>
  <button className="text-action" onClick={() => setEditing(biz)}>Edit</button>
</td>

{editing && (
  <Modal title="Edit business" onClose={() => setEditing(null)}>
    <form onSubmit={handleUpdateBusiness}>
      <input name="name" defaultValue={editing.name} required />
      <input name="ownerEmail" defaultValue={editing.ownerEmail} required />
      <button type="submit">Save</button>
    </form>
  </Modal>
)}
```

**API Call:**
```typescript
async function handleUpdateBusiness(e: FormEvent) {
  e.preventDefault();
  const formData = new FormData(e.target as HTMLFormElement);
  await apiClient.updateBusiness(editing.id, {
    name: formData.get('name') as string,
    ownerEmail: formData.get('ownerEmail') as string,
  });
  setEditing(null);
  businesses.reload();
}
```

**Deliverable:**
- "Edit" button in each business row
- Edit modal pre-filled with current values
- Updates business via API
- Refreshes list after update

---

#### 2.3 Add "Suspend/Resume" Actions

**What to Add:**

```tsx
// In business list table
<td>
  {biz.status === 'ACTIVE' ? (
    <button className="text-action text-danger" onClick={() => handleSuspend(biz.id)}>
      Suspend
    </button>
  ) : biz.status === 'SUSPENDED' ? (
    <button className="text-action text-success" onClick={() => handleResume(biz.id)}>
      Resume
    </button>
  ) : null}
</td>
```

**API Calls:**
```typescript
async function handleSuspend(businessId: string) {
  if (!confirm('Suspend this business? Their POS access will be blocked.')) return;
  await apiClient.suspendBusiness(businessId);
  businesses.reload();
}

async function handleResume(businessId: string) {
  if (!confirm('Resume this business? Their POS access will be restored.')) return;
  await apiClient.resumeBusiness(businessId);
  businesses.reload();
}
```

**Deliverable:**
- "Suspend" button for ACTIVE businesses
- "Resume" button for SUSPENDED businesses
- Confirmation dialog before action
- API calls to `/businesses/:id/suspend` and `/businesses/:id/resume`
- Status badge updates after action

---

#### 2.4 Add "Transfer Ownership" Action (Super Admin Only)

**What to Add:**

```tsx
// In business list table (only for Super Admins)
<CapabilityGate capability="biz.transfer">
  <button className="text-action" onClick={() => setTransferring(biz)}>
    Transfer
  </button>
</CapabilityGate>

{transferring && (
  <Modal title="Transfer ownership" onClose={() => setTransferring(null)}>
    <p>Current owner: <strong>{transferring.ownerEmail}</strong></p>
    <form onSubmit={handleTransfer}>
      <input name="newOwnerEmail" type="email" placeholder="New owner email" required />
      <button type="submit" className="button-danger">Transfer</button>
    </form>
  </Modal>
)}
```

**API Call:**
```typescript
async function handleTransfer(e: FormEvent) {
  e.preventDefault();
  const formData = new FormData(e.target as HTMLFormElement);
  const newEmail = formData.get('newOwnerEmail') as string;
  
  if (!confirm(`Transfer ownership to ${newEmail}? This cannot be undone.`)) return;
  
  await apiClient.transferBusiness(transferring.id, { newOwnerEmail: newEmail });
  setTransferring(null);
  businesses.reload();
}
```

**Deliverable:**
- "Transfer" button (Super Admin only)
- Transfer modal with new owner email input
- Confirmation dialog with warning
- API call to `/businesses/:id/transfer`
- Refreshes list after transfer

---

### 3. Account Management UI

**Goal:** Create and manage POS accounts

**Files to Create/Update:**
- Update `admin-web/src/pages/Businesses.tsx` to add account management
- OR create new page `admin-web/src/pages/Accounts.tsx` (your choice)

#### 3.1 Show Account Status in Business List

**What to Add:**

```tsx
// In business list table
<td>
  {biz.accountId ? (
    <Badge value="ACTIVE" />
  ) : (
    <Badge value="NO_ACCOUNT" tone="amber" />
  )}
</td>
```

**Deliverable:**
- Account status column in business list
- Shows "ACTIVE" if account exists, "NO ACCOUNT" if not

---

#### 3.2 Add "Create Account" Action

**What to Add:**

```tsx
// In business row actions
{!biz.accountId && (
  <button className="text-action" onClick={() => setCreatingAccount(biz)}>
    Create account
  </button>
)}

{creatingAccount && (
  <Modal title="Create POS account" onClose={() => setCreatingAccount(null)}>
    <p>Business: <strong>{creatingAccount.name}</strong></p>
    <form onSubmit={handleCreateAccount}>
      <input name="email" type="email" placeholder="POS login email" required />
      <input name="password" type="password" placeholder="Password" required />
      <button type="submit">Create</button>
    </form>
  </Modal>
)}
```

**API Call:**
```typescript
async function handleCreateAccount(e: FormEvent) {
  e.preventDefault();
  const formData = new FormData(e.target as HTMLFormElement);
  await apiClient.createAccount(creatingAccount.id, {
    email: formData.get('email') as string,
    password: formData.get('password') as string,
  });
  setCreatingAccount(null);
  businesses.reload();
}
```

**Deliverable:**
- "Create account" button for businesses without accounts
- Modal with email and password inputs
- Creates Firebase Auth user + account doc via API
- Updates business with accountId
- Refreshes list after creation

---

#### 3.3 Add "View Account" Action

**What to Add:**

```tsx
// In business row actions
{biz.accountId && (
  <button className="text-action" onClick={() => handleViewAccount(biz.accountId!)}>
    View account
  </button>
)}

{viewingAccount && (
  <Modal title="Account details" onClose={() => setViewingAccount(null)}>
    <dl>
      <dt>Email</dt>
      <dd>{viewingAccount.email}</dd>
      <dt>Status</dt>
      <dd><Badge value={viewingAccount.status} /></dd>
      <dt>Created</dt>
      <dd>{formatDate(viewingAccount.createdAt)}</dd>
    </dl>
    <div className="modal-actions">
      <button className="button-secondary" onClick={handleEditAccount}>Edit</button>
      <button className="button-danger" onClick={handleDisableAccount}>Disable</button>
    </div>
  </Modal>
)}
```

**API Calls:**
```typescript
async function handleViewAccount(accountId: string) {
  const account = await apiClient.getAccount(accountId);
  setViewingAccount(account);
}

async function handleDisableAccount() {
  if (!confirm('Disable this account? They cannot log in to POS app.')) return;
  await apiClient.disableAccount(viewingAccount.id);
  setViewingAccount(null);
  businesses.reload();
}
```

**Deliverable:**
- "View account" button for businesses with accounts
- Modal showing account details
- "Edit" and "Disable" actions
- API calls to `/businesses/:id/account`

---

### 4. Subscription Operations UI

**Goal:** Add suspend, resume, and manual renewal

**Files to Update:**
- `admin-web/src/pages/Subscriptions.tsx`
- `admin-web/src/data/useAdminData.ts`

#### 4.1 Add "Suspend/Resume" Actions

**What to Add:**

```tsx
// In subscription list table
<td>
  {sub.status === 'PAID' || sub.status === 'TRIAL' ? (
    <button className="text-action text-danger" onClick={() => handleSuspendSubscription(sub.businessId)}>
      Suspend
    </button>
  ) : sub.status === 'FROZEN' ? (
    <button className="text-action text-success" onClick={() => handleResumeSubscription(sub.businessId)}>
      Resume
    </button>
  ) : null}
</td>
```

**API Calls:**
```typescript
async function handleSuspendSubscription(businessId: string) {
  if (!confirm('Suspend subscription? Business will lose access immediately.')) return;
  await apiClient.suspendSubscription(businessId);
  subscriptions.reload();
}

async function handleResumeSubscription(businessId: string) {
  if (!confirm('Resume subscription?')) return;
  await apiClient.resumeSubscription(businessId);
  subscriptions.reload();
}
```

**Deliverable:**
- "Suspend" button for active subscriptions
- "Resume" button for frozen subscriptions
- Confirmation dialogs
- API calls to `/subscriptions/:businessId/suspend` and `/subscriptions/:businessId/resume`

---

#### 4.2 Add "Manual Renewal" Action

**What to Add:**

```tsx
// In subscription row actions
<button className="text-action" onClick={() => setRenewing(sub)}>
  Renew
</button>

{renewing && (
  <Modal title="Manual renewal" onClose={() => setRenewing(null)}>
    <p>Business: <strong>{renewing.businessName}</strong></p>
    <p>Current expiry: <strong>{formatDate(renewing.expiresAt)}</strong></p>
    <form onSubmit={handleRenew}>
      <input name="extensionDays" type="number" placeholder="Days to extend" required />
      <input name="note" placeholder="Reason (optional)" />
      <button type="submit">Renew</button>
    </form>
  </Modal>
)}
```

**API Call:**
```typescript
async function handleRenew(e: FormEvent) {
  e.preventDefault();
  const formData = new FormData(e.target as HTMLFormElement);
  await apiClient.renewSubscription(renewing.businessId, {
    extensionDays: parseInt(formData.get('extensionDays') as string),
    note: formData.get('note') as string,
  });
  setRenewing(null);
  subscriptions.reload();
}
```

**Deliverable:**
- "Renew" button in subscription rows
- Renewal modal with days input
- Extends expiresAt by specified days
- API call to `/subscriptions/:businessId/renew`
- Refreshes list after renewal

---

### 5. Payment Reversal UI

**Goal:** Add payment reversal feature

**Files to Update:**
- `admin-web/src/pages/Payments.tsx`
- `admin-web/src/data/useAdminData.ts`

**What to Add:**

```tsx
// In payment list table
<td>
  <CapabilityGate capability="payment.reverse">
    {!payment.isReversal && !payment.reversalOf && (
      <button className="text-action text-danger" onClick={() => setReversing(payment)}>
        Reverse
      </button>
    )}
  </CapabilityGate>
</td>

{reversing && (
  <Modal title="Reverse payment" onClose={() => setReversing(null)}>
    <p>Payment ID: <strong>{reversing.id}</strong></p>
    <p>Amount: <strong>{formatMinor(reversing.amountMinor, reversing.currency)}</strong></p>
    <form onSubmit={handleReverse}>
      <input name="reason" placeholder="Reason for reversal" required />
      <button type="submit" className="button-danger">Reverse</button>
    </form>
  </Modal>
)}
```

**API Call:**
```typescript
async function handleReverse(e: FormEvent) {
  e.preventDefault();
  const formData = new FormData(e.target as HTMLFormElement);
  
  if (!confirm('Reverse this payment? This creates a negative entry in the ledger.')) return;
  
  await apiClient.reversePayment(reversing.id, {
    reason: formData.get('reason') as string,
  });
  setReversing(null);
  payments.reload();
}
```

**Deliverable:**
- "Reverse" button in payment rows (Super Admin only)
- Reversal modal with reason input
- Confirmation dialog with warning
- API call to `/payments/:id/reverse`
- Payment list shows reversed entries with badge

---

### 6. Plan Management UI

**Goal:** Fix and complete plan editor

**Files to Update:**
- `admin-web/src/pages/PlanEditor.tsx`
- `admin-web/src/data/useAdminData.ts`

#### 6.1 Fix `usePlans()` Hook

**Current Problem:**
```typescript
export function usePlans(): ApiCallState<{ plans: Plan[] }> {
  return useApiCall(async () => ({ plans: [] }), false);  // <-- DISABLED!
}
```

**What to Fix:**
```typescript
export function usePlans(): ApiCallState<{ plans: Plan[] }> {
  const fetchPlans = useMemo(() => async () => {
    return apiClient.listPlans();  // Call API
  }, []);
  
  return useApiCall(fetchPlans);  // Enable it!
}
```

**Deliverable:**
- `usePlans()` calls API and returns real data
- Plan list shows actual plans from Firestore

---

#### 6.2 Add "Deprecate Version" Action

**What to Add:**

```tsx
// In plan version list
<td>
  {version.deprecatedAt ? (
    <Badge value="DEPRECATED" tone="amber" />
  ) : (
    <button className="text-action" onClick={() => handleDeprecateVersion(plan.planId, version.version)}>
      Deprecate
    </button>
  )}
</td>
```

**API Call:**
```typescript
async function handleDeprecateVersion(planId: string, version: number) {
  if (!confirm('Deprecate this version? No new subscriptions can use it.')) return;
  await apiClient.deprecatePlanVersion(planId, version);
  plans.reload();
}
```

**Deliverable:**
- "Deprecate" button for active versions
- Deprecated badge for deprecated versions
- API call to `/plans/:id/versions/:version` (PATCH with deprecatedAt)

---

### 7. Phone Search UI

**Goal:** Add phone number search for subscriptions

**Files to Update:**
- `admin-web/src/pages/Subscriptions.tsx`

**What to Add:**

```tsx
// Add search input above subscription list
const [phoneSearch, setPhoneSearch] = useState('');
const [phoneResults, setPhoneResults] = useState<Subscription | null>(null);

<div className="search-bar">
  <input 
    type="tel" 
    placeholder="Search by phone (+918072167070)" 
    value={phoneSearch}
    onChange={(e) => setPhoneSearch(e.target.value)}
  />
  <button onClick={handlePhoneSearch}>Search</button>
</div>

{phoneResults && (
  <article className="panel">
    <h3>Search Results</h3>
    <table>
      <tbody>
        <tr>
          <td>Business ID</td>
          <td>{phoneResults.businessId}</td>
        </tr>
        <tr>
          <td>Plan</td>
          <td>{phoneResults.planId}</td>
        </tr>
        <tr>
          <td>Status</td>
          <td><Badge value={phoneResults.status} /></td>
        </tr>
      </tbody>
    </table>
  </article>
)}
```

**API Call:**
```typescript
async function handlePhoneSearch() {
  if (!phoneSearch.startsWith('+')) {
    alert('Phone must be in E.164 format: +918072167070');
    return;
  }
  
  try {
    const result = await apiClient.searchSubscriptionByPhone(phoneSearch);
    setPhoneResults(result);
  } catch (error) {
    alert('No subscription found for this phone number');
    setPhoneResults(null);
  }
}
```

**Deliverable:**
- Phone search input at top of Subscriptions page
- Search button triggers API call
- Shows subscription details if found
- Error message if not found
- API call to `/subscriptions/search/phone?phoneE164=+918072167070`

---

### 8. Export Feature UI

**Goal:** Add data export button

**Files to Update:**
- `admin-web/src/pages/Dashboard.tsx`

**What to Add:**

```tsx
// In dashboard page heading actions
<CapabilityGate capability="export.all">
  <button className="button button-secondary" onClick={handleExport} disabled={exporting}>
    {exporting ? 'Exporting...' : '↓ Export data'}
  </button>
</CapabilityGate>
```

**API Call:**
```typescript
const [exporting, setExporting] = useState(false);

async function handleExport() {
  setExporting(true);
  try {
    const data = await apiClient.exportData();
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `admin-export-${new Date().toISOString()}.json`;
    a.click();
    URL.revokeObjectURL(url);
  } catch (error) {
    alert('Export failed: ' + (error as Error).message);
  } finally {
    setExporting(false);
  }
}
```

**Deliverable:**
- "Export data" button in Dashboard (Super Admin only)
- Downloads JSON file with all collections
- Loading state while exporting
- Error handling
- API call to `/export`

---

## Testing Your Work

**Manual Testing Checklist:**

1. **Business Management**
   - [ ] Create business
   - [ ] Edit business
   - [ ] Suspend business
   - [ ] Resume business
   - [ ] Transfer business (Super Admin)

2. **Account Management**
   - [ ] Create account for business
   - [ ] View account details
   - [ ] Disable account

3. **Subscription Management**
   - [ ] Suspend subscription
   - [ ] Resume subscription
   - [ ] Manual renewal

4. **Payment Management**
   - [ ] Reverse payment (Super Admin)

5. **Plan Management**
   - [ ] List plans
   - [ ] Create plan
   - [ ] Create plan version
   - [ ] Deprecate version

6. **Search**
   - [ ] Search subscription by phone

7. **Export**
   - [ ] Export all data (Super Admin)

---

## Deployment

```bash
cd c:\Users\user\Desktop\source\admin-web
npm run build
firebase deploy --only hosting --project pos-development-7fa10
```

**After deployment:**
- Hard refresh: Ctrl+Shift+R
- Test all features
- Check DevTools console for errors
- Verify API calls in Network tab

---

## Success Criteria

✅ All buttons/actions visible in UI
✅ All API calls working
✅ Error handling with user-friendly messages
✅ Loading states shown during operations
✅ Success feedback after operations
✅ Lists refresh after mutations
✅ Capability gates enforced
✅ No console errors

---

## Coordination with Agent 1

**Wait for Agent 1 to complete:**
- Cloud Functions deployed
- API endpoints documented
- Test curl commands provided

**When you're blocked:**
- Agent 1 hasn't deployed endpoint X → Skip that feature, move to next
- API returning errors → Report to Agent 1 with error details
- Authentication not working → Agent 1 needs to fix auth middleware

**Communication:**
- Update `UI_COMPLETE.md` with completed features
- Document any API issues found during testing
- Provide screenshots of completed features

**Don't Touch:**
- `functions/` directory (Agent 1's code)
- Firestore security rules
- Firebase Auth config

---

## Your Deliverable

When done, create `UI_COMPLETE.md` with:
1. Screenshots of each feature
2. List of completed tasks
3. Any API issues discovered
4. Known UI bugs or limitations

---

**START HERE:**
1. Wait for Agent 1's function URL
2. Update `api-client.ts` to use Cloud Functions
3. Build features in the order listed above
4. Test each feature before moving to next
5. Deploy incrementally (don't wait until everything is done)

Good luck! 🎨
