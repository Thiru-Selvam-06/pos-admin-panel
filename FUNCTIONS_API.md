# Cloud Functions API Documentation

**Base URL:** `https://asia-south1-pos-development-7fa10.cloudfunctions.net/api`

**Status:** 🚧 In Progress

---

## Authentication

All endpoints (except `/health`) require authentication via Firebase ID token.

**Header:**
```
Authorization: Bearer <Firebase_ID_Token>
```

**How to Get Token:**
```bash
# Login first
firebase login

# Get token
firebase auth:print-id-token
```

---

## Deployed Endpoints

### ✅ Health Check
**Endpoint:** `GET /health`  
**Auth:** Not required  
**Capability:** N/A

**Response:**
```json
{
  "status": "ok",
  "timestamp": "2025-01-10T12:00:00.000Z"
}
```

**Test:**
```bash
curl https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/health
```

---

### ✅ Get Current Admin
**Endpoint:** `GET /me`  
**Auth:** Required  
**Capability:** Any authenticated admin

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "xEYZVp3R50eFRjGc4y3SGGIFsKs1",
    "email": "aidhuntinformatics@gmail.com",
    "role": "SUPER_ADMIN",
    "capabilities": ["*"],
    "status": "ACTIVE",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:00:00.000Z",
    "createdBy": "system",
    "version": 1
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/me
```

---

## 🚧 Business Endpoints (Ready to Deploy)

### GET /businesses
List businesses with pagination and filters

**Capability:** `biz.list`

**Query Parameters:**
- `limit` (optional, number, default: 50) - Page size
- `cursor` (optional, string) - Pagination cursor
- `status` (optional, string) - Filter by status: `ACTIVE`, `SUSPENDED`, `ARCHIVED`

**Response:**
```json
{
  "success": true,
  "data": {
    "items": [
      {
        "id": "biz_123",
        "name": "Test Business",
        "ownerEmail": "owner@example.com",
        "ownerUid": "uid_123",
        "accountId": "acc_123",
        "status": "ACTIVE",
        "createdAt": "2025-01-10T12:00:00.000Z",
        "updatedAt": "2025-01-10T12:00:00.000Z",
        "createdBy": "admin_uid"
      }
    ],
    "hasMore": false,
    "cursor": null
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -H "Authorization: Bearer $TOKEN" \
  "https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses?limit=10"
```

---

### GET /businesses/:id
Get business by ID

**Capability:** `biz.read`

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "biz_123",
    "name": "Test Business",
    "ownerEmail": "owner@example.com",
    "status": "ACTIVE",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:00:00.000Z",
    "createdBy": "admin_uid"
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses/biz_123
```

---

### POST /businesses
Create new business

**Capability:** `biz.create`

**Body:**
```json
{
  "name": "New Business",
  "ownerEmail": "owner@example.com"
}
```

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "biz_456",
    "name": "New Business",
    "ownerEmail": "owner@example.com",
    "status": "ACTIVE",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:00:00.000Z",
    "createdBy": "admin_uid"
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -X POST -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Test Business","ownerEmail":"test@example.com"}' \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses
```

---

### PATCH /businesses/:id
Update business

**Capability:** `biz.edit`

**Body:**
```json
{
  "name": "Updated Name",
  "ownerEmail": "newemail@example.com"
}
```

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "biz_123",
    "name": "Updated Name",
    "ownerEmail": "newemail@example.com",
    "status": "ACTIVE",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:05:00.000Z",
    "createdBy": "admin_uid"
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -X PATCH -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Updated Business"}' \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses/biz_123
```

---

### POST /businesses/:id/suspend
Suspend business

**Capability:** `biz.suspend`

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "biz_123",
    "name": "Test Business",
    "ownerEmail": "owner@example.com",
    "status": "SUSPENDED",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:10:00.000Z",
    "createdBy": "admin_uid"
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -X POST -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses/biz_123/suspend
```

---

### POST /businesses/:id/resume
Resume suspended business

**Capability:** `biz.resume`

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "biz_123",
    "name": "Test Business",
    "ownerEmail": "owner@example.com",
    "status": "ACTIVE",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:15:00.000Z",
    "createdBy": "admin_uid"
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -X POST -H "Authorization: Bearer $TOKEN" \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses/biz_123/resume
```

---

### POST /businesses/:id/transfer
Transfer business ownership (Super Admin only)

**Capability:** `biz.transfer`

**Body:**
```json
{
  "newOwnerEmail": "newowner@example.com"
}
```

**Response:**
```json
{
  "success": true,
  "data": {
    "id": "biz_123",
    "name": "Test Business",
    "ownerEmail": "newowner@example.com",
    "status": "ACTIVE",
    "createdAt": "2025-01-10T12:00:00.000Z",
    "updatedAt": "2025-01-10T12:20:00.000Z",
    "createdBy": "admin_uid"
  }
}
```

**Test:**
```bash
export TOKEN=$(firebase auth:print-id-token)
curl -X POST -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"newOwnerEmail":"newowner@example.com"}' \
  https://asia-south1-pos-development-7fa10.cloudfunctions.net/api/businesses/biz_123/transfer
```

---

## Error Responses

All endpoints return errors in this format:

```json
{
  "success": false,
  "error": "Error message here"
}
```

**Common Error Codes:**
- `401` - Missing or invalid token
- `403` - Missing required capability or admin disabled
- `404` - Resource not found
- `400` - Validation error
- `500` - Server error

---

## TODO - Remaining Endpoints

### 🚧 Accounts
- GET `/businesses/:businessId/account`
- POST `/businesses/:businessId/account`
- PATCH `/businesses/:businessId/account`
- POST `/businesses/:businessId/account/disable`

### 🚧 Subscriptions
- GET `/subscriptions`
- GET `/subscriptions/:businessId`
- POST `/subscriptions`
- POST `/subscriptions/:businessId/suspend`
- POST `/subscriptions/:businessId/resume`
- POST `/subscriptions/:businessId/renew`

### 🚧 Payments
- GET `/payments`
- POST `/payments`
- POST `/payments/:id/reverse`

### 🚧 Phone Search
- GET `/subscriptions/search/phone?phoneE164=+918072167070`

### 🚧 Audit
- GET `/audit`

### 🚧 Export
- GET `/export`

---

**Last Updated:** 2025-01-10  
**Agent:** Agent 1 (Backend)
