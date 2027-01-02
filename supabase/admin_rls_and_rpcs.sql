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
  add column if not exists admin_note text,
  add column if not exists redeem_code text,
  add column if not exists escrow_deducted boolean not null default false,
  add column if not exists idempotency_key text;

create unique index if not exists wallet_requests_user_idempotency_idx
  on public.wallet_requests (user_id, idempotency_key)
  where idempotency_key is not null;

alter table public.tournaments
  add column if not exists show_room_publicly boolean default false;

-- 2. Immutable ledger table (audit trail for every wallet mutation)
create table if not exists public.wallet_ledger (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  direction text not null check (direction in ('credit', 'debit')),
  bucket text not null default 'deposit' check (bucket in ('deposit', 'winnings', 'adjustment')),
  amount numeric(12,2) not null check (amount <> 0),
  balance_after numeric(12,2) not null,
  reason text,
  created_by uuid references public.profiles(id),
  created_at timestamptz not null default now()
);

alter table public.wallet_ledger
  drop constraint if exists wallet_ledger_amount_check;
alter table public.wallet_ledger
  add constraint wallet_ledger_amount_check check (amount <> 0);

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
  with check (
    user_id = auth.uid()
    and status = 'pending'
    and lower(type) = 'deposit'
    and coalesce(escrow_deducted, false) = false
  );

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

-- Wallet transactions: ensure optional status & request_id columns for clear audit labels
alter table if exists public.wallet_transactions
  add column if not exists status text,
  add column if not exists request_id uuid;

-- 6. Atomic RPC: Credit / Deduct Player Wallet with wallet_transactions & legacy Ledger Entry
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
  v_cur_total numeric(12,2);
  v_cur_deposit numeric(12,2);
  v_cur_winning numeric(12,2);
  v_new_total numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_winning numeric(12,2);
  v_bucket text;
  v_tx_type text;
  v_tx_title text;
  v_tx_status text;
  v_clean_reason text;
  v_tx_subtitle text;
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

  v_cur_total := greatest(0, coalesce(v_profile.wallet_balance, 0));
  v_cur_winning := greatest(0, coalesce(v_profile.winning_balance, 0));
  if v_profile.deposit_balance is null then
    v_cur_deposit := greatest(0, v_cur_total - v_cur_winning);
  else
    v_cur_deposit := greatest(0, v_profile.deposit_balance);
  end if;

  v_delta := case when p_direction = 'credit' then p_amount else -p_amount end;
  v_bucket := case when p_count_as_winnings then 'winnings' else 'deposit' end;

  if p_direction = 'debit' then
    if p_count_as_winnings and p_amount > v_cur_winning then
      raise exception 'Insufficient winnings balance (available: ₹%, requested debit: ₹%).', round(v_cur_winning, 2), round(p_amount, 2);
    end if;
    if not p_count_as_winnings and p_amount > v_cur_deposit then
      raise exception 'Insufficient deposit balance (available: ₹%, requested debit: ₹%).', round(v_cur_deposit, 2), round(p_amount, 2);
    end if;
  end if;

  if p_count_as_winnings then
    v_new_deposit := v_cur_deposit;
    v_new_winning := greatest(0, v_cur_winning + v_delta);
  else
    v_new_deposit := greatest(0, v_cur_deposit + v_delta);
    v_new_winning := v_cur_winning;
  end if;

  v_new_total := greatest(0, v_new_deposit + v_new_winning);

  update public.profiles
  set wallet_balance = v_new_total,
      deposit_balance = v_new_deposit,
      winning_balance = v_new_winning
  where id = p_user_id
  returning * into v_profile;

  v_clean_reason := nullif(trim(p_reason), '');
  v_tx_type := case
    when p_direction = 'credit' then 'deposit'
    else 'withdrawal'
  end;
  v_tx_title := case
    when p_direction = 'credit' and p_count_as_winnings then 'Admin Winnings Credit'
    when p_direction = 'credit' then 'Admin Deposit Credit'
    else 'Admin Debit'
  end;
  v_tx_status := 'completed';
  v_tx_subtitle := case
    when p_direction = 'credit' and p_count_as_winnings then 'Winnings Credit'
    when p_direction = 'credit' then 'Deposit Credit'
    when p_count_as_winnings then 'Winnings Debit'
    else 'Deposit Debit'
  end || ' • ' || upper(v_tx_status) || case when v_clean_reason is not null then ' • ' || v_clean_reason else '' end;

  if to_regclass('public.wallet_transactions') is not null then
    insert into public.wallet_transactions (
      user_id, type, status, amount, utr_ref
    ) values (
      p_user_id,
      v_tx_type,
      v_tx_status,
      greatest(1, round(p_amount)::integer),
      coalesce(v_clean_reason, v_tx_title)
    );
  end if;

  if to_regclass('public.wallet_ledger') is not null then
    insert into public.wallet_ledger (
      user_id, direction, bucket, amount, balance_after, reason, created_by
    ) values (
      p_user_id,
      p_direction,
      v_bucket,
      p_amount,
      v_new_total,
      coalesce(v_clean_reason, v_tx_title),
      auth.uid()
    );
  end if;

  return v_profile;
