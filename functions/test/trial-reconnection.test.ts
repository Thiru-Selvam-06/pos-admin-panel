import { expect } from 'chai';
import { generateKeyPairSync } from 'crypto';
import { Timestamp } from 'firebase-admin/firestore';
import { db } from '../src/lib/firebase-admin';
import { buildBusinessRulePolicy } from '../src/lib/subscription-service';
import { buildSignedTicketForBusiness } from '../src/lib/ticket-service';

describe('Ticket refresh across trial expiry and paid activation', () => {
  const day = 86_400_000;
  const registration = Date.parse('2026-10-01T12:34:56.725Z');
  const expiry = registration + 7 * day;
  const business = Object.freeze({ status: 'ACTIVE', createdAt: Timestamp.fromMillis(registration) });
  const key = generateKeyPairSync('ec', { namedCurve: 'prime256v1' }).privateKey
    .export({ type: 'pkcs8', format: 'pem' }).toString();

  it('keeps one registration deadline across devices and restores the paid plan on reconnect', async () => {
    const collection = db.collection;
    const clock = Date.now;
    const previousKey = process.env.TICKET_ES256_PRIVATE_KEY;
    let now = registration;
    let subscription: Record<string, unknown> | undefined;
    const plan = { versions: [{ version: 1, capabilities: { 'pos.*': true, 'pos.loyalty': false } }] };
    const ticket = (uid: string, deviceId: string) =>
      buildSignedTicketForBusiness('demo-business', { uid, deviceId });
    try {
      process.env.TICKET_ES256_PRIVATE_KEY = key;
      Date.now = () => now;
      (db as any).collection = (name: string) => ({
        doc: () => ({ get: async () => {
          const records: Record<string, unknown> = { businesses: business, subscriptions: subscription, plans: plan };
          if (!(name in records)) throw new Error('Unexpected collection: ' + name);
          return { exists: records[name] !== undefined, data: () => records[name] };
        } }),
      });
      const owner = await ticket('owner', 'phone-1');
      expect(owner.state).to.equal('TRIAL');
      expect(owner.capabilities['pos.*']).to.equal(true);
      now = expiry - 5 * 60_000;
      for (const [uid, device] of [['cashier-a', 'phone-2'], ['cashier-b', 'phone-3']]) {
        const staff = await ticket(uid, device);
        const claims = JSON.parse(Buffer.from(staff.ticket.split('.')[1], 'base64url').toString());
        expect(claims).to.include({ sub: uid, deviceId: device, state: 'TRIAL' });
        expect(Date.parse(staff.mustSyncBefore)).to.equal(expiry);
        expect(Date.parse(claims.freezeAt)).to.equal(expiry);
      }
      now = expiry;
      expect(buildBusinessRulePolicy('demo-business', business, null).subscriptionStatus).to.equal('FROZEN');
      const expired = await ticket('cashier-a', 'replacement-phone');
      expect(expired.state).to.equal('FROZEN');
      expect(expired.capabilities['pos.billing']).to.equal(false);

      now += day;
      subscription = { planId: 'PAID-LIMITED', planVersion: 1, startsAt: new Date(now).toISOString(),
        expiresAt: new Date(now + 30 * day).toISOString() };
      const renewed = await ticket('cashier-b', 'phone-3');
      expect(renewed.state).to.equal('PAID');
      expect(renewed.capabilities['pos.billing']).to.equal(true);
      expect(renewed.capabilities['pos.loyalty']).to.equal(false);
      expect(business.createdAt.toMillis()).to.equal(registration);
    } finally {
      (db as any).collection = collection;
      Date.now = clock;
      if (previousKey === undefined) delete process.env.TICKET_ES256_PRIVATE_KEY;
      else process.env.TICKET_ES256_PRIVATE_KEY = previousKey;
    }
  });
});
