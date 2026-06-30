create table if not exists reflections(
  id uuid primary key default gen_random_uuid(),
  focus_block_id uuid not null,
  user_id uuid not null,
  score int,
  note text,
  created_at timestamptz not null default now()
);
