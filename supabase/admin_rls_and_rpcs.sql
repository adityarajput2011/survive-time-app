-- ============================================================================
-- Survive Time — Strict Admin Guard (6203098554 ONLY) RLS Policies & Atomic RPCs
-- Run in Supabase SQL Editor. Idempotent where possible.
-- ============================================================================

-- 1. Optional columns on existing core tables
alter table public.profiles
  add column if not exists deposit_balance numeric(12,2) not null default 0,
  add column if not exists winning_balance numeric(12,2) not null default 0,
  add column if not exists is_banned boolean not null default false;

alter table public.wallet_requests
  add column if not exists admin_note text;

alter table public.tournaments
  add column if not exists show_room_publicly boolean default false;

-- 2. Immutable ledger table (audit trail for every wallet mutation)
create table if not exists public.wallet_ledger (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  direction text not null check (direction in ('credit', 'debit')),
  bucket text not null default 'deposit' check (bucket in ('deposit', 'winnings', 'adjustment')),
  amount numeric(12,2) not null check (amount > 0),
  balance_after numeric(12,2) not null,
  reason text,
  created_by uuid references public.profiles(id),
  created_at timestamptz not null default now()
);

-- 3. Helper: Normalize Indian mobile number to 10 digits
create or replace function public.normalize_phone_10(raw_phone text)
returns text
language sql
immutable
as $$
  select case
    when length(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g')) = 12
      and left(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g'), 2) = '91'
      then substr(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g'), 3)
    when length(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g')) = 11
      and left(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g'), 1) = '0'
      then substr(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g'), 2)
    when length(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g')) > 10
      then right(regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g'), 10)
    else regexp_replace(coalesce(raw_phone, ''), '\D', '', 'g')
  end;
$$;

-- 4. Strict Admin Guard: ONLY normalized phone 6203098554 (+916203098554)
--    Works even when signed in via email/password without `auth.jwt() ->> 'phone'` populated:
--    checks auth.jwt() phone claim, auth.users.phone, and public.profiles.phone (never raw user metadata).
create or replace function public.is_authorized_admin()
returns boolean
language sql
stable
security definer
set search_path = public, auth
as $$
  select auth.uid() is not null and (
    public.normalize_phone_10(auth.jwt() ->> 'phone') = '6203098554'
    or exists (
      select 1
      from public.profiles p
      where p.id = auth.uid()
        and public.normalize_phone_10(p.phone) = '6203098554'
    )
    or exists (
      select 1
      from auth.users u
      where u.id = auth.uid()
        and public.normalize_phone_10(u.phone) = '6203098554'
    )
  );
$$;

revoke all on function public.is_authorized_admin() from public, anon;
grant execute on function public.is_authorized_admin() to authenticated;

-- 5. Enable RLS & enforce strict admin-only mutations
alter table public.profiles enable row level security;
alter table public.wallet_requests enable row level security;
alter table public.wallet_ledger enable row level security;
alter table public.banned_phones enable row level security;
alter table public.tournaments enable row level security;
alter table public.notices enable row level security;

-- Profiles: users read/update own non-balance fields; admin (6203098554) reads all
drop policy if exists "profiles_select_self_or_admin" on public.profiles;
create policy "profiles_select_self_or_admin"
  on public.profiles for select
  to authenticated
  using (id = auth.uid() or public.is_authorized_admin());

drop policy if exists "profiles_update_admin_only_or_self" on public.profiles;
create policy "profiles_update_admin_only_or_self"
  on public.profiles for update
  to authenticated
  using (id = auth.uid() or public.is_authorized_admin())
  with check (
    public.is_authorized_admin()
    or (
      id = auth.uid()
      and public.normalize_phone_10(phone) <> '6203098554'
    )
  );

-- Wallet Requests: users read own & insert pending only; admin reads/moderates all
drop policy if exists "wallet_requests_select_self_or_admin" on public.wallet_requests;
create policy "wallet_requests_select_self_or_admin"
  on public.wallet_requests for select
  to authenticated
  using (user_id = auth.uid() or public.is_authorized_admin());

drop policy if exists "wallet_requests_insert_self_pending" on public.wallet_requests;
create policy "wallet_requests_insert_self_pending"
  on public.wallet_requests for insert
  to authenticated
  with check (user_id = auth.uid() and status = 'pending');

drop policy if exists "wallet_requests_update_admin_only" on public.wallet_requests;
create policy "wallet_requests_update_admin_only"
  on public.wallet_requests for update
  to authenticated
  using (public.is_authorized_admin())
  with check (public.is_authorized_admin());

-- Explicit role privileges (RLS policies above strictly enforce admin 6203098554 for updates)
revoke update, delete on public.wallet_requests from anon;
grant select, insert, update on public.wallet_requests to authenticated;
grant select, update on public.profiles to authenticated;
grant select on public.wallet_ledger to authenticated;

-- Wallet Ledger: users read own; admin reads all (writes exclusively via SECURITY DEFINER RPC)
drop policy if exists "wallet_ledger_select_self_or_admin" on public.wallet_ledger;
create policy "wallet_ledger_select_self_or_admin"
  on public.wallet_ledger for select
  to authenticated
  using (user_id = auth.uid() or public.is_authorized_admin());

-- Banned Phones: admin-only full access
drop policy if exists "banned_phones_admin_all" on public.banned_phones;
create policy "banned_phones_admin_all"
  on public.banned_phones for all
  to authenticated
  using (public.is_authorized_admin())
  with check (
    public.is_authorized_admin()
    and public.normalize_phone_10(phone) <> '6203098554'
  );

-- Tournaments: authenticated read; admin-only write
drop policy if exists "tournaments_select_all" on public.tournaments;
create policy "tournaments_select_all"
  on public.tournaments for select
  to authenticated
  using (true);

drop policy if exists "tournaments_admin_write" on public.tournaments;
create policy "tournaments_admin_write"
  on public.tournaments for all
  to authenticated
  using (public.is_authorized_admin())
  with check (public.is_authorized_admin());

-- Notices: authenticated read; admin-only write
drop policy if exists "notices_select_all" on public.notices;
create policy "notices_select_all"
  on public.notices for select
  to authenticated
  using (true);

drop policy if exists "notices_admin_write" on public.notices;
create policy "notices_admin_write"
  on public.notices for all
  to authenticated
  using (public.is_authorized_admin())
  with check (public.is_authorized_admin());

-- Tournament participants: authenticated read; admin-only update results
grant update on public.tournament_participants to authenticated;
drop policy if exists "tournament_participants_admin_update" on public.tournament_participants;
create policy "tournament_participants_admin_update"
  on public.tournament_participants for update
  to authenticated
  using (public.is_authorized_admin())
  with check (public.is_authorized_admin());

-- Wallet transactions: authenticated read; admin-only insert credits
grant insert on public.wallet_transactions to authenticated;
drop policy if exists "wallet_transactions_admin_insert" on public.wallet_transactions;
create policy "wallet_transactions_admin_insert"
  on public.wallet_transactions for insert
  to authenticated
  with check (public.is_authorized_admin());

-- 6. Atomic RPC: Credit / Deduct Player Wallet with Ledger Entry
create or replace function public.admin_adjust_player_wallet(
  p_user_id uuid,
  p_direction text,
  p_amount numeric,
  p_count_as_winnings boolean default false,
  p_reason text default null
)
returns public.profiles
language plpgsql
security definer
set search_path = public
as $$
declare
  v_profile public.profiles;
  v_delta numeric(12,2);
  v_new_total numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_winning numeric(12,2);
begin
  if not public.is_authorized_admin() then
    raise exception 'Access denied: authorized admin 6203098554 required';
  end if;

  if p_amount is null or p_amount <= 0 then
    raise exception 'Amount must be greater than zero';
  end if;

  if p_direction not in ('credit', 'debit') then
    raise exception 'Direction must be credit or debit';
  end if;

  select * into v_profile
  from public.profiles
  where id = p_user_id
  for update;

  if not found then
    raise exception 'Player profile not found';
  end if;

  v_delta := case when p_direction = 'credit' then p_amount else -p_amount end;
  v_new_total := greatest(0, coalesce(v_profile.wallet_balance, 0) + v_delta);
  v_new_deposit := coalesce(v_profile.deposit_balance, 0);
  v_new_winning := coalesce(v_profile.winning_balance, 0);

  if p_count_as_winnings then
    v_new_winning := greatest(0, v_new_winning + v_delta);
  else
    v_new_deposit := greatest(0, v_new_deposit + v_delta);
  end if;

  update public.profiles
  set wallet_balance = v_new_total,
      deposit_balance = v_new_deposit,
      winning_balance = v_new_winning
  where id = p_user_id
  returning * into v_profile;

  insert into public.wallet_ledger (
    user_id, direction, bucket, amount, balance_after, reason, created_by
  ) values (
    p_user_id,
    p_direction,
    case when p_count_as_winnings then 'winnings' else 'deposit' end,
    p_amount,
    v_new_total,
    coalesce(nullif(trim(p_reason), ''), case when p_count_as_winnings then 'WINNINGS' else 'ADMIN_ADJUST' end),
    auth.uid()
  );

  return v_profile;
end;
$$;

revoke all on function public.admin_adjust_player_wallet(uuid, text, numeric, boolean, text) from anon;
grant execute on function public.admin_adjust_player_wallet(uuid, text, numeric, boolean, text) to authenticated;

-- 7. Atomic RPC: Approve / Reject Deposit or Withdrawal Request + Wallet Update
create or replace function public.admin_moderate_wallet_request(
  p_request_id uuid,
  p_status text,
  p_admin_note text default null
)
returns public.wallet_requests
language plpgsql
security definer
set search_path = public
as $$
declare
  v_req public.wallet_requests;
  v_profile public.profiles;
  v_new_total numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_winning numeric(12,2);
begin
  if not public.is_authorized_admin() then
    raise exception 'Access denied: authorized admin 6203098554 required';
  end if;

  if p_status not in ('approved', 'rejected') then
    raise exception 'Status must be approved or rejected';
  end if;

  select * into v_req
  from public.wallet_requests
  where id = p_request_id
  for update;

  if not found then
    raise exception 'Wallet request not found';
  end if;

  if lower(v_req.status) <> 'pending' then
    raise exception 'Wallet request is already finalized';
  end if;

  update public.wallet_requests
  set status = p_status,
      admin_note = nullif(trim(p_admin_note), '')
  where id = p_request_id
  returning * into v_req;

  if p_status = 'approved' then
    select * into v_profile
    from public.profiles
    where id = v_req.user_id
    for update;

    if found then
      v_new_deposit := coalesce(v_profile.deposit_balance, 0);
      v_new_winning := coalesce(v_profile.winning_balance, 0);

      if lower(v_req.type) = 'deposit' then
        v_new_total := coalesce(v_profile.wallet_balance, 0) + v_req.amount;
        v_new_deposit := v_new_deposit + v_req.amount;
        update public.profiles
        set wallet_balance = v_new_total,
            deposit_balance = v_new_deposit
        where id = v_req.user_id;

        insert into public.wallet_ledger (
          user_id, direction, bucket, amount, balance_after, reason, created_by
        ) values (
          v_req.user_id, 'credit', 'deposit', v_req.amount, v_new_total,
          coalesce(nullif(trim(p_admin_note), ''), 'UPI Deposit Approved'),
          auth.uid()
        );
      elsif lower(v_req.type) = 'withdrawal' then
        v_new_total := greatest(0, coalesce(v_profile.wallet_balance, 0) - v_req.amount);
        v_new_winning := greatest(0, v_new_winning - v_req.amount);
        update public.profiles
        set wallet_balance = v_new_total,
            winning_balance = v_new_winning
        where id = v_req.user_id;

        insert into public.wallet_ledger (
          user_id, direction, bucket, amount, balance_after, reason, created_by
        ) values (
          v_req.user_id, 'debit', 'winnings', v_req.amount, v_new_total,
          coalesce(nullif(trim(p_admin_note), ''), 'Withdrawal Approved'),
          auth.uid()
        );
      end if;
    end if;
  end if;

  return v_req;
end;
$$;

revoke all on function public.admin_moderate_wallet_request(uuid, text, text) from public, anon;
grant execute on function public.admin_moderate_wallet_request(uuid, text, text) to authenticated;

-- 8. Atomic RPC: Remove Non-Admin Player from Leaderboard
create or replace function public.admin_remove_from_leaderboard(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_phone text;
begin
  if not public.is_authorized_admin() then
    raise exception 'Access denied: authorized admin 6203098554 required';
  end if;

  select phone into v_phone from public.profiles where id = p_user_id;
  if public.normalize_phone_10(v_phone) = '6203098554' then
    raise exception 'Primary admin 6203098554 is exempt';
  end if;

  delete from public.tournament_entries
  where user_id = p_user_id and coalesce(payout, 0) = 0;

  if exists (select 1 from information_schema.tables where table_schema = 'public' and table_name = 'leaderboard_top50') then
    execute 'delete from public.leaderboard_top50 where user_id = $1' using p_user_id;
  end if;
end;
$$;

revoke all on function public.admin_remove_from_leaderboard(uuid) from anon;
grant execute on function public.admin_remove_from_leaderboard(uuid) to authenticated;

-- 9. Atomic RPC: Clear Old Finalized Wallet Transactions (> 30 days)
create or replace function public.admin_clear_old_transactions(p_days integer default 30)
returns integer
language plpgsql
security definer
set search_path = public
as $$
declare
  v_deleted integer := 0;
begin
  if not public.is_authorized_admin() then
    raise exception 'Access denied: authorized admin 6203098554 required';
  end if;

  delete from public.wallet_requests
  where lower(status) in ('approved', 'rejected')
    and created_at < now() - make_interval(days => greatest(7, coalesce(p_days, 30)));

  get diagnostics v_deleted = row_count;
  return v_deleted;
end;
$$;

revoke all on function public.admin_clear_old_transactions(integer) from public, anon;
grant execute on function public.admin_clear_old_transactions(integer) to authenticated;

-- 10. Immediately refresh PostgREST schema cache so new admin_note column, grants, and RPCs are live
notify pgrst, 'reload schema';
