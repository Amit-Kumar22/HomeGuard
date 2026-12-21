# Database design

The schema lives in `homeguard-backend/src/main/resources/db/migration`. Flyway applies it at startup and Hibernate only validates it.

## ER diagram

```mermaid
erDiagram
  users ||--o{ refresh_tokens : has
  users ||--o{ password_reset_codes : requests
  users ||--o{ household_members : joins
  households ||--o{ household_members : has
  households ||--o{ invitations : issues
  households ||--o{ activity_templates : customises
  households ||--o{ activities : owns
  users ||--o{ activities : starts
  activity_templates |o--o{ activities : based_on
  activities ||--|| reminder_rules : uses
  activities ||--o{ reminder_deliveries : escalates
  activities ||--o{ activity_audit_logs : records
  users ||--o{ notification_devices : registers
  notification_devices ||--o{ reminder_deliveries : receives
  household_members ||--|| notification_preferences : sets
  households ||--o{ checklists : customises
  checklists ||--o{ checklist_items : contains
  checklists ||--o{ checklist_sessions : run_as
  checklist_sessions ||--o{ checklist_responses : has
  checklist_items ||--o{ checklist_responses : answers
  checklist_sessions ||--o| vacation_plans : details
```

## Table design

All tables have a `BIGINT` key plus UTC `DATETIME(6)` `created_at` and `updated_at`. The tables I added are marked "added".

- **users**: accounts. name, email (unique), mobile in E.164 form (unique), password_hash, timezone, status. At least one of email or mobile is required.
- **refresh_tokens** (added; needed for rotation and logout): user_id, token_hash (unique), family_id, expires_at, revoked_at, replaced_by_id.
- **password_reset_codes** (added): user_id, code_hash, expires_at, attempts, used_at.
- **households**: name, created_by.
- **household_members**: household_id, user_id, role, joined_at. Unique (household_id, user_id). A household always keeps an OWNER.
- **invitations**: household_id, code_hash (unique), role, expires_at, max_uses, used_count, revoked_at, created_by.
- **activity_templates**: household_id (null = built-in), code, title, default_interval_min, priority, active.
- **activities**: client_id UUID (unique, makes start idempotent), household_id, started_by, origin_device_id, template_id, title, priority, status, started_at, first_reminder_at, snoozed_until, escalate_at, expires_at, ended_at, ended_by, schedule_version, row_version. Indexes: (household_id, status), (household_id, started_at), (status, escalate_at), (status, expires_at).
- **reminder_rules**: activity_id (unique), first_interval_min, repeat_offsets JSON, batch_size, escalation_enabled, escalation_delay_min (1 to 60, counted from the first reminder). A snapshot, so later template edits do not change a running timer.
- **reminder_deliveries**: push log and send queue. activity_id, device_id, recipient_id, schedule_version, escalation_level, status, attempts, next_attempt_at, fcm_message_id, error. Unique (activity_id, schedule_version, escalation_level, device_id) prevents duplicates.
- **checklists**: household_id (null = built-in), type NIGHT / LEAVING / VACATION / CUSTOM, title, active.
- **checklist_items**: checklist_id, household_id (null = built-in, set for a family's own item), text, position, active. Soft-deleted so history stays readable.
- **checklist_sessions**: checklist_id, household_id, started_by, status IN_PROGRESS / COMPLETED, started_at, completed_at.
- **checklist_responses**: session_id, item_id, item_text snapshot, checked, checked_by, checked_at. Unique (session_id, item_id).
- **vacation_plans** (added; dates do not belong on every session): session_id (unique), departure_date, return_date, status, confirmed_at. Return date cannot precede departure.
- **notification_devices**: user_id, installation_id (unique), fcm_token, model, app_version, last_seen_at, active.
- **notification_preferences**: household_id, user_id, receive_escalations, escalate_my_activities, delay_min (1 to 60, counted from the first reminder). Unique (household_id, user_id).
- **activity_audit_logs**: append-only. activity_id, actor_id, action, from_status, to_status, detail JSON, occurred_at.
