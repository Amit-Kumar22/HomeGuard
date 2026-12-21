import { readdirSync } from 'node:fs';

import * as Notifications from 'expo-notifications';

import { actOnActivity, startActivity, whenSynced } from '../features/activities/actions';
import { scheduleFrom } from '../features/activities/lifecycle';
import { allActivities, clearActivities, findActivity, nextOperation } from '../features/activities/store';
import { syncActivities } from '../features/activities/sync';
import type { ServerActivity } from '../features/activities/types';
import { voiceFor, VOICES } from '../notifications/voices';
import { handleAction } from '../notifications/responses';
import * as api from '../services/api';
import { ApiFailure } from '../services/errors';
import { saveSession } from '../services/session';

jest.mock('../services/api');

const { __alarms: alarms, __shown: shown } = Notifications as unknown as {
  __alarms: Map<string, { content: any; trigger: any }>;
  __shown: Map<string, object>;
};

/** A tiny server that follows the backend's contract. */
class FakeServer {
  online = true;
  calls: string[] = [];
  activities = new Map<number, ServerActivity>();

  handle = async ({ url, data }: { url?: string; data?: any }): Promise<any> => {
    if (!this.online) throw new ApiFailure('offline', null);
    this.calls.push(url!);
    if (url === '/activities/active') {
      return [...this.activities.values()].filter((a) => ['ACTIVE', 'SNOOZED'].includes(a.status));
    }
    if (url === '/activities/start') {
      const id = this.activities.size + 1;
      const first = new Date(Date.parse(data.startedAt) + data.intervalMin * 60_000).toISOString();
      this.activities.set(id, {
        ...data,
        id,
        ...scheduleFrom(first),
        status: 'ACTIVE',
        startedBy: { id: 1, name: 'Amit' },
        reminderOffsetsMin: [0, 2, 5, 10, 15, 25, 35, 45, 60, 75],
        snoozedUntil: null,
        endedAt: null,
        endedBy: null,
        scheduleVersion: 1,
      });
      return this.activities.get(id);
    }
    const [, , idText, action] = url!.split('/');
    const activity = this.activities.get(Number(idText));
    if (!activity) throw new ApiFailure('not found', 404);
    if (action === 'complete') this.finish(activity.id, 'COMPLETED', data.occurredAt);
    if (action === 'snooze') {
      const until = new Date(Date.parse(data.occurredAt) + data.minutes * 60_000).toISOString();
      this.activities.set(activity.id, {
        ...activity,
        ...scheduleFrom(until),
        status: 'SNOOZED',
        snoozedUntil: until,
        scheduleVersion: activity.scheduleVersion + 1,
      });
    }
    return this.activities.get(activity.id);
  };

  finish(id: number, status: 'COMPLETED' | 'CANCELLED', at = new Date().toISOString()) {
    const activity = this.activities.get(id)!;
    if (!['ACTIVE', 'SNOOZED'].includes(activity.status) && activity.status !== status) {
      throw new ApiFailure('already ended', 409);
    }
    this.activities.set(id, { ...activity, status, endedAt: at, endedBy: { id: 2, name: 'Priya' } });
  }
}

let server: FakeServer;

const milk = { householdId: 1, templateId: 1, title: 'Milk on Gas', intervalMin: 5, priority: 'HIGH' as const };

const tap = (clientId: string, version: number, actionIdentifier: string) =>
  handleAction({
    actionIdentifier,
    notification: { request: { content: { data: { clientId, version } } } },
  } as unknown as Notifications.NotificationResponse);

beforeEach(async () => {
  server = new FakeServer();
  jest.mocked(api.request).mockImplementation(server.handle);
  clearActivities();
  alarms.clear();
  shown.clear();
  await saveSession({
    user: { id: 1, name: 'Amit', email: null, mobile: null, timezone: 'Asia/Kolkata' },
    accessToken: 'a',
    accessTokenExpiresAt: '2099-01-01T00:00:00Z',
    refreshToken: 'r',
  });
});

test('starting offline still sets ten exact alarms with the milk voice', async () => {
  server.online = false;
  const { clientId } = await startActivity(milk);
  await whenSynced();
  expect(alarms.size).toBe(10);
  expect(alarms.get(`hg:${clientId}:1:0`)?.trigger).toMatchObject({
    channelId: VOICES.milk.channelId,
    delivery: 'alarmClock',
  });
  expect(nextOperation()?.operation.type).toBe('start');
});

