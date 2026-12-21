import { randomUUID } from 'expo-crypto';

import { dismissShown, syncAlarms } from '../../notifications/alarms';
import { installationId } from '../../services/installation';
import { loadSession } from '../../services/session';
import { addMinutes, applyAction, REMINDER_OFFSETS_MIN, scheduleFrom, type ActivityAction } from './lifecycle';
import { findActivity, saveWithOperation } from './store';
import { syncActivities } from './sync';
import type { LocalActivity, Priority } from './types';

export interface StartInput {
  householdId: number;
  templateId: number | null;
  title: string;
  intervalMin: number;
  priority: Priority;
}

/** Sets the alarms before any network call, so a reminder never depends on the internet. */
export async function startActivity(input: StartInput): Promise<LocalActivity> {
  const session = await loadSession();
  if (!session) throw new Error('Not signed in');
  const clientId = randomUUID();
  const startedAt = new Date().toISOString();
  const activity: LocalActivity = {
    ...input,
    ...scheduleFrom(addMinutes(startedAt, input.intervalMin)),
    clientId,
    serverId: null,
    ringsHere: true,
    status: 'ACTIVE',
    startedBy: { id: session.user.id, name: session.user.name },
    startedAt,
    reminderOffsetsMin: REMINDER_OFFSETS_MIN,
    snoozedUntil: null,
    endedAt: null,
    endedBy: null,
    scheduleVersion: 1,
  };
  saveWithOperation(activity, {
    type: 'start',
    request: { ...input, clientId, startedAt, installationId: installationId() },
  });
  await syncAlarms();
  syncInBackground(input.householdId);
  return activity;
}

type NewAction = { type: 'complete' | 'cancel' | 'extend' } | { type: 'snooze'; minutes: number };

/**
 * Returns false when nothing changed. Pass the version shown in a notification, so an old
 * reminder, or the same tap delivered twice, cannot snooze again.
 */
export async function actOnActivity(
  clientId: string,
  action: NewAction,
  expectedVersion?: number,
): Promise<boolean> {
  const session = await loadSession();
  const activity = findActivity(clientId);
  if (!activity) return false;
  if (action.type === 'snooze' && expectedVersion && expectedVersion !== activity.scheduleVersion) {
    return false;
  }
  const dated = { ...action, at: new Date().toISOString() } as ActivityAction;
  const actor = session ? { id: session.user.id, name: session.user.name } : null;
  const updated = applyAction(activity, dated, actor);
  if (!updated) {
    await dismissShown(clientId);
    return false;
  }
  saveWithOperation(updated, dated);
  await syncAlarms();
  await dismissShown(clientId);
  syncInBackground(activity.householdId);
  return true;
}

let lastSync: Promise<void> = Promise.resolve();

function syncInBackground(householdId: number): void {
  // A failure is fine here: the action is saved and is sent on the next sync.
  lastSync = syncActivities(householdId).catch(() => undefined);
}

/** The headless task waits for this, because Android may stop the app when the task returns. */
export function whenSynced(): Promise<void> {
  return lastSync;
}
