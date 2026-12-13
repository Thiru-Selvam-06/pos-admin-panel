import { randomUUID } from 'node:crypto';
import type { DeviceDiagnosticReport, DeviceSupportAction, DeviceSupportCommand, DeviceSupportState } from '../types';
import { buildAuditLogEntry } from './audit-service';
import { db } from './firebase-admin';

export const supportActions = ['CHECK_CONNECTION', 'REFRESH_ACCESS', 'REGISTER_PUSH'] as const;
const diagnosticChecks = new Set(['network', 'auth', 'entitlements', 'ticket', 'ack', 'notifications', 'push', 'sync']);

export const supportId = (value: unknown): value is string =>
  typeof value === 'string' && /^[\w-]{1,140}$/.test(value);

function shortText(value: unknown, limit: number): string | undefined {
  return typeof value === 'string' ? value.trim().slice(0, limit) || undefined : undefined;
}

export function deviceMetadata(source: Record<string, unknown>) {
  const asVersionNumber = (value: unknown) => {
    if (typeof value !== 'number' && (typeof value !== 'string' || !/^\d+$/.test(value))) return undefined;
    const number = Number(value);
    return Number.isSafeInteger(number) && number > 0 ? number : undefined;
  };
  return {
    model: shortText(source.model ?? source.deviceModel ?? source.deviceName, 80),
    androidVersion: shortText(source.androidVersion ?? source.osVersion, 40),
    manufacturer: shortText(source.manufacturer ?? source.brand, 80),
    appVersion: shortText(source.appVersion ?? source.versionName ?? source.clientVersion, 64),
    androidSdkInt: asVersionNumber(source.androidSdkInt ?? source.sdkInt ?? source.sdkVersion ?? source.androidSdk),
    appVersionCode: asVersionNumber(source.appVersionCode ?? source.versionCode),
  };
}

export function parseDiagnostic(input: unknown, now = new Date()): DeviceDiagnosticReport {
  const report = input as Partial<DeviceDiagnosticReport> | null;
  if (!report || !supportId(report.referenceId) || report.referenceId.length < 8 ||
      !Array.isArray(report.checks) || !report.checks.length || report.checks.length > diagnosticChecks.size) {
    throw new Error('Invalid diagnostic report');
  }
  const seen = new Set<string>();
  const checks = report.checks.map(check => {
    if (!check || !diagnosticChecks.has(check.id) || seen.has(check.id) ||
        !['PASSED', 'FAILED', 'SKIPPED'].includes(check.status)) throw new Error('Invalid diagnostic check');
    seen.add(check.id);
    return {
      id: check.id, status: check.status, detail: shortText(check.detail, 240),
      httpStatus: Number.isInteger(check.httpStatus) && check.httpStatus! >= 100 && check.httpStatus! <= 599
        ? check.httpStatus : undefined,
    };
  });
  const timestamp = typeof report.occurredAt === 'string' ? Date.parse(report.occurredAt) : NaN;
  const occurredAt = Number.isFinite(timestamp) && timestamp <= now.getTime() + 5 * 60_000
    ? new Date(timestamp).toISOString() : now.toISOString();
  return { referenceId: report.referenceId, occurredAt, receivedAt: now.toISOString(), checks };
}

type StoredCommand = DeviceSupportCommand & { recipientUid: string };

