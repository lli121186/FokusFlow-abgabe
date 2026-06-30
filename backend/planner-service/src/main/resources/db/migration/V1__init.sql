create extension if not exists "uuid-ossp";

create table if not exists users(
  id uuid primary key default gen_random_uuid(),
  email varchar(255) unique not null,
  created_at timestamptz not null default now()
);

create table if not exists plans(
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references users(id),
  week_start date not null,
  title varchar(255) not null,
  created_at timestamptz not null default now()
);
