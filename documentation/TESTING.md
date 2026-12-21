# Testing

```sh
cd homeguard-backend && ./mvnw test
```

Docker must be running: integration tests start their own MySQL 8.4 container.

Covered today: migrations and seed data, database constraints, UTC sessions, error format, token validation (missing, expired, wrong issuer), API docs off by default.

- Auth: setup code, validation, login by email or mobile, rate limit, token rotation and reuse, logout, password reset.
- Family: roles, single-use, expired and revoked invitations, last-owner rule, and a 404 for outsiders on every household route.
- Activities: template defaults, idempotent start and snooze, one winner for simultaneous done and cancel, expiry, late offline actions, extension, preferences, device ownership, household isolation.
