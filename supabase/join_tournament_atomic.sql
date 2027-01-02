-- ============================================================================
-- Survive Time — Atomic Tournament Join, Participants & Wallet Transactions
-- Run in Supabase SQL Editor. Idempotent & safe to re-run.
-- ============================================================================

-- 1. Canonical tournament_participants table (source of truth for slots & rosters)
create table if not exists public.tournament_participants (
  id uuid primary key default gen_random_uuid(),
  tournament_id uuid not null references public.tournaments(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  slot_number integer,
  kills integer not null default 0,
  rank integer,
  payout numeric(12,2) not null default 0,
  in_game_name text,
  free_fire_uid text,
  created_at timestamptz not null default now(),
  unique (tournament_id, user_id)
);

alter table public.tournament_participants
  add column if not exists slot_number integer,
  add column if not exists kills integer not null default 0,
  add column if not exists rank integer,
  add column if not exists payout numeric(12,2) not null default 0,
  add column if not exists in_game_name text,
  add column if not exists free_fire_uid text,
  add column if not exists created_at timestamptz not null default now();

create index if not exists idx_tournament_participants_tid
  on public.tournament_participants (tournament_id);
create index if not exists idx_tournament_participants_uid
  on public.tournament_participants (user_id);

alter table public.tournament_participants enable row level security;
grant select on public.tournament_participants to authenticated;
revoke insert, delete on public.tournament_participants from anon, authenticated;

drop policy if exists "tournament_participants_select_authenticated" on public.tournament_participants;
drop policy if exists "tournament_participants_insert_self" on public.tournament_participants;
drop policy if exists "tournament_participants_insert_authenticated" on public.tournament_participants;
drop policy if exists "Users can join tournaments" on public.tournament_participants;
create policy "tournament_participants_select_authenticated"
  on public.tournament_participants for select
  to authenticated
  using (true);

-- Backfill existing rows from legacy tournament_entries if that table exists
do $$
declare
  v_has_id boolean;
  v_has_tid boolean;
  v_has_uid boolean;
  v_has_slot boolean;
  v_has_kills boolean;
  v_has_rank boolean;
  v_has_payout boolean;
  v_has_created_at boolean;
  v_id_expr text;
  v_slot_expr text;
  v_kills_expr text;
  v_rank_expr text;
  v_payout_expr text;
  v_created_expr text;
begin
  if to_regclass('public.tournament_entries') is not null then
    select exists (
      select 1 from information_schema.columns
      where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'tournament_id'
    ) into v_has_tid;
    select exists (
      select 1 from information_schema.columns
      where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'user_id'
    ) into v_has_uid;

    if v_has_tid and v_has_uid then
      select exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'id'
      ) into v_has_id;
      select exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'slot_number'
      ) into v_has_slot;
      select exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'kills'
      ) into v_has_kills;
      select exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'rank'
      ) into v_has_rank;
      select exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'payout'
      ) into v_has_payout;
      select exists (
        select 1 from information_schema.columns
        where table_schema = 'public' and table_name = 'tournament_entries' and column_name = 'created_at'
      ) into v_has_created_at;

      v_id_expr := case when v_has_id then 'coalesce(te.id, gen_random_uuid())' else 'gen_random_uuid()' end;
      v_slot_expr := case when v_has_slot then 'te.slot_number' else 'null::integer' end;
      v_kills_expr := case when v_has_kills then 'coalesce(te.kills, 0)' else '0' end;
      v_rank_expr := case when v_has_rank then 'te.rank' else 'null::integer' end;
      v_payout_expr := case when v_has_payout then 'coalesce(te.payout, 0)' else '0' end;
      v_created_expr := case when v_has_created_at then 'coalesce(te.created_at, now())' else 'now()' end;

      execute format(
        $sql$
          insert into public.tournament_participants (
            id, tournament_id, user_id, slot_number, kills, rank, payout, created_at
          )
          select
            %s, te.tournament_id, te.user_id, %s, %s, %s, %s, %s
          from public.tournament_entries te
          inner join public.tournaments t on t.id = te.tournament_id
          inner join public.profiles p on p.id = te.user_id
          on conflict (tournament_id, user_id) do nothing
        $sql$,
        v_id_expr,
        v_slot_expr,
        v_kills_expr,
        v_rank_expr,
        v_payout_expr,
        v_created_expr
      );
    end if;
  end if;
end $$;

-- 2. Canonical wallet_transactions table (source of truth for Wallet Transaction History)
create table if not exists public.wallet_transactions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  direction text not null default 'debit' check (direction in ('credit', 'debit')),
  type text not null default 'debit',
  bucket text not null default 'deposit',
  amount numeric(12,2) not null check (amount >= 0),
  balance_after numeric(12,2),
  title text,
  subtitle text,
  reason text,
  description text,
  tournament_id uuid,
  mode text,
  match_time timestamptz,
  created_by uuid references public.profiles(id),
  created_at timestamptz not null default now()
);

