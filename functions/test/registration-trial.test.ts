import {expect} from 'chai';
import {Timestamp} from 'firebase-admin/firestore';
import {buildUnassignedTrialSubscription,buildBusinessRulePolicy} from '../src/lib/subscription-service';
import {buildSignedTicketForBusiness} from '../src/lib/ticket-service';
import {db} from '../src/lib/firebase-admin';
import {generateKeyPairSync} from 'crypto';

describe('Registration trial boundary', () => {
  const start = Date.parse('2026-11-01T20:15:30.723Z');
  const end = start + 7*86400000;
  const key = generateKeyPairSync('ec',{namedCurve:'prime256v1'}).privateKey.export({format:'pem',type:'pkcs8'}).toString();
  for (const [label,now,expected] of [
    ['registration',start,'TRIAL'],['day seven',end-1,'TRIAL'],['expiry',end,'FROZEN'],
    ['later login',end+86400000,'FROZEN'],['missing date',start,'FROZEN']
  ] as const) it(label, async () => {
    const clock=Date.now, collection=db.collection, secret=process.env.TICKET_ES256_PRIVATE_KEY;
    const biz={status:'ACTIVE',createdAt:label==='missing date'?undefined:Timestamp.fromMillis(start)};
    try {
      Date.now=()=>now;
      process.env.TICKET_ES256_PRIVATE_KEY=key;
      (db as any).collection=(name:string)=>({doc:()=>({get:async()=>({exists:name==='businesses',data:()=>biz})})});
      const trial=buildUnassignedTrialSubscription('business',biz);
      const policy=buildBusinessRulePolicy('business',biz,null);
      const ticket=await buildSignedTicketForBusiness('business',{uid:'employee',deviceId:'device'});
      expect(trial.status).to.equal(expected);
      expect(policy.subscriptionStatus).to.equal(expected);
      expect(ticket.state).to.equal(expected);
      expect(ticket.capabilities['pos.billing']).to.equal(expected==='TRIAL');
      const payload=JSON.parse(Buffer.from(ticket.ticket.split('.')[1],'base64url').toString());
      expect(payload.freezeAt).to.equal(trial.expiresAt);
      if(biz.createdAt) expect(policy.subscriptionExpiresAtMs).to.equal(end);
    } finally {
      Date.now=clock;
      (db as any).collection=collection;
      if(secret===undefined) delete process.env.TICKET_ES256_PRIVATE_KEY;
      else process.env.TICKET_ES256_PRIVATE_KEY=secret;
    }
  });
});
