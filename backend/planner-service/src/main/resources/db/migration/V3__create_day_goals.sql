-- Create day_goals table for Android app daily goals
CREATE TABLE IF NOT EXISTS day_goals (
  id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  workspace_id    VARCHAR(64) NOT NULL DEFAULT 'personal',
  title           TEXT NOT NULL,
  completed       BOOLEAN NOT NULL DEFAULT FALSE,
  score           INTEGER,
  goal_date       DATE NOT NULL DEFAULT CURRENT_DATE,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT chk_day_goal_score CHECK (score IS NULL OR (score BETWEEN 0 AND 10))
);

CREATE INDEX IF NOT EXISTS idx_day_goals_user_workspace_date ON day_goals(user_id, workspace_id, goal_date);
