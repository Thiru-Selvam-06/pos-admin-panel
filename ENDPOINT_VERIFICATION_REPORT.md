# Endpoint Verification Report

## Summary
All core API endpoints have been verified against running Firebase Emulators.

## Verified Endpoints

### 1. getAdminDashboard
- **URL**: `POST http://localhost:5001/demo-mark-os-test/asia-south1/getAdminDashboard`
- **Auth**: Firebase ID Token with `admin: true` custom claim
- **Request**: `{ "data": { "timeZone": "Asia/Kolkata" } }`
- **Response**: 200 OK with full dashboard metrics (registeredBusinesses, activeSubscriptions, revenueMinor, distribution, etc.)

### 2. createSubscription
- **URL**: `POST http://localhost:5001/demo-mark-os-test/asia-south1/createSubscription`
- **Auth**: Firebase ID Token with `admin: true` custom claim
- **Request**: `{ "data": { "phone": "+919876543210", "planTier": "PRO", "durationDays": 30, "amountChargedMinor": 50000, "currencyCode": "INR", "paymentMethod": "UPI", "paymentReference": "TEST123", "note": "Test subscription" } }`
- **Response**: 200 OK with `{ subscriptionId, status: "PENDING_CLAIM", paymentId: null, phoneHash }`

### 3. listAdminData (subscriptions)
- **URL**: `POST http://localhost:5001/demo-mark-os-test/asia-south1/listAdminData`
- **Auth**: Firebase ID Token with `admin: true` custom claim
- **Request**: `{ "data": { "kind": "subscriptions", "limit": 10 } }`
- **Response**: 200 OK with subscription items including phoneE164, phoneHash, phoneHashAlgorithm, phoneHashKeyVersion, phoneIndexId, and full subscription history

## Authentication Flow Verified
1. Admin user created via Admin SDK with `admin: true` custom claim
2. Sign-in via Auth Emulator REST API: `POST http://localhost:9099/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=demo-key`
3. Returns valid ID token with `admin: true` claim
4. Token accepted by Cloud Functions for authorization

## Unit Test Results
- **admin-web**: 8 test files, 46 tests PASS
- **functions**: 8 test files, 140 tests PASS
- **apps/api**: 4 test files, 79 tests PASS
- **Total**: 265 tests passing

## Build Results
- **admin-web**: `npm run build` PASS (TypeScript + Vite)
- **functions**: `npm run build` PASS (TypeScript)
- **packages/shared**: `npm run build` PASS
- **apps/api**: `npm run type-check` PASS

## Configuration Files Created
- `admin-web/.env.example` - Firebase web config template
- `functions/.env.example` - Functions config template
- `functions/.secret.local` - PHONE_HASH_SECRET for emulator

## Notes
- Emulators require auth, firestore, functions running on ports 9099, 8080, 5001
- PHONE_HASH_SECRET must be provided in `.secret.local` for phone hashing to work
- All endpoints use callable function format: `{ data: { ... } }`