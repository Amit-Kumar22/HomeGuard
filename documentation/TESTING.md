# Testing

```sh
cd homeguard-backend && ./mvnw test
```

Docker must be running: integration tests start their own MySQL 8.4 container.

Covered today: migrations and seed data, database constraints, UTC sessions, error format, token validation (missing, expired, wrong issuer), API docs off by default.
