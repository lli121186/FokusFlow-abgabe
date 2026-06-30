CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- plans table (no FK to users — planner service owns its own schema in tests)
CREATE TABLE IF NOT EXISTS plans (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID NOT NULL,
    week_start   DATE NOT NULL,
    title        VARCHAR(255) NOT NULL,
    workspace_id VARCHAR(64)  NOT NULL DEFAULT 'personal',
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    deleted_at   TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_plans_workspace_user ON plans (workspace_id, user_id);

CREATE TABLE IF NOT EXISTS day_goals (
    id           UUID    PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID    NOT NULL,
    workspace_id VARCHAR(64)  NOT NULL DEFAULT 'personal',
    title        TEXT    NOT NULL,
    completed    BOOLEAN NOT NULL DEFAULT FALSE,
    score        INTEGER,
    goal_date    DATE    NOT NULL DEFAULT CURRENT_DATE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_day_goal_score CHECK (score IS NULL OR (score BETWEEN 0 AND 10))
);

CREATE INDEX IF NOT EXISTS idx_day_goals_user_workspace_date
    ON day_goals (user_id, workspace_id, goal_date);

CREATE TABLE IF NOT EXISTS plan_shares (
    plan_id    UUID        NOT NULL REFERENCES plans(id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL,
    role       VARCHAR(16) NOT NULL DEFAULT 'VIEWER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (plan_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_plan_shares_plan ON plan_shares (plan_id);
CREATE INDEX IF NOT EXISTS idx_plan_shares_user ON plan_shares (user_id);