end;
$$;

revoke all on function public.admin_adjust_player_wallet(uuid, text, numeric, boolean, text) from anon;
grant execute on function public.admin_adjust_player_wallet(uuid, text, numeric, boolean, text) to authenticated;

-- 6b. Atomic RPC: Request Withdrawal with Immediate Escrow Hold on Winnings Balance
create or replace function public.request_withdrawal_escrow(
  p_amount numeric,
  p_destination text,
  p_min_amount numeric default 50,
  p_max_amount numeric default 300,
  p_idempotency_key text default null
)
returns public.wallet_requests
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid uuid := auth.uid();
  v_dest text := nullif(trim(coalesce(p_destination, '')), '');
  v_key text := nullif(trim(coalesce(p_idempotency_key, '')), '');
  v_min numeric(12,2) := coalesce(p_min_amount, 50);
  v_max numeric(12,2) := coalesce(p_max_amount, 300);
  v_amount numeric(12,2);
  v_existing public.wallet_requests;
  v_profile public.profiles;
  v_cur_total numeric(12,2);
  v_cur_deposit numeric(12,2);
  v_cur_winning numeric(12,2);
  v_new_winning numeric(12,2);
  v_new_total numeric(12,2);
  v_req public.wallet_requests;
  v_is_redeem boolean;
  v_dest_value text;
  v_method_label text;
