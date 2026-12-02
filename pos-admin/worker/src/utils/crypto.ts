// Crypto utilities for the Worker
// Note: Cloudflare Workers use Web Crypto API, not Node.js crypto

/**
 * Generates a random string for IDs
 */
export function generateId(prefix: string = ''): string {
  const timestamp = Date.now().toString(36);
  const randomPart = Math.random().toString(36).substring(2, 10);
  return `${prefix}${timestamp}${randomPart}`;
}

/**
 * Generates a secure random password for POS accounts
 */
export function generateSecurePassword(length: number = 16): string {
  const charset = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*';
  const array = new Uint8Array(length);
  crypto.getRandomValues(array);
  return Array.from(array, byte => charset[byte % charset.length]).join('');
}

/**
 * Verifies ES256 signature (for testing)
 */
export async function verifyES256Signature(
  payload: string,
  signature: string,
  publicKeyPem: string
): Promise<boolean> {
  try {
    const publicKey = await importSPKI(publicKeyPem, 'ES256');
    const encoder = new TextEncoder();
    const data = encoder.encode(payload);
    const sigBuffer = base64UrlToBuffer(signature);
    
    return await crypto.subtle.verify(
      { name: 'ECDSA', hash: 'SHA-256' },
      publicKey,
      sigBuffer,
      data
    );
  } catch {
    return false;
  }
}

/**
 * Base64URL decode
 */
function base64UrlToBuffer(str: string): ArrayBuffer {
  const base64 = str.replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64.padEnd(base64.length + (4 - base64.length % 4) % 4, '=');
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Import SPKI public key
 */
async function importSPKI(spkiPem: string, algorithm: string): Promise<CryptoKey> {
  const pem = spkiPem
    .replace('-----BEGIN PUBLIC KEY-----', '')
    .replace('-----END PUBLIC KEY-----', '')
    .replace(/\s/g, '');
  
  const binary = atob(pem);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  
  return await crypto.subtle.importKey(
    'spki',
    bytes.buffer,
    { name: 'ECDSA', namedCurve: 'P-256' },
    true,
    ['verify']
  );
}

/**
 * Create a hash for idempotency keys
 */
export async function createHash(data: string): Promise<string> {
  const encoder = new TextEncoder();
  const buffer = await crypto.subtle.digest('SHA-256', encoder.encode(data));
  const bytes = new Uint8Array(buffer);
  return Array.from(bytes, b => b.toString(16).padStart(2, '0')).join('');
}