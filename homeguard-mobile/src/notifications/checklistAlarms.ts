import * as Notifications from 'expo-notifications';

import { readSetting, writeSetting } from '../db/database';
import type { ChecklistSession, ChecklistType } from '../features/checklists/api';
import type { Page } from '../features/history/HistoryScreen';
import { request } from '../services/api';
import { runAlarmJob } from './alarms';
import { diffReminders, type PlannedAlarm } from './planner';
import { VOICES, type Voice } from './voices';

/**
 * Daily checklist alarms. They are kept on this phone only: each family member chooses their own
 * time. An alarm rings at the chosen time and keeps ringing until that day's checklist is finished.
 */
export interface ChecklistAlarm {
  checklistId: number;
  title: string;
  type: ChecklistType;
  hour: number;
  minute: number;
  /** When the alarm was set. Times before this never ring, so setting 11 PM at 11:05 PM waits a day. */
  since: number;
}

export interface PlannedChecklistAlarm extends PlannedAlarm {
  checklistId: number;
  /** The chosen time on that day. The later rings of the same day share it. */
  occursAt: number;
  title: string;
  body: string;
}

/** Minutes after the chosen time. Ten rings over 75 minutes, like activity reminders. */
export const CHECKLIST_OFFSETS_MIN = [0, 2, 5, 10, 15, 20, 30, 45, 60, 75];
/** Alarms are planned this far ahead and topped up whenever the app opens. */
export const DAYS_AHEAD = 7;
/** Finishing the checklist up to this long before the chosen time also silences that day. */
export const EARLY_FINISH_MS = 2 * 60 * 60_000;

const PREFIX = 'hgc:';
const ALARMS_KEY = 'checklistAlarms';
const FINISHED_KEY = 'checklistFinished';
const MINUTE = 60_000;

const VOICE_BY_TYPE: Record<ChecklistType, Voice> = {
  NIGHT: 'night',
  LEAVING: 'leaving',
  VACATION: 'checklist',
  CUSTOM: 'checklist',
};

export function readChecklistAlarms(): Record<string, ChecklistAlarm> {
  return readSetting<Record<string, ChecklistAlarm>>(ALARMS_KEY) ?? {};
}

export function readChecklistAlarm(checklistId: number): ChecklistAlarm | null {
  return readChecklistAlarms()[checklistId] ?? null;
}

export function saveChecklistAlarm(alarm: ChecklistAlarm): void {
  writeSetting(ALARMS_KEY, { ...readChecklistAlarms(), [alarm.checklistId]: alarm });
}

export function removeChecklistAlarm(checklistId: number): void {
  const { [checklistId]: _removed, ...rest } = readChecklistAlarms();
  writeSetting(ALARMS_KEY, rest);
}

/** Drops alarms for checklists that no longer exist, and keeps titles current. True if anything changed. */
export function tidyChecklistAlarms(checklists: { id: number; title: string }[]): boolean {
  const alarms = readChecklistAlarms();
  const titles = new Map(checklists.map((c) => [c.id, c.title]));
  const kept = Object.fromEntries(
    Object.values(alarms)
      .filter((alarm) => titles.has(alarm.checklistId))
      .map((alarm) => [alarm.checklistId, { ...alarm, title: titles.get(alarm.checklistId)! }]),
  );
  if (JSON.stringify(kept) === JSON.stringify(alarms)) return false;
  writeSetting(ALARMS_KEY, kept);
  return true;
}

export function readFinished(): Record<string, number> {
  return readSetting<Record<string, number>>(FINISHED_KEY) ?? {};
}

/** Remembers the latest time a checklist was finished, from this phone or from the server. */
export function noteChecklistFinished(checklistId: number, at: number): void {
  const finished = readFinished();
  if ((finished[checklistId] ?? 0) >= at) return;
  writeSetting(FINISHED_KEY, { ...finished, [checklistId]: at });
}

export function forgetChecklistAlarms(): void {
  writeSetting(ALARMS_KEY, null);
  writeSetting(FINISHED_KEY, null);
}

function dayKey(date: Date): string {
  return `${date.getFullYear()}${String(date.getMonth() + 1).padStart(2, '0')}${String(date.getDate()).padStart(2, '0')}`;
}