test('start and done made offline reach the server in order once online', async () => {
  server.online = false;
  const { clientId } = await startActivity(milk);
  await actOnActivity(clientId, { type: 'complete' });
  await whenSynced();
  expect(alarms.size).toBe(0);

  server.online = true;
  await syncActivities(1);
  expect(server.calls.slice(0, 2)).toEqual(['/activities/start', '/activities/1/complete']);
  expect(server.activities.get(1)?.status).toBe('COMPLETED');
  expect(nextOperation()).toBeNull();
  expect(findActivity(clientId)?.status).toBe('COMPLETED');
});

test('done from a notification cancels every alarm and clears shown reminders', async () => {
  const { clientId } = await startActivity(milk);
  await whenSynced();
  shown.set('n1', { clientId });
  shown.set('n2', { clientId: 'other' });
  await tap(clientId, 1, 'done');
  await whenSynced();
  expect(alarms.size).toBe(0);
  expect([...shown.keys()]).toEqual(['n2']);
  expect(server.activities.get(1)?.status).toBe('COMPLETED');
});

test('one snooze tap delivered twice snoozes once', async () => {
  const { clientId } = await startActivity(milk);
  await whenSynced();
  await tap(clientId, 1, 'snooze');
  await tap(clientId, 1, 'snooze');
  await whenSynced();
  expect(findActivity(clientId)).toMatchObject({ status: 'SNOOZED', scheduleVersion: 2 });
  expect(alarms.size).toBe(10);
  expect([...alarms.keys()].every((id) => id.startsWith(`hg:${clientId}:2:`))).toBe(true);
});

test('when family completes it, the next sync silences this phone', async () => {
  const { clientId } = await startActivity(milk);
  await whenSynced();
  server.finish(1, 'COMPLETED');
  await syncActivities(1);
  expect(alarms.size).toBe(0);
  expect(findActivity(clientId)?.endedBy?.name).toBe('Priya');
});

test('an action refused by the server is dropped and the server state wins', async () => {
  const { clientId } = await startActivity(milk);
  await whenSynced();
  server.finish(1, 'CANCELLED');
  await actOnActivity(clientId, { type: 'complete' });
  await whenSynced();
  expect(nextOperation()).toBeNull();
  expect(findActivity(clientId)?.status).toBe('CANCELLED');
});

test('activities started by others are listed but do not ring here', async () => {
  await server.handle({
    url: '/activities/start',
    data: { ...milk, clientId: 'theirs', startedAt: new Date().toISOString() },
  });
  await syncActivities(1);
  expect(allActivities()).toHaveLength(1);
  expect(alarms.size).toBe(0);
});

test('repeating a sync does not schedule anything twice', async () => {
  await startActivity(milk);
  await whenSynced();
  jest.mocked(Notifications.scheduleNotificationAsync).mockClear();
  await syncActivities(1);
  expect(Notifications.scheduleNotificationAsync).not.toHaveBeenCalled();
  expect(alarms.size).toBe(10);
});

test('alarms lost by the system are restored even without network', async () => {
  await startActivity(milk);
  await whenSynced();
  alarms.clear();
  server.online = false;
  await expect(syncActivities(1)).rejects.toThrow('offline');
  expect(alarms.size).toBe(10);
});

test('alarms from an older version move to the voice channel', async () => {
  await startActivity(milk);
  await whenSynced();
  for (const alarm of alarms.values()) {
    delete (alarm.content as { data: { channelId?: string } }).data.channelId;
    (alarm.trigger as { channelId: string }).channelId = 'urgent-reminders';
  }
  await syncActivities(1);
  expect(alarms.size).toBe(10);
  expect([...alarms.values()].every((a) => (a.trigger as { channelId: string }).channelId === VOICES.milk.channelId)).toBe(true);
});

test.each([
  ['Milk on Gas', 'milk'], ['dudh garam', 'milk'], ['दूध गैस पर', 'milk'], ['Tea on Gas', 'tea'], ['Food on Gas', 'food'],
  ['सब्ज़ी', 'food'], ['Geyser ON', 'geyser'], ['गीज़र', 'geyser'], ['Iron ON', 'iron'], ['Heater ON', 'heater'],
  ['Washing Machine', 'washing'], ['kapde', 'washing'], ['Eggs on gas', 'gas'], ['Take medicine', 'other'], ['Steam room', 'other'],
])('%s is spoken with the %s voice', (title, voice) => {
  expect(voiceFor(title)).toBe(voice);
});

test('every voice has its sound file', () => {
  const files = readdirSync('assets/sounds').sort();
  expect(Object.values(VOICES).map((voice) => voice.sound).sort()).toEqual(files);
});
