import * as Notifications from 'expo-notifications';

import { syncAlarms } from '../notifications/alarms';
import {
  forgetChecklistAlarms,
  noteChecklistFinished,
  planChecklistAlarms,
  refreshChecklistAlarms,
  saveChecklistAlarm,
  syncChecklistAlarms,
  tidyChecklistAlarms,
  readChecklistAlarms,
  type ChecklistAlarm,
} from '../notifications/checklistAlarms';
import { VOICES } from '../notifications/voices';
import * as api from '../services/api';

jest.mock('../services/api');

const { __alarms: alarms, __shown: shown } = Notifications as unknown as {
  __alarms: Map<string, { content: any; trigger: any }>;
  __shown: Map<string, object>;
};

/** A local time on 22 December 2026, or a later day. */
function at(time: string, dayOffset = 0): number {
  const [hour, minute] = time.split(':').map(Number);
  return new Date(2026, 11, 22 + dayOffset, hour, minute).getTime();
}

const night: ChecklistAlarm = {
  checklistId: 1,
  title: 'Night Safety Check',
  type: 'NIGHT',
  hour: 23,
  minute: 0,
  since: at('10:00'),
};

const leaving: ChecklistAlarm = { ...night, checklistId: 2, title: 'Leaving Home', type: 'LEAVING', hour: 9 };

let now = at('10:00');

beforeEach(() => {
  jest.clearAllMocks();
  alarms.clear();
  shown.clear();
  forgetChecklistAlarms();
  now = at('10:00');
  jest.spyOn(Date, 'now').mockImplementation(() => now);
});

afterEach(() => jest.restoreAllMocks());

test('rings ten times a day for the next seven days, starting at the chosen time', () => {
  const plan = planChecklistAlarms([night], {}, now);
  expect(plan).toHaveLength(70);
  expect(plan.slice(0, 10).map((a) => a.at)).toEqual(
    ['23:00', '23:02', '23:05', '23:10', '23:15', '23:20', '23:30', '23:45'].map((t) => at(t)).concat([at('00:00', 1), at('00:15', 1)]),
  );
  expect(plan[0]!.channelId).toBe(VOICES.night.channelId);
  expect(plan[9]!.body).toMatch(/Last reminder/);
  expect(new Set(plan.map((a) => a.id)).size).toBe(70);
});

test('a time already passed when the alarm is set waits until the next day', () => {
  now = at('23:05');
  const plan = planChecklistAlarms([{ ...night, since: now }], {}, now);
  expect(plan[0]!.at).toBe(at('23:00', 1));
});

test('finishing the checklist stops that day but not the next', () => {
  now = at('23:12');
  const plan = planChecklistAlarms([night], { 1: at('23:11') }, now);
  expect(plan[0]!.at).toBe(at('23:00', 1));
});

test('finishing up to two hours early also counts for that day', () => {
  expect(planChecklistAlarms([night], { 1: at('21:30') }, now)[0]!.at).toBe(at('23:00', 1));
  expect(planChecklistAlarms([night], { 1: at('20:00') }, now)[0]!.at).toBe(at('23:00'));
});

test('an unfinished checklist keeps ringing after midnight', () => {
  now = at('00:05', 1);
  const plan = planChecklistAlarms([night], {}, now);
  expect(plan[0]!.at).toBe(at('00:15', 1));
});

test('each checklist type has its own voice', () => {
  const plan = planChecklistAlarms([leaving, { ...night, checklistId: 3, type: 'CUSTOM' }], {}, now);
  expect(plan.find((a) => a.checklistId === 2)!.channelId).toBe(VOICES.leaving.channelId);
  expect(plan.find((a) => a.checklistId === 3)!.channelId).toBe(VOICES.checklist.channelId);
});

test('alarms are scheduled, and activity reminders leave them alone', async () => {
  saveChecklistAlarm(night);
  await syncChecklistAlarms();
  expect(alarms.size).toBe(70);
  const first = alarms.get('hgc:1:20261222:0')!;
  expect(first.trigger).toMatchObject({ date: at('23:00'), channelId: VOICES.night.channelId, delivery: 'alarmClock' });
  expect(first.content.data).toMatchObject({ checklistId: 1, occursAt: at('23:00') });

  await syncAlarms();
  expect(alarms.size).toBe(70);

  // Running again changes nothing.
  (Notifications.scheduleNotificationAsync as jest.Mock).mockClear();
  await syncChecklistAlarms();
  expect(Notifications.scheduleNotificationAsync).not.toHaveBeenCalled();
});

test('finishing removes the rest of today and clears the alarm on screen', async () => {
  saveChecklistAlarm(night);
  await syncChecklistAlarms();
  now = at('23:06');
  shown.set('hgc:1:20261222:2', { checklistId: 1, occursAt: at('23:00'), at: at('23:05') });
  noteChecklistFinished(1, now);
  await syncChecklistAlarms();
  expect([...alarms.keys()].some((id) => id.startsWith('hgc:1:20261222:'))).toBe(false);
  expect(alarms.has('hgc:1:20261223:0')).toBe(true);
  expect(shown.size).toBe(0);
});

test('a checklist finished on another phone silences this one', async () => {
  saveChecklistAlarm(night);
  now = at('23:03');
  jest.mocked(api.request).mockResolvedValue({
    items: [{ checklistId: 1, status: 'COMPLETED', completedAt: new Date(at('23:01')).toISOString() }],
  });
  await refreshChecklistAlarms(1);
  expect(api.request).toHaveBeenCalledWith(expect.objectContaining({ url: '/checklist-sessions' }));
  expect([...alarms.keys()].some((id) => id.startsWith('hgc:1:20261222:'))).toBe(false);
});

test('without a checklist alarm the server is not asked, and offline still works', async () => {
  await refreshChecklistAlarms(1);
  expect(api.request).not.toHaveBeenCalled();

  saveChecklistAlarm(night);
  jest.mocked(api.request).mockRejectedValue(new Error('offline'));
  await refreshChecklistAlarms(1);
  expect(alarms.size).toBe(70);
});

test('turning off, deleting the checklist or signing out removes the alarms', async () => {
  saveChecklistAlarm(night);
  saveChecklistAlarm(leaving);
  expect(tidyChecklistAlarms([{ id: 1, title: 'Night check' }])).toBe(true);
  expect(Object.values(readChecklistAlarms())).toEqual([{ ...night, title: 'Night check' }]);
  expect(tidyChecklistAlarms([{ id: 1, title: 'Night check' }])).toBe(false);

  await syncChecklistAlarms();
  expect(alarms.size).toBe(70);
  forgetChecklistAlarms();
  await syncChecklistAlarms();
  expect(alarms.size).toBe(0);
});
