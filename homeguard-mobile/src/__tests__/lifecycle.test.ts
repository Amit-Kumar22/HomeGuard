import {
  applyAction,
  mergeServer,
  nextReminderAt,
  reminderTimes,
  scheduleFrom,
  statusAt,
} from '../features/activities/lifecycle';
import type { LocalActivity, ServerActivity } from '../features/activities/types';
import { diffReminders, planReminders } from '../notifications/planner';
import { VOICES } from '../notifications/voices';

const at = (time: string) => `2026-12-21T${time}:00.000Z`;
const ms = (time: string) => Date.parse(at(time));

function milk(changes: Partial<LocalActivity> = {}): LocalActivity {
  return {
    clientId: 'c1',
    serverId: 1,
    householdId: 1,
    templateId: 1,
    title: 'Milk on Gas',
    priority: 'HIGH',
    status: 'ACTIVE',
    startedBy: { id: 1, name: 'Amit' },
    startedAt: at('10:00'),
    intervalMin: 5,
    ...scheduleFrom(at('10:05')),
    reminderOffsetsMin: [0, 2, 5, 10, 15, 25, 35, 45, 60, 75],
    snoozedUntil: null,
    endedAt: null,
    endedBy: null,
    scheduleVersion: 1,
    ringsHere: true,
    ...changes,
  };
}

const clock = (times: number[]) => times.map((t) => new Date(t).toISOString().slice(11, 16));

test('reminders follow the agreed finite schedule', () => {
  expect(clock(reminderTimes(milk()))).toEqual([
    '10:05', '10:07', '10:10', '10:15', '10:20', '10:30', '10:40', '10:50', '11:05', '11:20',
  ]);
  expect(milk().expiresAt).toBe(at('11:50'));
});

test('next reminder moves forward and stops at the end', () => {
  expect(nextReminderAt(milk(), ms('10:06'))).toBe(ms('10:07'));
  expect(nextReminderAt(milk(), ms('11:21'))).toBeNull();
});

test('snooze keeps the activity open and starts a new batch', () => {
  const snoozed = applyAction(milk(), { type: 'snooze', minutes: 10, at: at('10:06') }, null)!;
  expect(snoozed).toMatchObject({ status: 'SNOOZED', scheduleVersion: 2, firstReminderAt: at('10:16') });
  expect(statusAt(snoozed, ms('10:10'))).toBe('SNOOZED');
  expect(statusAt(snoozed, ms('10:16'))).toBe('ACTIVE');
});

test('finished and expired activities accept no action', () => {
  const done = applyAction(milk(), { type: 'complete', at: at('10:06') }, { id: 1, name: 'Amit' })!;
  expect(done).toMatchObject({ status: 'COMPLETED', endedAt: at('10:06') });
  expect(applyAction(done, { type: 'snooze', minutes: 5, at: at('10:07') }, null)).toBeNull();
  expect(applyAction(milk(), { type: 'complete', at: at('12:00') }, null)).toBeNull();
});

test('only future reminders of open activities started here are planned', () => {
  expect(planReminders([milk()], ms('10:12')).map((r) => r.id)).toEqual(
    [3, 4, 5, 6, 7, 8, 9].map((n) => `hg:c1:1:${n}`),
  );
  expect(planReminders([milk({ ringsHere: false }), milk({ status: 'COMPLETED' })], ms('10:00'))).toEqual([]);
  expect(planReminders([milk()], ms('10:00')).at(-1)?.body).toContain('Last reminder');
});

test('diff cancels stale alarms, adds missing ones and leaves correct and foreign ones alone', () => {
  const plan = planReminders([milk()], ms('10:18'));
  const { cancel, schedule } = diffReminders(plan, [
    { id: 'hg:c1:1:4', at: ms('10:20'), channelId: VOICES.milk.channelId },
    { id: 'hg:c1:1:5', at: ms('10:31'), channelId: VOICES.milk.channelId },
    { id: 'hg:old:1:0', at: ms('10:40'), channelId: VOICES.milk.channelId },
    { id: 'someone-else', at: null, channelId: VOICES.milk.channelId },
  ]);
  expect(cancel).toEqual(['hg:old:1:0']);
  expect(schedule.map((r) => r.id)).toEqual([5, 6, 7, 8, 9].map((n) => `hg:c1:1:${n}`));
});

test('a different server clock does not move alarms already set on this phone', () => {
  const { serverId, ringsHere, ...rest } = milk();
  const server: ServerActivity = { ...rest, id: 1, ...scheduleFrom(at('10:02')) };
  expect(mergeServer(milk(), server).firstReminderAt).toBe(at('10:05'));
  expect(mergeServer(milk(), { ...server, scheduleVersion: 2 }).firstReminderAt).toBe(at('10:02'));
  expect(mergeServer(null, server).ringsHere).toBe(false);
});
