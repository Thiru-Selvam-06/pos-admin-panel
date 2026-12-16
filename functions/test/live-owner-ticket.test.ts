import {expect} from 'chai';
import * as crypto from 'crypto';
import {db} from '../src/lib/firebase-admin';
import {buildSignedTicketForBusiness} from '../src/lib/ticket-service';
import {buildUnassignedTrialSubscription, computeStatus, ensureBusinessRulePolicy} from '../src/lib/subscription-service';

describe('Live owner tickets and account/device binding', () => {
  const key = crypto.generateKeyPairSync('ec', {namedCurve:'prime256v1'});
  let originalCollection: any;
  let originalKey: string | undefined;
  let subscription: any;
  let business: any;
  let plan: any;
  beforeEach(() => {
    originalKey = process.env.TICKET_ES256_PRIVATE_KEY;
    process.env.TICKET_ES256_PRIVATE_KEY = key.privateKey.export({format:'pem',type:'pkcs8'}).toString();
    originalCollection = db.collection;
    business = {ownerUserId:'owner',status:'ACTIVE',createdAt:new Date().toISOString()};
    subscription = null;
    plan = null;
    (db as any).collection = (collection: string) => ({doc: () => ({get: async () => {
      const value = collection === 'businesses' ? business : collection === 'subscriptions' ? subscription : collection === 'plans' ? plan : null;
      return {exists:value !== null,data:() => value};
    }})});
  });
  afterEach(() => {
    (db as any).collection = originalCollection;
    if (originalKey === undefined) delete process.env.TICKET_ES256_PRIVATE_KEY;
    else process.env.TICKET_ES256_PRIVATE_KEY = originalKey;
  });

  it('gives a fresh trial all features and issues an ES256 ticket bound to the user and device', async () => {
    const result = await buildSignedTicketForBusiness('business',{uid:'owner',deviceId:'device-one'});
    expect(result.capabilities['pos.*']).to.equal(true);
    expect(result.limits.deviceLimit).to.be.at.least(2);
    const [header,payload,signature] = result.ticket.split('.');
    const decoded = JSON.parse(Buffer.from(payload,'base64url').toString());
    expect(decoded).to.include({iss:'markos-admin',aud:'markos-pos',sub:'owner',deviceId:'device-one',businessId:'business'});
    expect(decoded.exp - decoded.iat).to.be.at.most(72*3600);
    expect(crypto.verify('sha256',Buffer.from(header+'.'+payload),{key:key.publicKey,dsaEncoding:'ieee-p1363'},Buffer.from(signature,'base64url'))).to.equal(true);
  });

  it('allows all features by default for both owners and staff and blocks restricted sections across the whole business', async () => {
    subscription = {planId:'LIMITED',planVersion:1,expiresAt:new Date(Date.now()+10*86400000).toISOString()};
    const owner = await buildSignedTicketForBusiness('business',{uid:'owner',deviceId:'one'});
    const staff = await buildSignedTicketForBusiness('business',{uid:'staff',deviceId:'two'});
    expect(owner.capabilities['pos.*']).to.equal(true);
    expect(staff.capabilities['pos.*']).to.equal(true);
    expect(owner.capabilities['pos.inventory']).to.equal(true);
    expect(staff.capabilities['pos.inventory']).to.equal(true);
    expect(JSON.parse(Buffer.from(staff.ticket.split('.')[1],'base64url').toString()).sub).to.equal('staff');

    // Blocking a single section (e.g. Key Reports) on the business restricts both owner and staff
    // while leaving every non-blocked module allowed.
    business.accessOverrides = { capabilities: { 'pos.reports.overview.key_reports': false } };
    const blockedOwner = await buildSignedTicketForBusiness('business',{uid:'owner',deviceId:'one'});
    const blockedStaff = await buildSignedTicketForBusiness('business',{uid:'staff',deviceId:'two'});
    expect(blockedOwner.capabilities['pos.*']).to.equal(undefined);
    expect(blockedStaff.capabilities['pos.*']).to.equal(undefined);
    expect(blockedOwner.capabilities['pos.reports.overview.key_reports']).to.equal(false);
    expect(blockedStaff.capabilities['pos.reports.overview.key_reports']).to.equal(false);
    expect(blockedOwner.capabilities['pos.inventory']).to.equal(true);
    expect(blockedStaff.capabilities['pos.inventory']).to.equal(true);
    expect(blockedOwner.capabilities['pos.reports.overview.hero_summary']).to.equal(true);
    expect(blockedStaff.capabilities['pos.reports.overview.hero_summary']).to.equal(true);
  });

  it('does not grant owner feature access to suspended businesses or expired trials', async () => {
    business.status = 'SUSPENDED';
    let result = await buildSignedTicketForBusiness('business',{uid:'owner',deviceId:'one'});
    expect(result.state).to.equal('FROZEN');
    expect(result.capabilities['pos.*']).not.to.equal(true);
    business.status = 'ACTIVE';business.createdAt = new Date(Date.now()-8*86400000).toISOString();
    result = await buildSignedTicketForBusiness('business',{uid:'owner',deviceId:'one'});
    expect(result.state).to.equal('FROZEN');
    expect(result.capabilities['pos.*']).not.to.equal(true);
  });

  it('keeps explicit paid-plan ceilings identical for owners and staff', async () => {
    subscription = {planId:'LIMITED',planVersion:2,expiresAt:new Date(Date.now()+86400000).toISOString()};
    plan = {versions:[{version:1,capabilities:{'pos.*':true}},
      {version:2,capabilities:{'pos.billing':true}}]};
    for (const uid of ['owner','staff']) {
      const ticket = await buildSignedTicketForBusiness('business',{uid,deviceId:'phone'});
      expect(ticket.capabilities['pos.billing']).to.equal(true);
      expect(ticket.capabilities['pos.inventory']).to.equal(false);
      expect(ticket.capabilities['pos.*']).not.to.equal(true);
    }
    subscription.capabilities = {};
    expect((await buildSignedTicketForBusiness('business')).capabilities['pos.billing']).to.equal(false);
    subscription.capabilities = {'pos.*':true,'pos.billing':false};
    const denied = await buildSignedTicketForBusiness('business');
    expect(denied.capabilities['pos.billing']).to.equal(false);
    expect(denied.capabilities['pos.inventory']).to.equal(true);
  });

  it('enforces explicit report restrictions for an owner and limits an offline ticket to the exception expiry', async () => {
    const expiresAt = new Date(Date.now() + 180_000).toISOString();
    business.accessOverrides = { expiresAt, capabilities: { 'pos.reports': false } };
    const result = await buildSignedTicketForBusiness('business', { uid: 'owner', deviceId: 'one' });
    expect(result.requiresReportPolicy).to.equal(true);
    expect(result.capabilities['pos.*']).to.equal(undefined);
    expect(result.capabilities['pos.reports']).to.equal(false);
    expect(result.capabilities['pos.reports.finance_accounting.tax_summary']).to.equal(false);
    expect(result.mustSyncBefore).to.equal(expiresAt);
    business.accessOverrides.expiresAt = new Date(Date.now() - 1).toISOString();
    const refreshed = await buildSignedTicketForBusiness('business', { uid: 'owner', deviceId: 'one' });
    expect(refreshed.requiresReportPolicy).to.equal(false);
    expect(refreshed.capabilities['pos.reports']).to.equal(true);
  });

  it('expires unassigned trials and never lets a future trial date override an expired subscription', () => {
    const trial = buildUnassignedTrialSubscription('business',{createdAt:new Date(Date.now()-8*86400000).toISOString()});
    expect(trial.status).to.equal('FROZEN');
    expect(computeStatus({...trial,expiresAt:'invalid'})).to.equal('FROZEN');
    expect(computeStatus({...trial,trialEndsAt:new Date(Date.now()+86400000).toISOString()})).to.equal('FROZEN');
  });

  it('materializes trial expiry for rules without extending its start or rewriting history', async () => {
    const originalTransaction = db.runTransaction;
    const started = new Date(Date.now()-8*86400000).toISOString();
    business.createdAt = started;
    const history = {amount:500}; business.history = history;
    let writes = 0;
    (db as any).runTransaction = async (action: any) => action({
      getAll: async () => [{id:'business',exists:true,data:()=>business},{exists:false}],
      update: (_ref: any, value: any) => { writes++; Object.assign(business,value); },
    });
    try {
      await ensureBusinessRulePolicy('business');
      expect(business.subscriptionEnforcementEnabled).to.equal(true);
      expect(business.subscriptionRequired).to.equal(false);
      expect(business.subscriptionStatus).to.equal('FROZEN');
      expect(business.subscriptionExpiresAtMs).to.equal(Date.parse(started)+7*86400000);
      expect(business.createdAt).to.equal(started);
      expect(business.history).to.equal(history);
      await ensureBusinessRulePolicy('business');
      expect(writes).to.equal(1);
    } finally { (db as any).runTransaction = originalTransaction; }
  });
});
