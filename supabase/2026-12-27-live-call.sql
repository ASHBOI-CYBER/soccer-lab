-- LIVE CALL WITH SOCCO, test stage (2026-12-27). One row per call, so we know what a call really costs, and hard
-- caps so a test can't run up a bill. Only the live-call edge function may use these (service role); players can't.
-- Caps (2026-12-28, owner's call): 45 minutes a day per player, in one call or several. While testing, 135 minutes a day
-- for everyone together (three testers, about $9.45). The app reports the seconds every 30 s, so a call that
-- crashed counts what it used and not the whole day.
-- Safe to re-run.
create table if not exists private.live_calls (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users (id) on delete cascade,
  session_id text,                       -- OpenAI's id for the call
  started_at timestamptz not null default now(),
  reserved_s integer not null,           -- the longest this call may run; counts in full until the call reports back
  seconds integer,                       -- what was billed, as OpenAI reported it to the app
  ended_at timestamptz,
  reason text
);
create index if not exists live_calls_started on private.live_calls (started_at);
alter table private.live_calls enable row level security;
revoke all on private.live_calls from public, anon, authenticated;

alter table private.live_calls add column if not exists seen_at timestamptz;     -- the app's last sign of life
alter table private.live_calls add column if not exists briefed boolean not null default false;   -- the summary was made

-- Books a call. {"id", "seconds"} = how long it may run, or {"why": "you" | "all" | "busy"}.
create or replace function public.live_start(p_user uuid)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  v_day timestamptz := date_trunc('day', now() at time zone 'utc') at time zone 'utc';
  v_mine integer; v_all integer; v_s integer; v_id uuid;
begin
  perform pg_advisory_xact_lock(hashtext('live_start'));   -- one at a time, so two calls can't share the last minutes
  if exists (select 1 from private.live_calls where user_id = p_user and ended_at is null
             and coalesce(seen_at, started_at) > now() - interval '90 seconds') then
    return jsonb_build_object('why', 'busy');
  end if;
  select coalesce(sum(u.s) filter (where u.user_id = p_user), 0), coalesce(sum(u.s), 0) into v_mine, v_all
    from (select c.user_id, case
            when c.ended_at is not null then c.seconds
            when coalesce(c.seen_at, c.started_at) > now() - interval '90 seconds' then c.reserved_s
            else least(c.reserved_s, coalesce(c.seconds, 15) + 60) end as s
          from private.live_calls c where c.started_at >= v_day) u;
  if 8100 - v_all < 30 then return jsonb_build_object('why', 'all'); end if;
  v_s := least(2700 - v_mine, 8100 - v_all);
  if v_s < 30 then return jsonb_build_object('why', 'you'); end if;
  insert into private.live_calls (user_id, reserved_s) values (p_user, v_s) returning id into v_id;
  return jsonb_build_object('id', v_id, 'seconds', v_s);
end $$;

create or replace function public.live_opened(p_id uuid, p_session text)
returns void language sql security definer set search_path = '' as $$
  update private.live_calls set session_id = p_session where id = p_id;
$$;

-- The call never opened: it costs nothing.
create or replace function public.live_cancel(p_id uuid)
returns void language sql security definer set search_path = '' as $$
  delete from private.live_calls where id = p_id and session_id is null;
$$;

-- Still going: how long so far.
create or replace function public.live_beat(p_user uuid, p_id uuid, p_seconds integer)
returns void language sql security definer set search_path = '' as $$
  update private.live_calls set seen_at = now(), seconds = greatest(coalesce(seconds, 15), least(p_seconds, reserved_s + 60))
   where id = p_id and user_id = p_user and ended_at is null;
$$;

create or replace function public.live_end(p_user uuid, p_id uuid, p_seconds integer, p_reason text)
returns void language sql security definer set search_path = '' as $$
  update private.live_calls
     set seconds = greatest(coalesce(seconds, 15), least(p_seconds, reserved_s + 60)), ended_at = now(), reason = left(p_reason, 40)
   where id = p_id and user_id = p_user and ended_at is null;
$$;

-- One summary per call. True = go ahead; p_undo gives it back when the AI failed.
create or replace function public.live_brief(p_user uuid, p_id uuid, p_undo boolean default false)
returns boolean language plpgsql security definer set search_path = '' as $$
begin
  update private.live_calls set briefed = not p_undo
   where id = p_id and user_id = p_user and session_id is not null and briefed = p_undo;
  return found;
end $$;

do $$ declare f text; begin
  foreach f in array array['live_start(uuid)','live_opened(uuid,text)','live_cancel(uuid)','live_beat(uuid,uuid,integer)',
                           'live_end(uuid,uuid,integer,text)','live_brief(uuid,uuid,boolean)'] loop
    execute 'revoke all on function public.' || f || ' from public, anon, authenticated';
    execute 'grant execute on function public.' || f || ' to service_role';
  end loop;
end $$;
