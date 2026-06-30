create table if not exists preferences(
  user_id uuid primary key,
  timezone text,
  notify_email text,
  push_token text,
  quiet_hours jsonb
);