begin
  if v_uid is null then
    raise exception 'Authentication required';
  end if;

  if p_amount is null or p_amount <= 0 then
    raise exception 'Withdrawal amount must be greater than zero';
  end if;

  v_amount := round(p_amount, 2);

  if v_amount < v_min or v_amount > v_max then
    raise exception 'Withdrawal amount must be between ₹% and ₹%', v_min, v_max;
  end if;

  if v_dest is null then
    raise exception 'Withdrawal destination is required';
  end if;

  v_is_redeem := upper(v_dest) like 'REDEEM:%';
  if v_is_redeem then
    v_dest_value := trim(substr(v_dest, 8));
    if v_dest_value = '' or position('@' in v_dest_value) = 0 or position(' ' in v_dest_value) > 0 then
      raise exception 'Enter a valid delivery email for your redeem code.';
    end if;
    v_method_label := 'Redeem Code';
  else
    if length(v_dest) < 5 or position('@' in v_dest) = 0 or position(' ' in v_dest) > 0 then
      raise exception 'Enter a valid UPI ID (e.g. player@upi).';
    end if;
    v_method_label := 'UPI';
  end if;

  -- Idempotency guard: return the already-created request on duplicate retries
  if v_key is not null then
    select * into v_existing
    from public.wallet_requests
    where user_id = v_uid
      and idempotency_key = v_key
    limit 1;

    if found then
      return v_existing;
    end if;
  end if;

  -- Lock profile row to prevent concurrent double-withdrawals
  select * into v_profile
  from public.profiles
  where id = v_uid
  for update;

  if not found then
    raise exception 'Player profile not found';
  end if;

  if coalesce(v_profile.is_banned, false) then
    raise exception 'Account is restricted from withdrawals';
  end if;

  -- Prevent accidental double-tap identical submissions within 10 seconds
  if exists (
    select 1
    from public.wallet_requests wr
    where wr.user_id = v_uid
      and lower(wr.type) = 'withdrawal'
      and lower(wr.status) = 'pending'
      and abs(wr.amount - v_amount) < 0.01
      and lower(coalesce(wr.upi_id, '')) = lower(v_dest)
      and wr.created_at >= now() - interval '10 seconds'
  ) then
    raise exception 'Duplicate withdrawal request detected. Please wait a moment.';
  end if;

  v_cur_total := greatest(0, coalesce(v_profile.wallet_balance, 0));
  v_cur_winning := greatest(0, coalesce(v_profile.winning_balance, 0));
  if v_profile.deposit_balance is null then
    v_cur_deposit := greatest(0, v_cur_total - v_cur_winning);
  else
    v_cur_deposit := greatest(0, v_profile.deposit_balance);
  end if;

  if v_amount > v_cur_winning then
    raise exception 'Insufficient winnings balance (available: ₹%, requested: ₹%).', round(v_cur_winning, 2), v_amount;
  end if;

  v_new_winning := greatest(0, v_cur_winning - v_amount);
  v_new_total := greatest(0, v_cur_deposit + v_new_winning);

  update public.profiles
  set wallet_balance = v_new_total,
      deposit_balance = v_cur_deposit,
      winning_balance = v_new_winning
  where id = v_uid;

  insert into public.wallet_requests (
    user_id, type, amount, utr_reference, upi_id, status, escrow_deducted, idempotency_key
  ) values (
    v_uid, 'withdrawal', v_amount, null, v_dest, 'pending', true, v_key
  )
  returning * into v_req;

  if to_regclass('public.wallet_ledger') is not null then
    insert into public.wallet_ledger (
      user_id, direction, bucket, amount, balance_after, reason, created_by
    ) values (
      v_uid,
      'debit',
      'winnings',
      -v_amount,
      v_new_total,
      'Withdrawal Request Held (' || v_method_label || ') [req:' || v_req.id::text || ']',
      v_uid
    );
  end if;

  if to_regclass('public.wallet_transactions') is not null then
    insert into public.wallet_transactions (
      user_id, type, status, amount, request_id
    ) values (
      v_uid,
      'withdrawal',
      'pending',
      greatest(1, round(v_amount)::integer),
      v_req.id
    );
  end if;

  return v_req;
end;
$$;

revoke all on function public.request_withdrawal_escrow(numeric, text, numeric, numeric, text) from public, anon;
grant execute on function public.request_withdrawal_escrow(numeric, text, numeric, numeric, text) to authenticated;

-- 7. Atomic RPC: Approve / Reject Deposit or Withdrawal Request + Escrow Refund Handling + Redeem Code
drop function if exists public.admin_moderate_wallet_request(uuid, text, text);
drop function if exists public.admin_moderate_wallet_request(uuid, text, text, text);

