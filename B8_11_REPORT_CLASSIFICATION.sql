-- B8.11: report classification only. No booking/payment deletion, no global public testing switch.
-- Run as postgres in SQL Editor after B8.9 and B8.10. Transactional, repeatable.
begin;
do $$ begin
 if to_regprocedure('public.admin_v323_snapshot()') is null
 or to_regprocedure('public.admin_v323_mutate(text,jsonb)') is null
 or to_regprocedure('public.create_graha_booking(text,text,text,timestamp with time zone,timestamp with time zone,bigint,text)') is null
 or to_regprocedure('public.create_guest_booking(text,text,text,timestamptz,timestamptz,bigint,text)') is null
 or to_regclass('public.admin_receipt_adjustments') is null then raise exception 'B8.11 requires B8.9 and B8.10'; end if;
end $$;

-- A classification belongs to the ROOT transaction, never to a customer/phone.
-- An order, payment, automatic receipt and correction inherit the booking's flag at read time.
create table if not exists public.admin_report_classifications (
 root_type text not null check (root_type in ('BOOKING','RECEIPT','EXPENSE','BLOCK')),
 root_id uuid not null,
 is_dummy boolean not null,
 updated_by uuid not null references auth.users(id),
 updated_at timestamptz not null default clock_timestamp(),
 primary key (root_type,root_id)
);
alter table public.admin_report_classifications enable row level security;
revoke all on public.admin_report_classifications from public,anon,authenticated;
grant select on public.admin_report_classifications to authenticated;
grant select,insert,update on public.admin_report_classifications to service_role;
drop policy if exists b811_admin_read on public.admin_report_classifications;
create policy b811_admin_read on public.admin_report_classifications for select to authenticated using (public.is_graha_admin());

create or replace function public.admin_b811_set_classification(p_type text,p_id uuid,p_expected boolean,p_dummy boolean,p_reason text)
returns void language plpgsql security definer set search_path='' as $$
declare old_flag boolean; uid uuid:=auth.uid();
begin
 if uid is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if p_id is null or p_expected is null or p_dummy is null or coalesce(length(btrim(p_reason)),0) not between 1 and 500 then raise exception 'INVALID_CLASSIFICATION'; end if;
 -- Lock the root record and a stable key; concurrent relabel requests detect stale state.
 case p_type
 when 'BOOKING' then perform 1 from public.bookings where id=p_id for update;
 when 'RECEIPT' then perform 1 from public.receipts where id=p_id and source='MANUAL' and not is_deleted for update;
 when 'EXPENSE' then perform 1 from public.expenses where id=p_id and not is_deleted for update;
 when 'BLOCK' then perform 1 from public.court_blocks where id=p_id and is_active for update;
 else raise exception 'INVALID_ROOT_TYPE';
 end case;
 if not found then raise exception 'REPORT_ROOT_NOT_FOUND'; end if;
 perform pg_advisory_xact_lock(hashtextextended('b811:'||p_type||':'||p_id::text,0));
 select is_dummy into old_flag from public.admin_report_classifications where root_type=p_type and root_id=p_id;
 old_flag:=coalesce(old_flag,false);
 if old_flag is distinct from p_expected then raise exception 'CLASSIFICATION_CONFLICT: Muat ulang data sebelum mengubah klasifikasi'; end if;
 if old_flag=p_dummy then return; end if;
 insert into public.admin_report_classifications(root_type,root_id,is_dummy,updated_by)
 values(p_type,p_id,p_dummy,uid)
 on conflict(root_type,root_id) do update set is_dummy=excluded.is_dummy,updated_by=excluded.updated_by,updated_at=clock_timestamp();
 insert into public.audit_logs(actor_id,actor_type,action,entity_type,entity_id,old_data,new_data,reason)
 values(uid,'ADMIN','REPORT_CLASSIFY',p_type,p_id,jsonb_build_object('is_dummy',old_flag),jsonb_build_object('is_dummy',p_dummy),btrim(p_reason));
end;$$;
revoke all on function public.admin_b811_set_classification(text,uuid,boolean,boolean,text) from public,anon,authenticated;

