import { randomUUID } from 'node:crypto';
import { getMessaging, type Message } from 'firebase-admin/messaging';
import type {
  AppReleaseDoc,
  AppRolloutAudience,
  AppRolloutMode,
  AppRolloutRuleDoc,
  ClientAppPolicyDoc,
  SubscriptionStatus,
} from '../types';
import { writeAuditLog } from './audit-service';
import { getClientAppPolicy } from './business-service';
import { compareSemver } from '../middleware/sanitize';
import { auth, db } from './firebase-admin';
import { getSubscription } from './subscription-service';
import { appUpdateUrl, validVersionCode } from './client-app-policy';

const RELEASES_COL = 'appReleases';
const ROLLOUTS_COL = 'appRollouts';
const PUSH_DEVICES_COL = 'posPushDevices';
const SEMVER_RE = /^\d+\.\d+\.\d+$/;
const VALID_MODES: AppRolloutMode[] = ['SILENT_CONFIG', 'OPTIONAL', 'FORCE'];
const VALID_AUDIENCES: AppRolloutAudience[] = [
  'ALL',
  'TRIAL',
  'PAID',
  'SPECIFIC_BUSINESS',
  'SPECIFIC_DEVICE',
];

function sanitizeFlags(
  raw: unknown,
): Record<string, boolean | string | number> | undefined {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return undefined;
  const out: Record<string, boolean | string | number> = {};
  for (const [k, v] of Object.entries(raw)) {
    const key = k.trim();
    if (!key || key.length > 64 || !/^[\w.-]+$/.test(key)) continue;
    if (typeof v === 'boolean') {
      out[key] = v;
    } else if (typeof v === 'number' && Number.isFinite(v)) {
      out[key] = v;
    } else if (typeof v === 'string') {
      out[key] = v.trim().slice(0, 200);
    }
  }
  return Object.keys(out).length > 0 ? out : undefined;
}

function sanitizeUrl(raw: unknown): string | undefined {
  if (typeof raw !== 'string') return undefined;
  const trimmed = raw.trim();
  if (!trimmed) return undefined;
  const url = appUpdateUrl(trimmed);
  if (!url) throw new Error('Download/Store URL must be a valid HTTPS link of up to 500 characters');
  return url;
}

export async function listAppReleases(): Promise<AppReleaseDoc[]> {
  const snap = await db.collection(RELEASES_COL).orderBy('createdAt', 'desc').limit(100).get();
  return snap.docs.map((doc) => ({ id: doc.id, ...(doc.data() as Omit<AppReleaseDoc, 'id'>) }));
}

export async function createAppRelease(
  payload: {
    versionName: string;
    versionCode?: number;
    releaseNotes?: string;
    downloadUrl?: string;
    remoteFlags?: Record<string, boolean | string | number>;
  },
  adminUid: string,
  adminEmail: string,
): Promise<AppReleaseDoc> {
  const versionName = String(payload.versionName || '').trim();
  if (!SEMVER_RE.test(versionName)) {
    throw new Error('Version must be in semantic X.Y.Z format (e.g., 1.5.0)');
  }
  const versionCode =
    payload.versionCode !== undefined && Number.isInteger(Number(payload.versionCode)) && Number(payload.versionCode) > 0
      ? Number(payload.versionCode)
      : undefined;
  const downloadUrl = sanitizeUrl(payload.downloadUrl);
  const releaseNotes =
    typeof payload.releaseNotes === 'string' && payload.releaseNotes.trim()
      ? payload.releaseNotes.trim().slice(0, 600)
      : undefined;
  const remoteFlags = sanitizeFlags(payload.remoteFlags);

  const now = new Date().toISOString();
  const ref = db.collection(RELEASES_COL).doc();
  const doc: AppReleaseDoc = {
    id: ref.id,
    versionName,
    ...(versionCode !== undefined && { versionCode }),
    ...(releaseNotes !== undefined && { releaseNotes }),
    ...(downloadUrl !== undefined && { downloadUrl }),
    ...(remoteFlags !== undefined && { remoteFlags }),
    status: 'ACTIVE',
    createdAt: now,
    updatedAt: now,
    createdBy: adminEmail,
  };

  await ref.set(doc);
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'config.release.create',
    resourceType: 'config',
    resourceId: ref.id,
    after: doc,
  });

  return doc;
}

export async function deleteAppRelease(
  releaseId: string,
  adminUid: string,
  adminEmail: string,
): Promise<void> {
  const ref = db.collection(RELEASES_COL).doc(releaseId);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('App release not found');
  }
  const before = snap.data() as AppReleaseDoc;
  await ref.delete();
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'config.release.delete',
    resourceType: 'config',
    resourceId: releaseId,
    before,
  });
}

