-- ============================================================================
-- FokusFlow – PostgreSQL DDL (v1)
-- Anforderungen/Modell: User, Plan, FocusBlock, Reflection, Notification
-- Konventionen: snake_case, UUID PK (gen_random_uuid), timestamptz Timestamps
-- ============================================================================

-- Extensions (für UUIDs & case-insensitive E-Mails)
CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS citext;

-- ============================================================================
-- Enums
-- ============================================================================
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'focus_block_status') THEN
    CREATE TYPE focus_block_status AS ENUM ('PLANNED','RUNNING','PAUSED','DONE','MISSED','CANCELLED');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'notification_kind') THEN
    CREATE TYPE notification_kind AS ENUM ('FOCUS_BLOCK_MISSED','REFLECTION_DUE','GENERAL');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'notification_status') THEN
    CREATE TYPE notification_status AS ENUM ('QUEUED','SENT','FAILED','CANCELLED');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'share_role') THEN
    CREATE TYPE share_role AS ENUM ('OWNER','EDITOR','VIEWER');
  END IF;

  IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'user_role') THEN
    CREATE TYPE user_role AS ENUM ('USER','ADMIN');
  END IF;
END$$;

-- ============================================================================
-- Helpers: updated_at Trigger
-- ============================================================================
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  NEW.updated_at := NOW();
  RETURN NEW;
END$$;