create or replace function public.admin_b811_classify(p_rows jsonb,p_dummy boolean,p_reason text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare x jsonb; n integer:=0;
begin
 if auth.uid() is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if jsonb_typeof(p_rows) is distinct from 'array' or p_dummy is null then raise exception 'INVALID_CLASSIFICATION'; end if;
 if jsonb_array_length(p_rows) not between 1 and 100 or coalesce(length(btrim(p_reason)),0) not between 1 and 500 then raise exception 'INVALID_CLASSIFICATION'; end if;
 for x in select value from jsonb_array_elements(p_rows) order by value->>'type',value->>'id' loop
   perform public.admin_b811_set_classification(x->>'type',(x->>'id')::uuid,(x->>'expected_dummy')::boolean,p_dummy,p_reason);
   n:=n+1;
 end loop;
 return jsonb_build_object('success',true,'count',n);
end;$$;
revoke all on function public.admin_b811_classify(jsonb,boolean,text) from public,anon,authenticated;
grant execute on function public.admin_b811_classify(jsonb,boolean,text) to authenticated;

-- Keep the original consistent snapshot and include classification in the same MVCC snapshot.
create or replace function public.admin_b811_snapshot()
returns jsonb language plpgsql stable security definer set search_path='' as $$
begin
 if auth.uid() is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 return public.admin_v323_snapshot() || jsonb_build_object('report_classifications',
 (select coalesce(jsonb_agg(jsonb_build_object('type',root_type,'id',root_id,'is_dummy',is_dummy)),'[]'::jsonb) from public.admin_report_classifications));
end;$$;
revoke all on function public.admin_b811_snapshot() from public,anon,authenticated;
grant execute on function public.admin_b811_snapshot() to authenticated;

-- Explicit per-device testing mode: each NEW admin-created record is tagged in the SAME transaction.
-- Editing existing records never changes their class. Do not relabel real bookings on payment/order actions.
create or replace function public.admin_b811_mutate(p_action text,p_data jsonb,p_dummy boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare r jsonb; t text; idv uuid;
begin
 if auth.uid() is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if p_dummy is null then raise exception 'INVALID_TEST_MODE'; end if;
 r:=public.admin_v323_mutate(p_action,p_data);
 if not coalesce((r->>'success')::boolean,false) then raise exception 'MUTATION_FAILED'; end if;
 if p_dummy and (p_data->>'id') is null then
  t:=case p_action when 'RECEIPT_SAVE' then 'RECEIPT' when 'EXPENSE_SAVE' then 'EXPENSE' when 'BLOCK_ADD' then 'BLOCK' else null end;
  if t is not null then
   idv:=(r->>'id')::uuid;
   perform public.admin_b811_set_classification(t,idv,false,true,'Mode pengujian saat membuat data');
  end if;
 end if;
 return r;
end;$$;
revoke all on function public.admin_b811_mutate(text,jsonb,boolean) from public,anon,authenticated;
grant execute on function public.admin_b811_mutate(text,jsonb,boolean) to authenticated;

create or replace function public.admin_b811_walk_in(p_name text,p_whatsapp text,p_court_id text,p_start_at timestamptz,p_end_at timestamptz,p_expected_total bigint,p_dummy boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare r jsonb;
begin
 if auth.uid() is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if p_dummy is null then raise exception 'INVALID_TEST_MODE'; end if;
 r:=public.create_graha_booking(p_name,p_whatsapp,p_court_id,p_start_at,p_end_at,p_expected_total,'WALK_IN');
 if not coalesce((r->>'success')::boolean,false) then raise exception 'BOOKING_FAILED'; end if;
 if p_dummy then perform public.admin_b811_set_classification('BOOKING',(r->'booking'->>'id')::uuid,false,true,'Mode pengujian saat membuat walk-in'); end if;
 return r;
end;$$;
revoke all on function public.admin_b811_walk_in(text,text,text,timestamptz,timestamptz,bigint,boolean) from public,anon,authenticated;
grant execute on function public.admin_b811_walk_in(text,text,text,timestamptz,timestamptz,bigint,boolean) to authenticated;

-- One-time capability for a WEB test booking. Only admin can issue, only the guest BFF can redeem.
-- Raw code is returned once, never stored or placed in a URL. No global public testing setting.
create table if not exists public.admin_web_test_codes (
 code_hash text primary key check(code_hash ~ '^[a-f0-9]{64}$'),
 issued_by uuid not null references auth.users(id),
 expires_at timestamptz not null,
 used_at timestamptz,
 booking_id uuid references public.bookings(id),
 created_at timestamptz not null default clock_timestamp()
);
alter table public.admin_web_test_codes enable row level security;
revoke all on public.admin_web_test_codes from public,anon,authenticated;
grant select,insert,update,delete on public.admin_web_test_codes to service_role;
create or replace function public.admin_b811_issue_web_code()
returns jsonb language plpgsql security definer set search_path='' as $$
declare c text:=replace(gen_random_uuid()::text,'-',''); uid uuid:=auth.uid(); expires timestamptz:=clock_timestamp()+interval '15 minutes';
begin
 if uid is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 -- Invalidate older unused codes for this account, under a lock.
 perform pg_advisory_xact_lock(hashtextextended('b811-web-code:'||uid::text,0));
 update public.admin_web_test_codes set expires_at=clock_timestamp() where issued_by=uid and used_at is null and expires_at>clock_timestamp();
 insert into public.admin_web_test_codes(code_hash,issued_by,expires_at) values(encode(sha256(convert_to(c,'UTF8')),'hex'),uid,expires);
 return jsonb_build_object('success',true,'code',c,'expires_at',expires);
end;$$;
revoke all on function public.admin_b811_issue_web_code() from public,anon,authenticated;
grant execute on function public.admin_b811_issue_web_code() to authenticated;

create or replace function public.create_guest_booking_b811_test(p_name text,p_whatsapp text,p_court_id text,p_start_at timestamptz,p_end_at timestamptz,p_expected_total bigint,p_token_hash text,p_test_code text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c public.admin_web_test_codes%rowtype; r jsonb; bid uuid;
begin
 if coalesce(auth.role(),'') <> 'service_role' then raise exception 'SERVER_REQUIRED' using errcode='42501'; end if;
 if p_test_code is null or p_test_code !~ '^[a-f0-9]{32}$' then raise exception 'INVALID_TEST_CODE'; end if;
 select * into c from public.admin_web_test_codes where code_hash=encode(sha256(convert_to(p_test_code,'UTF8')),'hex') for update;
 if not found or c.used_at is not null or c.expires_at<=clock_timestamp() then raise exception 'INVALID_TEST_CODE'; end if;
 if not exists(select 1 from public.admin_profiles where auth_user_id=c.issued_by and is_active) then raise exception 'INVALID_TEST_CODE'; end if;
 r:=public.create_guest_booking(p_name,p_whatsapp,p_court_id,p_start_at,p_end_at,p_expected_total,p_token_hash);
 bid:=(r->'booking'->>'id')::uuid;
 if bid is null then raise exception 'BOOKING_FAILED'; end if;
 insert into public.admin_report_classifications(root_type,root_id,is_dummy,updated_by) values('BOOKING',bid,true,c.issued_by);
 update public.admin_web_test_codes set used_at=clock_timestamp(),booking_id=bid where code_hash=c.code_hash;
 insert into public.audit_logs(actor_id,actor_type,action,entity_type,entity_id,old_data,new_data,reason)
 values(c.issued_by,'ADMIN','REPORT_CLASSIFY','BOOKING',bid,jsonb_build_object('is_dummy',false),jsonb_build_object('is_dummy',true),'Booking web menggunakan kode uji sekali pakai');
 return r;
end;$$;
revoke all on function public.create_guest_booking_b811_test(text,text,text,timestamptz,timestamptz,bigint,text,text) from public,anon,authenticated;
grant execute on function public.create_guest_booking_b811_test(text,text,text,timestamptz,timestamptz,bigint,text,text) to service_role;

-- Keep the existing financial view's columns and security_invoker semantics; exclude dummy roots.
create or replace view public.financial_transactions with (security_invoker=true) as
 select p.id as transaction_id, case when p.booking_id is not null then 'BOOKING'::text else 'ORDER'::text end as source,
 (p.paid_at at time zone 'Asia/Jakarta')::date as transaction_date,p.amount as income,0::bigint as expense
 from public.payments p left join public.orders o on o.id=p.order_id
 where p.status='PAID' and not exists(select 1 from public.admin_report_classifications t where t.root_type='BOOKING' and t.root_id=coalesce(p.booking_id,o.booking_id) and t.is_dummy)
 union all select r.id,'MANUAL'::text,(r.transaction_at at time zone 'Asia/Jakarta')::date,r.total_amount,0::bigint from public.receipts r where r.source='MANUAL' and not r.is_deleted
 and not exists(select 1 from public.admin_report_classifications t where t.root_type='RECEIPT' and t.root_id=r.id and t.is_dummy)
 union all select e.id,'EXPENSE'::text,e.expense_date,0::bigint,e.amount from public.expenses e where not e.is_deleted
 and not exists(select 1 from public.admin_report_classifications t where t.root_type='EXPENSE' and t.root_id=e.id and t.is_dummy)
 union all select a.id,'CORRECTION'::text,(a.created_at at time zone 'Asia/Jakarta')::date,a.delta,0::bigint
 from public.admin_receipt_adjustments a join public.receipts r on r.id=a.receipt_id left join public.payments p on p.id=r.payment_id left join public.orders o on o.id=p.order_id
 where not r.is_deleted and not exists(select 1 from public.admin_report_classifications t where t.is_dummy and ((t.root_type='RECEIPT' and t.root_id=r.id) or (t.root_type='BOOKING' and t.root_id=coalesce(p.booking_id,o.booking_id))));

-- Fail before commit if a new admin function is publicly executable.
do $$ begin
 if has_function_privilege('anon','public.admin_b811_snapshot()','EXECUTE')
 or has_function_privilege('anon','public.admin_b811_classify(jsonb,boolean,text)','EXECUTE')
 or has_function_privilege('anon','public.admin_b811_mutate(text,jsonb,boolean)','EXECUTE')
 or has_function_privilege('anon','public.admin_b811_walk_in(text,text,text,timestamptz,timestamptz,bigint,boolean)','EXECUTE')
 or has_function_privilege('anon','public.admin_b811_issue_web_code()','EXECUTE')
 or has_function_privilege('anon','public.create_guest_booking_b811_test(text,text,text,timestamptz,timestamptz,bigint,text,text)','EXECUTE')
 or has_function_privilege('authenticated','public.create_guest_booking_b811_test(text,text,text,timestamptz,timestamptz,bigint,text,text)','EXECUTE')
 or has_function_privilege('authenticated','public.admin_b811_set_classification(text,uuid,boolean,boolean,text)','EXECUTE')
 then raise exception 'B8.11 unexpected RPC privileges'; end if;
end $$;
commit;
select 'B8.11' as migration,'READY' as result,
 (select count(*) from public.admin_report_classifications where is_dummy) as classified_dummy_roots;
