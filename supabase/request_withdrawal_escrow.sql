-- ============================================================================
-- Survive Time — Player Withdrawal Escrow Migration
-- Standalone, idempotent migration for projects that already have
-- `admin_adjust_player_wallet` and `admin_moderate_wallet_request`.
-- Run in Supabase SQL Editor.
-- ============================================================================

-- 1. Ensure escrow & idempotency columns exist on public.wallet_requests
alter table public.wallet_requests
  add column if not exists admin_note text,
  add column if not exists escrow_deducted boolean not null default false,
  add column if not exists idempotency_key text;

create unique index if not exists wallet_requests_user_idempotency_idx
  on public.wallet_requests (user_id, idempotency_key)
  where idempotency_key is not null;

-- 2. Ensure optional audit columns exist on public.wallet_transactions
alter table if exists public.wallet_transactions
  add column if not exists status text,
  add column if not exists request_id uuid;

-- 3. Ensure public.wallet_ledger supports signed entries (negative debits, positive credits)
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

alter table public.wallet_ledger enable row level security;
grant select on public.wallet_ledger to authenticated;

drop policy if exists "wallet_ledger_select_self_or_admin" on public.wallet_ledger;
create policy "wallet_ledger_select_self_or_admin"
  on public.wallet_ledger for select
  to authenticated
  using (user_id = auth.uid() or public.is_authorized_admin());

-- 4. Block direct client-side withdrawal inserts (must go through request_withdrawal_escrow RPC)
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

-- 5. SECURITY DEFINER RPC: Player-side Withdrawal Escrow Hold (UPI & Redeem Code)
--    - Locks public.profiles row FOR UPDATE
--    - Verifies winning_balance >= p_amount
--    - Deducts winning_balance and wallet_balance immediately
--    - Inserts PENDING row into public.wallet_requests (escrow_deducted = true)
--    - Writes a NEGATIVE entry (-p_amount) into public.wallet_ledger
--    - Writes an audit debit entry (status = 'HELD', request_id) into public.wallet_transactions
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

  -- Idempotency guard: return the already-created request on retry without double-deducting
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

  -- Deduct winning_balance and wallet_balance immediately
  update public.profiles
  set wallet_balance = v_new_total,
      deposit_balance = v_cur_deposit,
      winning_balance = v_new_winning
  where id = v_uid;

  -- Insert PENDING withdrawal request marked as escrowed
  insert into public.wallet_requests (
    user_id, type, amount, utr_reference, upi_id, status, escrow_deducted, idempotency_key
  ) values (
    v_uid, 'withdrawal', v_amount, null, v_dest, 'pending', true, v_key
  )
  returning * into v_req;

  -- Write a NEGATIVE entry (-v_amount) to public.wallet_ledger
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

  -- Write audit row to public.wallet_transactions (positive amount + direction='debit')
  if to_regclass('public.wallet_transactions') is not null then
    insert into public.wallet_transactions (
      user_id, direction, type, bucket, amount, balance_after,
      title, subtitle, reason, description, status, request_id, created_by
    ) values (
      v_uid,
      'debit',
      'withdrawal',
      'winnings',
      v_amount,
      v_new_total,
      'Withdrawal Request Held',
      v_method_label || ' • Held from Winnings • PENDING',
      'Withdrawal escrow hold (' || v_method_label || ')',
      'Held from Winnings for ' || v_method_label || ' payout',
      'HELD',
      v_req.id,
      v_uid
    );
  end if;

  return v_req;
end;
$$;

revoke all on function public.request_withdrawal_escrow(numeric, text, numeric, numeric, text) from public, anon;
grant execute on function public.request_withdrawal_escrow(numeric, text, numeric, numeric, text) to authenticated;

-- 6. Verify/Upgrade admin_moderate_wallet_request:
--    - Locks request + profile FOR UPDATE, rejects already-finalized requests
--    - On withdrawal 'approved' with escrow_deducted = true: NEVER deducts a second time
--    - On withdrawal 'rejected' with escrow_deducted = true: refunds winning_balance ONCE
--      (guarded by both status='pending' lock and refund existence check)
--    - Legacy escrow_deducted = false withdrawals: deduct once on 'approved', no phantom refund on 'rejected'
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
  v_cur_total numeric(12,2);
  v_cur_deposit numeric(12,2);
  v_cur_winning numeric(12,2);
  v_new_total numeric(12,2);
  v_new_deposit numeric(12,2);
  v_new_winning numeric(12,2);
  v_clean_note text := nullif(trim(coalesce(p_admin_note, '')), '');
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
      admin_note = v_clean_note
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
          user_id, direction, type, bucket, amount, balance_after,
          title, subtitle, reason, description, status, request_id, created_by
        ) values (
          v_req.user_id, 'credit', 'deposit', 'deposit', v_req.amount, v_new_total,
          'UPI Deposit Approved',
          'Deposit Credit • APPROVED' || case when v_clean_note is not null then ' • ' || v_clean_note else '' end,
          coalesce(v_clean_note, 'UPI Deposit Approved'),
          coalesce(v_clean_note, 'UPI Deposit Approved'),
          'APPROVED',
          v_req.id,
          auth.uid()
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
          set status = 'PAID',
              subtitle = coalesce(v_clean_note, 'Paid • Winnings Escrow Settled')
          where request_id = v_req.id
            and lower(direction) = 'debit';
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
            user_id, direction, type, bucket, amount, balance_after,
            title, subtitle, reason, description, status, request_id, created_by
          ) values (
            v_req.user_id, 'debit', 'withdrawal', 'winnings', v_req.amount, v_new_total,
            'Withdrawal Approved',
            'Winnings Debit • PAID' || case when v_clean_note is not null then ' • ' || v_clean_note else '' end,
            coalesce(v_clean_note, 'Withdrawal Approved'),
            coalesce(v_clean_note, 'Withdrawal Approved'),
            'PAID',
            v_req.id,
            auth.uid()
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
            set status = 'REFUNDED'
            where request_id = v_req.id
              and lower(direction) = 'debit';

            insert into public.wallet_transactions (
              user_id, direction, type, bucket, amount, balance_after,
              title, subtitle, reason, description, status, request_id, created_by
            ) values (
              v_req.user_id,
              'credit',
              'refund',
              'winnings',
              v_req.amount,
              v_new_total,
              'Withdrawal Rejected Refund',
              'Winnings Refund • REFUNDED' || case when v_clean_note is not null then ' • ' || v_clean_note else '' end,
              coalesce(v_clean_note, 'Refund for rejected withdrawal request'),
              'Escrow amount refunded to Winnings balance',
              'REFUNDED',
              v_req.id,
              auth.uid()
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

revoke all on function public.admin_moderate_wallet_request(uuid, text, text) from public, anon;
grant execute on function public.admin_moderate_wallet_request(uuid, text, text) to authenticated;

-- 7. Immediately refresh PostgREST schema cache
notify pgrst, 'reload schema';
