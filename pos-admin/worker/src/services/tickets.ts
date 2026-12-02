import { SignJWT, importPKCS8, importSPKI, jwtVerify, KeyLike } from 'jose';
import { Timestamp } from 'firebase-admin/firestore';
import { TicketDoc } from './firestore';

// ES256 private key (PEM format) - should be stored as Cloudflare Worker secret
// Generated with: openssl ecparam -genkey -name prime256v1 -noout -out private_key.pem
// Then: openssl pkcs8 -topk8 -inform PEM -in private_key.pem -outform PEM -nocrypt -out private_key_pkcs8.pem

let privateKey: KeyLike | null = null;
let publicKey: KeyLike | null = null;

export async function initializeKeys(): Promise<void> {
  const privateKeyPem = process.env.ES256_PRIVATE_KEY;
  const publicKeyPem = process.env.ES256_PUBLIC_KEY;
  
  if (!privateKeyPem) {
    throw new Error('ES256_PRIVATE_KEY environment variable not set');
  }
  
  // Import private key for signing
  privateKey = await importPKCS8(privateKeyPem, 'ES256');
  
  // Import public key for verification (optional, for testing)
  if (publicKeyPem) {
    publicKey = await importSPKI(publicKeyPem, 'ES256');
  }
}

export async function signTicket(ticket: Omit<TicketDoc, 'id' | 'issuedAt' | 'signature'>): Promise<TicketDoc> {
  if (!privateKey) {
    await initializeKeys();
  }
  
  const now = Timestamp.now();
  const issuedAt = new Date(now.toMillis());
  const expiresAt = new Date(ticket.expiresAt.toMillis());
  
  // Validate max 72 hours
  const maxExpiry = new Date(issuedAt.getTime() + 72 * 60 * 60 * 1000);
  if (expiresAt > maxExpiry) {
    throw new Error('Ticket expiry cannot exceed 72 hours from issue');
  }
  
  // Create JWT payload
  const payload = {
    businessId: ticket.businessId,
    subscriptionId: ticket.subscriptionId,
    planId: ticket.planId,
    planVersion: ticket.planVersion,
    features: ticket.features,
    iat: Math.floor(issuedAt.getTime() / 1000),
    exp: Math.floor(expiresAt.getTime() / 1000),
    iss: 'pos-admin-worker'
  };
  
  // Sign with ES256
  const jwt = await new SignJWT(payload)
    .setProtectedHeader({ alg: 'ES256', typ: 'JWT' })
    .setIssuedAt(issuedAt)
    .setExpirationTime(expiresAt)
    .sign(privateKey!);
  
  const ticketDoc: TicketDoc = {
    ...ticket,
    id: ticket.businessId,
    issuedAt: now,
    signature: jwt
  };
  
  return ticketDoc;
}

export async function verifyTicket(token: string): Promise<TicketDoc | null> {
  if (!publicKey) {
    await initializeKeys();
  }
  
  try {
    const { payload } = await jwtVerify(token, publicKey!);
    
    // Verify issuer
    if (payload.iss !== 'pos-admin-worker') {
      return null;
    }
    
    return {
      id: payload.businessId as string,
      businessId: payload.businessId as string,
      subscriptionId: payload.subscriptionId as string,
      planId: payload.planId as string,
      planVersion: payload.planVersion as number,
      features: payload.features as string[],
      expiresAt: Timestamp.fromMillis((payload.exp as number) * 1000),
      issuedAt: Timestamp.fromMillis((payload.iat as number) * 1000),
      issuedBy: 'pos-admin-worker',
      signature: token
    };
  } catch (e) {
    return null;
  }
}

/**
 * Generates a new ES256 key pair for development/testing
 * This function only works in Node.js environment (not in Cloudflare Workers)
 * Use `npx tsx scripts/generate-keys.ts` to generate keys locally
 */
export async function generateKeyPair(): Promise<{ privateKeyPem: string; publicKeyPem: string }> {
  // This is a placeholder - actual implementation should run in Node.js
  // Use the generate-keys.ts script instead
  throw new Error('generateKeyPair is not available in Cloudflare Workers. Use the generate-keys.ts script in Node.js environment.');
}