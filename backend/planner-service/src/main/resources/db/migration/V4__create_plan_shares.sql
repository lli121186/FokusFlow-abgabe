CREATE TABLE IF NOT EXISTS plan_shares (
    plan_id    UUID NOT NULL REFERENCES plans(id) ON DELETE CASCADE,
    user_id    UUID NOT NULL,
    role       VARCHAR(16) NOT NULL DEFAULT 'VIEWER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (plan_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_plan_shares_plan ON plan_shares(plan_id);
CREATE INDEX IF NOT EXISTS idx_plan_shares_user ON plan_shares(user_id);
