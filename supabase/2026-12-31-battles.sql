-- 1v1 BATTLES (2026-12-31; Screens/Battles.swift). DRAFT RULES, still to be confirmed by the founders:
--   * challenge a player from the leaderboard; they must accept, within 48 hours
--   * the battle runs 7 days (168 hours) from the moment they accept
--   * the most XP gained in that time wins; the same XP is a draw
--   * one running battle at a time. No chat.
-- Safety (players can be 13): the app never gets another player's account id, only a random `tag`. Hidden players and
-- players who switched challenges off can't be challenged. Block and report work from every battle. One open challenge
-- at a time, 5 a day, and a player who said no can't be asked again by the same person for 7 days.
-- How the score is kept: a trigger on private.player_xp writes each player's gain into the battle while it runs. After
-- ends_at nothing is written any more, so the score freezes by itself and no timed job is needed. XP must therefore
-- reach the server before the end; the app sends it after every change.
-- Add-only: xp_sync(), leaderboard() and leaderboard_period() are not touched, so older app versions keep working.
-- Safe to re-run. Needs 2026-10-30-safety, 2026-11-15-ai-and-ranks and 2026-12-03-leaderboard-periods first.

alter table private.player_xp add column if not exists tag uuid not null default gen_random_uuid();
alter table private.player_xp add column if not exists battles_on boolean not null default true;
create unique index if not exists player_xp_tag on private.player_xp (tag);

create table if not exists private.battles (
  id uuid primary key default gen_random_uuid(),
  challenger uuid not null references auth.users (id) on delete cascade,
  opponent uuid not null references auth.users (id) on delete cascade,
  -- "expired" and "finished" are worked out from the times below, never stored
  status text not null default 'pending' check (status in ('pending', 'active', 'declined', 'withdrawn', 'cancelled')),
  created_at timestamptz not null default now(),
  answer_by timestamptz not null default now() + interval '48 hours',
  answered_at timestamptz,
  starts_at timestamptz,
  ends_at timestamptz,
  c_start integer, c_gain integer not null default 0,
  o_start integer, o_gain integer not null default 0,
  check (challenger <> opponent),
  check (status <> 'active' or (starts_at is not null and ends_at is not null and c_start is not null and o_start is not null))
);
create index if not exists battles_challenger on private.battles (challenger, created_at desc);
create index if not exists battles_opponent on private.battles (opponent, created_at desc);
alter table private.battles enable row level security;
revoke all on private.battles from public, anon, authenticated;

-- MARK: helpers (not callable from the app)

create or replace function private.in_battle(p uuid) returns boolean
language sql stable set search_path = '' as $$
  select exists (select 1 from private.battles
                 where p in (challenger, opponent) and status = 'active' and now() < ends_at);
$$;

create or replace function private.battle_blocked(a uuid, b uuid) returns boolean
language sql stable set search_path = '' as $$
  select exists (select 1 from public.blocks
                 where (blocker = a and blocked = b) or (blocker = b and blocked = a));
$$;

-- One change at a time per player, always locked in the same order, so two phones can't start two battles at once.
create or replace function private.battle_lock(a uuid, b uuid) returns void
language plpgsql set search_path = '' as $$
begin
  perform pg_advisory_xact_lock(hashtextextended('battle:' || least(a, b)::text, 0));
  perform pg_advisory_xact_lock(hashtextextended('battle:' || greatest(a, b)::text, 0));
end $$;

-- My XP on the server. Refuses while the phone holds more than the server has: the daily cap is still letting old XP
-- in, and that would count as XP gained in the battle.
create or replace function private.battle_xp(p_user uuid, p_xp integer) returns integer
language plpgsql stable set search_path = '' as $$
declare v integer;
begin
  select xp into v from private.player_xp where user_id = p_user;
  if v is null or coalesce(p_xp, 0) > v then raise exception 'battle_catching_up'; end if;
  return v;
end $$;

-- MARK: the score

create or replace function private.battle_score() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  update private.battles set
    c_gain = case when challenger = new.user_id then greatest(c_gain, new.xp - c_start) else c_gain end,
    o_gain = case when opponent = new.user_id then greatest(o_gain, new.xp - o_start) else o_gain end
  where new.user_id in (challenger, opponent) and status = 'active' and now() < ends_at;
  return new;
end $$;

drop trigger if exists player_xp_battle_score on private.player_xp;
create trigger player_xp_battle_score after update of xp on private.player_xp
  for each row when (new.xp > old.xp) execute function private.battle_score();

