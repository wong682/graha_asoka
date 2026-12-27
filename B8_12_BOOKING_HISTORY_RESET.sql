-- B8.12. Admin-only permanent cleanup by booking start date (inclusive WIB).
-- B8.11 must already be installed. No data is deleted by running this migration.
-- Real paid/played bookings, active slots, active sessions and open orders are protected.
-- Only classified test bookings can include paid test receipts in a deletion batch.
begin;
do $$ begin
 if to_regclass('public.admin_report_classifications') is null
 or to_regclass('public.admin_web_test_codes') is null
 or to_regclass('public.admin_receipt_adjustments') is null
 or to_regclass('public.guest_booking_access') is null
 or to_regprocedure('public.admin_b811_snapshot()') is null then
    raise exception 'B8.12 requires B8.11 and previous guest integration migrations';
 end if;
end $$;

-- Private helper. Exposed APIs verify the admin account; clients cannot execute this directly.
create or replace function public.admin_b812_booking_candidates(p_from date,p_to date,p_scope text)
returns table(id uuid, code text, date_wib date, status text, is_dummy boolean, order_count integer, paid_amount bigint, receipt_count integer, fingerprint text)
language sql stable set search_path='' set timezone='UTC' as $$
 select b.id,b.booking_code,(b.start_at at time zone 'Asia/Jakarta')::date,b.status,
   coalesce(c.is_dummy,false),
   (select count(*)::integer from public.orders o where o.booking_id=b.id),
   (select coalesce(sum(p.amount) filter(where p.status='PAID'),0)::bigint from public.payments p where p.booking_id=b.id or p.order_id in (select o.id from public.orders o where o.booking_id=b.id)),
   (select count(*)::integer from public.receipts r join public.payments p on p.id=r.payment_id where p.booking_id=b.id or p.order_id in (select o.id from public.orders o where o.booking_id=b.id)),
   md5(jsonb_build_object('booking',to_jsonb(b),'classification',to_jsonb(c),
       'orders',(select jsonb_agg(to_jsonb(o) order by o.id) from public.orders o where o.booking_id=b.id),
       'payments',(select jsonb_agg(to_jsonb(p) order by p.id) from public.payments p where p.booking_id=b.id or p.order_id in (select o.id from public.orders o where o.booking_id=b.id)),
       'receipts',(select jsonb_agg(to_jsonb(r) order by r.id) from public.receipts r join public.payments p on p.id=r.payment_id where p.booking_id=b.id or p.order_id in (select o.id from public.orders o where o.booking_id=b.id)),
       'adjustments',(select jsonb_agg(to_jsonb(a) order by a.id) from public.admin_receipt_adjustments a join public.receipts r on r.id=a.receipt_id join public.payments p on p.id=r.payment_id where p.booking_id=b.id or p.order_id in (select o.id from public.orders o where o.booking_id=b.id)),
       'sessions',(select jsonb_agg(to_jsonb(s) order by s.id) from public.playing_sessions s where s.booking_id=b.id)
   )::text)
 from public.bookings b
 left join public.admin_report_classifications c on c.root_type='BOOKING' and c.root_id=b.id
 where b.start_at >= (p_from::timestamp at time zone 'Asia/Jakarta')
   and b.start_at < ((p_to+1)::timestamp at time zone 'Asia/Jakarta')
   and b.end_at <= statement_timestamp()
   and b.status in ('REJECTED','CANCELLED','EXPIRED','NO_SHOW','COMPLETED')
   and not exists(select 1 from public.reservations z where z.booking_id=b.id and z.is_active)
   and not exists(select 1 from public.playing_sessions s where s.booking_id=b.id and s.actual_end_at is null)
   and not exists(select 1 from public.orders o where o.booking_id=b.id and o.status in ('WAITING','PROCESSING'))
   and not exists(select 1 from public.notification_outbox n where n.status='PROCESSING' and (n.entity_id=b.id or n.entity_id in(select o.id from public.orders o where o.booking_id=b.id)))
   and (
     (p_scope='DUMMY' and coalesce(c.is_dummy,false))
     or (p_scope='CLOSED_UNPAID' and not coalesce(c.is_dummy,false)
         and b.status in ('REJECTED','CANCELLED','EXPIRED','NO_SHOW')
         and not exists(select 1 from public.playing_sessions s where s.booking_id=b.id)
         and not exists(select 1 from public.orders o where o.booking_id=b.id)
         and not exists(select 1 from public.payments p where p.booking_id=b.id and (p.status <> 'UNPAID' or p.paid_at is not null or p.confirmed_by is not null))
         and not exists(select 1 from public.receipts r join public.payments p on p.id=r.payment_id where p.booking_id=b.id)
     )
   );
