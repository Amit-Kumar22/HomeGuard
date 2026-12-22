import * as Notifications from 'expo-notifications';

import { allActivities } from '../features/activities/store';
import { diffReminders, planReminders, type PlannedReminder } from './planner';
import { VOICES } from './voices';

const FAMILY_CHANNEL = 'family-alerts';
/** Used by version 1.0.0, which played one short tone. */
const OLD_CHANNELS = ['urgent-reminders', 'reminders'];

export const REMINDER_CATEGORY = 'activity-reminder';
export const DONE_ACTION = 'done';
export const SNOOZE_ACTION = 'snooze';
export const NOTIFICATION_SNOOZE_MIN = 5;

/** As long as the voice: 0.7 seconds on, 1.3 off, for one minute. */
const MINUTE_VIBRATION = [0, ...Array.from({ length: 30 }, () => [700, 1300]).flat()];

/** Android remembers channels, so repeating this is harmless. */
export async function prepareNotifications(): Promise<void> {
  const loud = {
    importance: Notifications.AndroidImportance.MAX,
    enableVibrate: true,
    lockscreenVisibility: Notifications.AndroidNotificationVisibility.PUBLIC,
  };
  await Promise.all([
    ...Object.values(VOICES).map(({ channelId, name, sound }) =>
      Notifications.setNotificationChannelAsync(channelId, {
        ...loud,
        name,
        sound,
        vibrationPattern: MINUTE_VIBRATION,
        // Follows the alarm volume, so it also rings when the phone is set to vibrate.
        audioAttributes: { usage: Notifications.AndroidAudioUsage.ALARM },
      }),
    ),
    Notifications.setNotificationChannelAsync(FAMILY_CHANNEL, {
      ...loud,
      name: 'Family alerts',
      sound: 'default',
      vibrationPattern: [0, 600, 300, 600, 300, 600],
    }),
    Notifications.setNotificationCategoryAsync(REMINDER_CATEGORY, [
      { identifier: DONE_ACTION, buttonTitle: 'Done', options: { opensAppToForeground: false } },
      {
        identifier: SNOOZE_ACTION,
        buttonTitle: `Snooze ${NOTIFICATION_SNOOZE_MIN} min`,
        options: { opensAppToForeground: false },
      },
    ]),
  ]);
}

/** Run after syncAlarms, so that no alarm still points to a removed channel. */
export async function removeOldChannels(): Promise<void> {
  await Promise.all(OLD_CHANNELS.map((id) => Notifications.deleteNotificationChannelAsync(id)));
}

let queue: Promise<void> = Promise.resolve();

/** Every change to Android's alarms goes through here, one at a time, to avoid duplicates. */
export function runAlarmJob(job: () => Promise<void>): Promise<void> {
  const run = queue.then(job);
  queue = run.catch(() => undefined);
  return run;
}

/** Makes Android's alarms match the saved activities. */
export function syncAlarms(): Promise<void> {
  return runAlarmJob(applyPlan);
}

async function applyPlan(): Promise<void> {
  const scheduled = await Notifications.getAllScheduledNotificationsAsync();
  const plan = planReminders(allActivities(), Date.now());
  const changes = diffReminders(
    plan,
    scheduled.map((n) => ({
      id: n.identifier,
      at: Number(n.content.data?.at) || null,
      channelId: n.content.data?.channelId,
    })),
  );
  // Cancel first: a stale reminder is worse than a new one that arrives a moment later.
  await Promise.all(changes.cancel.map((id) => Notifications.cancelScheduledNotificationAsync(id)));
  for (const reminder of changes.schedule) {
    await schedule(reminder);
  }
}

async function schedule(reminder: PlannedReminder): Promise<void> {
  await Notifications.scheduleNotificationAsync({
    identifier: reminder.id,
    content: {
      title: reminder.title,
      body: reminder.body,
      sound: 'default',
      priority: Notifications.AndroidNotificationPriority.MAX,
      categoryIdentifier: REMINDER_CATEGORY,
      data: { clientId: reminder.clientId, version: reminder.version, at: reminder.at, channelId: reminder.channelId },
    },
    trigger: {
      type: Notifications.SchedulableTriggerInputTypes.DATE,
      date: reminder.at,
      channelId: reminder.channelId,
      delivery: 'alarmClock',
    },
  });
}

/** Clears reminders already showing for an activity that has been answered. */
export async function dismissShown(clientId: string): Promise<void> {
  const shown = await Notifications.getPresentedNotificationsAsync();
  await Promise.all(
    shown
      .filter((n) => n.request.content.data?.clientId === clientId)
      .map((n) => Notifications.dismissNotificationAsync(n.request.identifier)),
  );
}

export async function cancelAllAlarms(): Promise<void> {
  await Notifications.cancelAllScheduledNotificationsAsync();
  await Notifications.dismissAllNotificationsAsync();
}
