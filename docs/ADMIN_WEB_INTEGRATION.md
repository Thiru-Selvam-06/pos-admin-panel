# Admin Web App - Integration Plan

**Date:** 2026-12-01
**Existing App:** `c:\Users\user\Desktop\source\admin-web\`

## Current State

### Technology Stack
- **Framework:** React 19 + TypeScript
- **Build Tool:** Vite 6
- **Routing:** React Router DOM v7
- **Auth:** Firebase 11
- **Testing:** Vitest + Testing Library

### Directory Structure
```
admin-web/src/
├── App.tsx                 Main app component
├── main.tsx               Entry point
├── auth/                  Auth provider
├── components/            UI components (modals, shell, etc.)
├── data/                  Data hooks
├── lib/                   Utilities (api, firebase, format, etc.)
├── pages/                 Page components (Dashboard, Businesses, etc.)
├── styles/                CSS files
└── test/                  Test setup
```

### Existing Features
Based on file structure:
- Authentication (Firebase Auth)
- Business management
- Subscription management
- Payment recording
- Activity logs
- Dashboard

## Integration Strategy

### Phase 1: Connect to New API ✅
1. **Install shared types package**
   ```bash
   cd admin-web
   npm install ../packages/shared
   ```

2. **Update API client** (`lib/api.ts`)
   - Replace direct Firestore calls with Worker API calls
   - Use types from `@pos-admin/shared`
   - Handle Bearer token authentication

3. **Update Firebase config**
   - Point to identity project only (for auth)
   - Remove direct Firestore access

### Phase 2: Update Components
1. **Auth Provider** (`auth/AuthProvider.tsx`)
   - Keep Firebase Auth for sign-in
   - Add ID token refresh logic
   - Call `GET /me` on load to verify admin status

2. **Data Hooks** (`data/useAdminData.ts`)
   - Replace Firestore hooks with API client calls
   - Use `@pos-admin/shared` types

3. **UI Components**
   - Update to match new API responses
   - Add capability-based UI hiding/showing
   - Add recent-auth prompt for sensitive actions

### Phase 3: New Features
1. **Admin Management** (new page)
   - List admins
   - Create/update/delete
   - Capability assignment
   - Last-Super-Admin protection UI

2. **Plan Editor** (catalog-driven)
   - Load catalog from API
   - Dynamic form generation
   - Version management UI

3. **Audit Log Viewer** (new page)
   - Paginated log display
   - Filter by action/actor
   - Batch delete for archival

4. **Dashboard Stats**
   - Subscription counts by state
   - Revenue charts
   - Real-time updates

### Phase 4: Testing
1. **Unit Tests**
   - API client tests
   - State computation tests (match vectors)
   - Component tests

2. **Integration Tests with Playwright**
   - Login flow
   - Create business
   - Assign plan
   - Record payment
   - Admin management
   - Sensitive action recent-auth

## API Client Pattern

```typescript
// lib/api-client.ts
import type { Admin, Business } from '@pos-admin/shared';

class ApiClient {
  private baseUrl = '/api/v1';
  
  async getMe(): Promise<Admin> {
    const token = await this.getIdToken();
    const res = await fetch(`${this.baseUrl}/me`, {
      headers: { 'Authorization': `Bearer ${token}` }
    });
    if (!res.ok) throw new Error('Failed to get user');
    return res.json();
  }
  
  private async getIdToken(): Promise<string> {
    const user = auth.currentUser;
    if (!user) throw new Error('Not authenticated');
    return await user.getIdToken();
  }
}
```

## Deployment

The admin web app will be **served by the same Cloudflare Worker** as static assets:

1. Build: `npm run build` → `dist/`
2. Worker serves `dist/` for any non-API routes
3. Same origin = no CORS issues
4. Single deployment unit

## Migration Checklist

- [ ] Install `@pos-admin/shared`
- [ ] Update `lib/api.ts` to use Worker endpoints
- [ ] Update Firebase config (identity project only)
- [ ] Update `useAdminData` hook
- [ ] Add capability checks to UI
- [ ] Add recent-auth modal
- [ ] Create Admin Management page
- [ ] Update Plan Editor (catalog-driven)
- [ ] Create Audit Log page
- [ ] Update Dashboard (new stats endpoint)
- [ ] Write Playwright tests
- [ ] Test all flows end-to-end
- [ ] Build and deploy with Worker

## Timeline

- **Week 1:** API integration + existing features working
- **Week 2:** New features (admin mgmt, plans, audit)
- **Week 3:** Testing + refinement
- **Week 4:** Production deployment

---

**Status:** Existing app analyzed. Ready for integration once backend API is complete.
