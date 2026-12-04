/**
 * Firebase Token Verifier
 * Verifies Firebase ID tokens using Firebase Admin SDK
 */

import type { Env } from '../index';

interface DecodedToken {
  uid: string;
  email?: string;
  email_verified?: boolean;
  auth_time?: number;
  [key: string]: any;
}

// In-memory cache for Google's public keys (persists within a Worker isolate)
const keyCache = {
  keys: null as Record<string, string> | null,
  fetchedAt: 0 as number,
  ttlMs: 3600 * 1000, // 1 hour
};

/**
 * Fetch Google's public keys with in-memory caching.
 * Reduces HTTP requests and CPU usage on token verification.
 */
async function getGooglePublicKeys(): Promise<Record<string, string> | null> {
  const now = Date.now();
  if (keyCache.keys && now - keyCache.fetchedAt < keyCache.ttlMs) {
    return keyCache.keys;
  }

  try {
    const response = await fetch(
      'https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com',
      { cf: { cacheTtl: 3600 } }
    );

    if (!response.ok) return null;

    const keys: Record<string, string> = await response.json();
    keyCache.keys = keys;
    keyCache.fetchedAt = now;
    return keys;
  } catch {
    return null;
  }
}

/**
 * Verify Firebase ID token
 * Uses Firebase's public keys to verify JWT signature
 * Supports both production (RS256) and emulator (none algorithm) tokens
 */
export async function verifyIdToken(
  token: string,
  env: Env
): Promise<DecodedToken | null> {
  try {
    // Parse JWT header to get kid and algorithm
    const [headerB64] = token.split('.');
    if (!headerB64) return null;

    const header = JSON.parse(base64UrlDecodeToString(headerB64));
    const kid = header.kid;
    const alg = header.alg;

    // Handle emulator tokens (alg: "none", no signature verification needed)
    if (alg === 'none') {
      const parts = token.split('.');
      const payload: DecodedToken = JSON.parse(base64UrlDecodeToString(parts[1]));

      // Verify claims for emulator tokens
      const now = Math.floor(Date.now() / 1000);
      if (payload.exp < now) return null; // Expired
      if (payload.iat > now) return null; // Issued in future
      if (payload.aud !== env.FIREBASE_IDENTITY_PROJECT_ID) return null; // Wrong audience
      if (payload.iss !== `https://securetoken.google.com/${env.FIREBASE_IDENTITY_PROJECT_ID}`) return null;

      return payload;
    }

    // Production tokens: verify with Google's public keys (RS256)
    if (!kid) return null;

    // Get cached public keys
    const keys = await getGooglePublicKeys();
    if (!keys) return null;

    const publicKeyPem = keys[kid];
    if (!publicKeyPem) return null;

    // Import public key
    const publicKey = await crypto.subtle.importKey(
      'spki',
      pemToArrayBuffer(publicKeyPem),
      { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256' },
      false,
      ['verify']
    );

    // Verify signature
    const parts = token.split('.');
    const signature = base64UrlDecode(parts[2]);
    const data = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);

    const isValid = await crypto.subtle.verify(
      'RSASSA-PKCS1-v1_5',
      publicKey,
      signature,
      data
    );

    if (!isValid) return null;

    // Decode and validate payload
    const payload: DecodedToken = JSON.parse(base64UrlDecodeToString(parts[1]));

    // Verify claims
    const now = Math.floor(Date.now() / 1000);
    if (payload.exp < now) return null; // Expired
    if (payload.iat > now) return null; // Issued in future
    if (payload.aud !== env.FIREBASE_IDENTITY_PROJECT_ID) return null; // Wrong audience
    if (payload.iss !== `https://securetoken.google.com/${env.FIREBASE_IDENTITY_PROJECT_ID}`) return null;

    return payload;
  } catch (error) {
    console.error('Token verification error:', error);
    return null;
  }
}

/**
 * Convert PEM to ArrayBuffer
 */
function pemToArrayBuffer(pem: string): ArrayBuffer {
  const b64 = pem
    .replace(/-----BEGIN CERTIFICATE-----/, '')
    .replace(/-----END CERTIFICATE-----/, '')
    .replace(/\s/g, '');

  const binary = atob(b64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Decode base64url string to ArrayBuffer
 */
function base64UrlDecode(str: string): ArrayBuffer {
  const base64 = str.replace(/-/g, '+').replace(/_/g, '/');
  const padding = '='.repeat((4 - (base64.length % 4)) % 4);
  const binary = atob(base64 + padding);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Decode base64url string to UTF-8 string
 * Works in Cloudflare Workers where atob/btoa may not be available
 */
function base64UrlDecodeToString(str: string): string {
  // Convert base64url to base64
  const base64 = str.replace(/-/g, '+').replace(/_/g, '/');
  // Add padding
  const padding = '='.repeat((4 - (base64.length % 4)) % 4);
  const padded = base64 + padding;
  
  // Manual base64 decode (since atob may not be available in Workers)
  const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=';
  let output = '';
  let i = 0;
  
  while (i < padded.length) {
    const enc1 = chars.indexOf(padded.charAt(i++));
    const enc2 = chars.indexOf(padded.charAt(i++));
    const enc3 = chars.indexOf(padded.charAt(i++));
    const enc4 = chars.indexOf(padded.charAt(i++));
    
    const chr1 = (enc1 << 2) | (enc2 >> 4);
    const chr2 = ((enc2 & 15) << 4) | (enc3 >> 2);
    const chr3 = ((enc3 & 3) << 6) | enc4;
    
    output += String.fromCharCode(chr1);
    if (enc3 !== 64) output += String.fromCharCode(chr2);
    if (enc4 !== 64) output += String.fromCharCode(chr3);
  }
  
  return output;
}