export async function listAppRollouts(): Promise<AppRolloutRuleDoc[]> {
  const snap = await db.collection(ROLLOUTS_COL).orderBy('triggeredAt', 'desc').limit(100).get();
  return snap.docs.map((doc) => ({ id: doc.id, ...(doc.data() as Omit<AppRolloutRuleDoc, 'id'>) }));
}

export async function triggerAppRollout(
  payload: {
    releaseId: string;
    mode: AppRolloutMode;
    targetAudience: AppRolloutAudience;
    targetBusinessId?: string;
    targetDeviceId?: string;
  },
  adminUid: string,
  adminEmail: string,
): Promise<AppRolloutRuleDoc> {
  const releaseId = String(payload.releaseId || '').trim();
  if (!releaseId) throw new Error('Select a release version');
  if (!VALID_MODES.includes(payload.mode)) {
    throw new Error('Invalid rollout mode');
  }
  if (!VALID_AUDIENCES.includes(payload.targetAudience)) {
    throw new Error('Invalid target audience');
  }

  const releaseSnap = await db.collection(RELEASES_COL).doc(releaseId).get();
  if (!releaseSnap.exists) {
    throw new Error('Selected release version was not found');
  }
  const release = { id: releaseSnap.id, ...(releaseSnap.data() as Omit<AppReleaseDoc, 'id'>) };

  const targetBusinessId =
    payload.targetAudience === 'SPECIFIC_BUSINESS' || payload.targetAudience === 'SPECIFIC_DEVICE'
      ? String(payload.targetBusinessId || '').trim()
      : undefined;
  const targetDeviceId =
    payload.targetAudience === 'SPECIFIC_DEVICE' ? String(payload.targetDeviceId || '').trim() : undefined;

  if ((payload.targetAudience === 'SPECIFIC_BUSINESS' || payload.targetAudience === 'SPECIFIC_DEVICE') && !targetBusinessId) {
    throw new Error('Business ID is required for business/device targeting');
  }
  if (payload.targetAudience === 'SPECIFIC_DEVICE' && !targetDeviceId) {
    throw new Error('Device ID is required for device targeting');
  }

  if (targetBusinessId) {
    const bizSnap = await db.collection('businesses').doc(targetBusinessId).get();
    if (!bizSnap.exists) throw new Error('Target business not found');
  }

  const now = new Date().toISOString();
  // Deactivate older active rules targeting the exact same scope + target so active policy stays deterministic
  const existingActive = await db.collection(ROLLOUTS_COL).where('active', '==', true).get();
  const batch = db.batch();
  for (const doc of existingActive.docs) {
    const prev = doc.data() as AppRolloutRuleDoc;
    if (
      prev.targetAudience === payload.targetAudience &&
      (prev.targetBusinessId || '') === (targetBusinessId || '') &&
      (prev.targetDeviceId || '') === (targetDeviceId || '')
    ) {
      batch.update(doc.ref, { active: false, deactivatedAt: now, deactivatedBy: adminEmail });
    }
  }

  const rolloutRef = db.collection(ROLLOUTS_COL).doc(randomUUID());
  const rule: AppRolloutRuleDoc = {
    id: rolloutRef.id,
    releaseId: release.id,
    versionName: release.versionName,
    ...(release.versionCode !== undefined && { versionCode: release.versionCode }),
    mode: payload.mode,
    targetAudience: payload.targetAudience,
    ...(targetBusinessId && { targetBusinessId }),
    ...(targetDeviceId && { targetDeviceId }),
    ...(release.downloadUrl && { downloadUrl: release.downloadUrl }),
    ...(release.releaseNotes && { releaseNotes: release.releaseNotes }),
    ...(release.remoteFlags && { remoteFlags: release.remoteFlags }),
    active: true,
    triggeredAt: now,
    triggeredBy: adminEmail,
  };
  batch.set(rolloutRef, rule);
  // Touch platformConfig/clientPolicy timestamp so connected Android snapshot listeners refresh /client/entitlements
  batch.set(
    db.collection('platformConfig').doc('clientPolicy'),
    { updatedAt: now, updatedBy: adminEmail },
    { merge: true },
  );
  await batch.commit();

  // Dispatch silent FCM data payload to eligible online devices
  const pushedCount = await dispatchRolloutPush(rule);
  if (pushedCount > 0) {
    await rolloutRef.update({ pushedCount });
    rule.pushedCount = pushedCount;
  }

  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'config.rollout.trigger',
    resourceType: 'config',
    resourceId: rule.id,
    after: rule,
  });

  return rule;
}

