# HomeGuard

A private Android app that helps a family remember home-safety tasks.

> HomeGuard only sends reminders. It cannot detect whether gas or an appliance is on. Always check physically and never leave cooking unattended.

- `homeguard-backend/`: Spring Boot API ([setup](documentation/LOCAL_SETUP.md))
- `homeguard-mobile/`: Expo Android app
- `deployment/`: service, Nginx, release and backup files
- `documentation/`: architecture, database, API, notifications, security, testing, deployment, APK

## Status

- [x] Phase 1: architecture
- [x] Phase 2: backend foundation
- [x] Phase 3: authentication
- [x] Phase 4: family management
- [x] Phase 5: activity engine
- [x] Phase 6: mobile foundation
- [ ] Phase 7: notification engine (built and unit tested; real phone test pending)
- [x] Phase 8: checklists
- [ ] Phase 9: Firebase and escalation (built; delivery to a real phone pending)
- [ ] Phase 10: deployment
- [ ] Phase 11: APK release
