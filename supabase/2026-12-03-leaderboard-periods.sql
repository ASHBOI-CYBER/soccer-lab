-- 2026-12-03: TODAY / WEEK / TOTAL on the leaderboard (the new podium design, Screens/Ranks.swift).
-- Add-only: xp_sync() and leaderboard() are not touched, so the App Store version keeps working.
--   today = xp - day_start_xp when the row's day is today (xp_sync already rolls the day)
--   week  = xp - the XP the player had when this UTC week (Monday) began, kept in private.xp_week_marks
--           by a trigger on private.player_xp (first change of the week writes the mark; later ones are no-ops)
--   total = xp

create table if not exists private.xp_week_marks (
  user_id uuid not null references auth.users (id) on delete cascade,
  week date not null,                      -- the UTC Monday
  start_xp integer not null default 0,
  primary key (user_id, week)
);
alter table private.xp_week_marks enable row level security;
revoke all on private.xp_week_marks from public, anon, authenticated;

create or replace function private.xp_week_mark() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  insert into private.xp_week_marks (user_id, week, start_xp)
  values (new.user_id, date_trunc('week', now() at time zone 'utc')::date,
          case when tg_op = 'INSERT' then 0 else coalesce(old.xp, 0) end)
  on conflict (user_id, week) do nothing;
  return new;
end $$;

drop trigger if exists player_xp_week_mark on private.player_xp;
create trigger player_xp_week_mark after insert or update on private.player_xp
  for each row execute function private.xp_week_mark();

-- This week so far, for everyone already on the table: what they had at the start of their last active day if that
-- was this week (gains earlier this week are unknown), otherwise everything they have (so this week = 0).
insert into private.xp_week_marks (user_id, week, start_xp)
select p.user_id, date_trunc('week', now() at time zone 'utc')::date,
       case when p.day >= date_trunc('week', now() at time zone 'utc')::date then p.day_start_xp else p.xp end
from private.player_xp p
on conflict (user_id, week) do nothing;

-- The table for one period: the top p_limit (players with 0 in today/week left out) plus my own row wherever I am.
create or replace function public.leaderboard_period(p_scope text default 'total', p_limit integer default 50)
returns table (place bigint, name text, pos text, xp integer, me boolean)
language sql
stable
security definer
set search_path = ''
as $$
  with t as (
    select (now() at time zone 'utc')::date as today, date_trunc('week', now() at time zone 'utc')::date as monday),
  s as (
    select p.user_id, p.name, p.position, p.hidden, p.updated_at, p.user_id = auth.uid() as me,
      case lower(coalesce(p_scope, 'total'))
        when 'today' then case when p.day = t.today then greatest(0, p.xp - p.day_start_xp) else 0 end
        when 'week' then greatest(0, p.xp - coalesce(m.start_xp, p.xp))
        else p.xp end as v
    from private.player_xp p
    cross join t
    left join private.xp_week_marks m on m.user_id = p.user_id and m.week = t.monday
    where auth.uid() is not null),
  r as (
    select s.*, rank() over (order by v desc) as place, row_number() over (order by v desc, updated_at) as rn
    from s
    where (not hidden or me) and (lower(coalesce(p_scope, 'total')) = 'total' or v > 0 or me))
  select r.place, r.name, r.position as pos, r.v as xp, r.me
  from r
  where r.rn <= least(greatest(coalesce(p_limit, 50), 1), 100) or r.me
  order by r.rn;
$$;

revoke all on function public.leaderboard_period(text, integer) from public, anon;
grant execute on function public.leaderboard_period(text, integer) to authenticated;