-- ============================================================================
-- users
-- ============================================================================
CREATE TABLE IF NOT EXISTS users (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  email           CITEXT NOT NULL UNIQUE,
  password_hash   TEXT   NOT NULL,           -- für Spring Security (BCrypt/Argon2)
  phone_number    TEXT,                      -- Optional phone number
  display_name    TEXT,
  locale          VARCHAR(8) NOT NULL DEFAULT 'de-CH',
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at      TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS user_roles (
  id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id   UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  role      TEXT NOT NULL,
  UNIQUE (user_id, role)
);

CREATE TRIGGER trg_users_updated_at
BEFORE UPDATE ON users
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================================
-- plans (Wochenpläne)
-- ============================================================================
CREATE TABLE IF NOT EXISTS plans (
  id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  week_start  DATE NOT NULL,                  -- Wochenbeginn (z.B. Montag)
  title       TEXT,
  workspace_id VARCHAR(64) NOT NULL DEFAULT 'personal',
  created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at  TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_plans_user_week ON plans(user_id, week_start);
CREATE INDEX IF NOT EXISTS idx_plans_user_workspace ON plans(user_id, workspace_id);

CREATE TRIGGER trg_plans_updated_at
BEFORE UPDATE ON plans
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================================
-- goals (Tagesziele / bewertbare Ziele)
-- ============================================================================
CREATE TABLE IF NOT EXISTS goals (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  plan_id         UUID REFERENCES plans(id) ON DELETE CASCADE,
  title           TEXT NOT NULL,
  description     TEXT,
  target_date     DATE,                         -- Zieldatum
  completed       BOOLEAN NOT NULL DEFAULT FALSE,
  score           SMALLINT,                     -- Bewertung 1..10
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at      TIMESTAMPTZ,
  CONSTRAINT chk_goal_score CHECK (score IS NULL OR (score BETWEEN 1 AND 10))
);

CREATE INDEX IF NOT EXISTS idx_goals_user_date ON goals(user_id, target_date);
CREATE INDEX IF NOT EXISTS idx_goals_plan ON goals(plan_id);

-- ============================================================================
-- day_goals (Daily Goals für Android App)
-- ============================================================================
CREATE TABLE IF NOT EXISTS day_goals (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  workspace_id    VARCHAR(64) NOT NULL DEFAULT 'personal',
  title           TEXT NOT NULL,
  completed       BOOLEAN NOT NULL DEFAULT FALSE,
  score           INTEGER,                      -- Bewertung 0..10
  goal_date       DATE NOT NULL DEFAULT CURRENT_DATE,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_day_goal_score CHECK (score IS NULL OR (score BETWEEN 0 AND 10))
);

CREATE INDEX IF NOT EXISTS idx_day_goals_user_workspace_date ON day_goals(user_id, workspace_id, goal_date);

CREATE TRIGGER trg_goals_updated_at
BEFORE UPDATE ON goals
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- Gemeinsame Nutzung (bis 5 Personen gleichzeitig)
CREATE TABLE IF NOT EXISTS plan_shares (
  plan_id   UUID NOT NULL REFERENCES plans(id) ON DELETE CASCADE,
  user_id   UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  role      share_role NOT NULL DEFAULT 'VIEWER',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (plan_id, user_id)
);

-- ============================================================================
-- focus_blocks (Arbeitsblöcke)
-- ============================================================================
CREATE TABLE IF NOT EXISTS focus_blocks (
  id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  plan_id           UUID REFERENCES plans(id) ON DELETE CASCADE,
  user_id           UUID NOT NULL,                         -- Benutzer-ID (wenn kein Plan zugeordnet)
  start_at          TIMESTAMPTZ NOT NULL,
  end_at            TIMESTAMPTZ NOT NULL,
  goal              TEXT NOT NULL,                         -- Ziel(e) des Blocks
  description       TEXT,                                  -- Detaillierte Beschreibung
  color             VARCHAR(50),                           -- Farbe für UI (z.B. #RRGGBB oder CSS-Farbe)
  workspace_id      VARCHAR(64) NOT NULL DEFAULT 'personal',
  status            VARCHAR(32) NOT NULL DEFAULT 'PLANNED',
  checkup_at        TIMESTAMPTZ,                           -- Halbzeit-Check
  created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at        TIMESTAMPTZ,
  CONSTRAINT chk_focus_time CHECK (end_at > start_at)
);

CREATE INDEX IF NOT EXISTS idx_focus_blocks_plan_time ON focus_blocks(plan_id, start_at);
CREATE INDEX IF NOT EXISTS idx_focus_blocks_status ON focus_blocks(status);
CREATE INDEX IF NOT EXISTS idx_focus_blocks_workspace_user ON focus_blocks(workspace_id, user_id);

CREATE TRIGGER trg_focus_blocks_updated_at
BEFORE UPDATE ON focus_blocks
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================================
-- reflections (Reflexionen pro Fokusblock oder Goal; mehrere möglich)
-- ============================================================================
CREATE TABLE IF NOT EXISTS reflections (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  focus_block_id  UUID REFERENCES focus_blocks(id) ON DELETE CASCADE,
  goal_id         UUID REFERENCES goals(id) ON DELETE CASCADE,
  user_id         UUID,
  note            TEXT,                         -- Freitext
  score           SMALLINT,                     -- z.B. 1..10
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  deleted_at      TIMESTAMPTZ,
  CONSTRAINT chk_reflection_score CHECK (score IS NULL OR (score BETWEEN 1 AND 10)),
  CONSTRAINT chk_reflection_target CHECK (focus_block_id IS NOT NULL OR goal_id IS NOT NULL)
);

CREATE INDEX IF NOT EXISTS idx_reflections_block ON reflections(focus_block_id);
CREATE INDEX IF NOT EXISTS idx_reflections_goal ON reflections(goal_id);

CREATE TRIGGER trg_reflections_updated_at
BEFORE UPDATE ON reflections
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================================
-- notification_preferences (pro User)
-- ============================================================================
CREATE TABLE IF NOT EXISTS notification_preferences (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id            UUID NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
  email_enabled      BOOLEAN NOT NULL DEFAULT TRUE,
  push_enabled       BOOLEAN NOT NULL DEFAULT FALSE,
  sms_enabled        BOOLEAN NOT NULL DEFAULT FALSE,
  dnd_start          TIME,               -- Do-Not-Disturb Start (optional)
  dnd_end            TIME,               -- Do-Not-Disturb Ende  (optional)
  created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TRIGGER trg_notification_preferences_updated_at
BEFORE UPDATE ON notification_preferences
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================================
-- notifications (Outbox/Queue für Benachrichtigungen)
-- ============================================================================
CREATE TABLE IF NOT EXISTS notifications (
  id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id        UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  kind           notification_kind NOT NULL,
  payload_json   JSONB NOT NULL DEFAULT '{}'::jsonb,
  status         notification_status NOT NULL DEFAULT 'QUEUED',
  scheduled_at   TIMESTAMPTZ,       -- geplant (vom Scheduler/Job abgeholt)
  sent_at        TIMESTAMPTZ,
  error_message  TEXT,
  attempt_count  INTEGER NOT NULL DEFAULT 0,
  next_attempt_at TIMESTAMPTZ,
  event_id       UUID,
  channel        VARCHAR(20),
  created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_due
  ON notifications(status, scheduled_at) WHERE status = 'QUEUED';
CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_payload_gin ON notifications USING GIN (payload_json);
CREATE UNIQUE INDEX IF NOT EXISTS uq_notification_event_channel ON notifications(event_id, channel) WHERE event_id IS NOT NULL;

CREATE TRIGGER trg_notifications_updated_at
BEFORE UPDATE ON notifications
FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ============================================================================
-- FCM / Push device tokens
-- ============================================================================
CREATE TABLE IF NOT EXISTS user_devices (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    fcm_token     TEXT NOT NULL,
    device_name   VARCHAR(100),
    platform      VARCHAR(20),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at  TIMESTAMPTZ,
    revoked_at    TIMESTAMPTZ,
    CONSTRAINT uq_user_devices_token UNIQUE(fcm_token)
);

CREATE INDEX IF NOT EXISTS idx_user_devices_user ON user_devices(user_id) WHERE revoked_at IS NULL;

-- ============================================================================
-- Optional: Sessions (für Multi-Device Übersicht/Revocation)
-- ============================================================================
CREATE TABLE IF NOT EXISTS sessions (
  id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id        UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  device_label   TEXT,                 -- z.B. "Pixel 7", "Chrome macOS"
  ip_address     INET,
  last_seen_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  revoked_at          TIMESTAMPTZ,
  refresh_token_hash  TEXT,
  expires_at          TIMESTAMPTZ,
  user_agent          TEXT
);

CREATE INDEX IF NOT EXISTS idx_sessions_user ON sessions(user_id);

-- ============================================================================
-- preferences (User Preferences for Preferences-Service)
-- ============================================================================
CREATE TABLE IF NOT EXISTS preferences (
  user_id               UUID PRIMARY KEY,
  name                  TEXT,
  email                 TEXT,
  language              VARCHAR(10),
  theme                 VARCHAR(20),
  notifications_enabled BOOLEAN DEFAULT TRUE,
  notify_email          VARCHAR(255),
  push_token            VARCHAR(255),
  quiet_hours           JSONB,
  timezone              VARCHAR(255),
  notifications         JSONB
);

-- ============================================================================
-- daily_metrics (Analytics Service Aggregated Metrics)
-- ============================================================================
CREATE TABLE IF NOT EXISTS daily_metrics (
  day           DATE NOT NULL,
  user_id       UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  avg_score     DOUBLE PRECISION,
  score_count   INTEGER DEFAULT 0,
  blocks_done   INTEGER,
  focus_minutes INTEGER,
  PRIMARY KEY (day, user_id)
);

CREATE INDEX IF NOT EXISTS idx_daily_metrics_user ON daily_metrics(user_id);

-- ============================================================================
-- Startdaten (optional, auskommentiert)
-- ============================================================================
-- INSERT INTO users(email, password_hash, display_name) VALUES
--   ('admin@fokusflow.local','{BCryptHashHier}','Admin');

-- INSERT INTO user_roles(user_id, role)
--   SELECT id, 'ADMIN'::user_role FROM users WHERE email='admin@fokusflow.local';
