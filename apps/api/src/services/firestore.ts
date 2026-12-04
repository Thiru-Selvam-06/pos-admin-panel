/**
 * Firestore Service
 * Handles Firestore operations via REST API
 */

import type { Env } from '../index';

/**
 * Base URL for the Firestore REST API.
 * Points at the local Firestore emulator when FIRESTORE_EMULATOR_HOST is set
 * (set automatically by `wrangler dev` via .dev.vars in local development).
 */
function getFirestoreBaseUrl(env: Env): string {
  return env.FIRESTORE_EMULATOR_HOST
    ? `http://${env.FIRESTORE_EMULATOR_HOST}`
    : 'https://firestore.googleapis.com';
}

/**
 * Get service account access token.
 * When the Firestore emulator is configured, returns the emulator's admin
 * bypass token ("owner") instead of exchanging a service-account JWT —
 * this mirrors how the Firebase Admin SDK behaves against the emulator.
 */
async function getAccessToken(env: Env): Promise<string> {
  if (env.FIRESTORE_EMULATOR_HOST) {
    return 'owner';
  }
  const serviceAccount = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT_JSON);
  
  // Create JWT for token exchange
  const header = {
    alg: 'RS256',
    typ: 'JWT',
  };

  const now = Math.floor(Date.now() / 1000);
  const payload = {
    iss: serviceAccount.client_email,
    sub: serviceAccount.client_email,
    aud: 'https://oauth2.googleapis.com/token',
    iat: now,
    exp: now + 3600,
    scope: 'https://www.googleapis.com/auth/datastore',
  };

  // Import private key
  const privateKey = await crypto.subtle.importKey(
    'pkcs8',
    pemToArrayBuffer(serviceAccount.private_key),
    { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
    false,
    ['sign']
  );

  // Sign JWT
  const headerB64 = base64UrlEncode(JSON.stringify(header));
  const payloadB64 = base64UrlEncode(JSON.stringify(payload));
  const data = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  
  const signature = await crypto.subtle.sign('RSASSA-PKCS1-v1_5', privateKey, data);
  const signatureB64 = base64UrlEncode(signature);
  
  const jwt = `${headerB64}.${payloadB64}.${signatureB64}`;

  // Exchange JWT for access token
  const response = await fetch('https://oauth2.googleapis.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion: jwt,
    }),
  });

  if (!response.ok) {
    throw new Error('Failed to get access token');
  }

  const data_1 = await response.json() as { access_token: string };
  return data_1.access_token;
}

/**
 * Get a Firestore document
 */
export async function getFirestoreDoc<T>(
  env: Env,
  documentPath: string
): Promise<T | null> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents/${documentPath}`;

  const response = await fetch(url, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });

  if (response.status === 404) {
    return null;
  }

  if (!response.ok) {
    throw new Error(`Firestore read failed: ${response.statusText}`);
  }

  const doc = await response.json();
  return firestoreDocToObject(doc) as T;
}

/**
 * Query Firestore collection
 */
export async function queryFirestore<T>(
  env: Env,
  collectionPath: string,
  filters?: Array<{
    field: string;
    op: 'EQUAL' | 'LESS_THAN' | 'GREATER_THAN' | 'IN' | 'ARRAY_CONTAINS';
    value: any;
  }>,
  orderBy?: { field: string; direction: 'ASCENDING' | 'DESCENDING' },
  limit?: number
): Promise<T[]> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents:runQuery`;

  const structuredQuery: any = {
    from: [{ collectionId: collectionPath.split('/').pop() }],
  };

  if (filters && filters.length > 0) {
    structuredQuery.where = {
      compositeFilter: {
        op: 'AND',
        filters: filters.map((f) => ({
          fieldFilter: {
            field: { fieldPath: f.field },
            op: f.op,
            value: objectToFirestoreValue(f.value),
          },
        })),
      },
    };
  }

  if (orderBy) {
    structuredQuery.orderBy = [
      {
        field: { fieldPath: orderBy.field },
        direction: orderBy.direction,
      },
    ];
  }

  if (limit) {
    structuredQuery.limit = limit;
  }

  const response = await fetch(url, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ structuredQuery }),
  });

  if (!response.ok) {
    throw new Error(`Firestore query failed: ${response.statusText}`);
  }

  const results = await response.json() as any[];
  return results
    .filter((r: any) => r.document)
    .map((r: any) => firestoreDocToObject(r.document) as T);
}

/**
 * Begin a Firestore transaction via REST API
 */
export async function beginTransaction(env: Env): Promise<string> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents:beginTransaction`;

  const response = await fetch(url, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
  });

  if (!response.ok) {
    throw new Error(`Firestore beginTransaction failed: ${response.statusText}`);
  }

  const data = await response.json() as { transaction: string };
  return data.transaction;
}

/**
 * Commit a Firestore transaction atomically via REST API
 * All writes in the batch succeed or none do.
 */
export async function commitTransaction(
  env: Env,
  transactionId: string,
  writes: Array<{
    update?: { name: string; fields: any };
    delete?: { name: string };
    transform?: { name: string; fieldUpdates: any[] };
  }>
): Promise<void> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents:commit`;

  const response = await fetch(url, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      transaction: transactionId,
      writes,
    }),
  });

  if (!response.ok) {
    throw new Error(`Firestore commit failed: ${response.statusText}`);
  }
}

/**
 * Rollback a Firestore transaction
 */
