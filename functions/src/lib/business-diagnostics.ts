import {
  AccountDoc,
  BusinessDeviceDoc,
  BusinessDiagnosticsResult,
  BusinessMemberDoc,
  ClientAppPolicyDoc,
  DiagnosticCheckItem,
  DiagnosticPillarKey,
  SubscriptionDoc,
  SubscriptionStatus,
} from '../types';
import { compareSemver } from '../middleware/sanitize';
import { appUpdateRequiredMessage, isAppBelowMinimum } from './client-app-policy';
import { auth, db } from './firebase-admin';
import { getClientAppPolicy, listBusinessControls, toIsoString } from './business-service';
import { getSubscription } from './subscription-service';

export interface EvaluateDiagnosticsInput {
  businessId: string;
  business: any;
  account: AccountDoc | null;
  authUser: { uid: string; email?: string; disabled: boolean } | null;
  members: BusinessMemberDoc[];
  devices: BusinessDeviceDoc[];
  ownerMembershipIndexed: boolean;
  subscription: (SubscriptionDoc & { status: SubscriptionStatus }) | null;
  unresolvedErrors: Array<{ severity?: string }>;
  appPolicy: ClientAppPolicyDoc;
  nowMs?: number;
}

function summarizePillar<T extends 'CONNECTED' | 'HEALTHY'>(
  checks: DiagnosticCheckItem[],
  okStatus: T,
  brokenStatus: 'DISCONNECTED' | 'BLOCKED',
): T | 'DEGRADED' | 'DISCONNECTED' | 'BLOCKED' {
  if (checks.some((c) => c.status === 'BROKEN')) return brokenStatus;
  if (checks.some((c) => c.status === 'WARN')) return 'DEGRADED';
  return okStatus;
}

