import * as Notifications from 'expo-notifications';
import * as TaskManager from 'expo-task-manager';

import { actOnActivity, whenSynced } from '../features/activities/actions';
import { syncActivities } from '../features/activities/sync';
import { readSetting } from '../db/database';
import { DONE_ACTION, NOTIFICATION_SNOOZE_MIN, SNOOZE_ACTION } from './alarms';

const BACKGROUND_TASK = 'homeguard-notifications';

/**
 * Handles Done and Snooze. Android can deliver one tap both to the background task and to the open
 * app, which is safe because the second delivery changes nothing.
 */
export async function handleAction(response: Notifications.NotificationResponse): Promise<void> {
  const { clientId, version } = response.notification.request.content.data ?? {};
  if (typeof clientId !== 'string') return;
  if (response.actionIdentifier === DONE_ACTION) {
    await actOnActivity(clientId, { type: 'complete' });
  } else if (response.actionIdentifier === SNOOZE_ACTION) {
    await actOnActivity(
      clientId,
      { type: 'snooze', minutes: NOTIFICATION_SNOOZE_MIN },
      typeof version === 'number' ? version : undefined,
    );
  }
}

/** Must run at the top level of the bundle, because the task also starts without any screen. */
export function defineBackgroundTask(): void {
  TaskManager.defineTask<Notifications.NotificationTaskPayload>(BACKGROUND_TASK, async ({ data, error }) => {
    if (error) return;
    if ('actionIdentifier' in data) {
      await handleAction(data);
      await whenSynced();
      return;
    }
    // A silent push: someone in the family changed an activity.
    const householdId = readSetting<number>('householdId');
    if (householdId) await syncActivities(householdId).catch(() => undefined);
  });
}

export async function registerBackgroundTask(): Promise<void> {
  await Notifications.registerTaskAsync(BACKGROUND_TASK);
}