export async function deactivateAppRollout(
  rolloutId: string,
  adminUid: string,
  adminEmail: string,
): Promise<AppRolloutRuleDoc> {
  const ref = db.collection(ROLLOUTS_COL).doc(rolloutId);
  const snap = await ref.get();
  if (!snap.exists) {
    throw new Error('Rollout rule not found');
  }
  const before = snap.data() as AppRolloutRuleDoc;
  const now = new Date().toISOString();
  await ref.update({ active: false, deactivatedAt: now, deactivatedBy: adminEmail });
  await db.collection('platformConfig').doc('clientPolicy').set(
    { updatedAt: now, updatedBy: adminEmail },
    { merge: true },
  );

  const after: AppRolloutRuleDoc = { ...before, active: false, deactivatedAt: now, deactivatedBy: adminEmail };
  await writeAuditLog({
    adminUid,
    adminEmail,
    action: 'config.rollout.deactivate',
    resourceType: 'config',
    resourceId: rolloutId,
    before,
    after,
  });

  return after;
}

async function dispatchRolloutPush(rule: AppRolloutRuleDoc): Promise<number> {
  try {
    let query: FirebaseFirestore.Query = db.collection(PUSH_DEVICES_COL);
    if (rule.targetDeviceId) {
      query = query.where('deviceId', '==', rule.targetDeviceId);
    } else if (rule.targetBusinessId) {
      query = query.where('businessId', '==', rule.targetBusinessId);
    }
    const snap = await query.get();
    if (snap.empty) return 0;

    const uids = [...new Set(snap.docs.map((d) => String(d.get('uid') || '')).filter(Boolean))];
    if (uids.length === 0) return 0;
    const authRes = await auth.getUsers(uids.map((uid) => ({ uid })));
    const activeUids = new Set(authRes.users.filter((u) => !u.disabled).map((u) => u.uid));
    const bizEligibility = new Map<string, Promise<boolean>>();

    const isBizEligible = (businessId: string) => {
      const cached = bizEligibility.get(businessId);
      if (cached) return cached;
      const check = (async () => {
        const biz = await db.collection('businesses').doc(businessId).get();
        if (!biz.exists || ['ARCHIVED', 'SUSPENDED'].includes(String(biz.get('status') || ''))) {
          return false;
        }
        if (rule.targetAudience === 'ALL' || rule.targetAudience === 'SPECIFIC_BUSINESS' || rule.targetAudience === 'SPECIFIC_DEVICE') {
          return true;
        }
        const sub = await getSubscription(businessId);
        if (rule.targetAudience === 'TRIAL') return sub?.status === 'TRIAL';
        return sub?.status === 'PAID' || sub?.status === 'EXPIRING';
      })();
      bizEligibility.set(businessId, check);
      return check;
    };

    const messages: { ref: FirebaseFirestore.DocumentReference; message: Message }[] = [];
    for (const reg of snap.docs) {
      const uid = String(reg.get('uid') || '');
      const businessId = String(reg.get('businessId') || '');
      const deviceId = String(reg.get('deviceId') || '');
      const token = String(reg.get('token') || '');
      if (!uid || !businessId || !token || !activeUids.has(uid)) continue;
      if (rule.targetBusinessId && businessId !== rule.targetBusinessId) continue;
      if (rule.targetDeviceId && deviceId !== rule.targetDeviceId) continue;
      if (!(await isBizEligible(businessId))) continue;
      messages.push({
        ref: reg.ref,
        message: {
          token,
          data: {
            kind: 'markos_rollout',
            rolloutId: rule.id,
            businessId,
            deviceId,
            uid,
            versionName: rule.versionName,
            mode: rule.mode,
            ...(rule.downloadUrl && { downloadUrl: rule.downloadUrl, updateUrl: rule.downloadUrl }),
            ...(rule.versionCode && { versionCode: String(rule.versionCode) }),
            ...(rule.mode === 'FORCE' && rule.versionCode && { minVersionCode: String(rule.versionCode) }),
            ...(rule.remoteFlags && { remoteFlags: JSON.stringify(rule.remoteFlags) }),
          },
          android: {
            priority: rule.mode === 'FORCE' ? 'high' : 'normal',
            ttl: 24 * 60 * 60 * 1000,
          },
        },
      });
    }

    if (messages.length === 0) return 0;
    const res = await getMessaging().sendEach(messages.map((m) => m.message));
    await Promise.all(
      res.responses.map((r, i) =>
        !r.success && r.error?.code === 'messaging/registration-token-not-registered'
          ? messages[i].ref.delete().catch(() => undefined)
          : Promise.resolve(),
      ),
    );
    return res.successCount;
  } catch (err) {
    console.warn('Silent rollout push skipped/failed:', err);
    return 0;
  }
}

const AUDIENCE_RANK: Record<AppRolloutAudience, number> = {
  ALL: 1,
  TRIAL: 2,
  PAID: 2,
  SPECIFIC_BUSINESS: 3,
  SPECIFIC_DEVICE: 4,
};

