create table if not exists focus_blocks(
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null,
  plan_id uuid,
  start_at timestamptz not null,
  end_at timestamptz not null,
  goal text,
  status varchar(16) not null default 'PLANNED'
);
