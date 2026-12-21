# Testing

```sh
cd homeguard-backend && ./mvnw test
```

Docker must be running: integration tests start their own MySQL 8.4 container. To test another version, such as the server's: `./mvnw test -DargLine="-Dmysql.version=8.0.46"`. All 56 tests passed on both on 21 December 2026.

Also run by hand that day: the packaged JAR over HTTP with the real Firebase project. Registration, invitation, reminder, escalation and completion worked. Firebase accepted the server key and rejected the made-up phone token, as expected. Delivery to a real phone is not tested yet.

On the server: health over HTTPS, 401 without a token, API docs and other actuator pages closed, port 8095 unreachable from outside, backup file readable, and a password reset email accepted by Gmail.

Covered today: migrations and seed data, database constraints, UTC sessions, error format, token validation (missing, expired, wrong issuer), API docs off by default.

- Auth: setup code, validation, login by email or mobile, rate limit, token rotation and reuse, logout, password reset.
- Family: roles, single-use, expired and revoked invitations, last-owner rule, and a 404 for outsiders on every household route.
- Activities: template defaults, idempotent start and snooze, one winner for simultaneous done and cancel, expiry, late offline actions, extension, preferences, device ownership, household isolation.
- Checklists and vacation: progress, reopening, custom items, history, dates, household isolation.
- Family alerts (with a fake Firebase): delay, wording, no duplicates, retries, stop after completion or snooze, opt-out, removed members.

Mobile:

```sh
cd homeguard-mobile && npm run typecheck && npm test
```

Covered: reminder schedule, offline start and done, notification buttons, duplicate taps, alarm repair, family completion, choice of voice, moving old alarms to the voice channels, no repeated push-token registration. Android itself is replaced by a small fake here, so sound, reboot, battery saver and killed-app behaviour must be tested on a real phone.
