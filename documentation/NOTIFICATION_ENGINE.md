# Notification engine

> Approved design. Features are built phase by phase; the README lists what exists today.

## Activity lifecycle and notification state machine

```mermaid
stateDiagram-v2
  [*] --> ACTIVE : start
  ACTIVE --> SNOOZED : snooze
  SNOOZED --> ACTIVE : snooze ends
  SNOOZED --> SNOOZED : snooze again
  ACTIVE --> COMPLETED : done
  SNOOZED --> COMPLETED : done
  ACTIVE --> CANCELLED : cancel
  SNOOZED --> CANCELLED : cancel
  ACTIVE --> EXPIRED : batch ended, no response
  COMPLETED --> [*]
  CANCELLED --> [*]
  EXPIRED --> [*]
```

- **Batch:** with a 5-minute interval started at 10:00, reminders fire at 10:05, 10:07, 10:10, 10:15 and 10:20, then 10:30, 10:40, 10:50, 11:05 and 11:20. That is 10 in total, then it stops.
- The last reminder says reminders are ending. "Keep reminding" in the app explicitly schedules one more batch.
- **EXPIRED** is set 30 minutes after the last reminder. It means "nobody confirmed", never "safe".
- **Snooze** cancels the batch, raises `schedule_version` and schedules a new batch from the snooze end. It also moves escalation later.
- **Final states win.** Repeating the same action returns the current state; a conflicting one returns 409 with the current state.
- Each alarm ID is `clientId:version:sequence`, so rescheduling replaces alarms instead of duplicating them.

## Notification reliability

- **Local alarms:** SDK 58 supports `delivery: 'alarmClock'`, which uses Android's `setAlarmClock()`. Its source shows it falls back to inexact alarms if permission is missing.
- **Permission:** `USE_EXACT_ALARM` on Android 13+ (HomeGuard is a timer app) and `SCHEDULE_EXACT_ALARM` on Android 12.
- **App killed or phone rebooted:** Android holds the alarms, and the library restores them after boot. "Force stop" removes them until the app is reopened.
- **Done and Snooze buttons:** a background task cancels the alarms first, then syncs. If tests show this fails on a killed app, the buttons will open the app instead.
- **Reconciliation:** on launch, foreground and reconnect: send queued actions, fetch server state, cancel stale alarms, add missing ones.
- **Someone else taps Done:** the starting phone gets a silent push to cancel its alarms. That push can be late or lost, so one stale reminder is possible.
- **Escalation:** a 30-second job locks due rows, writes delivery rows in the same transaction, re-checks status just before sending, and retries with a limit.
- **Offline limits:** a timer started offline cannot alert the family until it syncs, and the app will say so. A Done tapped offline may still trigger a family alert.
- **No guarantees:** silent mode, Do Not Disturb and phone-maker battery savers can still block reminders. The health check screen shows what is wrong.

## Late reports from offline phones

- Every action carries `occurredAt`. The server limits it to the range from the activity's start to now.
- If the server already expired an activity, an action taken before the expiry still counts.
- Repeating a start, snooze, extend, done or cancel changes nothing the second time.

## Spoken reminders

Each reminder plays a chime and a Hindi sentence, repeated for one minute, on the phone's alarm volume. `src/notifications/voices.ts` picks the voice from words in the title, such as milk, doodh or दूध. Other titles get a general sentence.

- The sentences say "must have" or "please check", never that something is on or off. HomeGuard cannot know that.
- `scripts/make-voices.sh` creates the files in `assets/sounds` with the macOS voice Lekha, which Apple licenses for personal use only. To use a family member's voice instead, replace a file with a recording of the same name.
- Android fixes the sound when a channel is first created. After changing a file, also change that voice's `channelId`.
- After an update, open the app once so that waiting reminders move to the new channels.
- Family alerts still use the phone's normal notification tone.

## Daily checklist alarms

Any checklist except vacation can have a daily alarm, set from its card on the Checklists tab. Code: `src/notifications/checklistAlarms.ts`.

- The time is stored on the phone only (SQLite `settings`), so each family member chooses their own. The server is not changed.
- At the chosen time it rings 10 times over 75 minutes (0, 2, 5, 10, 15, 20, 30, 45, 60 and 75 minutes), with the night, leaving home or general checklist voice.
- Tapping the alarm continues the unfinished session, or starts one.
- Finishing the checklist stops the rest of that day, also if it is finished up to 2 hours before the time. Someone else finishing it counts once this phone opens the app, which then asks the server for finished sessions. A phone with the app closed keeps ringing until then.
- Alarms are planned 7 days ahead and topped up whenever the app opens or returns to the front. A phone left unopened for 7 days stops ringing.
- A time already passed when the alarm is set starts the next day.
- Ids start with `hgc:`, so activity reminders (`hg:`) and checklist alarms never cancel each other.
- About 70 alarms per checklist alarm. Android allows about 500 per app, so a few checklist alarms plus activity reminders fit.