alter table public.wallet_transactions
  add column if not exists direction text default 'debit',
  add column if not exists type text default 'debit',
  add column if not exists bucket text default 'deposit',
  add column if not exists balance_after numeric(12,2),
  add column if not exists title text,
  add column if not exists subtitle text,
  add column if not exists reason text,
  add column if not exists description text,
  add column if not exists tournament_id uuid,
  add column if not exists mode text,
  add column if not exists match_time timestamptz,
  add column if not exists created_by uuid references public.profiles(id),
  add column if not exists created_at timestamptz not null default now();

-- Preserve non-null tournament_id on debits & refunds even after a match is deleted.
do $$
declare
  v_fk_name text;
begin
  for v_fk_name in
    select con.conname
    from pg_constraint con
    join pg_class rel on rel.oid = con.conrelid
    join pg_namespace nsp on nsp.oid = rel.relnamespace
    join pg_attribute att on att.attrelid = rel.oid and att.attnum = any(con.conkey)
    where nsp.nspname = 'public'
      and rel.relname = 'wallet_transactions'
      and con.contype = 'f'
      and att.attname = 'tournament_id'
  loop
    execute format('alter table public.wallet_transactions drop constraint if exists %I', v_fk_name);
  end loop;
end $$;

create index if not exists idx_wallet_transactions_uid_created
  on public.wallet_transactions (user_id, created_at desc);

alter table public.wallet_transactions enable row level security;
grant select on public.wallet_transactions to authenticated;

drop policy if exists "wallet_transactions_select_self_or_admin" on public.wallet_transactions;
create policy "wallet_transactions_select_self_or_admin"
  on public.wallet_transactions for select
  to authenticated
  using (user_id = auth.uid() or public.is_authorized_admin());

-- Keep legacy wallet_ledger readable if still queried
create table if not exists public.wallet_ledger (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  direction text not null check (direction in ('credit', 'debit')),
  bucket text not null default 'deposit' check (bucket in ('deposit', 'winnings', 'adjustment')),
  amount numeric(12,2) not null check (amount >= 0),
  balance_after numeric(12,2) not null,
  reason text,
  created_by uuid references public.profiles(id),
  created_at timestamptz not null default now()
);

alter table public.wallet_ledger
  drop constraint if exists wallet_ledger_amount_check;
alter table public.wallet_ledger
  add constraint wallet_ledger_amount_check check (amount >= 0);

alter table public.wallet_ledger enable row level security;
grant select on public.wallet_ledger to authenticated;

drop policy if exists "wallet_ledger_select_self_or_admin" on public.wallet_ledger;
create policy "wallet_ledger_select_self_or_admin"
  on public.wallet_ledger for select
  to authenticated
  using (user_id = auth.uid() or public.is_authorized_admin());

-- 3. Atomic RPC: Validate -> Lock -> Reconcile Stale Legacy Row / Enforce SLOT FULL -> Deduct Fee -> Insert tournament_participants & wallet_transactions
-- Drop ALL existing overloads of public.join_tournament_atomic so PostgREST can never route to a stale legacy function.
do $$
declare
  v_sig text;
begin
  for v_sig in
    select p.oid::regprocedure::text
    from pg_proc p
    join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public'
      and p.proname = 'join_tournament_atomic'
  loop
    execute format('drop function if exists %s cascade', v_sig);
  end loop;
end $$;

create or replace function public.join_tournament_atomic(
  p_tournament_id uuid,
  p_desired_slot integer default null
)
returns public.tournament_participants
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_tournament public.tournaments;
  v_profile public.profiles;
  v_participant public.tournament_participants;
  v_legacy_exists boolean := false;
  v_legacy_slot integer;
  v_already_debited boolean := false;
  v_fee numeric(12,2);
  v_filled_count integer;
  v_slot integer;
  v_new_total numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_winning numeric(12,2);
  v_from_deposit numeric(12,2);
  v_from_winning numeric(12,2);
  v_mode_label text;
  v_tx_title text;
  v_match_start timestamptz;
  v_bucket text;
  v_has_bucket boolean;
