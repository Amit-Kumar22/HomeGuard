# Architecture

> Approved design. Features are built phase by phase; the README lists what exists today.

## System architecture

- **Mobile:** Expo SDK 58 with its bundled React Native 0.88.2 (not the newer 0.89.1), TypeScript strict, development build.
- **Backend:** one Spring Boot 4.2.1 modular monolith, Java 21, Flyway, springdoc 3.3, Firebase Admin 9.12. Final compatibility is proven by the first Phase 2 build.
- **Database:** MySQL 8.4 LTS in tests and production. Your local MySQL is 9.6, so tests use a container.
- **Flow:** phone → HTTPS → Nginx → Spring Boot on localhost → MySQL. Spring Boot → FCM → family phones.
- **Offline-first timers:** the phone saves the activity and schedules its alarms first, then syncs. A dead network never blocks a reminder.
- **Push:** the backend calls FCM directly, with no Expo push service in between.

## Modules

Backend, each with controller, service, repository, DTO and entity:
- `auth`: registration, login, token rotation, rate limits
- `users`: profile, timezone
- `household`, `invitations`: membership, roles, codes, the shared access guard
- `activities`: templates, lifecycle, sync
- `reminders`: escalation scheduler, expiry sweep
- `notifications`: devices, preferences, FCM sender, delivery log
- `checklist`: templates, sessions, vacation plans
- `history`: audit log and history queries
- `common`, `configuration`: errors, response format, security, clock

Mobile:
- `features/`: auth, dashboard, activities, checklist, family, history, settings
- `notifications/`: planner (pure functions), scheduler, action handler, reconciler
- `services/`: Axios client, token refresh, sync queue in `expo-sqlite`
- `state/` (Zustand), `components/`, `theme/`

## Mobile screens

- **Signed out:** Welcome with safety notice, Login, Register, Reset password
- **Setup:** Create or join household, Notification permission and battery guide
- **Tabs:** Home, Checklists, Family, History, Settings
- **Home:** greeting, household, active reminders, quick start, checklist cards, vacation, recent and family activity
- **Checklists tab:** each checklist card can set a daily alarm on this phone that rings until the checklist is finished
- **Pushed screens:** Start activity, Activity detail (large Done / Snooze / Cancel), Checklist session, Session summary, Vacation plan, Invite, Member detail, Alert preferences, Reminder health check
- Every data screen has loading, empty, error and offline states, in light and dark themes.
- The physical-check notice appears on first run, the start screen and activity detail.
