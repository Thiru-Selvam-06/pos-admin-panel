/**
 * Tests for ticket signing and verification
 * Validates against test vectors from contract/vectors/ticket.json
 */

import { describe, it, expect, beforeAll } from 'vitest';
import { signTicket, verifyTicket, createTicketPayload } from './ticket-signer';
import ticketVectors from '../../../../contract/vectors/ticket.json';

describe('Ticket Service', () => {
  let privateKeyJwk: JsonWebKey;
  let publicKeyJwk: JsonWebKey;

  beforeAll(async () => {
    // Generate test key pair for ES256
    const keyPair = await crypto.subtle.generateKey(
      {
        name: 'ECDSA',
        namedCurve: 'P-256',
      },
      true,
      ['sign', 'verify']
    ) as CryptoKeyPair;

    privateKeyJwk = await crypto.subtle.exportKey('jwk', keyPair.privateKey) as JsonWebKey;
    publicKeyJwk = await crypto.subtle.exportKey('jwk', keyPair.publicKey) as JsonWebKey;
  });

  describe('Ticket Signing', () => {
    ticketVectors.vectors.forEach((vector) => {
      it(`should sign ${vector.name}`, async () => {
        const payload = createTicketPayload({
          keyId: vector.payload.kid,
          businessId: vector.payload.bid,
          planId: vector.payload.planId,
          planVersion: vector.payload.planVersion,
          state: vector.payload.state,
          capabilities: vector.payload.capabilities,
          limits: vector.payload.limits,
          validUntil: vector.payload.validUntil,
          freezeAt: vector.payload.freezeAt,
        });

        const ticket = await signTicket(payload, privateKeyJwk);

        // Verify structure
        expect(ticket.v).toBe(1);
        expect(ticket.kid).toBe(vector.payload.kid);
        expect(ticket.bid).toBe(vector.payload.bid);
        expect(ticket.planId).toBe(vector.payload.planId);
        expect(ticket.planVersion).toBe(vector.payload.planVersion);
        expect(ticket.state).toBe(vector.payload.state);
        expect(ticket.capabilities).toEqual(vector.payload.capabilities);
        expect(ticket.limits).toEqual(vector.payload.limits);
        expect(ticket.signature).toBeDefined();
        expect(ticket.signature.length).toBeGreaterThan(0);
        expect(ticket.nonce).toBeDefined();
        expect(ticket.issuedAt).toBeDefined();
        expect(ticket.mustSyncBefore).toBeDefined();

        // Verify signature is valid
        const isValid = await verifyTicket(ticket, publicKeyJwk);
        expect(isValid).toBe(true);
      });
    });

    it('should include 72-hour mustSyncBefore window', async () => {
      const now = new Date();
      const validUntil = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      const issuedAt = new Date(ticket.issuedAt);
      const mustSyncBefore = new Date(ticket.mustSyncBefore);
      const diffHours = (mustSyncBefore.getTime() - issuedAt.getTime()) / (1000 * 60 * 60);

      expect(diffHours).toBeCloseTo(72, 0);
    });

    it('should include freezeAt when provided', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
      const freezeAt = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'EXPIRING',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
        freezeAt,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      expect(ticket.freezeAt).toBe(freezeAt);
    });

    it('should set freezeAt to null when not provided', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      expect(ticket.freezeAt).toBeNull();
    });

    it('should generate unique nonces', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload1 = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const payload2 = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      expect(payload1.nonce).not.toBe(payload2.nonce);
    });
  });

  describe('Ticket Verification', () => {
    it('should verify valid tickets', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true, inventory: true },
        limits: { devices: 5, users: 10 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);
      const isValid = await verifyTicket(ticket, publicKeyJwk);

      expect(isValid).toBe(true);
    });

    it('should reject expired tickets', async () => {
      const validUntil = new Date(Date.now() - 1000).toISOString(); // Expired 1 second ago

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);
      const isValid = await verifyTicket(ticket, publicKeyJwk);

      expect(isValid).toBe(false);
    });

    it('should reject tampered ticket payload', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Tamper with the ticket
      const tamperedTicket = { ...ticket, bid: 'different-biz' };

      const isValid = await verifyTicket(tamperedTicket, publicKeyJwk);

      expect(isValid).toBe(false);
    });

    it('should reject ticket with invalid signature', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Replace signature with invalid one
      const invalidTicket = { ...ticket, signature: 'invalid-signature-XYZ123' };

      const isValid = await verifyTicket(invalidTicket, publicKeyJwk);

      expect(isValid).toBe(false);
    });

    it('should reject ticket with wrong public key', async () => {
      // Generate a different key pair
      const differentKeyPair = await crypto.subtle.generateKey(
        { name: 'ECDSA', namedCurve: 'P-256' },
        true,
        ['sign', 'verify']
      ) as CryptoKeyPair;
      const differentPublicKey = await crypto.subtle.exportKey('jwk', differentKeyPair.publicKey) as JsonWebKey;

      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Try to verify with wrong public key
      const isValid = await verifyTicket(ticket, differentPublicKey);

      expect(isValid).toBe(false);
    });

    it('should reject ticket with tampered capabilities', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true, inventory: false },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Tamper with capabilities
      const tamperedTicket = {
        ...ticket,
        capabilities: { pos: true, inventory: true }, // Changed from false to true
      };

      const isValid = await verifyTicket(tamperedTicket, publicKeyJwk);

      expect(isValid).toBe(false);
    });

    it('should reject ticket with tampered limits', async () => {
      const validUntil = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

      const payload = createTicketPayload({
        keyId: 'test-key',
        businessId: 'biz-123',
        planId: 'premium',
        planVersion: 1,
        state: 'PAID',
        capabilities: { pos: true },
        limits: { devices: 5 },
        validUntil,
      });

      const ticket = await signTicket(payload, privateKeyJwk);

      // Tamper with limits
      const tamperedTicket = {
        ...ticket,
        limits: { devices: 100 }, // Changed from 5 to 100
      };

      const isValid = await verifyTicket(tamperedTicket, publicKeyJwk);

      expect(isValid).toBe(false);
    });
  });

  describe('Offline validation tests from vectors', () => {
    ticketVectors.offlineTests.forEach((test) => {
      it(test.name, () => {
        const issuedAt = new Date(test.issuedAt);
        const mustSyncBefore = new Date(test.mustSyncBefore);
        const currentTime = new Date(test.currentTime);

        // Simulate offline validation logic
        const shouldAccept = currentTime < mustSyncBefore;

        expect(shouldAccept).toBe(test.expected === 'ACCEPT');
      });
    });
  });
});
