/**
 * Tests for ticket signing service
 */

import { describe, it, expect } from 'vitest';
import { signTicket, verifyTicket, createTicketPayload } from './ticket-signer';

// Generate test key pair for ES256
async function generateKeyPair(): Promise<{ privateKeyJwk: JsonWebKey; publicKeyJwk: JsonWebKey }> {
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

  // Add required alg field for ECDSA ES256 (required by Web Crypto API importKey)
  privateKeyJwk.alg = 'ES256';
  publicKeyJwk.alg = 'ES256';

  return { privateKeyJwk, publicKeyJwk };
}

describe('ticket-signer', () => {
  describe('signTicket', () => {
    it('should sign a ticket payload', async () => {
      const { privateKeyJwk } = await generateKeyPair();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true, inventory: true },
        limits: { devices: 5, users: 10 },
        validUntil: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString(),
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      expect(ticket.v).toBe(1);
      expect(ticket.kid).toBe('key-1');
      expect(ticket.bid).toBe('biz-123');
      expect(ticket.planId).toBe('premium');
      expect(ticket.signature).toBeDefined();
      expect(ticket.signature.length).toBeGreaterThan(0);
      expect(ticket.nonce).toBeDefined();
      expect(ticket.issuedAt).toBeDefined();
      expect(ticket.mustSyncBefore).toBeDefined();
    });

    it('should include 72-hour offline window', async () => {
      const { privateKeyJwk } = await generateKeyPair();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString(),
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      const issuedAt = new Date(ticket.issuedAt);
      const mustSyncBefore = new Date(ticket.mustSyncBefore);
      const diffHours = (mustSyncBefore.getTime() - issuedAt.getTime()) / (1000 * 60 * 60);

      expect(diffHours).toBeCloseTo(72, 0);
    });

    it('should include freezeAt when provided', async () => {
      const { privateKeyJwk } = await generateKeyPair();

      const freezeAt = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'EXPIRING',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString(),
        freezeAt,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      expect(ticket.freezeAt).toBe(freezeAt);
    });
  });

  describe('verifyTicket', () => {
    it('should verify a valid ticket', async () => {
      const { privateKeyJwk, publicKeyJwk } = await generateKeyPair();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true, inventory: true },
        limits: { devices: 5, users: 10 },
        validUntil: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString(),
      });

      const ticket = await signTicket(payload, privateKeyJwk);
      const isValid = await verifyTicket(ticket, publicKeyJwk);

      expect(isValid).toBe(true);
    });

    it('should reject a tampered ticket', async () => {
      const { privateKeyJwk, publicKeyJwk } = await generateKeyPair();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString(),
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Tamper with the ticket
      const tamperedTicket = { ...ticket, bid: 'different-biz' };

      const isValid = await verifyTicket(tamperedTicket, publicKeyJwk);

      expect(isValid).toBe(false);
    });

    it('should reject a ticket with wrong signature', async () => {
      const { privateKeyJwk, publicKeyJwk } = await generateKeyPair();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString(),
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Replace signature with invalid one
      const invalidTicket = { ...ticket, signature: 'invalid-signature-data' };

      const isValid = await verifyTicket(invalidTicket, publicKeyJwk);

      expect(isValid).toBe(false);
    });
  });

  describe('createTicketPayload', () => {
    it('should create a valid ticket payload', () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true, inventory: true },
        limits: { devices: 5, users: 10 },
        validUntil,
      });

      expect(payload.v).toBe(1);
      expect(payload.kid).toBe('key-1');
      expect(payload.bid).toBe('biz-123');
      expect(payload.planId).toBe('premium');
      expect(payload.planVersion).toBe(1);
      expect(payload.state).toBe('PAID');
      expect(payload.capabilities).toEqual({ pos: true, inventory: true });
      expect(payload.limits).toEqual({ devices: 5, users: 10 });
      expect(payload.validUntil).toBe(validUntil);
      expect(payload.freezeAt).toBeNull();
    });

    it('should include freezeAt when provided', () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
      const freezeAt = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'key-1',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'EXPIRING',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
        freezeAt,
      });

      expect(payload.freezeAt).toBe(freezeAt);
    });
  });
});
