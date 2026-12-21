CREATE TABLE users (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(80) NOT NULL,
  email VARCHAR(254) NULL,
  mobile VARCHAR(16) NULL,
  password_hash VARCHAR(100) NOT NULL,
  timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
  status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_users_email UNIQUE (email),
  CONSTRAINT uk_users_mobile UNIQUE (mobile),
  CONSTRAINT ck_users_contact CHECK (email IS NOT NULL OR mobile IS NOT NULL),
  CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE','DISABLED'))
);

CREATE TABLE refresh_tokens (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  token_hash VARCHAR(64) NOT NULL,
  family_id VARCHAR(36) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  revoked_at DATETIME(6) NULL,
  replaced_by_id BIGINT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
  CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_refresh_tokens_next FOREIGN KEY (replaced_by_id) REFERENCES refresh_tokens (id),
  INDEX ix_refresh_tokens_family (family_id),
  INDEX ix_refresh_tokens_expiry (expires_at)
);

CREATE TABLE password_reset_codes (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  code_hash VARCHAR(64) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  used_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id),
  INDEX ix_password_reset_user (user_id, created_at)
);

CREATE TABLE households (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(80) NOT NULL,
  created_by BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_households_creator FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE TABLE household_members (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  household_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  role VARCHAR(20) NOT NULL,
  joined_at DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_household_members UNIQUE (household_id, user_id),
  CONSTRAINT fk_household_members_household FOREIGN KEY (household_id) REFERENCES households (id),
  CONSTRAINT fk_household_members_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT ck_household_members_role CHECK (role IN ('OWNER','ADMIN','MEMBER'))
);

CREATE TABLE invitations (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  household_id BIGINT NOT NULL,
  code_hash VARCHAR(64) NOT NULL,
  role VARCHAR(20) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  max_uses INT NOT NULL DEFAULT 1,
  used_count INT NOT NULL DEFAULT 0,
  revoked_at DATETIME(6) NULL,
  created_by BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_invitations_code UNIQUE (code_hash),
  CONSTRAINT fk_invitations_household FOREIGN KEY (household_id) REFERENCES households (id),
  CONSTRAINT fk_invitations_creator FOREIGN KEY (created_by) REFERENCES users (id),
  CONSTRAINT ck_invitations_role CHECK (role IN ('ADMIN','MEMBER')),
  CONSTRAINT ck_invitations_uses CHECK (max_uses > 0 AND used_count BETWEEN 0 AND max_uses)
);

CREATE TABLE notification_devices (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  installation_id VARCHAR(36) NOT NULL,
  fcm_token VARCHAR(512) NULL,
  model VARCHAR(120) NULL,
  app_version VARCHAR(40) NULL,
  last_seen_at DATETIME(6) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_notification_devices_installation UNIQUE (installation_id),
  CONSTRAINT fk_notification_devices_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE notification_preferences (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  household_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  receive_escalations BOOLEAN NOT NULL DEFAULT TRUE,
  escalate_my_activities BOOLEAN NOT NULL DEFAULT TRUE,
  delay_min INT NOT NULL DEFAULT 10,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_notification_preferences UNIQUE (household_id, user_id),
  -- Preferences belong to a membership and disappear with it.
  CONSTRAINT fk_notification_preferences_member FOREIGN KEY (household_id, user_id)
    REFERENCES household_members (household_id, user_id) ON DELETE CASCADE,
  CONSTRAINT ck_notification_preferences_delay CHECK (delay_min BETWEEN 1 AND 120)
);

CREATE TABLE activity_templates (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  household_id BIGINT NULL COMMENT 'NULL = built in',
  code VARCHAR(40) NOT NULL,
  title VARCHAR(80) NOT NULL,
  default_interval_min INT NOT NULL,
  priority VARCHAR(20) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_activity_templates UNIQUE (household_id, code),
  CONSTRAINT fk_activity_templates_household FOREIGN KEY (household_id) REFERENCES households (id),
  CONSTRAINT ck_activity_templates_interval CHECK (default_interval_min BETWEEN 1 AND 1440),
  CONSTRAINT ck_activity_templates_priority CHECK (priority IN ('NORMAL','HIGH'))
);

CREATE TABLE activities (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  client_id VARCHAR(36) NOT NULL COMMENT 'Generated on the phone; makes start idempotent',
  household_id BIGINT NOT NULL,
  started_by BIGINT NOT NULL,
  origin_device_id BIGINT NULL,
  template_id BIGINT NULL,
  title VARCHAR(80) NOT NULL,
  priority VARCHAR(20) NOT NULL,
  status VARCHAR(20) NOT NULL,
  started_at DATETIME(6) NOT NULL,
  first_reminder_at DATETIME(6) NOT NULL COMMENT 'Start of the current batch',
  snoozed_until DATETIME(6) NULL,
  escalate_at DATETIME(6) NULL,
  expires_at DATETIME(6) NOT NULL,
  ended_at DATETIME(6) NULL,
  ended_by BIGINT NULL,
  schedule_version INT NOT NULL DEFAULT 1,
  row_version BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_activities_client UNIQUE (client_id),
  CONSTRAINT fk_activities_household FOREIGN KEY (household_id) REFERENCES households (id),
  CONSTRAINT fk_activities_starter FOREIGN KEY (started_by) REFERENCES users (id),
  CONSTRAINT fk_activities_ender FOREIGN KEY (ended_by) REFERENCES users (id),
  CONSTRAINT fk_activities_device FOREIGN KEY (origin_device_id) REFERENCES notification_devices (id),
  CONSTRAINT fk_activities_template FOREIGN KEY (template_id) REFERENCES activity_templates (id),
  CONSTRAINT ck_activities_status CHECK (status IN ('ACTIVE','SNOOZED','COMPLETED','CANCELLED','EXPIRED')),
  CONSTRAINT ck_activities_priority CHECK (priority IN ('NORMAL','HIGH')),
  INDEX ix_activities_household_status (household_id, status),
  INDEX ix_activities_household_started (household_id, started_at),
  INDEX ix_activities_escalation (status, escalate_at),
  INDEX ix_activities_expiry (status, expires_at)
);

CREATE TABLE reminder_rules (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  activity_id BIGINT NOT NULL,
  first_interval_min INT NOT NULL,
  repeat_offsets JSON NOT NULL COMMENT 'Minutes after the first reminder',
  batch_size INT NOT NULL,
  escalation_enabled BOOLEAN NOT NULL,
  escalation_delay_min INT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_reminder_rules_activity UNIQUE (activity_id),
  CONSTRAINT fk_reminder_rules_activity FOREIGN KEY (activity_id) REFERENCES activities (id) ON DELETE CASCADE,
  CONSTRAINT ck_reminder_rules_batch CHECK (batch_size BETWEEN 1 AND 20)
);

CREATE TABLE reminder_deliveries (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  activity_id BIGINT NOT NULL,
  device_id BIGINT NOT NULL,
  recipient_id BIGINT NOT NULL,
  schedule_version INT NOT NULL,
  escalation_level INT NOT NULL,
  status VARCHAR(20) NOT NULL,
  attempts INT NOT NULL DEFAULT 0,
  next_attempt_at DATETIME(6) NULL,
  fcm_message_id VARCHAR(255) NULL,
  error VARCHAR(500) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_reminder_deliveries UNIQUE (activity_id, schedule_version, escalation_level, device_id),
  CONSTRAINT fk_reminder_deliveries_activity FOREIGN KEY (activity_id) REFERENCES activities (id),
  CONSTRAINT fk_reminder_deliveries_device FOREIGN KEY (device_id) REFERENCES notification_devices (id),
  CONSTRAINT fk_reminder_deliveries_recipient FOREIGN KEY (recipient_id) REFERENCES users (id),
  CONSTRAINT ck_reminder_deliveries_status CHECK (status IN ('PENDING','SENT','FAILED','SKIPPED')),
  INDEX ix_reminder_deliveries_queue (status, next_attempt_at)
);

CREATE TABLE activity_audit_logs (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  activity_id BIGINT NOT NULL,
  actor_id BIGINT NULL COMMENT 'NULL = system',
  action VARCHAR(30) NOT NULL,
  from_status VARCHAR(20) NULL,
  to_status VARCHAR(20) NOT NULL,
  detail JSON NULL,
  occurred_at DATETIME(6) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_activity_audit_activity FOREIGN KEY (activity_id) REFERENCES activities (id),
  CONSTRAINT fk_activity_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id),
  INDEX ix_activity_audit_activity (activity_id, occurred_at)
);

CREATE TABLE checklists (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  household_id BIGINT NULL COMMENT 'NULL = built in',
  type VARCHAR(20) NOT NULL,
  title VARCHAR(80) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_checklists_household FOREIGN KEY (household_id) REFERENCES households (id),
  CONSTRAINT ck_checklists_type CHECK (type IN ('NIGHT','LEAVING','VACATION','CUSTOM'))
);

CREATE TABLE checklist_items (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  checklist_id BIGINT NOT NULL,
  household_id BIGINT NULL COMMENT 'NULL = built in; set for an item one household added',
  text VARCHAR(200) NOT NULL,
  position INT NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_checklist_items_checklist FOREIGN KEY (checklist_id) REFERENCES checklists (id),
  CONSTRAINT fk_checklist_items_household FOREIGN KEY (household_id) REFERENCES households (id),
  INDEX ix_checklist_items_order (checklist_id, position)
);

CREATE TABLE checklist_sessions (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  checklist_id BIGINT NOT NULL,
  household_id BIGINT NOT NULL,
  started_by BIGINT NOT NULL,
  status VARCHAR(20) NOT NULL,
  started_at DATETIME(6) NOT NULL,
  completed_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT fk_checklist_sessions_checklist FOREIGN KEY (checklist_id) REFERENCES checklists (id),
  CONSTRAINT fk_checklist_sessions_household FOREIGN KEY (household_id) REFERENCES households (id),
  CONSTRAINT fk_checklist_sessions_starter FOREIGN KEY (started_by) REFERENCES users (id),
  CONSTRAINT ck_checklist_sessions_status CHECK (status IN ('IN_PROGRESS','COMPLETED')),
  INDEX ix_checklist_sessions_history (household_id, started_at)
);

CREATE TABLE checklist_responses (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  item_id BIGINT NOT NULL,
  item_text VARCHAR(200) NOT NULL COMMENT 'Copy, so later edits do not rewrite history',
  checked BOOLEAN NOT NULL DEFAULT FALSE,
  checked_by BIGINT NULL,
  checked_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_checklist_responses UNIQUE (session_id, item_id),
  CONSTRAINT fk_checklist_responses_session FOREIGN KEY (session_id) REFERENCES checklist_sessions (id),
  CONSTRAINT fk_checklist_responses_item FOREIGN KEY (item_id) REFERENCES checklist_items (id),
  CONSTRAINT fk_checklist_responses_checker FOREIGN KEY (checked_by) REFERENCES users (id)
);

CREATE TABLE vacation_plans (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  departure_date DATE NOT NULL,
  return_date DATE NOT NULL,
  status VARCHAR(20) NOT NULL,
  confirmed_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  CONSTRAINT uk_vacation_plans_session UNIQUE (session_id),
  CONSTRAINT fk_vacation_plans_session FOREIGN KEY (session_id) REFERENCES checklist_sessions (id),
  CONSTRAINT ck_vacation_plans_dates CHECK (return_date >= departure_date),
  CONSTRAINT ck_vacation_plans_status CHECK (status IN ('PREPARING','CONFIRMED','ENDED'))
);