export async function requestDeviceSupport(
  businessId: string,
  deviceId: string,
  action: DeviceSupportAction,
  adminUid: string,
  adminEmail: string,
): Promise<DeviceSupportCommand> {
  if (!supportId(businessId) || !supportId(deviceId) || !supportActions.includes(action)) throw new Error('Invalid support request');
  const business = db.collection('businesses').doc(businessId);
  const support = business.collection('deviceSupport').doc(deviceId);
  return db.runTransaction(async tx => {
    const [biz, device, state] = await Promise.all([tx.get(business), tx.get(business.collection('devices').doc(deviceId)), tx.get(support)]);
    const recipientUid = device.get('uid');
    if (!biz.exists || (biz.get('status') || 'ACTIVE') !== 'ACTIVE' || device.get('status') !== 'ACTIVE' || !recipientUid) {
      throw new Error('Support commands require an active business and registered device');
    }
    const now = new Date();
    const pending = state.get('command') as StoredCommand | undefined;
    if (pending?.status === 'PENDING' && Date.parse(pending.expiresAt) > now.getTime()) {
      throw new Error('This device is already waiting for a support action');
    }
    const command: DeviceSupportCommand = {
      id: randomUUID(), action, status: 'PENDING', requestedAt: now.toISOString(),
      expiresAt: new Date(now.getTime() + 15 * 60_000).toISOString(),
    };
    tx.set(support, { command: { ...command, recipientUid } }, { mergeFields: ['command'] });
    const audit = buildAuditLogEntry({
      adminUid, adminEmail, action: 'pos.device.support', resourceType: 'business', resourceId: businessId,
      after: { deviceId, action, commandId: command.id },
    });
    tx.set(db.collection('adminAuditLogs').doc(audit.id), audit);
    return command;
  });
}

export async function clientDeviceSupport(
  businessId: string,
  deviceId: string,
  uid: string,
  submission?: { commandId?: string; status?: unknown; detail?: unknown; diagnostic?: unknown },
): Promise<{ command?: DeviceSupportCommand; referenceId?: string } | null> {
  if (!supportId(businessId) || !supportId(deviceId)) throw new Error('Invalid business or device ID');
  const business = db.collection('businesses').doc(businessId);
  const support = business.collection('deviceSupport').doc(deviceId);
  const diagnostic = submission?.diagnostic === undefined ? undefined : parseDiagnostic(submission.diagnostic);
  if (submission && !diagnostic && !submission.commandId) throw new Error('Submit a report or a command result');
  return db.runTransaction(async tx => {
    const [biz, device, member, state] = await Promise.all([
      tx.get(business), tx.get(business.collection('devices').doc(deviceId)),
      tx.get(business.collection('members').doc(uid)), tx.get(support),
    ]);
    const ownerUid = biz.get('ownerUserId') || biz.get('ownerUid');
    if (!biz.exists || (biz.get('status') || 'ACTIVE') !== 'ACTIVE' || device.get('status') !== 'ACTIVE' ||
        device.get('uid') !== uid || (member.exists ? member.get('status') !== 'ACTIVE' : ownerUid !== uid)) return null;
    const stored = state.get('command') as StoredCommand | undefined;
    const match = stored?.recipientUid === uid && stored ? stored : undefined;
    const { recipientUid: _recipientUid, ...command } = match || {};
    if (!submission) {
      return match?.status === 'PENDING' && Date.parse(match.expiresAt) > Date.now()
        ? { command: command as DeviceSupportCommand } : {};
    }
    if (submission.commandId) {
      if (!match || match.id !== submission.commandId) throw new Error('Support action no longer matches this device');
      if (submission.status !== 'APPLIED' && submission.status !== 'FAILED') throw new Error('Invalid support action result');
      if (match.status !== 'PENDING') return { referenceId: state.get('diagnostic.referenceId') };
      if (Date.parse(match.expiresAt) <= Date.now()) throw new Error('Support action expired');
      if (match.action === 'CHECK_CONNECTION' && submission.status === 'APPLIED' && !diagnostic) {
        throw new Error('Submit the diagnostic results with this action');
      }
      tx.update(support, {
        'command.status': submission.status,
        'command.completedAt': new Date().toISOString(),
        'command.detail': shortText(submission.detail, 240) || '',
      });
    }
    if (diagnostic) {
      const storedState = state.data() as DeviceSupportState | undefined;
      const recent = storedState?.recentDiagnostics || (storedState?.diagnostic ? [storedState.diagnostic] : []);
      if (!recent.some(report => report.referenceId === diagnostic.referenceId)) {
        const recentDiagnostics = [diagnostic, ...recent]
          .sort((first, second) => second.occurredAt.localeCompare(first.occurredAt)).slice(0, 10);
        tx.set(support, { diagnostic: recentDiagnostics[0], recentDiagnostics }, { merge: true });
      }
    }
    return { referenceId: diagnostic?.referenceId };
  });
}
