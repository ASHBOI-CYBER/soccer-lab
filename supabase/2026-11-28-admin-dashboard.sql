-- 2026-11-28: numbers for the team dashboard (dashboard/index.html). Portal admins only.
-- Who paid or started a trial (RevenueCat webhook -> purchase_events, real App Store only), and what they do in the app
-- (AI uses, Socco messages, XP, onboarding answers). No names, emails or messages: a short id per person.
create or replace function private.dashboard_data(p_days int default 14) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
  since date := (now() at time zone 'utc')::date - greatest(1, least(p_days, 90)) + 1;
  out jsonb;
begin
  with ev as (
    select * from public.purchase_events where environment = 'PRODUCTION' and app_user_id is not null and type <> 'TRANSFER'),
  buyers as (
    select app_user_id uid,
      bool_or(period_type = 'NORMAL' and type in ('INITIAL_PURCHASE','RENEWAL','PRODUCT_CHANGE') and price_usd > 0) paid,
      bool_or(period_type = 'TRIAL') trial,
      min(event_at) first_at,
      sum(coalesce(price_usd, 0)) usd,
      sum(coalesce(net_usd, 0)) net,
      (array_agg(product_id order by event_at desc) filter (where product_id is not null))[1] product,
      (array_agg(type order by event_at desc) filter (where type in ('INITIAL_PURCHASE','RENEWAL','PRODUCT_CHANGE','CANCELLATION','UNCANCELLATION','EXPIRATION')))[1] last_type,
      bool_or(type = 'RENEWAL') renewed,
      max(creator_id::text) creator
    from ev group by app_user_id),
  people as (
    select b.*,
      case when b.last_type = 'EXPIRATION' then 'ended' when b.last_type = 'CANCELLATION' then 'renewal off' else 'renewing' end status,
      x.xp, x.updated_at xp_at,
      (select coalesce(sum(used),0) from private.ai_usage a where a.user_id::text = b.uid and a.kind = 'film') film,
      (select coalesce(sum(used),0) from private.ai_usage a where a.user_id::text = b.uid and a.kind = 'food') food,
      (select coalesce(sum(used),0) from private.ai_usage a where a.user_id::text = b.uid and a.kind = 'plan') plan,
      (select coalesce(sum(used),0) from private.coach_usage c where c.user_id::text = b.uid) socco,
      k.updated_at backup_at,
      k.data::jsonb->'data'->'sm.answers.v1' ans,
      (select cr.tiktok from public.creators cr where cr.id::text = b.creator) creator_handle
    from buyers b
    left join private.player_xp x on x.user_id::text = b.uid
    left join public.backups k on k.user_id::text = b.uid),
  rows as (
    select jsonb_build_object(
      'id', left(regexp_replace(uid, '^\$RCAnonymousID:', ''), 6),
      'account', uid !~ '^\$RC',
      'kind', case when paid then 'paid' else 'trial' end,
      'plan', case when product like '%weekly' then 'Weekly' when product like '%annual' then 'Yearly' else product end,
      'status', status, 'renewed', renewed,
      'first', first_at, 'usd', round(usd::numeric, 2), 'net', round(net::numeric, 2),
      'xp', coalesce(xp, 0), 'film', film, 'food', food, 'plan_ai', plan, 'socco', socco,
      'last_seen', greatest(xp_at, backup_at),
      'position', ans->>'position', 'level', ans->>'level', 'source', ans->>'source', 'age', ans->>'age',
      'creator', creator_handle) r, paid, first_at
    from people)
  select jsonb_build_object(
    'generated', now(),
    'since', since,
    'totals', jsonb_build_object(
      'accounts', (select count(*) from public.backups),
      'accounts_today', (select count(*) from public.backups where data::jsonb->'plain'->>'sm.since' = (now() at time zone 'utc')::date::text),
      'paid_people', (select count(*) from people where paid),
      'paying_now', (select count(*) from people where paid and status = 'renewing'),
      'trials', (select count(*) from people where not paid and trial),
      'trials_renewing', (select count(*) from people where not paid and trial and status = 'renewing'),
      'revenue', (select round(coalesce(sum(price_usd),0)::numeric, 2) from ev),
      'net', (select round(coalesce(sum(net_usd),0)::numeric, 2) from ev),
      'film', (select coalesce(sum(used),0) from private.ai_usage where kind = 'film'),
      'food', (select coalesce(sum(used),0) from private.ai_usage where kind = 'food'),
      'plan', (select coalesce(sum(used),0) from private.ai_usage where kind = 'plan'),
      'socco', (select coalesce(sum(used),0) from private.coach_usage),
      'trained', (select count(*) from private.player_xp where xp > 0)),
    'days', (
      select jsonb_agg(jsonb_build_object(
        'day', d::date,
        'accounts', (select count(*) from public.backups where data::jsonb->'plain'->>'sm.since' = d::date::text),
        'trials', (select count(distinct app_user_id) from ev where type = 'INITIAL_PURCHASE' and period_type = 'TRIAL' and event_at::date = d::date),
        'paid', (select count(distinct app_user_id) from ev where type in ('INITIAL_PURCHASE','PRODUCT_CHANGE','RENEWAL') and period_type = 'NORMAL' and price_usd > 0 and event_at::date = d::date),
        'revenue', (select round(coalesce(sum(price_usd),0)::numeric, 2) from ev where event_at::date = d::date),
        'film', (select coalesce(sum(used),0) from private.ai_usage where kind = 'film' and day = d::date),
        'food', (select coalesce(sum(used),0) from private.ai_usage where kind = 'food' and day = d::date),
        'plan', (select coalesce(sum(used),0) from private.ai_usage where kind = 'plan' and day = d::date),
        'socco', (select coalesce(sum(used),0) from private.coach_usage where day = d::date)) order by d)
      from generate_series(since, (now() at time zone 'utc')::date, interval '1 day') d),
    'sources', (select jsonb_object_agg(s, n) from (select coalesce(data::jsonb->'data'->'sm.answers.v1'->>'source', 'Not answered') s, count(*) n from public.backups group by 1) t),
    'levels', (select jsonb_object_agg(s, n) from (select coalesce(data::jsonb->'data'->'sm.answers.v1'->>'level', 'Not answered') s, count(*) n from public.backups group by 1) t),
    'positions', (select jsonb_object_agg(s, n) from (select coalesce(data::jsonb->'data'->'sm.answers.v1'->>'position', 'Not answered') s, count(*) n from public.backups group by 1) t),
    'people', (select coalesce(jsonb_agg(r order by paid desc, first_at desc), '[]'::jsonb) from rows)
  ) into out;
  return out;
end $$;
revoke all on function private.dashboard_data(int) from public, anon, authenticated;

-- Portal admins, logged in.
create or replace function public.admin_dashboard(p_days int default 14) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
  if not private.is_portal_admin() then raise exception 'not allowed'; end if;
  return private.dashboard_data(p_days);
end $$;
revoke all on function public.admin_dashboard(int) from public, anon;
grant execute on function public.admin_dashboard(int) to authenticated;

-- 2026-11-28: a private link instead of a login (the team asked). The page sends the key from its link (#k=...);
-- keys live only here, never in the repo. Remove a row to turn that link off.
create table if not exists private.dashboard_keys (key text primary key, note text, created_at timestamptz default now());
create or replace function public.dashboard_by_key(p_key text, p_days int default 14) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
  if p_key is null or length(p_key) < 24 or not exists (select 1 from private.dashboard_keys k where k.key = p_key) then
    raise exception 'not allowed';
  end if;
  return private.dashboard_data(p_days);
end $$;
revoke all on function public.dashboard_by_key(text, int) from public;
grant execute on function public.dashboard_by_key(text, int) to anon, authenticated;