begin
  if v_uid is null then
    raise exception 'Authentication required to join a tournament.';
  end if;

  if p_tournament_id is null then
    raise exception 'Tournament ID is required.';
  end if;

  select * into v_tournament
  from public.tournaments
  where id = p_tournament_id
  for update;

  if not found then
    raise exception 'Tournament not found.';
  end if;

  if lower(coalesce(v_tournament.status, 'upcoming')) in ('completed', 'finished', 'ended', 'cancelled') then
    raise exception 'This tournament is no longer open for entry.';
  end if;

  select * into v_participant
  from public.tournament_participants
  where tournament_id = p_tournament_id
    and user_id = v_uid
  limit 1;

  if found then
    raise exception 'You have already joined this tournament (Slot #%).', coalesce(v_participant.slot_number, 1);
  end if;

  -- Check if a stale/legacy row exists in tournament_entries while tournament_participants has 0 rows.
  if to_regclass('public.tournament_entries') is not null then
    begin
      execute 'select exists (select 1 from public.tournament_entries where tournament_id = $1 and user_id = $2)'
        into v_legacy_exists
        using p_tournament_id, v_uid;
    exception when undefined_column then
      v_legacy_exists := false;
    end;

    if v_legacy_exists then
      begin
        execute 'select slot_number from public.tournament_entries where tournament_id = $1 and user_id = $2 limit 1'
          into v_legacy_slot
          using p_tournament_id, v_uid;
      exception when undefined_column then
        v_legacy_slot := null;
      end;
    end if;
  end if;

  -- Check if this user already paid for this exact tournament (avoid double-charging during reconciliation).
  select exists (
    select 1
    from public.wallet_transactions wt
    where wt.user_id = v_uid
      and wt.tournament_id = p_tournament_id
      and lower(coalesce(wt.direction, wt.type, '')) = 'debit'
  ) into v_already_debited;

  if not v_already_debited and to_regclass('public.wallet_ledger') is not null then
    select exists (
      select 1
      from public.wallet_ledger wl
      where wl.user_id = v_uid
        and lower(coalesce(wl.direction, '')) = 'debit'
        and wl.reason ilike '%[tid:' || p_tournament_id::text || ']%'
    ) into v_already_debited;
  end if;

  select count(*)::integer into v_filled_count
  from public.tournament_participants
  where tournament_id = p_tournament_id;

  if coalesce(v_tournament.max_slots, 0) > 0 and v_filled_count >= v_tournament.max_slots and not v_already_debited then
    raise exception 'SLOT FULL (% / % slots joined).', v_filled_count, v_tournament.max_slots;
  end if;

  if v_legacy_slot is not null and v_legacy_slot >= 1 then
    if not exists (
      select 1 from public.tournament_participants
      where tournament_id = p_tournament_id and slot_number = v_legacy_slot
    ) then
      v_slot := v_legacy_slot;
    end if;
  end if;

  if v_slot is null and p_desired_slot is not null and p_desired_slot >= 1 and (coalesce(v_tournament.max_slots, 0) <= 0 or p_desired_slot <= v_tournament.max_slots) then
    if not exists (
      select 1 from public.tournament_participants
      where tournament_id = p_tournament_id and slot_number = p_desired_slot
    ) then
      v_slot := p_desired_slot;
    end if;
  end if;

  if v_slot is null then
    select s into v_slot
    from generate_series(1, greatest(coalesce(v_tournament.max_slots, v_filled_count + 1), 1)) as s
    where not exists (
      select 1 from public.tournament_participants tp
      where tp.tournament_id = p_tournament_id and tp.slot_number = s
    )
    order by s asc
    limit 1;
  end if;

  if v_slot is null then
    v_slot := v_filled_count + 1;
  end if;

  -- If the player already has a stale/legacy entry or prior debit for this tournament,
  -- reconcile the missing public.tournament_participants row cleanly WITHOUT charging again.
  if v_already_debited or v_legacy_exists then
    insert into public.tournament_participants (
      tournament_id,
      user_id,
      slot_number
    ) values (
      p_tournament_id,
      v_uid,
      v_slot
    )
    on conflict (tournament_id, user_id) do update
      set slot_number = coalesce(public.tournament_participants.slot_number, excluded.slot_number)
    returning * into v_participant;

    return v_participant;
  end if;

  select * into v_profile
  from public.profiles
  where id = v_uid
  for update;

  if not found then
    raise exception 'Player profile not found. Complete your profile first.';
  end if;

  if coalesce(v_profile.is_banned, false) then
    raise exception 'Your account is restricted from joining tournaments.';
  end if;

  v_fee := greatest(0, coalesce(v_tournament.entry_fee, 0));

  if coalesce(v_profile.wallet_balance, 0) < v_fee then
    raise exception 'Insufficient wallet balance. Available: ₹%, Entry Fee: ₹%.',
      round(coalesce(v_profile.wallet_balance, 0), 2), round(v_fee, 2);
  end if;

  v_new_total := greatest(0, coalesce(v_profile.wallet_balance, 0) - v_fee);
  v_from_deposit := least(coalesce(v_profile.deposit_balance, 0), v_fee);
  v_from_winning := greatest(0, v_fee - v_from_deposit);
  v_new_deposit := greatest(0, coalesce(v_profile.deposit_balance, 0) - v_from_deposit);
  v_new_winning := greatest(0, coalesce(v_profile.winning_balance, 0) - v_from_winning);

  if v_fee > 0 then
    update public.profiles
    set wallet_balance = v_new_total,
        deposit_balance = v_new_deposit,
        winning_balance = v_new_winning
    where id = v_uid;
  end if;

  v_mode_label := upper(
    regexp_replace(
      coalesce(nullif(trim(replace(replace(v_tournament.mode, '_', ' '), '-', ' ')), ''), 'SURVIVAL'),
      '\s+', ' ', 'g'
    )
  );
  v_tx_title := 'Joined match : ' || v_mode_label;
  v_match_start := coalesce(v_tournament.starts_at, v_tournament.created_at, now());
  v_bucket := case when v_from_deposit >= v_from_winning then 'deposit' else 'winnings' end;

  select exists (
    select 1
    from information_schema.columns
    where table_schema = 'public'
      and table_name = 'wallet_transactions'
      and column_name = 'bucket'
  ) into v_has_bucket;

  if v_has_bucket then
    insert into public.wallet_transactions (
      user_id,
      direction,
      type,
      bucket,
      amount,
      balance_after,
      title,
      reason,
      description,
      tournament_id,
      mode,
      match_time,
      created_by
    ) values (
      v_uid,
      'debit',
      'debit',
      v_bucket,
      v_fee,
      v_new_total,
      v_tx_title,
      v_tx_title,
      v_tx_title,
      p_tournament_id,
      v_mode_label,
      v_match_start,
      v_uid
    );
  else
    insert into public.wallet_transactions (
      user_id,
      direction,
      type,
      amount,
      balance_after,
      title,
      reason,
      description,
      tournament_id,
      mode,
      match_time,
      created_by
    ) values (
      v_uid,
      'debit',
      'debit',
      v_fee,
      v_new_total,
      v_tx_title,
      v_tx_title,
      v_tx_title,
      p_tournament_id,
      v_mode_label,
      v_match_start,
      v_uid
    );
  end if;

  if to_regclass('public.wallet_ledger') is not null then
    insert into public.wallet_ledger (
      user_id, direction, bucket, amount, balance_after, reason, created_by
    ) values (
      v_uid,
      'debit',
      v_bucket,
      v_fee,
      v_new_total,
      v_tx_title || ' [tid:' || p_tournament_id::text || ']',
      v_uid
    );
  end if;

  insert into public.tournament_participants (
    tournament_id,
    user_id,
    slot_number
  ) values (
    p_tournament_id,
    v_uid,
    v_slot
  )
  on conflict (tournament_id, user_id) do nothing
  returning * into v_participant;

  if v_participant.id is null then
    select * into v_participant
    from public.tournament_participants
    where tournament_id = p_tournament_id
      and user_id = v_uid
    limit 1;
  end if;

  if to_regclass('public.tournament_entries') is not null then
    begin
      insert into public.tournament_entries (tournament_id, user_id, slot_number)
      values (p_tournament_id, v_uid, v_slot)
      on conflict do nothing;
    exception when unique_violation then
      null;
    end;
  end if;

  if exists (
    select 1
    from information_schema.columns
    where table_schema = 'public'
      and table_name = 'tournaments'
      and column_name = 'joined_slots'
  ) then
    execute 'update public.tournaments set joined_slots = $1 where id = $2'
    using (v_filled_count + 1), p_tournament_id;
  end if;

  return v_participant;
