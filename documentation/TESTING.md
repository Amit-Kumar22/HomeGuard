# Testing

```sh
cd homeguard-backend && ./mvnw test
```

Docker must be running: integration tests start their own MySQL 8.4 container.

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

Covered: reminder schedule, offline start and done, notification buttons, duplicate taps, alarm repair, family completion. Android itself is replaced by a small fake here, so sound, reboot, battery saver and killed-app behaviour must be tested on a real phone.
