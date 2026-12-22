import { isOpen, reminderTimes, statusAt } from '../features/activities/lifecycle';
import type { LocalActivity } from '../features/activities/types';
import { voiceFor, VOICES } from './voices';

export interface PlannedReminder {
  id: string;
  at: number;
  title: string;
  body: string;
  clientId: string;
  version: number;
  channelId: string;
}

const ID_PREFIX = 'hg:';

/** Anything that becomes one scheduled alarm. */
export interface PlannedAlarm {
  id: string;
  at: number;
  channelId: string;
}

/** The finite list of alarms that should exist for this phone right now. */
export function planReminders(activities: LocalActivity[], now: number): PlannedReminder[] {
  return activities
    .filter((a) => a.ringsHere && isOpen(statusAt(a, now)))
    .flatMap((a) => {
      const times = reminderTimes(a);
      return times
        .map((at, index): PlannedReminder => ({
          id: `${ID_PREFIX}${a.clientId}:${a.scheduleVersion}:${index}`,
          at,
          title: a.title,
          body:
            index === times.length - 1
              ? 'Last reminder. Please check in person, or open the app to keep reminding.'
              : 'Please check in person, then tap Done.',
          clientId: a.clientId,
          version: a.scheduleVersion,
          channelId: VOICES[voiceFor(a.title)].channelId,
        }))
        .filter((reminder) => reminder.at > now);
    });
}

export interface ScheduledAlarm {
  id: string;
  at: number | null;
  channelId: unknown;
}

/**
 * Compares what should ring with what Android has, so nothing is duplicated or left behind.
 * Only alarms whose id starts with the prefix are touched.
 */
export function diffReminders<T extends PlannedAlarm>(planned: T[], scheduled: ScheduledAlarm[], prefix = ID_PREFIX) {
  const ours = scheduled.filter((alarm) => alarm.id.startsWith(prefix));
  const wanted = new Map(planned.map((reminder) => [reminder.id, reminder]));
  const correct = new Set(
    ours
      .filter((a) => wanted.get(a.id)?.at === a.at && wanted.get(a.id)?.channelId === a.channelId)
      .map((a) => a.id),
  );
  return {
    cancel: ours.filter((alarm) => !wanted.has(alarm.id)).map((alarm) => alarm.id),
    // Scheduling an existing id replaces it, so a changed time or voice needs no separate cancel.
    schedule: planned.filter((reminder) => !correct.has(reminder.id)),
  };
}
