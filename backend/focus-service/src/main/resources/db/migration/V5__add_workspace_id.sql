ALTER TABLE focus_blocks
  ADD COLUMN IF NOT EXISTS workspace_id VARCHAR(64) NOT NULL DEFAULT 'personal';

CREATE INDEX IF NOT EXISTS idx_focus_blocks_workspace_user
  ON focus_blocks (workspace_id, user_id);
