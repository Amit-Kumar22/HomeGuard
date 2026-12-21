import type { ActivityStatus, LocalActivity, ServerActivity } from './types';

/**
 * The same rules as the backend's ReminderRule and Activity, so a phone without network behaves
 * exactly like the server will once it syncs.
 */
export const REMINDER_OFFSETS_MIN = [0, 2, 5, 10, 15, 25, 35, 45, 60, 75];
const EXPIRY_GRACE_MIN = 30;

export type ActivityAction =
  | { type: 'complete'; at: string }
  | { type: 'cancel'; at: string }
  | { type: 'snooze'; at: string; minutes: number }
  | { type: 'extend'; at: string };

export function addMinutes(iso: string, minutes: number): string {
  return new Date(Date.parse(iso) + minutes * 60_000).toISOString();
}

export function scheduleFrom(firstReminderAt: string, offsets: number[] = REMINDER_OFFSETS_MIN) {
  const last = offsets[offsets.length - 1] ?? 0;
  return { firstReminderAt, expiresAt: addMinutes(firstReminderAt, last + EXPIRY_GRACE_MIN) };
}

export function isOpen(status: ActivityStatus): boolean {
  return status === 'ACTIVE' || status === 'SNOOZED';
}

/** What the status is right now, before the server has said so. */
export function statusAt(activity: LocalActivity, now: number): ActivityStatus {
  if (!isOpen(activity.status)) return activity.status;
  if (now >= Date.parse(activity.expiresAt)) return 'EXPIRED';
  if (activity.snoozedUntil && now < Date.parse(activity.snoozedUntil)) return 'SNOOZED';
  return 'ACTIVE';
}

/** Returns null when the action no longer applies, for example Done on a finished activity. */
export function applyAction(
  activity: LocalActivity,
  action: ActivityAction,
  actor: LocalActivity['endedBy'],
): LocalActivity | null {
  if (!isOpen(statusAt(activity, Date.parse(action.at)))) return null;
  switch (action.type) {
    case 'complete':
    case 'cancel':
      return {
        ...activity,
        status: action.type === 'complete' ? 'COMPLETED' : 'CANCELLED',
        snoozedUntil: null,
        endedAt: action.at,
        endedBy: actor,
      };
    case 'snooze': {
      const until = addMinutes(action.at, action.minutes);
      return {
        ...activity,
        ...scheduleFrom(until, activity.reminderOffsetsMin),
        status: 'SNOOZED',
        snoozedUntil: until,
        scheduleVersion: activity.scheduleVersion + 1,
      };
    }
    case 'extend':
      return {
        ...activity,
        ...scheduleFrom(addMinutes(action.at, activity.intervalMin), activity.reminderOffsetsMin),
        status: 'ACTIVE',
        snoozedUntil: null,
        scheduleVersion: activity.scheduleVersion + 1,
      };
  }
}

/** Combines the server's answer with what this phone knows. */
export function mergeServer(
  local: LocalActivity | null,
  { id, ...server }: ServerActivity,
): LocalActivity {
  const merged: LocalActivity = { ...server, serverId: id, ringsHere: local?.ringsHere ?? false };
  if (
    local?.ringsHere &&
    isOpen(local.status) &&
    isOpen(server.status) &&
    local.scheduleVersion === server.scheduleVersion
  ) {
    // Alarms follow this phone's clock, so a clock that differs from the server's must not move them.
    merged.startedAt = local.startedAt;
    merged.firstReminderAt = local.firstReminderAt;
    merged.expiresAt = local.expiresAt;
    merged.snoozedUntil = local.snoozedUntil;
  }
  return merged;
}

export function reminderTimes(activity: LocalActivity): number[] {
  const first = Date.parse(activity.firstReminderAt);
  return activity.reminderOffsetsMin.map((offset) => first + offset * 60_000);
}

export function nextReminderAt(activity: LocalActivity, now: number): number | null {
  if (!isOpen(statusAt(activity, now))) return null;
  return reminderTimes(activity).find((time) => time > now) ?? null;
}
