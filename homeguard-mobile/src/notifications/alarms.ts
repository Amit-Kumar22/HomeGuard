import * as Notifications from 'expo-notifications';

import { allActivities } from '../features/activities/store';
import { diffReminders, planReminders, type PlannedReminder } from './planner';

export const CHANNELS = {
  urgent: 'urgent-reminders',
  normal: 'reminders',
  family: 'family-alerts',
} as const;

export const REMINDER_CATEGORY = 'activity-reminder';
export const DONE_ACTION = 'done';
export const SNOOZE_ACTION = 'snooze';
export const NOTIFICATION_SNOOZE_MIN = 5;

/** Android remembers channels, so repeating this is harmless. */
export async function prepareNotifications(): Promise<void> {
  const loud = {
    importance: Notifications.AndroidImportance.MAX,
    vibrationPattern: [0, 600, 300, 600, 300, 600],
    enableVibrate: true,
    sound: 'default',
    lockscreenVisibility: Notifications.AndroidNotificationVisibility.PUBLIC,
  };
  await Promise.all([
    Notifications.setNotificationChannelAsync(CHANNELS.urgent, {
      ...loud,
      name: 'Gas and heating reminders',
      // Follows the phone's alarm volume instead of its notification volume.
      audioAttributes: { usage: Notifications.AndroidAudioUsage.ALARM },
    }),
    Notifications.setNotificationChannelAsync(CHANNELS.normal, { ...loud, name: 'Other reminders' }),
    Notifications.setNotificationChannelAsync(CHANNELS.family, { ...loud, name: 'Family alerts' }),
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

let queue: Promise<void> = Promise.resolve();

/** Makes Android's alarms match the saved activities. Runs one at a time to avoid duplicates. */
export function syncAlarms(): Promise<void> {
  const run = queue.then(applyPlan);
  queue = run.catch(() => undefined);
  return run;
}

async function applyPlan(): Promise<void> {
  const scheduled = await Notifications.getAllScheduledNotificationsAsync();
  const plan = planReminders(allActivities(), Date.now());
  const changes = diffReminders(
    plan,
    scheduled.map((n) => ({ id: n.identifier, at: Number(n.content.data?.at) || null })),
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
      data: { clientId: reminder.clientId, version: reminder.version, at: reminder.at },
    },
    trigger: {
      type: Notifications.SchedulableTriggerInputTypes.DATE,
      date: reminder.at,
      channelId: reminder.highPriority ? CHANNELS.urgent : CHANNELS.normal,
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