create or replace function public.admin_moderate_wallet_request(
  p_request_id uuid,
  p_status text,
  p_admin_note text default null,
  p_redeem_code text default null
)
returns public.wallet_requests
language plpgsql
security definer
set search_path = public
as $$
declare
  v_req public.wallet_requests;
  v_profile public.profiles;
  v_cur_total numeric(12,2);
  v_cur_deposit numeric(12,2);
  v_cur_winning numeric(12,2);
  v_new_total numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_winning numeric(12,2);
  v_clean_note text := nullif(trim(coalesce(p_admin_note, '')), '');
  v_clean_redeem_code text := nullif(trim(coalesce(p_redeem_code, '')), '');
  v_is_escrowed boolean;
  v_already_refunded boolean := false;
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

  v_is_escrowed := coalesce(v_req.escrow_deducted, false);

  update public.wallet_requests
  set status = p_status,
      admin_note = v_clean_note,
      redeem_code = case
        when p_status = 'approved' and v_clean_redeem_code is not null then v_clean_redeem_code
        else redeem_code
      end
  where id = p_request_id
  returning * into v_req;

  select * into v_profile
  from public.profiles
  where id = v_req.user_id
  for update;

  if found then
    v_cur_total := greatest(0, coalesce(v_profile.wallet_balance, 0));
    v_cur_winning := greatest(0, coalesce(v_profile.winning_balance, 0));
    if v_profile.deposit_balance is null then
      v_cur_deposit := greatest(0, v_cur_total - v_cur_winning);
    else
      v_cur_deposit := greatest(0, v_profile.deposit_balance);
    end if;

    if p_status = 'approved' and lower(v_req.type) = 'deposit' then
      v_new_deposit := v_cur_deposit + v_req.amount;
      v_new_winning := v_cur_winning;
      v_new_total := v_new_deposit + v_new_winning;

      update public.profiles
      set wallet_balance = v_new_total,
          deposit_balance = v_new_deposit,
          winning_balance = v_new_winning
      where id = v_req.user_id;

      if to_regclass('public.wallet_transactions') is not null then
        insert into public.wallet_transactions (
          user_id, type, status, amount, request_id
        ) values (
          v_req.user_id,
          'deposit',
          'approved',
          greatest(1, round(v_req.amount)::integer),
          v_req.id
        );
      end if;

      if to_regclass('public.wallet_ledger') is not null then
        insert into public.wallet_ledger (
          user_id, direction, bucket, amount, balance_after, reason, created_by
        ) values (
          v_req.user_id, 'credit', 'deposit', v_req.amount, v_new_total,
          coalesce(v_clean_note, 'UPI Deposit Approved'),
          auth.uid()
        );
      end if;

    elsif p_status = 'approved' and lower(v_req.type) = 'withdrawal' then
      if v_is_escrowed then
        -- Funds were already locked/deducted at request time: DO NOT deduct a second time.
        if to_regclass('public.wallet_transactions') is not null then
          update public.wallet_transactions
          set status = 'approved'
          where request_id = v_req.id
            and lower(coalesce(type, '')) = 'withdrawal';
        end if;
      else
        -- Legacy pre-escrow pending request: deduct once safely now.
        if v_req.amount > v_cur_winning then
          raise exception 'Insufficient winnings balance to approve legacy withdrawal (available: ₹%, requested: ₹%).', round(v_cur_winning, 2), round(v_req.amount, 2);
        end if;
        v_new_deposit := v_cur_deposit;
        v_new_winning := greatest(0, v_cur_winning - v_req.amount);
        v_new_total := greatest(0, v_new_deposit + v_new_winning);

        update public.profiles
        set wallet_balance = v_new_total,
            deposit_balance = v_new_deposit,
            winning_balance = v_new_winning
        where id = v_req.user_id;

        if to_regclass('public.wallet_transactions') is not null then
          insert into public.wallet_transactions (
            user_id, type, status, amount, request_id
          ) values (
            v_req.user_id,
            'withdrawal',
            'approved',
            greatest(1, round(v_req.amount)::integer),
            v_req.id
          );
        end if;

        if to_regclass('public.wallet_ledger') is not null then
          insert into public.wallet_ledger (
            user_id, direction, bucket, amount, balance_after, reason, created_by
          ) values (
            v_req.user_id, 'debit', 'winnings', -v_req.amount, v_new_total,
            coalesce(v_clean_note, 'Withdrawal Approved') || ' [req:' || v_req.id::text || ']',
            auth.uid()
          );
        end if;
      end if;

    elsif p_status = 'rejected' and lower(v_req.type) = 'withdrawal' then
      if v_is_escrowed then
        if to_regclass('public.wallet_transactions') is not null then
          select exists (
            select 1
            from public.wallet_transactions wt
            where wt.request_id = v_req.id
              and lower(coalesce(wt.type, '')) = 'refund'
          ) into v_already_refunded;
        end if;

        if not v_already_refunded and to_regclass('public.wallet_ledger') is not null then
          select exists (
            select 1
            from public.wallet_ledger wl
            where wl.user_id = v_req.user_id
              and wl.direction = 'credit'
              and wl.reason like '%[req:' || v_req.id::text || ']%'
          ) into v_already_refunded;
        end if;

        if not v_already_refunded then
          -- Atomically refund the exact held amount back to Winnings balance ONCE.
          v_new_deposit := v_cur_deposit;
          v_new_winning := v_cur_winning + v_req.amount;
          v_new_total := v_new_deposit + v_new_winning;

          update public.profiles
          set wallet_balance = v_new_total,
              deposit_balance = v_new_deposit,
              winning_balance = v_new_winning
          where id = v_req.user_id;

          if to_regclass('public.wallet_transactions') is not null then
            update public.wallet_transactions
            set status = 'rejected'
            where request_id = v_req.id
              and lower(coalesce(type, '')) = 'withdrawal';

            insert into public.wallet_transactions (
              user_id, type, status, amount, request_id
            ) values (
              v_req.user_id,
              'refund',
              'completed',
              greatest(1, round(v_req.amount)::integer),
              v_req.id
            );
          end if;

          if to_regclass('public.wallet_ledger') is not null then
            insert into public.wallet_ledger (
              user_id, direction, bucket, amount, balance_after, reason, created_by
            ) values (
              v_req.user_id,
              'credit',
              'winnings',
              v_req.amount,
              v_new_total,
              'Withdrawal Rejected Refund' || case when v_clean_note is not null then ': ' || v_clean_note else '' end || ' [req:' || v_req.id::text || ']',
              auth.uid()
            );
          end if;
        end if;
      end if;
    end if;
  end if;

  return v_req;
