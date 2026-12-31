-- =====================================================================
-- Survive Time: Mode Banners Storage, Table & Legacy Mode Migration
-- Package: com.aistudio.survivetime.kxpvzm
-- Run this in Supabase SQL Editor (after supabase/admin_rls_and_rpcs.sql).
-- Strict hybrid split:
--   * Supabase: matches, auth, wallet, banners storage & mode_banners table.
--   * Firestore: app_config/* and admin_gate/config (6203098554 admin guard).
-- =====================================================================

-- 1. Mode banners metadata table (cache-busted public/signed URLs)
create table if not exists public.mode_banners (
  mode_key text primary key,
  banner_url text not null,
  updated_at timestamptz not null default now()
);

alter table public.mode_banners enable row level security;

drop policy if exists "mode_banners_public_read" on public.mode_banners;
create policy "mode_banners_public_read"
  on public.mode_banners
  for select
  using (true);

drop policy if exists "mode_banners_admin_write" on public.mode_banners;
create policy "mode_banners_admin_write"
  on public.mode_banners
  for all
  to authenticated
  using (public.is_authorized_admin())
  with check (public.is_authorized_admin());

-- 2. Public Storage bucket `banners` for custom mode banner uploads
insert into storage.buckets (id, name, public)
values ('banners', 'banners', true)
on conflict (id) do update set public = true;

drop policy if exists "banners_public_read" on storage.objects;
create policy "banners_public_read"
  on storage.objects
  for select
  using (bucket_id = 'banners');

drop policy if exists "banners_admin_insert" on storage.objects;
create policy "banners_admin_insert"
  on storage.objects
  for insert
  to authenticated
  with check (bucket_id = 'banners' and public.is_authorized_admin());

drop policy if exists "banners_admin_update" on storage.objects;
create policy "banners_admin_update"
  on storage.objects
  for update
  to authenticated
  using (bucket_id = 'banners' and public.is_authorized_admin())
  with check (bucket_id = 'banners' and public.is_authorized_admin());

drop policy if exists "banners_admin_delete" on storage.objects;
create policy "banners_admin_delete"
  on storage.objects
  for delete
  to authenticated
  using (bucket_id = 'banners' and public.is_authorized_admin());

-- 3. Idempotent migration of legacy tournament `mode` labels to the exact 8-mode set
--    (App also maps all legacy strings safely client-side so historical matches never crash.)
update public.tournaments
set mode = 'Survival'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) = 'survival';

update public.tournaments
set mode = 'Per Kill'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in ('per kill', 'perkill');

update public.tournaments
set mode = 'Lone Wolf'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in ('lone wolf', 'lonewolf', 'lone wolf 1v1', 'lone wolf 1 v 1');

update public.tournaments
set mode = 'Lone Wolf 2v2'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in ('lone wolf 2v2', 'lone wolf 2 v 2', 'lonewolf 2v2');

update public.tournaments
set mode = 'Lone Wolf Head 1v1'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in ('lone wolf head', 'lonewolf head', 'lonewolfhead', 'lone wolf head 1v1', 'lone wolf head 1 v 1');

update public.tournaments
set mode = 'Lone Wolf Head 2v2'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in ('lone wolf head 2v2', 'lone wolf head 2 v 2', 'lonewolf head 2v2');

update public.tournaments
set mode = 'Clash Squad 1v1/2v2'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in (
  'clash squad', 'clashsquad', 'clash squad 1v1', 'clash squad 2v2',
  'clash squad 1v1/2v2', 'clash squad 1v1 2v2', 'clash squad 1 v 1', 'clash squad 2 v 2'
);

update public.tournaments
set mode = 'Clash Squad Head 1v1/2v2'
where lower(trim(regexp_replace(replace(replace(mode, '_', ' '), '-', ' '), '\s+', ' ', 'g'))) in (
  'clash squad head', 'clashsquad head', 'clashsquadhead', 'clash squad head 1v1',
  'clash squad head 2v2', 'clash squad head 1v1/2v2', 'clash squad head 1v1 2v2',
  'clash squad head 1 v 1', 'clash squad head 2 v 2'
);