end;
$$;

revoke all on function public.join_tournament_atomic(uuid, integer) from public, anon;
grant execute on function public.join_tournament_atomic(uuid, integer) to authenticated;

-- 4. Safe Read-Only Participants Roster RPC (privacy-safe: omits player UID/phone from public roster)
drop function if exists public.get_tournament_participants(uuid);

create or replace function public.get_tournament_participants(
  p_tournament_id uuid
)
returns table (
  id uuid,
  tournament_id uuid,
  user_id uuid,
  slot_number integer,
  kills integer,
  rank integer,
  payout numeric,
  created_at timestamptz,
  in_game_name text
)
language sql
stable
security definer
set search_path = public
as $$
  select
    tp.id,
    tp.tournament_id,
    tp.user_id,
    tp.slot_number,
    tp.kills,
    tp.rank,
    tp.payout,
    tp.created_at,
    coalesce(nullif(trim(tp.in_game_name), ''), p.in_game_name) as in_game_name
  from public.tournament_participants tp
  left join public.profiles p on p.id = tp.user_id
  where tp.tournament_id = p_tournament_id
  order by tp.slot_number asc nulls last, tp.created_at asc;
$$;

revoke all on function public.get_tournament_participants(uuid) from public, anon;
grant execute on function public.get_tournament_participants(uuid) to authenticated;

notify pgrst, 'reload schema';