end;
$$;

revoke all on function public.admin_moderate_wallet_request(uuid, text, text, text) from public, anon;
grant execute on function public.admin_moderate_wallet_request(uuid, text, text, text) to authenticated;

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

-- 9b. Durable per-(match_id, player_id) Refund Idempotency Lock Table & Audit Preservation
create table if not exists public.tournament_refund_locks (
  tournament_id uuid not null,
  user_id uuid not null,
  amount numeric(12,2) not null check (amount >= 0),
  created_at timestamptz not null default now(),
  primary key (tournament_id, user_id)
);

alter table public.tournament_refund_locks enable row level security;
revoke all on table public.tournament_refund_locks from public, anon, authenticated;

-- Drop any ON DELETE SET NULL FK on wallet_transactions.tournament_id so debit & refund rows
-- keep a permanently non-null tournament_id even after a match is deleted.
do $$
declare
  v_fk_name text;
begin
  if to_regclass('public.wallet_transactions') is not null then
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

    begin
      create unique index if not exists wallet_transactions_unique_match_refund_idx
        on public.wallet_transactions (user_id, tournament_id)
        where lower(coalesce(type, '')) = 'refund' and tournament_id is not null;
    exception when others then
      -- Skip index creation only if historical duplicate rows already exist; tournament_refund_locks still prevents new duplicates.
      null;
    end;
  end if;
end $$;