export async function rollbackTransaction(env: Env, transactionId: string): Promise<void> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents:rollback`;

  const response = await fetch(url, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({
      transaction: transactionId,
    }),
  });

  if (!response.ok) {
    throw new Error(`Firestore rollback failed: ${response.statusText}`);
  }
}

/**
 * Patch a Firestore document using field masks (updateMask.fieldPaths).
 * Only the specified fields are updated, avoiding read-modify-write contention.
 */
export async function patchFirestoreDoc(
  env: Env,
  documentPath: string,
  data: any,
  fieldPaths: string[]
): Promise<void> {
  const accessToken = await getAccessToken(env);
  const mask = fieldPaths.map((fp) => `updateMask.fieldPaths=${encodeURIComponent(fp)}`).join('&');
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents/${documentPath}?${mask}`;

  const firestoreDoc = {
    fields: toFirestoreFields(data),
  };

  const response = await fetch(url, {
    method: 'PATCH',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(firestoreDoc),
  });

  if (!response.ok) {
    throw new Error(`Firestore patch failed: ${response.statusText}`);
  }
}

/**
 * Create or update Firestore document
 */
export async function setFirestoreDoc(
  env: Env,
  documentPath: string,
  data: any
): Promise<void> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents/${documentPath}`;

  const firestoreDoc = {
    fields: toFirestoreFields(data),
  };

  const response = await fetch(url, {
    method: 'PATCH',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      'Content-Type': 'application/json',
    },
    body: JSON.stringify(firestoreDoc),
  });

  if (!response.ok) {
    throw new Error(`Firestore write failed: ${response.statusText}`);
  }
}

/**
 * Delete Firestore document
 */
export async function deleteFirestoreDoc(
  env: Env,
  documentPath: string
): Promise<void> {
  const accessToken = await getAccessToken(env);
  const url = `${getFirestoreBaseUrl(env)}/v1/projects/${env.FIREBASE_PROJECT_ID}/databases/(default)/documents/${documentPath}`;

  const response = await fetch(url, {
    method: 'DELETE',
    headers: { Authorization: `Bearer ${accessToken}` },
  });

  if (!response.ok && response.status !== 404) {
    throw new Error(`Firestore delete failed: ${response.statusText}`);
  }
}

/**
 * Convert Firestore document to plain object
 */
function firestoreDocToObject(doc: any): any {
  if (!doc.fields) return null;

  const obj: any = {};
  for (const [key, value] of Object.entries(doc.fields)) {
    obj[key] = firestoreValueToNative(value);
  }

  // Add document ID if available
  if (doc.name) {
    const parts = doc.name.split('/');
    obj.id = parts[parts.length - 1];
  }

  return obj;
}

/**
 * Convert Firestore value to native JavaScript
 */
function firestoreValueToNative(value: any): any {
  if (value.nullValue !== undefined) return null;
  if (value.booleanValue !== undefined) return value.booleanValue;
  if (value.integerValue !== undefined) return parseInt(value.integerValue, 10);
  if (value.doubleValue !== undefined) return value.doubleValue;
  if (value.stringValue !== undefined) return value.stringValue;
  if (value.timestampValue !== undefined) return value.timestampValue;
  if (value.arrayValue !== undefined) {
    return value.arrayValue.values?.map(firestoreValueToNative) || [];
  }
  if (value.mapValue !== undefined) {
    const obj: any = {};
    for (const [k, v] of Object.entries(value.mapValue.fields || {})) {
      obj[k] = firestoreValueToNative(v);
    }
    return obj;
  }
  return null;
}

/**
 * Convert plain object to Firestore fields (public for transaction usage)
 */
export function toFirestoreFields(obj: any): any {
  const fields: any = {};
  for (const [key, value] of Object.entries(obj)) {
    fields[key] = objectToFirestoreValue(value);
  }
  return fields;
}

/**
 * Convert native value to Firestore value
 */
function objectToFirestoreValue(value: any): any {
  if (value === null || value === undefined) return { nullValue: null };
  if (typeof value === 'boolean') return { booleanValue: value };
  if (typeof value === 'number') {
    return Number.isInteger(value)
      ? { integerValue: value.toString() }
      : { doubleValue: value };
  }
  if (typeof value === 'string') return { stringValue: value };
  if (Array.isArray(value)) {
    return {
      arrayValue: {
        values: value.map(objectToFirestoreValue),
      },
    };
  }
  if (typeof value === 'object') {
    return {
      mapValue: {
        fields: toFirestoreFields(value),
      },
    };
  }
  return { nullValue: null };
}

/**
 * Utility: Convert PEM to ArrayBuffer
 */
function pemToArrayBuffer(pem: string): ArrayBuffer {
  const b64 = pem
    .replace(/-----BEGIN PRIVATE KEY-----/, '')
    .replace(/-----END PRIVATE KEY-----/, '')
    .replace(/\s/g, '');
  
  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Utility: Base64 URL encode
 */
function base64UrlEncode(data: string | ArrayBuffer): string {
  let base64: string;
  
  if (typeof data === 'string') {
    base64 = btoa(data);
  } else {
    const bytes = new Uint8Array(data);
    let binary = '';
    for (let i = 0; i < bytes.length; i++) {
      binary += String.fromCharCode(bytes[i]);
    }
    base64 = btoa(binary);
  }
  
  return base64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=/g, '');
}
