import type { BroadcastNotificationDoc } from '../types';

export const BROADCASTS = 'userBroadcastNotifications';
export const TARGETED_BROADCASTS = 'posTargetedNotifications';

export function matchesBroadcastTarget(
  notice: Pick<BroadcastNotificationDoc, 'targetBusinessId' | 'targetDeviceId' | 'targetUid'>,
  recipient: { businessId?: string; deviceId?: string; uid: string },
): boolean {
  if (notice.targetBusinessId && notice.targetBusinessId !== recipient.businessId) return false;
  if (!notice.targetDeviceId) return true;
  return notice.targetDeviceId === recipient.deviceId && notice.targetUid === recipient.uid;
}