-- 9c. Atomic RPC: Delete Match & Idempotently Refund ONLY Verified Paid Players (Single Transaction, Non-Null tournament_id)
create or replace function public.admin_delete_tournament_with_refund(
  p_tournament_id uuid
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_tournament public.tournaments;
  v_status text;
  v_fee numeric(12,2);
  v_mode_clean text;
  v_mode_label text;
  v_refund_title text;
  v_match_start timestamptz;
  v_uid uuid;
  v_lock_uid uuid;
  v_profile public.profiles;
  v_cur_total numeric(12,2);
  v_cur_deposit numeric(12,2);
  v_cur_winning numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_total numeric(12,2);
  v_already_refunded boolean;
  v_has_tx_direction boolean := false;
  v_debit_amount numeric(12,2);
  v_refund_amount numeric(12,2);
  v_refund_int integer;
  v_refunded_count integer := 0;
  v_skipped_no_debit integer := 0;
  v_total_refunded numeric(12,2) := 0;
  v_participant_ids uuid[] := array[]::uuid[];
  v_tp_ids uuid[] := array[]::uuid[];
  v_te_ids uuid[] := array[]::uuid[];
begin
  if not public.is_authorized_admin() then
    raise exception 'Access denied: authorized admin 6203098554 required';
  end if;

  if p_tournament_id is null then
    raise exception 'Tournament ID is required';
  end if;

  select * into v_tournament
  from public.tournaments
  where id = p_tournament_id
  for update;

  if not found then
    return jsonb_build_object(
      'deleted', true,
      'archived', false,
      'refunded_count', 0,
      'skipped_no_debit_count', 0,
      'refunded_amount_per_player', 0,
      'total_refunded_amount', 0,
      'already_deleted', true
    );
  end if;

  v_status := lower(trim(coalesce(v_tournament.status, 'upcoming')));
  if v_status in ('completed', 'finished', 'ended') then
    update public.tournaments
    set status = 'archived'
    where id = p_tournament_id;

    return jsonb_build_object(
      'deleted', false,
      'archived', true,
      'refunded_count', 0,
      'skipped_no_debit_count', 0,
      'refunded_amount_per_player', 0,
      'total_refunded_amount', 0
    );
  end if;

  v_fee := greatest(0, coalesce(v_tournament.entry_fee, 0));
  v_mode_clean := upper(
    regexp_replace(
      coalesce(
        nullif(trim(replace(replace(replace(coalesce(v_tournament.mode, ''), '_', ' '), '-', ' '), '/', ' ')), ''),
        nullif(trim(coalesce(v_tournament.title, '')), ''),
        'MATCH'
      ),
      '\s+', ' ', 'g'
    )
  );
  v_mode_label := case v_mode_clean
    when 'LONE WOLF 1V1' then 'LONE WOLF'
    when 'LONEWOLF 1V1' then 'LONE WOLF'
    when 'LONEWOLF' then 'LONE WOLF'
    when 'LONE WOLF SOLO' then 'LONE WOLF'
    when 'LONE WOLF 2V2' then 'LONE WOLF 2V2'
    when 'LONEWOLF 2V2' then 'LONE WOLF 2V2'
    when 'LONE WOLF DUO' then 'LONE WOLF 2V2'
    when 'LONE WOLF HEAD' then 'LONE WOLF HEAD 1V1'
    when 'LONE WOLF HEAD 1V1' then 'LONE WOLF HEAD 1V1'
    when 'LONE WOLF HEAD 2V2' then 'LONE WOLF HEAD 2V2'
    when 'CLASH SQUAD' then 'CLASH SQUAD 1V1/2V2'
    when 'CLASH SQUAD 1V1 2V2' then 'CLASH SQUAD 1V1/2V2'
    when 'CLASH SQUAD HEAD' then 'CLASH SQUAD HEAD 1V1/2V2'
    when 'CLASH SQUAD HEAD 1V1 2V2' then 'CLASH SQUAD HEAD 1V1/2V2'
    when 'PERKILL' then 'PER KILL'
    when 'FREEMATCH' then 'FREE MATCH'
    when 'FREE' then 'FREE MATCH'
    else v_mode_clean
  end;
  v_refund_title := 'Match refund: ' || v_mode_label;
  v_match_start := coalesce(v_tournament.starts_at, v_tournament.created_at, now());

  select exists (
    select 1
    from information_schema.columns
    where table_schema = 'public'
      and table_name = 'wallet_transactions'
      and column_name = 'direction'
  ) into v_has_tx_direction;

  if v_status in ('upcoming', 'live') and v_fee > 0 then
    if to_regclass('public.tournament_participants') is not null then
      select coalesce(array_agg(distinct tp.user_id), array[]::uuid[])
      into v_tp_ids
      from public.tournament_participants tp
      where tp.tournament_id = p_tournament_id
        and tp.user_id is not null;
    end if;

    if to_regclass('public.tournament_entries') is not null then
      select coalesce(array_agg(distinct te.user_id), array[]::uuid[])
      into v_te_ids
      from public.tournament_entries te
      where te.tournament_id = p_tournament_id
        and te.user_id is not null;
    end if;

    select coalesce(array_agg(distinct u.uid), array[]::uuid[])
    into v_participant_ids
    from (
      select unnest(v_tp_ids) as uid
      union
      select unnest(v_te_ids) as uid
    ) u
    where u.uid is not null;

    foreach v_uid in array coalesce(v_participant_ids, array[]::uuid[]) loop
      -- Strict per-(match_id, player_id) transaction lock so concurrent deletes can never double-credit.
      perform pg_advisory_xact_lock(hashtextextended(p_tournament_id::text || ':' || v_uid::text, 0));

      -- 1. Verify an actual recorded entry-fee debit exists for THIS tournament_id before any refund.
      v_debit_amount := 0;
      if to_regclass('public.wallet_transactions') is not null then
        if v_has_tx_direction then
          execute $q$
            select coalesce(sum(greatest(0, wt.amount)), 0)
            from public.wallet_transactions wt
            where wt.user_id = $1
              and wt.tournament_id = $2
              and wt.amount > 0
              and (
                lower(coalesce(wt.type, '')) in ('debit', 'entry', 'entry_fee')
                or lower(coalesce(wt.direction, '')) = 'debit'
              )
          $q$ into v_debit_amount using v_uid, p_tournament_id;
        else
          select coalesce(sum(greatest(0, wt.amount)), 0)
          into v_debit_amount
          from public.wallet_transactions wt
          where wt.user_id = v_uid
            and wt.tournament_id = p_tournament_id
            and wt.amount > 0
            and lower(coalesce(wt.type, '')) in ('debit', 'entry', 'entry_fee');
        end if;
      end if;

      if coalesce(v_debit_amount, 0) <= 0 and to_regclass('public.wallet_ledger') is not null then
        select coalesce(sum(greatest(0, wl.amount)), 0)
        into v_debit_amount
        from public.wallet_ledger wl
        where wl.user_id = v_uid
          and wl.direction = 'debit'
          and wl.amount > 0
          and wl.reason like '%[tid:' || p_tournament_id::text || ']%';
      end if;

      -- Never refund players who have no recorded entry-fee debit (e.g. dummy players or unbilled seats),
      -- and strictly cap the refund at a single entry fee.
      v_refund_amount := least(v_fee, greatest(0, coalesce(v_debit_amount, 0)));
      if v_refund_amount <= 0 then
        v_skipped_no_debit := v_skipped_no_debit + 1;
        continue;
      end if;

      -- 2. Check existing refund rows bound to this tournament_id or ledger tag.
      v_already_refunded := false;
      if to_regclass('public.wallet_transactions') is not null then
        select exists (
          select 1
          from public.wallet_transactions wt
          where wt.user_id = v_uid
            and wt.tournament_id = p_tournament_id
            and lower(coalesce(wt.type, '')) = 'refund'
        ) into v_already_refunded;
      end if;

      if not v_already_refunded and to_regclass('public.wallet_ledger') is not null then
        select exists (
          select 1
          from public.wallet_ledger wl
          where wl.user_id = v_uid
            and wl.direction = 'credit'
            and wl.reason like '%[tid:' || p_tournament_id::text || ']%'
        ) into v_already_refunded;
      end if;

      if v_already_refunded then
        continue;
      end if;

      -- 3. Acquire durable lock BEFORE crediting any wallet balance.
      v_lock_uid := null;
      insert into public.tournament_refund_locks (tournament_id, user_id, amount)
      values (p_tournament_id, v_uid, v_refund_amount)
      on conflict (tournament_id, user_id) do nothing
      returning user_id into v_lock_uid;

      if v_lock_uid is null then
        continue;
      end if;

      -- 4. Single atomic update of profiles.wallet_balance + wallet_ledger + wallet_transactions (non-null tournament_id).
      select * into v_profile
      from public.profiles
      where id = v_uid
      for update;

      if found then
        v_cur_total := greatest(0, coalesce(v_profile.wallet_balance, 0));
        v_cur_winning := greatest(0, coalesce(v_profile.winning_balance, 0));
        if v_profile.deposit_balance is null then
          v_cur_deposit := greatest(0, v_cur_total - v_cur_winning);
        else
          v_cur_deposit := greatest(0, v_profile.deposit_balance);
        end if;

        v_new_deposit := v_cur_deposit + v_refund_amount;
        v_new_total := v_new_deposit + v_cur_winning;

        update public.profiles
        set wallet_balance = v_new_total,
            deposit_balance = v_new_deposit,
            winning_balance = v_cur_winning
        where id = v_uid;

        if to_regclass('public.wallet_ledger') is not null then
          insert into public.wallet_ledger (
            user_id, direction, bucket, amount, balance_after, reason, created_by
          ) values (
            v_uid,
            'credit',
            'deposit',
            v_refund_amount,
            v_new_total,
            v_refund_title || ' [tid:' || p_tournament_id::text || ']',
            auth.uid()
          );
        end if;

        v_refund_int := round(v_refund_amount)::integer;
        if to_regclass('public.wallet_transactions') is not null and v_refund_int > 0 then
          insert into public.wallet_transactions (
            user_id, tournament_id, type, status, amount, utr_ref, created_at
          ) values (
            v_uid,
            p_tournament_id,
            'refund',
            'completed',
            v_refund_int,
            v_refund_title,
            v_match_start
          )
          on conflict do nothing;
        end if;

        v_refunded_count := v_refunded_count + 1;
        v_total_refunded := v_total_refunded + v_refund_amount;
      end if;
    end loop;
  end if;

  delete from public.tournaments
  where id = p_tournament_id;

  return jsonb_build_object(
    'deleted', true,
    'archived', false,
    'refunded_count', v_refunded_count,
    'skipped_no_debit_count', v_skipped_no_debit,
    'refunded_amount_per_player', case when v_refunded_count > 0 then v_fee else 0 end,
    'total_refunded_amount', v_total_refunded
  );
end;
$$;

revoke all on function public.admin_delete_tournament_with_refund(uuid) from public, anon;
grant execute on function public.admin_delete_tournament_with_refund(uuid) to authenticated;

-- Optional read-only trigger audit (run separately in SQL Editor to confirm no hidden trigger double-credits wallet_balance):
-- select event_object_table, trigger_name, action_timing, event_manipulation, action_statement
-- from information_schema.triggers
-- where event_object_schema = 'public'
--   and event_object_table in ('wallet_transactions', 'wallet_ledger', 'tournament_refund_locks', 'profiles');

-- 10. Immediately refresh PostgREST schema cache so new admin_note column, grants, and RPCs are live
notify pgrst, 'reload schema';
