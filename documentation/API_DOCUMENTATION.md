# API

> Contract for all phases. With `API_DOCS_ENABLED=true`, `/swagger-ui.html` shows the endpoints that exist today.

## API specification

Success is `{ data, timestamp }`. Errors are `{ code, message, fieldErrors, traceId, timestamp }`. All routes sit under `/api/v1` and need a Bearer token unless marked public. Another household's data returns 404.

Common errors: 400 validation, 401 token, 403 role, 404 not found, 409 state conflict, 429 rate limit.

- **Auth**
  - `POST /auth/register` (public): name, email or mobile, password (10–72 bytes), accessCode, timezone → user, tokens
  - `POST /auth/login` (public): identifier, password → user, tokens
  - `POST /auth/refresh` (public): refreshToken → new token pair
  - `POST /auth/logout`: refreshToken, installationId → 204
  - `POST /auth/password-reset/request` (public, added): email → always 202, so accounts cannot be discovered
  - `POST /auth/password-reset` (public, added): identifier, resetCode, newPassword → 204
- **Users** (added): `GET /users/me`, `PUT /users/me` with name and timezone
- **Households**
  - `POST /households`: name → household, caller becomes OWNER
  - `GET /households`, `GET /households/{id}`, `GET /households/{id}/members`: any member
  - `POST /households/{id}/invite`: role, expiresInHours (default 48), maxUses (default 1) → code, shown once; OWNER or ADMIN (only an OWNER can invite an ADMIN)
  - `GET /households/{id}/invitations`, `DELETE /households/{id}/invitations/{invitationId}` (added): list usable codes, revoke one; OWNER or ADMIN
  - `POST /households/join`: code → household
  - `DELETE /households/{id}/members/{userId}`: OWNER removes anyone else; ADMIN removes MEMBER only
  - `PUT /households/{id}/members/{userId}/role` (added): OWNER only
  - `POST /households/{id}/leave` (added): the last OWNER must transfer ownership first
- **Activities** (any household member)
  - `GET /activity-templates?householdId=` (added)
  - `POST /activities/start`: clientId, householdId, templateId or title, intervalMin (1–1440), priority, startedAt, installationId → activity with firstReminderAt, reminderOffsetsMin and scheduleVersion; repeating a clientId returns the original. Interval and priority default to the template
  - `GET /activities/active?householdId=`, `GET /activities/history?householdId=&page=&size=`, `GET /activities/{id}`
  - `POST /activities/{id}/complete` and `/cancel`: occurredAt → activity
  - `POST /activities/{id}/snooze`: minutes (1–60), occurredAt → activity
  - `POST /activities/{id}/extend` (added): schedules one more batch
- **Checklists**
  - `GET /checklists`, `POST /checklists`: title, type, items
  - `POST /checklists/{id}/items`, `DELETE /checklist-items/{id}` (added)
  - `POST /checklists/{id}/sessions` → session with every item unchecked
  - `GET /checklist-sessions` (added, paged history), `GET /checklist-sessions/{id}`
  - `PUT /checklist-responses/{id}`: checked → response, completion percentage
  - `POST /checklist-sessions/{id}/complete` (added) → summary of done and missed items
- **Vacation** (added): `POST /vacations` with dates, `GET /vacations/current`, `POST /vacations/{id}/confirm`, `POST /vacations/{id}/end`
- **Notifications:** `GET /notification-preferences?householdId=`, `PUT /notification-preferences`, `POST /devices/register`, `POST /devices/unregister`

Example, `POST /api/v1/activities/start`:

```json
{ "clientId": "5b0c…", "householdId": 1, "templateId": 1, "intervalMin": 5,
  "priority": "HIGH", "startedAt": "2026-12-21T04:30:00Z", "installationId": "a91f…" }
```
```json
{ "data": { "id": 42, "status": "ACTIVE", "title": "Milk on Gas",
  "firstReminderAt": "2026-12-21T04:35:00Z", "scheduleVersion": 1 },
  "timestamp": "2026-12-21T04:30:01Z" }
```

Examples for every other endpoint go into OpenAPI and `API_DOCUMENTATION.md` as each one is built.
