-- LIVE CALL WITH SOCCO, test stage (2026-12-27). One row per call, so we know what a call really costs, and hard
-- caps so a test can't run up a bill. Only the live-call edge function may use these (service role); players can't.
-- Caps: 5 minutes a call, 10 minutes a day per player, 60 minutes a day for everyone together (about $4.20).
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

-- Books a call. {"id", "seconds"} = how long it may run, or {"why": "you" | "all"} when today's minutes are gone.
create or replace function public.live_start(p_user uuid)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  v_day timestamptz := date_trunc('day', now() at time zone 'utc') at time zone 'utc';
  v_mine integer; v_all integer; v_s integer; v_id uuid;
begin
  perform pg_advisory_xact_lock(hashtext('live_start'));   -- one at a time, so two calls can't share the last minutes
  select coalesce(sum(coalesce(seconds, reserved_s)) filter (where user_id = p_user), 0), coalesce(sum(coalesce(seconds, reserved_s)), 0)
    into v_mine, v_all from private.live_calls where started_at >= v_day;
  if 3600 - v_all < 30 then return jsonb_build_object('why', 'all'); end if;
  v_s := least(300, 600 - v_mine, 3600 - v_all);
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

create or replace function public.live_end(p_user uuid, p_id uuid, p_seconds integer, p_reason text)
returns void language sql security definer set search_path = '' as $$
  update private.live_calls
     set seconds = greatest(15, least(p_seconds, reserved_s + 60)), ended_at = now(), reason = left(p_reason, 40)
   where id = p_id and user_id = p_user and seconds is null;
$$;

revoke all on function public.live_start(uuid) from public, anon, authenticated;
revoke all on function public.live_opened(uuid, text) from public, anon, authenticated;
revoke all on function public.live_cancel(uuid) from public, anon, authenticated;
revoke all on function public.live_end(uuid, uuid, integer, text) from public, anon, authenticated;
grant execute on function public.live_start(uuid), public.live_opened(uuid, text), public.live_cancel(uuid),
  public.live_end(uuid, uuid, integer, text) to service_role;