export function evaluateBusinessDiagnostics(
  input: EvaluateDiagnosticsInput,
): BusinessDiagnosticsResult {
  const nowMs = input.nowMs ?? Date.now();
  const checkedAt = new Date(nowMs).toISOString();
  const biz = input.business || {};
  const checks: DiagnosticCheckItem[] = [];

  // 1. Admin Backend Connection Checks
  const lastSync = biz.lastClientSync;
  const lastSyncAt = typeof lastSync?.at === 'string' && lastSync.at.trim() ? lastSync.at.trim() : undefined;
  const lastSyncMs = lastSyncAt ? new Date(lastSyncAt).getTime() : NaN;
  const syncAgeHours =
    Number.isFinite(lastSyncMs) ? Math.max(0, Math.round((nowMs - lastSyncMs) / 3_600_000)) : null;

  if (!lastSyncAt) {
    checks.push({
      id: 'client_ack',
      pillar: 'ADMIN_BACKEND',
      label: 'Android App Sync Handshake (/client/ack)',
      status: 'WARN',
      detail: 'No /client/ack handshake received from Android POS app yet.',
      actionHint: 'Connect Android POS app to GET /client/entitlements and POST /client/ack on startup.',
    });
  } else if (syncAgeHours !== null && syncAgeHours > 72) {
    checks.push({
      id: 'client_ack',
      pillar: 'ADMIN_BACKEND',
      label: 'Android App Sync Handshake (/client/ack)',
      status: 'WARN',
      detail: `Last sync was ${Math.floor(syncAgeHours / 24)}d ago (${syncAgeHours}h), exceeding the 72h offline ticket window.`,
      actionHint: 'Ask user to open the POS app online so a fresh entitlement sync and ack are recorded.',
    });
  } else {
    checks.push({
      id: 'client_ack',
      pillar: 'ADMIN_BACKEND',
      label: 'Android App Sync Handshake (/client/ack)',
      status: 'OK',
      detail: `Last synced ${syncAgeHours ?? 0}h ago via ${lastSync?.deviceId || 'device'} (v${lastSync?.appVersion || 'unknown'}).`,
    });
  }

  const activeDevices = input.devices.filter((d) => d.status === 'ACTIVE').length;
  const revokedDevices = input.devices.filter((d) => d.status === 'REVOKED').length;

  if (revokedDevices > 0 && activeDevices === 0) {
    checks.push({
      id: 'registered_devices',
      pillar: 'ADMIN_BACKEND',
      label: 'Registered POS Hardware',
      status: 'BROKEN',
      detail: `All ${revokedDevices} registered device(s) are REVOKED; device syncs return HTTP 403.`,
      actionHint: 'Sign in on an authorized Android device to register an active device session.',
    });
  } else if (activeDevices > 0) {
    checks.push({
      id: 'registered_devices',
      pillar: 'ADMIN_BACKEND',
      label: 'Registered POS Hardware',
      status: 'OK',
      detail: `${activeDevices} active POS device(s)${revokedDevices > 0 ? `, ${revokedDevices} revoked` : ''}.`,
    });
  } else {
    checks.push({
      id: 'registered_devices',
      pillar: 'ADMIN_BACKEND',
      label: 'Registered POS Hardware',
      status: 'WARN',
      detail: 'No device hardware registered under businesses/{id}/devices yet.',
      actionHint: 'Registered automatically as soon as POS sends POST /client/ack with deviceId.',
    });
  }

  const forceReauthAt = typeof biz.forceReauthAt === 'string' && biz.forceReauthAt.trim() ? biz.forceReauthAt : undefined;
  const forceReauthPending = Boolean(
    forceReauthAt && (!Number.isFinite(lastSyncMs) || new Date(forceReauthAt).getTime() > lastSyncMs),
  );
  if (forceReauthPending) {
    checks.push({
      id: 'force_reauth',
      pillar: 'ADMIN_BACKEND',
      label: 'Session Re-Authentication State',
      status: 'WARN',
      detail: `Force sign-out triggered at ${forceReauthAt}; user has not completed fresh sign-in + sync yet.`,
      actionHint: 'User must sign back in on the POS app to establish a fresh session.',
    });
  } else {
    checks.push({
      id: 'force_reauth',
      pillar: 'ADMIN_BACKEND',
      label: 'Session Re-Authentication State',
      status: 'OK',
      detail: 'No pending forced sign-out.',
    });
  }

  const lastVersion =
    typeof lastSync?.appVersion === 'string' && /^\d+\.\d+\.\d+/.test(lastSync.appVersion.trim())
      ? lastSync.appVersion.trim()
      : '';
  const lastBuild = lastSync?.appVersionCode;
  const versionBlocked = input.appPolicy.forceUpdate && Boolean(lastVersion)
    && isAppBelowMinimum(input.appPolicy, lastVersion, lastBuild);
  const policyBlocked = input.appPolicy.maintenanceMode || versionBlocked;

  if (input.appPolicy.maintenanceMode) {
    checks.push({
      id: 'app_policy_gate',
      pillar: 'ADMIN_BACKEND',
      label: 'Client App Policy & Version Gate',
      status: 'BROKEN',
      detail: 'Global Maintenance Mode is enabled — blocking POS client access.',
      actionHint: 'Disable Maintenance Mode in Dashboard -> Client App Policy when ready.',
    });
  } else if (versionBlocked) {
    checks.push({
      id: 'app_policy_gate',
      pillar: 'ADMIN_BACKEND',
      label: 'Client App Policy & Version Gate',
      status: 'BROKEN',
      detail: `Last synced POS app v${lastVersion}${lastBuild ? ` (build ${lastBuild})` : ''}. ${appUpdateRequiredMessage(input.appPolicy)}.`,
      actionHint: 'Update MarkOS on the device or adjust the minimum version in Client App Policy.',
    });
  } else if (lastVersion && compareSemver(lastVersion, input.appPolicy.latestAppVersion) < 0) {
    checks.push({
      id: 'app_policy_gate',
      pillar: 'ADMIN_BACKEND',
      label: 'Client App Policy & Version Gate',
      status: 'WARN',
      detail: `Running v${lastVersion}; newer release v${input.appPolicy.latestAppVersion} is available.`,
    });
  } else {
    checks.push({
      id: 'app_policy_gate',
      pillar: 'ADMIN_BACKEND',
      label: 'Client App Policy & Version Gate',
      status: 'OK',
      detail: `Compliant with platform policy (min v${input.appPolicy.minSupportedAppVersion}).`,
    });
  }

  // 2. Cloud & Firebase Identity Checks
  const ownerUid = String(biz.ownerUid || biz.ownerUserId || '').trim();
  const hasPosAccount = Boolean(input.account);
  const authDisabled = Boolean(input.authUser?.disabled || input.account?.status === 'DISABLED');

  if (authDisabled) {
    checks.push({
      id: 'firebase_auth_account',
      pillar: 'CLOUD',
      label: 'Firebase Auth & POS Account',
      status: 'BROKEN',
      detail: 'POS login account is DISABLED in Firebase Auth / accounts collection.',
      actionHint: 'Click "Re-enable account" in the Linked POS Account panel to restore cloud login.',
    });
  } else if (input.authUser && input.account) {
    checks.push({
      id: 'firebase_auth_account',
      pillar: 'CLOUD',
      label: 'Firebase Auth & POS Account',
      status: 'OK',
      detail: `Active Firebase Auth UID ${input.authUser.uid} linked to POS account record.`,
    });
  } else if (input.authUser && !input.account) {
    checks.push({
      id: 'firebase_auth_account',
      pillar: 'CLOUD',
      label: 'Firebase Auth & POS Account',
      status: 'WARN',
      detail: `Firebase Auth user (${input.authUser.email || input.authUser.uid}) is active, but no admin \`accounts\` document is linked yet.`,
      actionHint: 'Create or link a POS account record if you want admin password-reset / disable controls.',
    });
  } else if (input.account && !input.authUser) {
    checks.push({
      id: 'firebase_auth_account',
      pillar: 'CLOUD',
      label: 'Firebase Auth & POS Account',
      status: 'BROKEN',
      detail: 'Linked `accounts` doc exists, but the underlying Firebase Auth user could not be found.',
      actionHint: 'Re-create the POS account or re-link the valid owner email/UID.',
    });
  } else {
    checks.push({
      id: 'firebase_auth_account',
      pillar: 'CLOUD',
      label: 'Firebase Auth & POS Account',
      status: 'BROKEN',
      detail: 'No Firebase Auth user or linked POS account found for this business.',
      actionHint: 'Click "+ Create POS Account" or transfer ownership to a signed-up user.',
    });
  }

  const activeMembersCount = input.members.filter((m) => m.status === 'ACTIVE').length;
  const revokedMembersCount = input.members.filter((m) => m.status === 'REVOKED').length;

  if (!ownerUid && activeMembersCount === 0) {
    checks.push({
      id: 'cloud_membership',
      pillar: 'CLOUD',
      label: 'Firestore Membership & Cloud ACLs',
      status: 'BROKEN',
      detail: 'Missing `ownerUid` / `ownerUserId` and zero active members in Firestore `members` subcollection.',
      actionHint: 'Assign or transfer ownership to a valid Firebase Auth user so Firestore Security Rules permit access.',
    });
  } else if (revokedMembersCount > 0 && activeMembersCount === 0) {
    checks.push({
      id: 'cloud_membership',
      pillar: 'CLOUD',
      label: 'Firestore Membership & Cloud ACLs',
      status: 'BROKEN',
      detail: `All ${revokedMembersCount} member(s) have status REVOKED — cloud sync queries are denied.`,
      actionHint: 'Restore access for at least one owner/manager under Team Members.',
    });
  } else if (ownerUid && !input.ownerMembershipIndexed) {
    checks.push({
      id: 'cloud_membership',
      pillar: 'CLOUD',
      label: 'Firestore Membership & Cloud ACLs',
      status: 'WARN',
      detail: `Owner UID ${ownerUid} is set, but \`users/${ownerUid}/businessMemberships/${input.businessId}\` index doc is missing.`,
      actionHint: 'Ensure POS onboarding creates the reverse membership index or rely on `GET /client/me`.',
    });
  } else {
    checks.push({
      id: 'cloud_membership',
      pillar: 'CLOUD',
      label: 'Firestore Membership & Cloud ACLs',
      status: 'OK',
      detail: `${activeMembersCount} active member(s) wired with Firestore cloud rules access.`,
    });
  }

  const phone = String(biz.phone || biz.businessPhone || biz.ownerPhone || '').trim();
  const ownerEmail = String(biz.ownerEmail || input.account?.email || input.authUser?.email || '').trim();
  const hasValidPhoneE164 = /^\+[1-9]\d{9,14}$/.test(phone);

  if (hasValidPhoneE164 && ownerEmail) {
    checks.push({
      id: 'contact_directory',
      pillar: 'CLOUD',
      label: 'Contact & Phone Lookup Integrity',
      status: 'OK',
      detail: 'Valid E.164 phone and owner email are configured for phone search and recovery.',
    });
  } else if (phone || ownerEmail) {
    const gaps: string[] = [];
    if (!phone) gaps.push('business phone number');
    else if (!hasValidPhoneE164) gaps.push(`E.164 country code on phone ("${phone}")`);
    if (!ownerEmail) gaps.push('owner email');
    checks.push({
      id: 'contact_directory',
      pillar: 'CLOUD',
      label: 'Contact & Phone Lookup Integrity',
      status: 'WARN',
      detail: `Missing or unstandardized ${gaps.join(' & ')}.`,
      actionHint: 'Update business contact info to include E.164 phone (+91...) and owner email.',
    });
  } else {
    checks.push({
      id: 'contact_directory',
      pillar: 'CLOUD',
      label: 'Contact & Phone Lookup Integrity',
      status: 'BROKEN',
      detail: 'Both owner email and business phone number are missing.',
      actionHint: 'Click "Edit business" to add contact details.',
    });
  }

  // 3. Operations & Entitlements Checks
  const bizStatus = String(biz.status || 'ACTIVE');
  if (bizStatus === 'ACTIVE') {
    checks.push({
      id: 'business_status',
      pillar: 'OPERATIONS',
      label: 'Workspace Operational Status',
      status: 'OK',
      detail: 'Business is ACTIVE; billing and operational workflows are enabled.',
    });
  } else {
    checks.push({
      id: 'business_status',
      pillar: 'OPERATIONS',
      label: 'Workspace Operational Status',
      status: 'BROKEN',
      detail: `Business is ${bizStatus} — POS app enters BLOCKED lockout mode.`,
      actionHint: bizStatus === 'SUSPENDED' ? 'Click "Resume business" to restore operations.' : 'Business is permanently archived.',
    });
  }

  const subStatus = input.subscription?.status || 'TRIAL';
  const planName = input.subscription?.planName || input.subscription?.planId || 'Free Trial';
  const hasAssignedPlan = Boolean(input.subscription && !input.subscription.isUnassignedTrial);

  if (subStatus === 'FROZEN') {
    checks.push({
      id: 'subscription_state',
      pillar: 'OPERATIONS',
      label: 'Subscription & Plan Entitlements',
      status: 'BROKEN',
      detail: `Subscription (${planName}) is FROZEN — POS app is forced into Read-Only mode.`,
      actionHint: 'Renew or assign an active subscription plan to restore billing writes.',
    });
  } else if (subStatus === 'EXPIRING') {
    checks.push({
      id: 'subscription_state',
      pillar: 'OPERATIONS',
      label: 'Subscription & Plan Entitlements',
      status: 'WARN',
      detail: `${planName} is EXPIRING soon (<= 3 days remaining).`,
      actionHint: 'Record manual UPI/cash payment and extend subscription validity.',
    });
  } else if (!hasAssignedPlan) {
    checks.push({
      id: 'subscription_state',
      pillar: 'OPERATIONS',
      label: 'Subscription & Plan Entitlements',
      status: 'WARN',
      detail: 'No paid plan preset assigned (running on unassigned Free Trial fallback).',
      actionHint: 'Click "Assign subscription plan" when customer upgrades.',
    });
  } else {
    checks.push({
      id: 'subscription_state',
      pillar: 'OPERATIONS',
      label: 'Subscription & Plan Entitlements',
      status: 'OK',
      detail: `Assigned ${planName} (v${input.subscription?.planVersion ?? 1}) — status ${subStatus}.`,
    });
  }

  const unresolvedErrorCount = input.unresolvedErrors.length;
  const unresolvedFatalCount = input.unresolvedErrors.filter((e) => e.severity === 'FATAL').length;
  if (unresolvedFatalCount > 0) {
    checks.push({
      id: 'telemetry_errors',
      pillar: 'OPERATIONS',
      label: 'Runtime Health & Error Telemetry',
      status: 'BROKEN',
      detail: `${unresolvedFatalCount} unresolved FATAL error(s) (${unresolvedErrorCount} total unresolved).`,
      actionHint: 'Inspect Business Error & Crash Logs below and resolve underlying POS issue.',
    });
  } else if (unresolvedErrorCount > 0) {
    checks.push({
      id: 'telemetry_errors',
      pillar: 'OPERATIONS',
      label: 'Runtime Health & Error Telemetry',
      status: 'WARN',
      detail: `${unresolvedErrorCount} unresolved WARN/ERROR telemetry item(s) logged.`,
      actionHint: 'Review and mark errors resolved once fixed.',
    });
  } else {
    checks.push({
      id: 'telemetry_errors',
      pillar: 'OPERATIONS',
      label: 'Runtime Health & Error Telemetry',
      status: 'OK',
      detail: 'Zero unresolved POS runtime or sync errors.',
    });
  }

  const filterPillar = (pillar: DiagnosticPillarKey) => checks.filter((c) => c.pillar === pillar);
  const backendChecks = filterPillar('ADMIN_BACKEND');
  const cloudChecks = filterPillar('CLOUD');
  const opsChecks = filterPillar('OPERATIONS');

  const backendStatus = summarizePillar(backendChecks, 'CONNECTED', 'DISCONNECTED') as
    | 'CONNECTED'
    | 'DEGRADED'
    | 'DISCONNECTED';
  const cloudStatus = summarizePillar(cloudChecks, 'CONNECTED', 'DISCONNECTED') as
    | 'CONNECTED'
    | 'DEGRADED'
    | 'DISCONNECTED';
  const opsStatus = summarizePillar(opsChecks, 'HEALTHY', 'BLOCKED') as
    | 'HEALTHY'
    | 'DEGRADED'
    | 'BLOCKED';

  const brokenConnections = checks.filter((c) => c.status === 'BROKEN');
  const missingItems = checks.filter((c) => c.status === 'WARN');
  const passed = checks.filter((c) => c.status === 'OK').length;

  const overallStatus =
    brokenConnections.length > 0
      ? 'DISCONNECTED'
      : missingItems.length > 0
      ? 'DEGRADED'
      : 'HEALTHY';

  return {
    businessId: input.businessId,
    checkedAt,
    overallStatus,
    score: {
      passed,
      warned: missingItems.length,
      broken: brokenConnections.length,
      total: checks.length,
    },
    pillars: {
      adminBackend: {
        status: backendStatus,
        summary:
          backendStatus === 'CONNECTED'
            ? 'Synced cleanly with Admin API & Policy gates.'
            : backendStatus === 'DISCONNECTED'
            ? 'Critical Admin Backend link blocked or revoked.'
            : 'Partial sync: client heartbeat or device registration lacking.',
        lastSyncAt,
        syncAgeHours,
        activeDevices,
        revokedDevices,
        forceReauthPending,
      },
      cloud: {
        status: cloudStatus,
        summary:
          cloudStatus === 'CONNECTED'
            ? 'Firebase Auth, Cloud ACLs & lookup fields properly wired.'
            : cloudStatus === 'DISCONNECTED'
            ? 'Cloud Auth or Firestore ownership link broken.'
            : 'Cloud functional, with minor identity or lookup gaps.',
        hasPosAccount,
        accountStatus: input.account?.status,
        authUserExists: Boolean(input.authUser),
        authDisabled,
        activeMembersCount,
        revokedMembersCount,
        ownerMembershipIndexed: input.ownerMembershipIndexed,
        hasValidPhoneE164,
      },
      operations: {
        status: opsStatus,
        summary:
          opsStatus === 'HEALTHY'
            ? 'Workspace, subscription & POS runtime operating normally.'
            : opsStatus === 'BLOCKED'
            ? 'Operations blocked (suspended, frozen, or fatal runtime errors).'
            : 'Operational with warnings (trial/expiring or non-fatal errors).',
        businessStatus: bizStatus,
        subscriptionStatus: subStatus,
        planName,
        hasAssignedPlan,
        unresolvedErrorCount,
        unresolvedFatalCount,
        policyBlocked,
      },
    },
    checks,
    brokenConnections,
    missingItems,
  };
}