function matchesTarget(
  rule: AppRolloutRuleDoc,
  context: { businessId: string; deviceId?: string; subscriptionStatus: SubscriptionStatus },
): boolean {
  if (!rule.active) return false;
  switch (rule.targetAudience) {
    case 'ALL':
      return true;
    case 'TRIAL':
      return context.subscriptionStatus === 'TRIAL';
    case 'PAID':
      return context.subscriptionStatus === 'PAID' || context.subscriptionStatus === 'EXPIRING';
    case 'SPECIFIC_BUSINESS':
      return Boolean(context.businessId && rule.targetBusinessId === context.businessId);
    case 'SPECIFIC_DEVICE':
      return Boolean(
        context.deviceId &&
          rule.targetDeviceId === context.deviceId &&
          (!rule.targetBusinessId || rule.targetBusinessId === context.businessId),
      );
    default:
      return false;
  }
}

/**
 * Pure policy resolver combining global baseline policy and matching targeted rollouts.
 */
export function resolveEffectivePolicyFromRules(
  basePolicy: ClientAppPolicyDoc,
  rollouts: AppRolloutRuleDoc[],
  context: { businessId: string; deviceId?: string; subscriptionStatus: SubscriptionStatus },
): ClientAppPolicyDoc {
  const baseUrl = appUpdateUrl(basePolicy.updateUrl) ?? appUpdateUrl(basePolicy.downloadUrl);
  const matching = rollouts
    .filter((r) => matchesTarget(r, context))
    .sort((a, b) => {
      const rankDiff = AUDIENCE_RANK[a.targetAudience] - AUDIENCE_RANK[b.targetAudience];
      if (rankDiff !== 0) return rankDiff;
      return String(a.triggeredAt || '').localeCompare(String(b.triggeredAt || ''));
    });

  if (matching.length === 0) {
    return baseUrl ? { ...basePolicy, downloadUrl: baseUrl, updateUrl: baseUrl } : basePolicy;
  }

  // Merge remote flags cleanly from general -> most specific; winning rule sets mode/version/url
  const mergedFlags: Record<string, boolean | string | number> = {
    ...(basePolicy.remoteFlags || {}),
  };
  for (const rule of matching) {
    if (rule.remoteFlags) {
      Object.assign(mergedFlags, rule.remoteFlags);
    }
  }

  const winning = matching[matching.length - 1];
  const latestVersion =
    compareSemver(winning.versionName, basePolicy.latestAppVersion) >= 0
      ? winning.versionName
      : basePolicy.latestAppVersion;

  const isForced = winning.mode === 'FORCE';
  const minVersion = isForced
    ? compareSemver(winning.versionName, basePolicy.minSupportedAppVersion) >= 0
      ? winning.versionName
      : basePolicy.minSupportedAppVersion
    : basePolicy.minSupportedAppVersion;
  const releaseCode = validVersionCode(winning.versionCode);
  const baseMinCode = validVersionCode(basePolicy.minVersionCode);
  const minVersionCode = isForced ? Math.max(baseMinCode ?? 0, releaseCode ?? 0) || undefined : baseMinCode;
  const releaseSupportsMinimum = !(isForced || basePolicy.forceUpdate)
    || (compareSemver(winning.versionName, minVersion) >= 0
      && (minVersionCode === undefined || (releaseCode !== undefined && releaseCode >= minVersionCode)));
  const updateUrl = (releaseSupportsMinimum ? appUpdateUrl(winning.downloadUrl) : undefined) ?? baseUrl;

  return {
    ...basePolicy,
    minSupportedAppVersion: minVersion,
    minVersionCode,
    latestAppVersion: latestVersion,
    forceUpdate: Boolean(basePolicy.forceUpdate || isForced),
    updateMode: winning.mode,
    rolloutId: winning.id,
    downloadUrl: updateUrl,
    updateUrl,
    releaseNotes: winning.releaseNotes || basePolicy.releaseNotes,
    ...(Object.keys(mergedFlags).length > 0 && { remoteFlags: mergedFlags }),
  };
}

export async function getResolvedClientPolicy(context: {
  businessId: string;
  deviceId?: string;
  subscriptionStatus: SubscriptionStatus;
}): Promise<ClientAppPolicyDoc> {
  const [basePolicy, activeSnap] = await Promise.all([
    getClientAppPolicy(),
    db.collection(ROLLOUTS_COL).where('active', '==', true).get(),
  ]);
  const rules = activeSnap.docs.map(
    (doc) => ({ id: doc.id, ...(doc.data() as Omit<AppRolloutRuleDoc, 'id'>) }),
  );
  return resolveEffectivePolicyFromRules(basePolicy, rules, context);
}