$$;
revoke all on function public.admin_b812_booking_candidates(date,date,text) from public,anon,authenticated,service_role;

create or replace function public.admin_b812_validate_reset(p_from date,p_to date,p_scope text)
returns void language plpgsql set search_path='' as $$
begin
 if auth.uid() is null or not coalesce(public.is_graha_admin(),false) then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if p_from is null or p_to is null or p_to<p_from or p_to-p_from>365 or p_to>(clock_timestamp() at time zone 'Asia/Jakarta')::date
 or p_scope is null or p_scope not in ('DUMMY','CLOSED_UNPAID') then
   raise exception 'INVALID_PERIOD: pilih rentang WIB maksimal 366 hari, tidak melebihi hari ini';
 end if;
end;$$;
revoke all on function public.admin_b812_validate_reset(date,date,text) from public,anon,authenticated,service_role;

create or replace function public.admin_b812_preview_booking_reset(p_from date,p_to date,p_scope text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare result jsonb;
begin
 perform public.admin_b812_validate_reset(p_from,p_to,p_scope);
 with candidates as materialized (select * from public.admin_b812_booking_candidates(p_from,p_to,p_scope)),
 batch as (select * from candidates order by date_wib,id limit 100)
 select jsonb_build_object('success',true,
  'total',(select count(*) from public.bookings b where b.start_at >= (p_from::timestamp at time zone 'Asia/Jakarta') and b.start_at < ((p_to+1)::timestamp at time zone 'Asia/Jakarta')),
  'eligible',(select count(*) from candidates),
  'rows',(select coalesce(jsonb_agg(to_jsonb(b) order by b.date_wib,b.id),'[]'::jsonb) from batch b)) into result;
 return result;
end;$$;
revoke all on function public.admin_b812_preview_booking_reset(date,date,text) from public,anon,authenticated,service_role;
grant execute on function public.admin_b812_preview_booking_reset(date,date,text) to authenticated;

create or replace function public.admin_b812_execute_booking_reset(p_from date,p_to date,p_scope text,p_rows jsonb,p_reason text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare ids uuid[]; orders_ids uuid[]; payment_ids uuid[]; receipt_ids uuid[]; session_ids uuid[]; actual jsonb; n integer; uid uuid:=auth.uid();
begin
 perform public.admin_b812_validate_reset(p_from,p_to,p_scope);
 if jsonb_typeof(p_rows) is distinct from 'array' or coalesce(length(btrim(p_reason)),0) not between 1 and 500 then raise exception 'INVALID_CONFIRMATION'; end if;
 if jsonb_array_length(p_rows) not between 1 and 100 then raise exception 'INVALID_BATCH'; end if;
 select array_agg(distinct (x->>'id')::uuid) into ids from jsonb_array_elements(p_rows) x;
 if cardinality(ids)<>jsonb_array_length(p_rows) or array_position(ids,null::uuid) is not null then raise exception 'INVALID_BATCH'; end if;
 -- Serialize deletion batches; lock parents and children before eligibility/snapshot recheck.
 -- FK parent locks block new referencing transactions while deleting. Conflicting transactions abort safely.
 perform pg_advisory_xact_lock(hashtextextended('graha-b812-reset',0));
 perform 1 from public.bookings b where b.id=any(ids) order by b.id for update;
 perform 1 from public.admin_report_classifications c where c.root_type='BOOKING' and c.root_id=any(ids) order by c.root_id for update;
 perform 1 from public.playing_sessions s where s.booking_id=any(ids) order by s.id for update;
 perform 1 from public.reservations r where r.booking_id=any(ids) order by r.id for update;
 perform 1 from public.orders o where o.booking_id=any(ids) order by o.id for update;
 select coalesce(array_agg(o.id),'{}'::uuid[]) into orders_ids from public.orders o where o.booking_id=any(ids);
 perform 1 from public.payments p where p.booking_id=any(ids) or p.order_id=any(orders_ids) order by p.id for update;
 select coalesce(array_agg(p.id),'{}'::uuid[]) into payment_ids from public.payments p where p.booking_id=any(ids) or p.order_id=any(orders_ids);
 perform 1 from public.receipts r where r.payment_id=any(payment_ids) order by r.id for update;
 select coalesce(array_agg(r.id),'{}'::uuid[]) into receipt_ids from public.receipts r where r.payment_id=any(payment_ids);
 select coalesce(array_agg(s.id),'{}'::uuid[]) into session_ids from public.playing_sessions s where s.booking_id=any(ids);
 perform 1 from public.order_items i where i.order_id=any(orders_ids) order by i.id for update;
 perform 1 from public.receipt_items i where i.receipt_id=any(receipt_ids) order by i.id for update;
 perform 1 from public.admin_receipt_adjustments a where a.receipt_id=any(receipt_ids) order by a.id for update;
 perform 1 from public.notification_outbox n where n.entity_id=any(ids) or n.entity_id=any(orders_ids) or n.entity_id=any(payment_ids) or n.entity_id=any(receipt_ids) or n.entity_id=any(session_ids) order by n.id for update;
 if exists(select 1 from public.notification_outbox n where n.status='PROCESSING' and (n.entity_id=any(ids) or n.entity_id=any(orders_ids) or n.entity_id=any(payment_ids) or n.entity_id=any(receipt_ids) or n.entity_id=any(session_ids))) then raise exception 'RESET_CONFLICT: antrean notifikasi masih diproses'; end if;
 select coalesce(jsonb_agg(to_jsonb(c) order by c.date_wib,c.id),'[]'::jsonb) into actual from public.admin_b812_booking_candidates(p_from,p_to,p_scope) c where c.id=any(ids);
 if actual is distinct from p_rows then raise exception 'RESET_CONFLICT: data berubah atau sudah dihapus; buat pratinjau baru'; end if;
 -- Defence in depth: even if the eligibility helper changes, real financial records cannot be deleted.
 if p_scope='CLOSED_UNPAID' and (cardinality(receipt_ids)>0 or cardinality(orders_ids)>0 or cardinality(session_ids)>0 or exists(select 1 from public.payments p where p.id=any(payment_ids) and p.status<>'UNPAID')) then raise exception 'FINANCIAL_HISTORY_PROTECTED'; end if;
 -- Preserve prior audit logs and shared customers/guest sessions; only selected booking descendants are removed.
 delete from public.customer_notifications where booking_id=any(ids) or order_id=any(orders_ids);
 delete from public.notification_outbox where entity_id=any(ids) or entity_id=any(orders_ids) or entity_id=any(payment_ids) or entity_id=any(receipt_ids) or entity_id=any(session_ids);
 delete from public.booking_access_tokens where booking_id=any(ids);
 delete from public.guest_booking_access where booking_id=any(ids);
 delete from public.admin_web_test_codes where booking_id=any(ids);
 delete from public.admin_receipt_adjustments where receipt_id=any(receipt_ids);
 delete from public.receipt_items where receipt_id=any(receipt_ids);
 delete from public.receipts where id=any(receipt_ids);
 delete from public.payments where id=any(payment_ids);
 delete from public.order_items where order_id=any(orders_ids);
 delete from public.orders where id=any(orders_ids);
 delete from public.playing_sessions where id=any(session_ids);
 delete from public.reservations where booking_id=any(ids);
 delete from public.admin_report_classifications where root_type='BOOKING' and root_id=any(ids);
 delete from public.bookings where id=any(ids);
 get diagnostics n=row_count;
 if n<>cardinality(ids) then raise exception 'RESET_CONFLICT: jumlah berubah'; end if;
 insert into public.audit_logs(actor_id,actor_type,action,entity_type,old_data,new_data,reason)
 values(uid,'ADMIN','BOOKING_HISTORY_RESET','BOOKING',jsonb_build_object('from_wib',p_from,'to_wib',p_to,'scope',p_scope,'booking_ids',to_jsonb(ids)),jsonb_build_object('deleted_bookings',n,'deleted_orders',cardinality(orders_ids),'deleted_receipts',cardinality(receipt_ids)),btrim(p_reason));
 return jsonb_build_object('success',true,'deleted',n);
end;$$;
revoke all on function public.admin_b812_execute_booking_reset(date,date,text,jsonb,text) from public,anon,authenticated,service_role;
grant execute on function public.admin_b812_execute_booking_reset(date,date,text,jsonb,text) to authenticated;

do $$ begin
 if has_function_privilege('anon','public.admin_b812_preview_booking_reset(date,date,text)','EXECUTE')
 or has_function_privilege('anon','public.admin_b812_execute_booking_reset(date,date,text,jsonb,text)','EXECUTE')
 or has_function_privilege('authenticated','public.admin_b812_booking_candidates(date,date,text)','EXECUTE') then raise exception 'RESET_PERMISSION_CHECK_FAILED'; end if;
end $$;
commit;
select 'B8.12' as migration,'READY - no history deleted' as result,
 has_function_privilege('authenticated','public.admin_b812_execute_booking_reset(date,date,text,jsonb,text)','EXECUTE') as admin_rpc_granted,
 not has_function_privilege('anon','public.admin_b812_execute_booking_reset(date,date,text,jsonb,text)','EXECUTE') as anon_blocked;