export async function getBusinessDiagnostics(businessId: string): Promise<BusinessDiagnosticsResult> {
  const bizSnap = await db.collection('businesses').doc(businessId).get();
  if (!bizSnap.exists) {
    throw new Error('Business not found');
  }
  const bizRaw = bizSnap.data() as any;
  const ownerUid = String(bizRaw?.ownerUid || bizRaw?.ownerUserId || '').trim();
  const ownerEmail = String(bizRaw?.ownerEmail || '').trim();

  const [controls, accSnap, subscription, errSnap, appPolicy, ownerIdxSnap] = await Promise.all([
    listBusinessControls(businessId),
    db.collection('accounts').where('businessId', '==', businessId).limit(1).get(),
    getSubscription(businessId),
    db.collection('businessErrors').where('businessId', '==', businessId).limit(100).get(),
    getClientAppPolicy(),
    ownerUid
      ? db.collection('users').doc(ownerUid).collection('businessMemberships').doc(businessId).get()
      : Promise.resolve(null),
  ]);

  const account = accSnap.empty
    ? null
    : ({
        id: accSnap.docs[0].id,
        ...accSnap.docs[0].data(),
        createdAt: toIsoString((accSnap.docs[0].data() as any).createdAt),
        updatedAt: toIsoString((accSnap.docs[0].data() as any).updatedAt),
      } as AccountDoc);

  let authUser: { uid: string; email?: string; disabled: boolean } | null = null;
  const lookupUid = String(account?.firebaseUid || ownerUid || '').trim();
  if (lookupUid) {
    try {
      const rec = await auth.getUser(lookupUid);
      authUser = { uid: rec.uid, email: rec.email || undefined, disabled: Boolean(rec.disabled) };
    } catch {
      authUser = null;
    }
  }
  if (!authUser && (account?.email || ownerEmail)) {
    try {
      const rec = await auth.getUserByEmail(account?.email || ownerEmail);
      authUser = { uid: rec.uid, email: rec.email || undefined, disabled: Boolean(rec.disabled) };
    } catch {
      authUser = null;
    }
  }

  const unresolvedErrors = errSnap.docs
    .map((d) => d.data() as any)
    .filter((e) => !e.resolved)
    .map((e) => ({ severity: typeof e.severity === 'string' ? e.severity : 'ERROR' }));

  return evaluateBusinessDiagnostics({
    businessId,
    business: bizRaw,
    account,
    authUser,
    members: controls.members,
    devices: controls.devices,
    ownerMembershipIndexed: Boolean(ownerIdxSnap?.exists),
    subscription,
    unresolvedErrors,
    appPolicy,
  });
}
