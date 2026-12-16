import { expect } from 'chai';
import { hashPhone, hashPhoneLegacy, isValidE164 } from '../src/lib/phone-hash';
import { buildUnassignedTrialSubscription, computeStatus } from '../src/lib/subscription-service';
import { buildAuditLogEntry } from '../src/lib/audit-service';
import { requireCapability, requireSuperAdmin } from '../src/middleware/auth';
import { authenticatePosUser } from '../src/middleware/pos-user-auth';
import { DEFAULT_SUPER_ADMIN_EMAIL, isDefaultSuperAdminDoc } from '../src/lib/admin-service';
import { resolveReports } from '../src/lib/report-policy';
import { getPublicTicketJwks } from '../src/lib/ticket-service';
import * as crypto from 'crypto';
import { rateLimit, resetRateLimiterForTests } from '../src/middleware/rate-limit';
import { compareSemver, sanitizeInputs, securityHeaders } from '../src/middleware/sanitize';
import { evaluateBusinessDiagnostics } from '../src/lib/business-diagnostics';
import { activeAccessOverrides } from '../src/lib/access-overrides';
import { canPurgeBusiness } from '../src/lib/business-service';
import { matchesBroadcastTarget } from '../src/lib/broadcast-target';
import { deviceMetadata, normalizeSupportCommandStatus, parseDiagnostic } from '../src/lib/device-support';
import { resolveEffectivePolicyFromRules } from '../src/lib/app-rollout-service';
import { isAppBelowMinimum } from '../src/lib/client-app-policy';
import { isEligibleSaleForTotals } from '../src/lib/report-service';
import type { AppRolloutRuleDoc } from '../src/types';