-- MARK: what the app calls

create or replace function public.battle_challenge(p_tag uuid, p_xp integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
  me uuid := auth.uid();
  mine private.player_xp;
  them private.player_xp;
begin
  if me is null then raise exception 'sign in first'; end if;
  select * into them from private.player_xp where tag = p_tag;
  if not found or them.user_id = me then raise exception 'battle_unavailable'; end if;
  perform private.battle_lock(me, them.user_id);

  select * into mine from private.player_xp where user_id = me;
  if not found or mine.hidden then raise exception 'battle_hidden'; end if;
  perform private.battle_xp(me, p_xp);
  -- the same answer for hidden, switched off and blocked, so nobody can find out they were blocked
  select * into them from private.player_xp where tag = p_tag;
  if not found or them.hidden or not them.battles_on or private.battle_blocked(me, them.user_id) then
    raise exception 'battle_unavailable';
  end if;
  if private.in_battle(me) then raise exception 'battle_busy_me'; end if;
  if private.in_battle(them.user_id) then raise exception 'battle_busy_them'; end if;
  if exists (select 1 from private.battles where challenger = them.user_id and opponent = me
             and status = 'pending' and now() < answer_by) then
    raise exception 'battle_answer_first';
  end if;
  if exists (select 1 from private.battles where challenger = me and status = 'pending' and now() < answer_by) then
    raise exception 'battle_waiting';
  end if;
  if exists (select 1 from private.battles where challenger = me and opponent = them.user_id
             and status = 'declined' and answered_at > now() - interval '7 days') then
    raise exception 'battle_declined';
  end if;
  if (select count(*) from private.battles where challenger = me and created_at > now() - interval '24 hours') >= 5 then
    raise exception 'battle_limit';
  end if;
  insert into private.battles (challenger, opponent) values (me, them.user_id);
end $$;

create or replace function public.battle_answer(p_id uuid, p_accept boolean, p_xp integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
  me uuid := auth.uid();
  b private.battles;
begin
  if me is null then raise exception 'sign in first'; end if;
  select * into b from private.battles where id = p_id and opponent = me;
  if not found then raise exception 'battle_gone'; end if;
  perform private.battle_lock(b.challenger, me);
  select * into b from private.battles where id = p_id;   -- again, now that nobody else can change it
  if not found or b.status <> 'pending' or now() >= b.answer_by then raise exception 'battle_gone'; end if;

  if not coalesce(p_accept, false) then
    update private.battles set status = 'declined', answered_at = now() where id = p_id;
    return;
  end if;
  if private.battle_blocked(b.challenger, me) then raise exception 'battle_gone'; end if;
  if private.in_battle(me) then raise exception 'battle_busy_me'; end if;
  if private.in_battle(b.challenger) then raise exception 'battle_busy_them'; end if;

  update private.battles set
    status = 'active', answered_at = now(), starts_at = now(), ends_at = now() + interval '168 hours',
    o_start = private.battle_xp(me, p_xp),
    c_start = (select xp from private.player_xp where user_id = b.challenger)
  where id = p_id;
  -- both are busy for a week, so their other open challenges can't be played
  update private.battles set status = 'withdrawn', answered_at = now()
  where id <> p_id and status = 'pending'
    and (challenger in (me, b.challenger) or opponent in (me, b.challenger));
end $$;

create or replace function public.battle_withdraw(p_id uuid) returns void
language plpgsql security definer set search_path = '' as $$
begin
  update private.battles set status = 'withdrawn', answered_at = now()
  where id = p_id and challenger = auth.uid() and status = 'pending' and now() < answer_by;
  if not found then raise exception 'battle_gone'; end if;
end $$;

-- Block the other player of a battle, and report them too when a reason is given. Anything open between the two ends
-- with no winner; a finished battle keeps its result.
create or replace function public.battle_block(p_id uuid, p_reason text default null) returns void
language plpgsql security definer set search_path = '' as $$
declare
  me uuid := auth.uid();
  them uuid;
begin
  if me is null then raise exception 'sign in first'; end if;
  select case when challenger = me then opponent else challenger end into them
  from private.battles where id = p_id and me in (challenger, opponent);
  if them is null then raise exception 'battle_gone'; end if;
  perform private.battle_lock(me, them);
  insert into public.blocks (blocker, blocked) values (me, them) on conflict do nothing;
  if p_reason is not null then
    insert into public.reports (reporter, reported, kind, reason) values (me, them, 'battle', left(p_reason, 60));
  end if;
  update private.battles set status = 'cancelled', answered_at = coalesce(answered_at, now())
  where challenger in (me, them) and opponent in (me, them)
    and ((status = 'pending' and now() < answer_by) or (status = 'active' and now() < ends_at));
end $$;

-- Let other players challenge me, or not.
create or replace function public.battle_setting(p_on boolean) returns void
language plpgsql security definer set search_path = '' as $$
begin
  update private.player_xp set battles_on = coalesce(p_on, true) where user_id = auth.uid();
end $$;

-- Everything the battles page shows: {"on", "wins", "losses", "draws", "battles": [...]}. Times are seconds since 1970.
-- The running battle first, then open challenges, then the last 10 results.
create or replace function public.my_battles() returns json
language sql stable security definer set search_path = '' as $$
  with me as (select auth.uid() as id),
  b as (
    select b.*, b.challenger = me.id as sent,
      case when b.challenger = me.id then b.opponent else b.challenger end as them,
      case when b.challenger = me.id then b.c_gain else b.o_gain end as mine,
      case when b.challenger = me.id then b.o_gain else b.c_gain end as theirs,
      case when b.status = 'pending' then 'pending' when now() < b.ends_at then 'active' else 'finished' end as state
    from private.battles b, me
    where me.id in (b.challenger, b.opponent)
      and ((b.status = 'pending' and now() < b.answer_by) or b.status = 'active')),
  shown as (
    select * from b where state = 'active'
    union all (select * from b where state = 'pending' order by created_at desc limit 20)
    union all (select * from b where state = 'finished' order by ends_at desc limit 10))
  select json_build_object(
    'on', coalesce((select battles_on from private.player_xp, me where user_id = me.id), true),
    'wins', (select count(*) from b where state = 'finished' and mine > theirs),
    'losses', (select count(*) from b where state = 'finished' and mine < theirs),
    'draws', (select count(*) from b where state = 'finished' and mine = theirs),
    'battles', coalesce((
      select json_agg(json_build_object(
        'id', s.id, 'state', s.state, 'sent', s.sent, 'name', coalesce(p.name, 'Player'), 'pos', p.position,
        'mine', s.mine, 'theirs', s.theirs,
        'answer_by', extract(epoch from s.answer_by), 'ends_at', extract(epoch from s.ends_at))
        order by case s.state when 'active' then 0 when 'pending' then 1 else 2 end, coalesce(s.ends_at, s.created_at) desc)
      from shown s left join private.player_xp p on p.user_id = s.them), '[]'::json));
$$;

-- leaderboard_period() plus `tag`: who can be challenged. Empty for me, for players who switched challenges off, and
-- where one of us blocked the other.
create or replace function public.leaderboard_battle(p_scope text default 'total', p_limit integer default 50)
returns table (place bigint, name text, pos text, xp integer, me boolean, tag uuid)
language sql stable security definer set search_path = '' as $$
  with t as (
    select (now() at time zone 'utc')::date as today, date_trunc('week', now() at time zone 'utc')::date as monday),
  s as (
    select p.user_id, p.name, p.position, p.hidden, p.updated_at, p.tag, p.battles_on, p.user_id = auth.uid() as me,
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
  select r.place, r.name, r.position as pos, r.v as xp, r.me,
    case when not r.me and r.battles_on and not private.battle_blocked(auth.uid(), r.user_id) then r.tag end as tag
  from r
  where r.rn <= least(greatest(coalesce(p_limit, 50), 1), 100) or r.me
  order by r.rn;
$$;

do $$ declare f text; begin
  foreach f in array array['in_battle(uuid)', 'battle_blocked(uuid,uuid)', 'battle_lock(uuid,uuid)',
                           'battle_xp(uuid,integer)', 'battle_score()'] loop
    execute 'revoke all on function private.' || f || ' from public, anon, authenticated';
  end loop;
  foreach f in array array['battle_challenge(uuid,integer)', 'battle_answer(uuid,boolean,integer)', 'battle_withdraw(uuid)',
                           'battle_block(uuid,text)', 'battle_setting(boolean)', 'my_battles()',
                           'leaderboard_battle(text,integer)'] loop
    execute 'revoke all on function public.' || f || ' from public, anon';
    execute 'grant execute on function public.' || f || ' to authenticated';
  end loop;
end $$;
