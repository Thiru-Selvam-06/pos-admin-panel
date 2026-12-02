/**
 * Ticket Signer Service
 * Signs POS access tickets with private key
 */

export interface TicketPayload {
  v: number;
  kid: string;
  bid: string;
  planId: string;
  planVersion: number;
  state: string;
  capabilities: Record<string, any>;
  limits: Record<string, any>;
  issuedAt: string;
  validUntil: string;
  mustSyncBefore: string;
  freezeAt: string | null;
  nonce: string;
  signature: string;
}

export interface CreateTicketPayloadOptions {
  keyId: string;
  businessId: string;
  planId: string;
  planVersion: number;
  state: string;
  capabilities: Record<string, any>;
  limits: Record<string, any>;
  validUntil: string;
  freezeAt?: string | null;
}

/**
 * Create a ticket payload (unsigned)
 */
export function createTicketPayload(options: CreateTicketPayloadOptions): Omit<TicketPayload, 'signature'> {
  const now = new Date();
  const issuedAt = now.toISOString();
  const validUntil = new Date(options.validUntil);
  const mustSyncBefore = new Date(now.getTime() + 72 * 60 * 60 * 1000); // 72 hours

  // Generate a nonce
  const nonce = crypto.randomUUID().replace(/-/g, '').substring(0, 16);

  return {
    v: 1,
    kid: options.keyId,
    bid: options.businessId,
    planId: options.planId,
    planVersion: options.planVersion,
    state: options.state,
    capabilities: options.capabilities,
    limits: options.limits,
    issuedAt,
    validUntil: options.validUntil,
    mustSyncBefore: mustSyncBefore.toISOString(),
    freezeAt: options.freezeAt ?? null,
    nonce,
  };
}

/**
 * Sign a ticket payload with a private key (JWK format)
 * Returns the signed ticket object
 */
export async function signTicket(
  payload: ReturnType<typeof createTicketPayload>,
  privateKeyJwk: JsonWebKey
): Promise<TicketPayload> {
  // Import private key from JWK
  const privateKey = await crypto.subtle.importKey(
    'jwk',
    privateKeyJwk,
    { name: 'ECDSA', namedCurve: 'P-256' },
    false,
    ['sign']
  );

  // Create the data to sign (excluding signature field)
  const dataToSign = JSON.stringify(payload);
  const data = new TextEncoder().encode(dataToSign);

  // Sign
  const signature = await crypto.subtle.sign(
    { name: 'ECDSA', hash: 'SHA-256' },
    privateKey,
    data
  );

  const signatureB64 = base64UrlEncode(signature);

  return {
    ...payload,
    signature: signatureB64,
  };
}

/**
 * Verify a ticket with a public key (JWK format)
 * Returns true if valid, false otherwise
 */
export async function verifyTicket(
  ticket: TicketPayload,
  publicKeyJwk: JsonWebKey
): Promise<boolean> {
  try {
    // Import public key from JWK
    const publicKey = await crypto.subtle.importKey(
      'jwk',
      publicKeyJwk,
      { name: 'ECDSA', namedCurve: 'P-256' },
      false,
      ['verify']
    );

    // Extract signature and create data to verify
    const { signature, ...payloadWithoutSig } = ticket;
    const dataToVerify = JSON.stringify(payloadWithoutSig);
    const data = new TextEncoder().encode(dataToVerify);

    // Decode signature
    const signatureBytes = base64UrlDecode(signature);

    // Verify
    const isValid = await crypto.subtle.verify(
      { name: 'ECDSA', hash: 'SHA-256' },
      publicKey,
      signatureBytes,
      data
    );

    // Check expiration
    if (isValid) {
      const validUntil = new Date(ticket.validUntil);
      if (validUntil < new Date()) {
        return false;
      }
    }

    return isValid;
  } catch (error) {
    console.error('Ticket verification error:', error);
    return false;
  }
}

/**
 * Base64 URL encode
 */
function base64UrlEncode(data: ArrayBuffer): string {
  const bytes = new Uint8Array(data);
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  const base64 = btoa(binary);
  return base64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=/g, '');
}

/**
 * Base64 URL decode
 */
function base64UrlDecode(input: string): ArrayBuffer {
  // Add padding if needed
  let base64 = input.replace(/-/g, '+').replace(/_/g, '/');
  const padding = base64.length % 4;
  if (padding) {
    base64 += '='.repeat(4 - padding);
  }
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

/**
 * Generate a test key pair for ES256 (for testing purposes)
 */
export async function generateKeyPair(): Promise<{ privateKeyJwk: JsonWebKey; publicKeyJwk: JsonWebKey }> {
  const keyPair = await crypto.subtle.generateKey(
    {
      name: 'ECDSA',
      namedCurve: 'P-256',
    },
    true,
    ['sign', 'verify']
  ) as CryptoKeyPair;

  const privateKeyJwk = await crypto.subtle.exportKey('jwk', keyPair.privateKey) as JsonWebKey;
  const publicKeyJwk = await crypto.subtle.exportKey('jwk', keyPair.publicKey) as JsonWebKey;

  return { privateKeyJwk, publicKeyJwk };
}