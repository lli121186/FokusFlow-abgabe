-- Migration: Add checkup_at column to focus_blocks
ALTER TABLE focus_blocks ADD COLUMN IF NOT EXISTS checkup_at TIMESTAMPTZ;