describe('Functions Core Security & Logic', () => {
  describe('admin recovery and device support', () => {
    const now = new Date('2026-12-11T10:00:00.000Z');
    it('keeps an exception active until its exact expiry and blocks purge before its recovery deadline', () => {
      const exception = { limits: { deviceLimit: 7 }, expiresAt: now.toISOString() };
      expect(activeAccessOverrides(exception, now.getTime() - 1)).to.equal(exception);
      expect(activeAccessOverrides(exception, now.getTime())).to.equal(undefined);
      const trash = { movedAt: '2026-11-11T10:00:00.000Z', purgeAfter: now.toISOString(), previousStatus: 'ACTIVE' as const };
      expect(canPurgeBusiness(undefined, now.getTime())).to.equal(false);
      expect(canPurgeBusiness(trash, now.getTime() - 1)).to.equal(false);
      expect(canPurgeBusiness(trash, now.getTime())).to.equal(true);
    });

    it('keeps device-scoped broadcasts within the selected business, device and user', () => {
      const target = { targetBusinessId: 'business', targetDeviceId: 'device', targetUid: 'operator' };
      const recipient = { businessId: 'business', deviceId: 'device', uid: 'operator' };
      expect(matchesBroadcastTarget(target, recipient)).to.equal(true);
      expect(matchesBroadcastTarget(target, { ...recipient, businessId: 'other' })).to.equal(false);
      expect(matchesBroadcastTarget(target, { ...recipient, deviceId: undefined })).to.equal(false);
      expect(matchesBroadcastTarget(target, { ...recipient, uid: 'other' })).to.equal(false);
    });

    it('keeps diagnostic failure and skipped results distinct and validates device metadata', () => {
      const diagnostic = {
        referenceId: 'support-ref-1', occurredAt: now.toISOString(),
        checks: [{ id: 'entitlements', status: 'FAILED', httpStatus: 403, detail: 'Workspace access denied' },
          { id: 'push', status: 'SKIPPED', detail: 'Permission unavailable' }],
      };
      expect(parseDiagnostic(diagnostic, now).checks).to.deep.include(diagnostic.checks[0]);
      expect(parseDiagnostic(diagnostic, now).checks[1].status).to.equal('SKIPPED');
      expect(() => parseDiagnostic({ ...diagnostic, checks: [diagnostic.checks[0], diagnostic.checks[0]] }, now))
        .to.throw('Invalid diagnostic check');
      expect(deviceMetadata({ model: ' Test phone ', appVersionCode: '15', androidSdkInt: -2 }))
        .to.include({ model: 'Test phone', appVersionCode: 15, androidSdkInt: undefined });
      expect(normalizeSupportCommandStatus('REJECTED')).to.equal('FAILED');
      expect(normalizeSupportCommandStatus('COMPLETED')).to.equal('APPLIED');
      expect(normalizeSupportCommandStatus('UNKNOWN')).to.equal(null);
      const mapReport = parseDiagnostic({ network: { ok: true, detail: 'Reachable' }, push: 'SKIPPED' }, now, 'cmd-support-123');
      expect(mapReport.referenceId).to.equal('cmd-support-123');
      expect(mapReport.checks).to.deep.include({ id: 'network', status: 'PASSED', detail: 'Reachable' });
      expect(mapReport.checks).to.deep.include({ id: 'push', status: 'SKIPPED', detail: 'SKIPPED' });
    });
  });

  describe('phone-hash', () => {
    it('validates E.164 numbers properly', () => {
      expect(isValidE164('+918072167070')).to.equal(true);
      expect(isValidE164('918072167070')).to.equal(false);
      expect(isValidE164('+0123456789')).to.equal(false);
    });

    it('produces deterministic HMAC-SHA-256 hashes distinct from legacy SHA-256', () => {
      const hmac = hashPhone('+918072167070');
      const hmac2 = hashPhone('+918072167070');
      const legacy = hashPhoneLegacy('+918072167070');

      expect(hmac).to.have.lengthOf(64);
      expect(hmac).to.equal(hmac2);
      expect(hmac).to.not.equal(legacy);
    });
  });

  describe('computeStatus', () => {
    const baseSub = {
      id: 'biz_1',
      businessId: 'biz_1',
      planId: 'MONTHLY',
      planVersion: 1,
      startsAt: new Date(Date.now() - 10 * 86_400_000).toISOString(),
      createdAt: new Date().toISOString(),
      updatedAt: new Date().toISOString(),
      createdBy: 'admin_1',
    };

    it('returns TRIAL while trialEndsAt is in the future', () => {
      const status = computeStatus({
        ...baseSub,
        expiresAt: new Date(Date.now() + 30 * 86_400_000).toISOString(),
        trialEndsAt: new Date(Date.now() + 2 * 86_400_000).toISOString(),
      });
      expect(status).to.equal('TRIAL');
    });

    it('returns FROZEN when expiresAt is in the past', () => {
      const status = computeStatus({
        ...baseSub,
        expiresAt: new Date(Date.now() - 1000).toISOString(),
      });
      expect(status).to.equal('FROZEN');
    });

    it('returns EXPIRING only within last 3 days, keeping 7-day weekly plans PAID initially', () => {
      const weeklyStartStatus = computeStatus({
        ...baseSub,
        expiresAt: new Date(Date.now() + 7 * 86_400_000).toISOString(),
      });
      expect(weeklyStartStatus).to.equal('PAID');

      const status = computeStatus({
        ...baseSub,
        expiresAt: new Date(Date.now() + 3 * 86_400_000).toISOString(),
      });
      expect(status).to.equal('EXPIRING');
    });

    it('returns PAID when active beyond 7 days', () => {
      const status = computeStatus({
        ...baseSub,
        expiresAt: new Date(Date.now() + 20 * 86_400_000).toISOString(),
      });
      expect(status).to.equal('PAID');
    });

    it('handles future-scheduled plans and 2-minute short test expiry schedules', () => {
      const now = Date.now();
      const scheduledFuture = computeStatus({
        ...baseSub,
        startsAt: new Date(now + 60_000).toISOString(),
        expiresAt: new Date(now + 180_000).toISOString(),
      });
      expect(scheduledFuture).to.equal('FROZEN');

      const shortActive = computeStatus({
        ...baseSub,
        startsAt: new Date(now - 20_000).toISOString(),
        expiresAt: new Date(now + 100_000).toISOString(),
      });
      expect(shortActive).to.equal('PAID');

      const shortExpiring = computeStatus({
        ...baseSub,
        startsAt: new Date(now - 100_000).toISOString(),
        expiresAt: new Date(now + 20_000).toISOString(),
      });
      expect(shortExpiring).to.equal('EXPIRING');
    });
  });

  describe('auth middleware', () => {
    const makeRes = () => {
      const out: any = { statusCode: 200, body: null };
      out.status = (code: number) => {
        out.statusCode = code;
        return out;
      };
      out.json = (payload: any) => {
        out.body = payload;
        return out;
      };
      out.setHeader = () => undefined;
      return out;
    };

    it('allows wildcard capability and blocks missing capability', () => {
      let called = false;
      const reqWildcard: any = { admin: { capabilities: ['*'], role: 'SUPER_ADMIN' } };
      requireCapability('biz.create')(reqWildcard, makeRes(), () => {
        called = true;
      });
      expect(called).to.equal(true);

      let deniedCalled = false;
      const resDenied = makeRes();
      const reqLimited: any = { admin: { capabilities: ['biz.list'], role: 'WORKER' } };
      requireCapability('biz.create')(reqLimited, resDenied, () => {
        deniedCalled = true;
      });
      expect(deniedCalled).to.equal(false);
      expect(resDenied.statusCode).to.equal(403);
    });

    it('enforces requireSuperAdmin strictly', () => {
      const resDenied = makeRes();
      let called = false;
      requireSuperAdmin({ admin: { role: 'SUB_ADMIN' } } as any, resDenied, () => {
        called = true;
      });
      expect(called).to.equal(false);
      expect(resDenied.statusCode).to.equal(403);
    });

    it('rejects missing bearer token on POS client auth middleware', async () => {
      const resDenied = makeRes();
      let called = false;
      await authenticatePosUser({ headers: {} } as any, resDenied, () => {
        called = true;
      });
      expect(called).to.equal(false);
      expect(resDenied.statusCode).to.equal(401);
    });
  });

  describe('rateLimit middleware', () => {
    beforeEach(() => resetRateLimiterForTests());

    it('allows requests under limit and returns 429 when exceeded', async () => {
      const limiter = rateLimit({ keyPrefix: 'test', maxRequests: 2, windowMs: 60_000 });
      const req: any = { adminUid: 'admin_1', ip: '127.0.0.1', headers: {} };
      const headers: Record<string, string> = {};
      const makeRes = () => {
        const res: any = { statusCode: 200, body: null };
        res.setHeader = (k: string, v: string) => {
          headers[k] = v;
        };
        res.status = (code: number) => {
          res.statusCode = code;
          return res;
        };
        res.json = (payload: any) => {
          res.body = payload;
          return res;
        };
        return res;
      };

      let hits = 0;
      await limiter(req, makeRes(), () => { hits += 1; });
      await limiter(req, makeRes(), () => { hits += 1; });
      expect(hits).to.equal(2);

      const thirdRes = makeRes();
      await limiter(req, thirdRes, () => { hits += 1; });
      expect(hits).to.equal(2);
      expect(thirdRes.statusCode).to.equal(429);
      expect(headers['Retry-After']).to.be.a('string');
    });
  });

  describe('default super admin protection', () => {
    it('identifies default super admin by flag or configured email', () => {
      if (DEFAULT_SUPER_ADMIN_EMAIL) {
        expect(isDefaultSuperAdminDoc({ email: DEFAULT_SUPER_ADMIN_EMAIL.toUpperCase() })).to.equal(true);
      }
      expect(isDefaultSuperAdminDoc({ email: 'other@example.com', isDefaultSuperAdmin: true })).to.equal(true);
      expect(isDefaultSuperAdminDoc({ email: 'secondary@example.com', isDefaultSuperAdmin: false })).to.equal(false);
    });
  });

  describe('report access policy', () => {
    it('keeps business overrides local and applies parent restrictions to all tax components', () => {
      const tax = 'pos.reports.finance_accounting.tax_summary';
      const plan = { 'pos.reports': true, [tax + '.gstr_3b']: false };
      const restricted = resolveReports(plan, { [tax]: false, [tax + '.gstr_1']: true });
      expect(restricted[tax + '.gstr_1'].allowed).to.equal(false);
      expect(restricted[tax + '.export'].allowed).to.equal(false);
      expect(restricted['pos.reports.sales_customers.sales_report'].allowed).to.equal(true);
      const unchanged = resolveReports(plan);
      expect(unchanged[tax + '.gstr_1'].allowed).to.equal(true);
      expect(unchanged[tax + '.gstr_3b'].allowed).to.equal(false);
      expect(resolveReports(plan, { 'pos.reports': false })[tax].allowed).to.equal(false);
    });
  });

  describe('ES256 ticket JWKS export', () => {
    it('derives public P-256 JWK without exposing private key material', () => {
      const { privateKey } = crypto.generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
      const pem = privateKey.export({ type: 'pkcs8', format: 'pem' }).toString();
      const prev = process.env.TICKET_ES256_PRIVATE_KEY;
      process.env.TICKET_ES256_PRIVATE_KEY = pem;
      try {
        const res = getPublicTicketJwks();
        expect(res.jwks).to.have.lengthOf(1);
        expect(res.jwks[0].kty).to.equal('EC');
        expect(res.jwks[0].crv).to.equal('P-256');
        expect(res.jwks[0].alg).to.equal('ES256');
        expect((res.jwks[0] as any).d).to.equal(undefined);
        expect(res.keys[res.jwks[0].kid]).to.deep.equal(res.jwks[0]);
      } finally {
        if (prev === undefined) {
          delete process.env.TICKET_ES256_PRIVATE_KEY;
        } else {
          process.env.TICKET_ES256_PRIVATE_KEY = prev;
        }
      }
    });
  });

  describe('unassigned trial fallback', () => {
    it('represents a business without a subscription doc as TRIAL', () => {
      const sub = buildUnassignedTrialSubscription('biz_android_1', {
        displayName: 'First Cry',
        businessPhone: '8925624885',
        planTier: 'FREE',
        status: 'ACTIVE',
        createdAt: { _seconds: Math.floor((Date.now() - 86_400_000) / 1000), _nanoseconds: 0 },
      });
      expect(sub.businessId).to.equal('biz_android_1');
      expect(sub.status).to.equal('TRIAL');
      expect(sub.planId).to.equal('FREE');
      expect(sub.isUnassignedTrial).to.equal(true);
      expect(sub.planName).to.include('Trial');
    });

    it('expires the unassigned trial seven days after business creation', () => {
      const start = new Date(Date.now() - 8 * 24 * 60 * 60 * 1000).toISOString();
      expect(buildUnassignedTrialSubscription('old_trial', { createdAt: start }).status).to.equal('FROZEN');
    });
  });

  describe('audit log entry sanitization', () => {
    it('omits undefined before/after/metadata properties for Firestore compatibility', () => {
      const entry = buildAuditLogEntry({
        adminUid: 'admin_1',
        adminEmail: 'root@example.com',
        action: 'plan.delete',
        resourceType: 'plan',
        resourceId: 'PRO',
        before: { planId: 'PRO' },
      });
      expect(Object.prototype.hasOwnProperty.call(entry, 'after')).to.equal(false);
      expect(Object.prototype.hasOwnProperty.call(entry, 'metadata')).to.equal(false);
      expect(entry.before).to.deep.equal({ planId: 'PRO' });
    });
  });

  describe('securityHeaders, sanitizeInputs & compareSemver', () => {
    it('sets strict hardening headers on responses', () => {
      const headers: Record<string, string> = {};
      const res: any = {
        setHeader(k: string, v: string) {
          headers[k] = v;
        },
      };
      let nextCalled = false;
      securityHeaders({} as any, res, () => {
        nextCalled = true;
      });
      expect(nextCalled).to.equal(true);
      expect(headers['X-Content-Type-Options']).to.equal('nosniff');
      expect(headers['X-Frame-Options']).to.equal('DENY');
      expect(headers['Strict-Transport-Security']).to.include('max-age=');
    });

    it('blocks path traversal segments and strips prototype/operator keys', () => {
      let statusCode = 200;
      let payload: any;
      const blockedRes: any = {
        status(code: number) {
          statusCode = code;
          return this;
        },
        json(body: any) {
          payload = body;
          return this;
        },
      };
      let nextCalled = false;
      sanitizeInputs(
        { path: '/businesses/..%2Fadmins', body: {}, query: {} } as any,
        blockedRes,
        () => {
          nextCalled = true;
        },
      );
      expect(statusCode).to.equal(400);
      expect(nextCalled).to.equal(false);
      expect(payload?.success).to.equal(false);

      const reqObj: any = {
        path: '/businesses/biz_123/controls',
        body: {
          name: 'Valid\0Name',
          $where: '1 == 1',
          nested: { constructor: { evil: true }, ok: 42 },
        },
        query: { $ne: 'bad', phoneE164: '+918939889471' },
      };
      let passNext = false;
      sanitizeInputs(reqObj, blockedRes, () => {
        passNext = true;
      });
      expect(passNext).to.equal(true);
      expect(reqObj.body.name).to.equal('ValidName');
      expect(Object.prototype.hasOwnProperty.call(reqObj.body, '$where')).to.equal(false);
      expect(Object.prototype.hasOwnProperty.call(reqObj.body.nested, 'constructor')).to.equal(false);
      expect(reqObj.body.nested.ok).to.equal(42);
      expect(Object.prototype.hasOwnProperty.call(reqObj.query, '$ne')).to.equal(false);
      expect(reqObj.query.phoneE164).to.equal('+918939889471');
    });

    it('compares dotted semver versions accurately', () => {
      expect(compareSemver('1.0.0', '1.2.0')).to.equal(-1);
      expect(compareSemver('1.10.0', '1.2.0')).to.equal(1);
      expect(compareSemver('v2.1.0-beta', '2.1.0')).to.equal(0);
    });
  });

  describe('evaluateBusinessDiagnostics', () => {
    const basePolicy = {
      minSupportedAppVersion: '1.0.0',
      latestAppVersion: '1.2.0',
      forceUpdate: false,
      maintenanceMode: false,
      maintenanceMessage: '',
    };

    it('marks a fully wired synced business HEALTHY with zero broken or missing checks', () => {
      const nowMs = Date.UTC(2026, 11, 7, 10, 0, 0);
      const res = evaluateBusinessDiagnostics({
        businessId: 'biz_ok',
        nowMs,
        business: {
          status: 'ACTIVE',
          ownerUid: 'uid_owner_1',
          ownerEmail: 'owner@store.com',
          phone: '+919876543210',
          lastClientSync: {
            at: new Date(nowMs - 2 * 3_600_000).toISOString(),
            deviceId: 'android-1',
            appVersion: '1.2.0',
          },
        },
        account: {
          id: 'acc_1',
          businessId: 'biz_ok',
          email: 'owner@store.com',
          firebaseUid: 'uid_owner_1',
          status: 'ACTIVE',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin_1',
        },
        authUser: { uid: 'uid_owner_1', email: 'owner@store.com', disabled: false },
        members: [{ uid: 'uid_owner_1', role: 'OWNER', status: 'ACTIVE' }],
        devices: [{ deviceId: 'android-1', uid: 'uid_owner_1', lastSyncAt: new Date(nowMs).toISOString(), status: 'ACTIVE' }],
        ownerMembershipIndexed: true,
        subscription: {
          id: 'biz_ok',
          businessId: 'biz_ok',
          planId: 'MONTHLY',
          planName: 'Monthly Plan',
          planVersion: 1,
          startsAt: '2026-12-01T00:00:00.000Z',
          expiresAt: '2027-01-01T00:00:00.000Z',
          status: 'PAID',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin_1',
        },
        unresolvedErrors: [],
        appPolicy: basePolicy,
      });

      expect(res.overallStatus).to.equal('HEALTHY');
      expect(res.score.passed).to.equal(res.score.total);
      expect(res.brokenConnections).to.have.lengthOf(0);
      expect(res.missingItems).to.have.lengthOf(0);
      expect(res.pillars.adminBackend.status).to.equal('CONNECTED');
      expect(res.pillars.cloud.status).to.equal('CONNECTED');
      expect(res.pillars.operations.status).to.equal('HEALTHY');
    });

    it('flags broken connections and missing items distinctly', () => {
      const nowMs = Date.UTC(2026, 11, 7, 10, 0, 0);
      const res = evaluateBusinessDiagnostics({
        businessId: 'biz_bad',
        nowMs,
        business: {
          status: 'ACTIVE',
          ownerUid: 'uid_owner_2',
          ownerEmail: 'owner2@store.com',
          phone: '9876543210',
        },
        account: {
          id: 'acc_2',
          businessId: 'biz_bad',
          email: 'owner2@store.com',
          firebaseUid: 'uid_owner_2',
          status: 'DISABLED',
          createdAt: '2026-12-01T00:00:00.000Z',
          updatedAt: '2026-12-01T00:00:00.000Z',
          createdBy: 'admin_1',
        },
        authUser: { uid: 'uid_owner_2', email: 'owner2@store.com', disabled: true },
        members: [],
        devices: [],
        ownerMembershipIndexed: false,
        subscription: {
          id: 'biz_bad',
          businessId: 'biz_bad',
          planId: 'FREE',
          planName: 'Free Trial',
          planVersion: 1,
          startsAt: '2026-11-01T00:00:00.000Z',
          expiresAt: '2026-11-08T00:00:00.000Z',
          status: 'FROZEN',
          isUnassignedTrial: true,
          createdAt: '2026-11-01T00:00:00.000Z',
          updatedAt: '2026-11-01T00:00:00.000Z',
          createdBy: 'pos',
        },
        unresolvedErrors: [{ severity: 'FATAL' }],
        appPolicy: basePolicy,
      });

      expect(res.overallStatus).to.equal('DISCONNECTED');
      expect(res.brokenConnections.map((c) => c.id)).to.include.members([
        'firebase_auth_account',
        'subscription_state',
        'telemetry_errors',
      ]);
      expect(res.missingItems.map((c) => c.id)).to.include.members([
        'client_ack',
        'registered_devices',
        'cloud_membership',
        'contact_directory',
      ]);
    });
  });

  describe('resolveEffectivePolicyFromRules', () => {
    const base = {
      minSupportedAppVersion: '1.0.0',
      latestAppVersion: '1.0.0',
      forceUpdate: false,
      maintenanceMode: false,
      maintenanceMessage: '',
    };

    it('requires a reported build when a numeric minimum is set and otherwise checks the version name', () => {
      const policy = { ...base, minVersionCode: 10002 };
      expect(isAppBelowMinimum(policy, '1.0.0', 10001)).to.equal(true);
      expect(isAppBelowMinimum(policy, '1.0.0', 10002)).to.equal(false);
      expect(isAppBelowMinimum(policy, '1.0.0')).to.equal(true);
      expect(isAppBelowMinimum(policy, '0.9.9', 10002)).to.equal(true);
      expect(isAppBelowMinimum(base, '1.0.0')).to.equal(false);
    });

    it('raises the build minimum for forced rollouts and keeps the baseline minimum for optional rollouts', () => {
      const downloadUrl = 'https://updates.example.com/markos/1.5.0';
      const policy = { ...base, minVersionCode: 10002 };
      const forceRule: AppRolloutRuleDoc = {
        id: 'roll_build',
        releaseId: 'rel_150',
        versionName: '1.5.0',
        versionCode: 10500,
        downloadUrl,
        mode: 'FORCE',
        targetAudience: 'ALL',
        active: true,
        triggeredAt: '2026-12-11T10:00:00.000Z',
        triggeredBy: 'admin@markos.test',
      };
      const client = { businessId: 'biz_1', subscriptionStatus: 'PAID' as const };
      const forced = resolveEffectivePolicyFromRules(policy, [forceRule], client);
      expect(forced).to.include({ minVersionCode: 10500, downloadUrl, updateUrl: downloadUrl });

      const optional = resolveEffectivePolicyFromRules(policy, [{ ...forceRule, mode: 'OPTIONAL' }], client);
      expect(optional).to.include({ minVersionCode: 10002, downloadUrl, updateUrl: downloadUrl });

      const updateUrl = 'https://updates.example.com/markos/required';
      const stricter = resolveEffectivePolicyFromRules({ ...policy, minVersionCode: 10600, updateUrl }, [forceRule], client);
      expect(stricter).to.include({ minVersionCode: 10600, downloadUrl: updateUrl, updateUrl });
    });

    it('applies FORCE rollout only to targeted TRIAL cohort while leaving PAID untouched', () => {
      const trialForceRule = {
        id: 'roll_trial',
        releaseId: 'rel_150',
        versionName: '1.5.0',
        mode: 'FORCE' as const,
        targetAudience: 'TRIAL' as const,
        active: true,
        triggeredAt: '2026-12-11T10:00:00.000Z',
        triggeredBy: 'admin@markos.test',
      };

      const trialEffective = resolveEffectivePolicyFromRules(base, [trialForceRule], {
        businessId: 'biz_1',
        deviceId: 'dev_1',
        subscriptionStatus: 'TRIAL',
      });
      expect(trialEffective.forceUpdate).to.equal(true);
      expect(trialEffective.minSupportedAppVersion).to.equal('1.5.0');
      expect(trialEffective.updateMode).to.equal('FORCE');

      const paidEffective = resolveEffectivePolicyFromRules(base, [trialForceRule], {
        businessId: 'biz_2',
        deviceId: 'dev_2',
        subscriptionStatus: 'PAID',
      });
      expect(paidEffective.forceUpdate).to.equal(false);
      expect(paidEffective.minSupportedAppVersion).to.equal('1.0.0');
    });

    it('merges remoteFlags across layers without triggering forceUpdate for SILENT_CONFIG', () => {
      const rules: AppRolloutRuleDoc[] = [
        {
          id: 'roll_all',
          releaseId: 'rel_140',
          versionName: '1.4.0',
          mode: 'SILENT_CONFIG' as const,
          targetAudience: 'ALL' as const,
          remoteFlags: { newTheme: true, iconVariant: 'festive' },
          active: true,
          triggeredAt: '2026-12-11T09:00:00.000Z',
          triggeredBy: 'admin@markos.test',
        },
        {
          id: 'roll_biz',
          releaseId: 'rel_141',
          versionName: '1.4.1',
          mode: 'SILENT_CONFIG' as const,
          targetAudience: 'SPECIFIC_BUSINESS' as const,
          targetBusinessId: 'biz_vip',
          remoteFlags: { iconVariant: 'vip_gold' },
          active: true,
          triggeredAt: '2026-12-11T10:00:00.000Z',
          triggeredBy: 'admin@markos.test',
        },
      ];

      const res = resolveEffectivePolicyFromRules(base, rules, {
        businessId: 'biz_vip',
        subscriptionStatus: 'PAID',
      });
      expect(res.forceUpdate).to.equal(false);
      expect(res.updateMode).to.equal('SILENT_CONFIG');
      expect(res.latestAppVersion).to.equal('1.4.1');
      expect(res.remoteFlags).to.deep.equal({ newTheme: true, iconVariant: 'vip_gold' });
    });
  });

  describe('admin business report sale eligibility', () => {
    it('excludes VOIDED, CANCELLED, DELETED, REFUNDED, and DRAFT bills from totals while keeping COMPLETED and ADJUSTED', () => {
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'COMPLETED' })).to.equal(true);
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'ADJUSTED' })).to.equal(true);
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'VOIDED' })).to.equal(false);
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'CANCELLED' })).to.equal(false);
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'DELETED' })).to.equal(false);
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'REFUNDED' })).to.equal(false);
      expect(isEligibleSaleForTotals({ deletedFlag: false }, { status: 'DRAFT' })).to.equal(false);
      expect(isEligibleSaleForTotals({ deletedFlag: true }, { status: 'COMPLETED' })).to.equal(false);
    });
  });
});