/** The chosen time on yesterday, today and the following days, in the phone's own time zone. */
function dailyTimes(alarm: ChecklistAlarm, now: number): { key: string; at: number }[] {
  // Yesterday too: an 11:30 PM alarm still rings after midnight.
  return Array.from({ length: DAYS_AHEAD + 1 }, (_, index) => {
    const date = new Date(now);
    date.setDate(date.getDate() + index - 1);
    date.setHours(alarm.hour, alarm.minute, 0, 0);
    return { key: dayKey(date), at: date.getTime() };
  });
}

/** The finite list of checklist alarms that should exist on this phone right now. */
export function planChecklistAlarms(
  alarms: ChecklistAlarm[],
  finished: Record<string, number>,
  now: number,
): PlannedChecklistAlarm[] {
  return alarms.flatMap((alarm) =>
    dailyTimes(alarm, now)
      .filter(({ at }) => at >= alarm.since && (finished[alarm.checklistId] ?? 0) < at - EARLY_FINISH_MS)
      .flatMap(({ key, at }) =>
        CHECKLIST_OFFSETS_MIN.map(
          (offset, index): PlannedChecklistAlarm => ({
            id: `${PREFIX}${alarm.checklistId}:${key}:${index}`,
            at: at + offset * MINUTE,
            checklistId: alarm.checklistId,
            occursAt: at,
            title: alarm.title,
            body:
              index === CHECKLIST_OFFSETS_MIN.length - 1
                ? 'Last reminder for today. Open the app and finish the checklist.'
                : 'Check each item in person, tick it in the app, then tap Finish.',
            channelId: VOICES[VOICE_BY_TYPE[alarm.type]].channelId,
          }),
        ),
      )
      .filter((planned) => planned.at > now),
  );
}

/** Makes Android's checklist alarms match the saved times and finished checklists. */
export function syncChecklistAlarms(): Promise<void> {
  return runAlarmJob(async () => {
    const finished = readFinished();
    const scheduled = await Notifications.getAllScheduledNotificationsAsync();
    const plan = planChecklistAlarms(Object.values(readChecklistAlarms()), finished, Date.now());
    const changes = diffReminders(
      plan,
      scheduled.map((n) => ({
        id: n.identifier,
        at: Number(n.content.data?.at) || null,
        channelId: n.content.data?.channelId,
      })),
      PREFIX,
    );
    await Promise.all(changes.cancel.map((id) => Notifications.cancelScheduledNotificationAsync(id)));
    for (const alarm of changes.schedule) {
      await Notifications.scheduleNotificationAsync({
        identifier: alarm.id,
        content: {
          title: alarm.title,
          body: alarm.body,
          sound: 'default',
          priority: Notifications.AndroidNotificationPriority.MAX,
          data: { checklistId: alarm.checklistId, occursAt: alarm.occursAt, at: alarm.at, channelId: alarm.channelId },
        },
        trigger: {
          type: Notifications.SchedulableTriggerInputTypes.DATE,
          date: alarm.at,
          channelId: alarm.channelId,
          delivery: 'alarmClock',
        },
      });
    }
    // A finished checklist should not leave its alarm on the screen.
    const shown = await Notifications.getPresentedNotificationsAsync();
    await Promise.all(
      shown
        .filter(({ request: { content } }) => {
          const { checklistId, occursAt } = content.data ?? {};
          return typeof checklistId === 'number' && (finished[checklistId] ?? 0) >= Number(occursAt) - EARLY_FINISH_MS;
        })
        .map((n) => Notifications.dismissNotificationAsync(n.request.identifier)),
    );
  });
}

/**
 * Learns which checklists someone in the family finished, then updates the alarms. Asks the server
 * only when this phone has a checklist alarm, and still updates the alarms when offline.
 */
export async function refreshChecklistAlarms(householdId: number): Promise<void> {
  if (Object.keys(readChecklistAlarms()).length > 0) {
    try {
      const page = await request<Page<ChecklistSession>>({
        url: '/checklist-sessions',
        params: { householdId, size: 30 },
      });
      for (const session of page.items) {
        if (session.status === 'COMPLETED' && session.completedAt) {
          noteChecklistFinished(session.checklistId, Date.parse(session.completedAt));
        }
      }
    } catch {
      // Offline: what this phone already knows is used.
    }
  }
  await syncChecklistAlarms();
}
