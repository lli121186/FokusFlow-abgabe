-- Add user profile fields to preferences table
alter table preferences add column if not exists name text;
alter table preferences add column if not exists email text;
alter table preferences add column if not exists language text default 'de';
alter table preferences add column if not exists theme text default 'light';
alter table preferences add column if not exists notifications_enabled boolean default true;
