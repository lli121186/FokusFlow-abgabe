ALTER TABLE plans
  ADD COLUMN IF NOT EXISTS workspace_id VARCHAR(64) NOT NULL DEFAULT 'personal';

CREATE INDEX IF NOT EXISTS idx_plans_workspace_user
  ON plans (workspace_id, user_id);
