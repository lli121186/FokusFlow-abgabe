create table if not exists daily_metrics(
  day date not null,
  user_id uuid not null,
  focus_minutes int default 0,
  blocks_done int default 0,
  avg_score numeric(4,2),
  score_count int default 0,
  primary key (day, user_id)
);
