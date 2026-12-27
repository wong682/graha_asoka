-- Graha Admin B8.9: additive migration. Existing guest/booking/payment RPCs are unchanged.
-- Review/run in SQL Editor as postgres; no demo data or destructive reset.
begin;
-- Fail before modifying anything if this is not the expected live schema.
do $$ begin
 if to_regprocedure('public.admin_live_order_transition(uuid,text)') is null
 or to_regprocedure('public.admin_confirm_onsite_payment(text,uuid,bigint)') is null
 or to_regprocedure('public.create_graha_booking(text,text,text,timestamp with time zone,timestamp with time zone,bigint,text)') is null
 or to_regprocedure('public.admin_start_session(uuid)') is null
 or to_regprocedure('public.admin_end_session(uuid)') is null
 or to_regprocedure('public.admin_decide_booking(uuid,boolean,text)') is null
 or to_regprocedure('public.create_guest_booking(text,text,text,timestamp with time zone,timestamp with time zone,bigint,text)') is null
 or to_regprocedure('public.create_guest_order(uuid,text,jsonb)') is null then
   raise exception 'B8_9_PRECHECK_FAILED: existing B7/B8 RPC missing';
 end if;
end $$;

alter table public.receipts add column if not exists manual_kind text;
create table if not exists public.admin_receipt_adjustments (
 id uuid primary key default gen_random_uuid(), receipt_id uuid not null references public.receipts(id),
 previous_amount bigint not null check(previous_amount >= 0), corrected_amount bigint not null check(corrected_amount >= 0),
 delta bigint generated always as (corrected_amount - previous_amount) stored,
 reason text not null check(length(btrim(reason)) > 0), created_by uuid not null references auth.users(id),
 created_at timestamptz not null default clock_timestamp()
);
alter table public.admin_receipt_adjustments enable row level security;
revoke all on public.admin_receipt_adjustments from public,anon,authenticated;
grant select,insert on public.admin_receipt_adjustments to service_role;
grant select on public.admin_receipt_adjustments to authenticated;
drop policy if exists graha_v323_adjustment_read on public.admin_receipt_adjustments;
create policy graha_v323_adjustment_read on public.admin_receipt_adjustments for select to authenticated using (public.is_graha_admin());

-- Preserve all existing financial view rows and append signed corrections.
create or replace view public.financial_transactions with (security_invoker=true) as
 select p.id as transaction_id, case when p.booking_id is not null then 'BOOKING'::text else 'ORDER'::text end as source,
 (p.paid_at at time zone 'Asia/Jakarta')::date as transaction_date,p.amount as income,0::bigint as expense
 from public.payments p where p.status='PAID'
 union all select r.id,'MANUAL'::text,(r.transaction_at at time zone 'Asia/Jakarta')::date,r.total_amount,0::bigint
 from public.receipts r where r.source='MANUAL' and not r.is_deleted
 union all select e.id,'EXPENSE'::text,e.expense_date,0::bigint,e.amount from public.expenses e where not e.is_deleted
 union all select a.id,'CORRECTION'::text,(a.created_at at time zone 'Asia/Jakarta')::date,a.delta,0::bigint from public.admin_receipt_adjustments a;

-- Private media remains private; only the published hero has a public bucket.
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
 values('graha-hero-images','graha-hero-images',true,5242880,array['image/jpeg']) on conflict(id) do nothing;
drop policy if exists graha_v323_admin_read on storage.objects;
create policy graha_v323_admin_read on storage.objects for select to authenticated
 using (public.is_graha_admin() and bucket_id in ('product-images','event-images','racket-service-images','admin-avatars','expense-proofs','graha-hero-images'));
drop policy if exists graha_v323_admin_insert on storage.objects;
create policy graha_v323_admin_insert on storage.objects for insert to authenticated
 with check (public.is_graha_admin() and bucket_id in ('product-images','event-images','racket-service-images','admin-avatars','expense-proofs','graha-hero-images')
 and name ~ ('^admin/' || auth.uid()::text || '/[0-9a-f-]{36}[.]jpg$'));

-- Shared helper checks actual uploaded storage object, never accepts arbitrary asset URLs.
create or replace function public.admin_v323_asset(p_bucket text,p_path text)
returns uuid language plpgsql security definer set search_path='' as $$
declare a uuid; sz bigint;
begin
 if not coalesce(public.is_graha_admin(),false) or auth.uid() is null then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if p_bucket not in ('product-images','event-images','racket-service-images','admin-avatars','expense-proofs','graha-hero-images')
 or p_path is null or p_path !~ ('^admin/' || auth.uid()::text || '/[0-9a-f-]{36}[.]jpg$') then raise exception 'INVALID_MEDIA'; end if;
 select (metadata->>'size')::bigint into sz from storage.objects where bucket_id=p_bucket and name=p_path and metadata->>'mimetype'='image/jpeg';
 if not found or sz is null or sz not between 1 and 5242880 then raise exception 'INVALID_MEDIA'; end if;
 insert into public.media_assets(bucket_id,storage_path,mime_type,size_bytes,created_by)
 values(p_bucket,p_path,'image/jpeg',sz,auth.uid()) on conflict(bucket_id,storage_path) do nothing;
 select id into strict a from public.media_assets where bucket_id=p_bucket and storage_path=p_path;
 return a;
end;$$;
revoke all on function public.admin_v323_asset(text,text) from public,anon,authenticated;

-- One consistent read snapshot for the ORIGINAL dashboard and screens; no guest token, credentials or device tokens exposed.
create or replace function public.admin_v323_snapshot()
returns jsonb language plpgsql stable security definer set search_path='' as $$
begin
 if not coalesce(public.is_graha_admin(),false) or auth.uid() is null then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 return jsonb_build_object(
 'settings',(select to_jsonb(s) from public.website_settings s where s.id=1),
 'profile',(select to_jsonb(p) from public.admin_profiles p where p.auth_user_id=auth.uid()),
 'bookings',(select coalesce(jsonb_agg(to_jsonb(b) || jsonb_build_object('customer_name',c.name,'whatsapp',c.whatsapp_number,'actual_start_at',s.actual_start_at,'actual_end_at',s.actual_end_at,'payment_id',p.id,'payment_status',p.status,'payment_amount',p.amount) order by b.start_at desc),'[]'::jsonb) from public.bookings b join public.customers c on c.id=b.customer_id left join public.playing_sessions s on s.booking_id=b.id left join public.payments p on p.booking_id=b.id),
 'blocks',(select coalesce(jsonb_agg(to_jsonb(b) || jsonb_build_object('start_at',r.start_at,'end_at',r.end_at)),'[]'::jsonb) from public.court_blocks b join public.reservations r on r.block_id=b.id where b.is_active and r.is_active),
 'products',(select coalesce(jsonb_agg(to_jsonb(p) || jsonb_build_object('image_path',(select i.storage_path from public.product_images i where i.product_id=p.id order by i.is_primary desc,i.sort_order,i.id limit 1)) order by p.sort_order,p.name),'[]'::jsonb) from public.products p where not p.is_deleted),
 'orders',(select coalesce(jsonb_agg(to_jsonb(o) || jsonb_build_object('booking_code',b.booking_code,'court_id',b.court_id,'customer_name',c.name,'payment_id',p.id,'payment_status',p.status) order by o.created_at desc),'[]'::jsonb) from public.orders o join public.bookings b on b.id=o.booking_id join public.customers c on c.id=b.customer_id left join public.payments p on p.order_id=o.id),
 'items',(select coalesce(jsonb_agg(to_jsonb(i)),'[]'::jsonb) from public.order_items i),
 'receipts',(select coalesce(jsonb_agg(to_jsonb(r) || jsonb_build_object('source_id',coalesce(p.booking_id,p.order_id),'title',(select i.item_name from public.receipt_items i where i.receipt_id=r.id order by i.created_at,i.id limit 1)) order by r.transaction_at desc),'[]'::jsonb) from public.receipts r left join public.payments p on p.id=r.payment_id where not r.is_deleted),
 'adjustments',(select coalesce(jsonb_agg(to_jsonb(a) order by a.created_at desc),'[]'::jsonb) from public.admin_receipt_adjustments a),
 'expenses',(select coalesce(jsonb_agg(to_jsonb(e) order by e.expense_date desc),'[]'::jsonb) from public.expenses e where not e.is_deleted),
 'events',(select coalesce(jsonb_agg(to_jsonb(e) || jsonb_build_object('bucket',a.bucket_id,'image_path',a.storage_path) order by e.sort_order,e.start_date),'[]'::jsonb) from public.events e left join public.media_assets a on a.id=e.image_asset_id where not e.is_deleted or e.end_date < (now() at time zone 'Asia/Jakarta')::date),
 'services',(select coalesce(jsonb_agg(to_jsonb(s) || jsonb_build_object('bucket',a.bucket_id,'image_path',a.storage_path) order by s.sort_order,s.title),'[]'::jsonb) from public.racket_services s left join public.media_assets a on a.id=s.image_asset_id where not s.is_deleted),
 'audit',(select coalesce(jsonb_agg(to_jsonb(a)),'[]'::jsonb) from (select id,actor_type,action,entity_id,reason,created_at from public.audit_logs order by created_at desc limit 200) a)
 );
end;$$;
revoke all on function public.admin_v323_snapshot() from public,anon,authenticated;
grant execute on function public.admin_v323_snapshot() to authenticated;

-- Explicit allow-list, all business writes in one DB transaction. Existing payment/session/decision RPCs remain authoritative.
create or replace function public.admin_v323_mutate(p_action text,p_data jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
 uid uuid:=auth.uid(); idv uuid; result_id uuid; asset uuid; path text; reason text;
 oldj jsonb; newj jsonb; entity text; affected integer:=0; n integer;
 b public.bookings%rowtype; o public.orders%rowtype; p public.products%rowtype; r public.receipts%rowtype;
 s public.website_settings%rowtype; oldphone text; t0 timestamptz; t1 timestamptz; court text;
 d0 date; d1 date; local0 timestamp; local1 timestamp; amt bigint; previous_amt bigint; avail boolean; target text;
 row_order record; expected timestamptz;
begin
 if not coalesce(public.is_graha_admin(),false) or uid is null then raise exception 'ADMIN_REQUIRED' using errcode='42501'; end if;
 if jsonb_typeof(p_data) is distinct from 'object' then raise exception 'INVALID_INPUT'; end if;
 idv:=nullif(p_data->>'id','')::uuid; reason:=nullif(btrim(p_data->>'reason'),''); path:=nullif(p_data->>'image_path','');
 expected:=nullif(p_data->>'expected_updated_at','')::timestamptz;
 if p_action in ('BOOKING_CANCEL','BOOKING_NO_SHOW','BOOKING_RESCHEDULE') then
   -- Same customer advisory lock as create_graha_booking, then row lock; reservation trigger and exclusion constraint remain in force.
   select c.whatsapp_number into oldphone from public.bookings x join public.customers c on c.id=x.customer_id where x.id=idv;
   if not found then raise exception 'BOOKING_NOT_FOUND'; end if;
   perform pg_advisory_xact_lock(hashtextextended(oldphone,0));
   perform public.expire_pending_bookings();
   select * into strict b from public.bookings where id=idv for update;
   oldj:=to_jsonb(b); entity:='BOOKING'; result_id:=idv;
   if p_action='BOOKING_CANCEL' then
     if reason is null or b.status not in ('PENDING','APPROVED') or exists(select 1 from public.playing_sessions where booking_id=idv) then raise exception 'INVALID_TRANSITION'; end if;
     update public.bookings set status='CANCELLED',cancellation_reason=reason,updated_at=now() where id=idv returning to_jsonb(bookings) into newj;
   elsif p_action='BOOKING_NO_SHOW' then
     if b.status<>'APPROVED' or clock_timestamp()<b.start_at+interval '20 minutes' or exists(select 1 from public.playing_sessions where booking_id=idv) then raise exception 'NO_SHOW_NOT_ALLOWED'; end if;
     update public.bookings set status='NO_SHOW',updated_at=now() where id=idv returning to_jsonb(bookings) into newj;
   else
     if b.status<>'APPROVED' or b.start_at<=clock_timestamp() or exists(select 1 from public.playing_sessions where booking_id=idv) then raise exception 'INVALID_TRANSITION'; end if;
     t0:=(p_data->>'start_at')::timestamptz; t1:=t0+(b.end_at-b.start_at); court:=p_data->>'court_id';
     local0:=t0 at time zone 'Asia/Jakarta'; local1:=t1 at time zone 'Asia/Jakarta';
     select * into strict s from public.website_settings where id=1 for share;
     if t0 is null or t0<=clock_timestamp() or local0::date>(now() at time zone 'Asia/Jakarta')::date+20 or date_trunc('hour',local0)<>local0 or local0<local0::date::timestamp+make_interval(hours=>s.open_hour) or local1>local0::date::timestamp+make_interval(hours=>s.close_hour) then raise exception 'INVALID_BOOKING_TIME'; end if;
     perform 1 from public.courts where id=court and is_active for share; if not found then raise exception 'COURT_UNAVAILABLE'; end if;
     if exists(select 1 from (select t0 point union select x.start_at from public.bookings x where x.id<>idv and x.customer_id=b.customer_id and x.status in ('PENDING','APPROVED','PLAYING') and x.start_at>t0 and x.start_at<t1) q where (select count(*) from public.bookings x where x.id<>idv and x.customer_id=b.customer_id and x.status in ('PENDING','APPROVED','PLAYING') and x.start_at<=q.point and x.end_at>q.point)>=3) then raise exception 'CUSTOMER_LIMIT'; end if;
     update public.bookings set court_id=court,start_at=t0,end_at=t1,updated_at=now() where id=idv returning to_jsonb(bookings) into newj;
   end if;
 elsif p_action='BLOCK_ADD' then
   d0:=(p_data->>'start_date')::date; d1:=(p_data->>'end_date')::date; court:=p_data->>'court_id';
   if d0 is null or d1 is null or d0<(now() at time zone 'Asia/Jakarta')::date or d1<d0 or reason is null then raise exception 'INVALID_BLOCK'; end if;
   perform 1 from public.courts where id=court and is_active for share; if not found then raise exception 'COURT_UNAVAILABLE'; end if;
   perform public.expire_pending_bookings();
   insert into public.court_blocks(court_id,start_date,end_date,reason,created_by) values(court,d0,d1,reason,uid) returning id,to_jsonb(court_blocks) into result_id,newj; entity:='BLOCK';
 elsif p_action='BLOCK_REMOVE' then
   select to_jsonb(x) into oldj from public.court_blocks x where x.id=idv and x.is_active for update; if not found then raise exception 'BLOCK_NOT_FOUND'; end if;
   update public.court_blocks set is_active=false where id=idv returning to_jsonb(court_blocks) into newj; result_id:=idv; entity:='BLOCK';
 elsif p_action in ('ORDER_CANCEL','ORDER_ITEM_CANCEL') then
   select * into strict o from public.orders where id=idv for update;
   if o.status not in ('WAITING','PROCESSING') or reason is null then raise exception 'INVALID_TRANSITION'; end if;
   oldj:=to_jsonb(o); result_id:=idv; entity:='ORDER';
   if p_action='ORDER_CANCEL' then
     update public.order_items set is_cancelled=true,cancellation_reason=reason where order_id=idv and not is_cancelled;
   else
     update public.order_items set is_cancelled=true,cancellation_reason=reason where order_id=idv and id=(p_data->>'item_id')::uuid and not is_cancelled;
     if not found then raise exception 'ITEM_NOT_FOUND'; end if;
   end if;
   get diagnostics affected=row_count;
   if not exists(select 1 from public.order_items where order_id=idv and not is_cancelled) then
     update public.orders set status='CANCELLED',cancellation_reason=reason,cancelled_at=now(),updated_at=now() where id=idv;
   end if;
   select to_jsonb(x) into newj from public.orders x where x.id=idv;
   insert into public.customer_notifications(customer_id,booking_id,order_id,event_type,title,message) select bk.customer_id,bk.id,idv,p_action,'Perubahan pesanan',reason from public.bookings bk where bk.id=o.booking_id;
 elsif p_action in ('PRODUCT_SAVE','PRODUCT_AVAILABILITY','PRODUCT_DELETE') then
   entity:='PRODUCT';
   if p_action<>'PRODUCT_SAVE' or idv is not null then
     select * into strict p from public.products where id=idv and not is_deleted for update;
     if expected is null or p.updated_at<>expected then raise exception 'VERSION_CONFLICT'; end if;
     oldj:=to_jsonb(p);
   end if;
   if p_action='PRODUCT_SAVE' then
     amt:=(p_data->>'price')::bigint; avail:=(p_data->>'is_available')::boolean;
     if amt is null or amt<=0 or avail is null or nullif(btrim(p_data->>'name'),'') is null or length(btrim(p_data->>'name'))>120 or p_data->>'category' not in ('FOOD','DRINK','EQUIPMENT') then raise exception 'INVALID_PRODUCT'; end if;
     if idv is null then
       insert into public.products(name,description,category,price,is_available) values(btrim(p_data->>'name'),coalesce(p_data->>'description',''),p_data->>'category',amt,avail) returning id into result_id;
     else
       update public.products set name=btrim(p_data->>'name'),description=coalesce(p_data->>'description',''),category=p_data->>'category',price=amt,is_available=avail,updated_at=now() where id=idv; result_id:=idv;
     end if;
     if path is not null then
       perform public.admin_v323_asset('product-images',path);
       update public.product_images set is_primary=false where product_id=result_id;
       insert into public.product_images(product_id,storage_path,is_primary) values(result_id,path,true) on conflict(product_id,storage_path) do update set is_primary=true;
     end if;
   elsif p_action='PRODUCT_DELETE' then
     update public.products set is_deleted=true,is_available=false,updated_at=now() where id=idv; result_id:=idv; avail:=false;
   else
     avail:=(p_data->>'is_available')::boolean; if avail is null then raise exception 'INVALID_PRODUCT'; end if;
     update public.products set is_available=avail,updated_at=now() where id=idv; result_id:=idv;
   end if;
   if not avail then
     reason:=case when p_action='PRODUCT_DELETE' then 'Produk dihapus' else 'Stok produk habis' end;
     for row_order in select distinct x.order_id from public.order_items x join public.orders q on q.id=x.order_id where x.product_id=result_id and not x.is_cancelled and q.status='WAITING' loop
       select * into o from public.orders where id=row_order.order_id for update;
       if o.status='WAITING' then
         update public.order_items set is_cancelled=true,cancellation_reason=reason where order_id=o.id and product_id=result_id and not is_cancelled;
         get diagnostics n=row_count; affected:=affected+n;
         if n>0 then
           if not exists(select 1 from public.order_items where order_id=o.id and not is_cancelled) then update public.orders set status='CANCELLED',cancellation_reason=reason,cancelled_at=now(),updated_at=now() where id=o.id; end if;
           insert into public.customer_notifications(customer_id,booking_id,order_id,event_type,title,message) select bk.customer_id,bk.id,o.id,'PRODUCT_UNAVAILABLE','Perubahan pesanan',reason from public.bookings bk where bk.id=o.booking_id;
         end if;
       end if;
     end loop;
   end if;
   select to_jsonb(x) into newj from public.products x where x.id=result_id;
 elsif p_action in ('BUSINESS_SETTINGS','WEBSITE_SETTINGS','PROFILE_SAVE') then
   select * into strict s from public.website_settings where id=1 for update;
   if (p_data->>'version')::integer is distinct from s.version then raise exception 'VERSION_CONFLICT'; end if;
   oldj:=to_jsonb(s); entity:='WEBSITE_SETTINGS';
   if p_action='BUSINESS_SETTINGS' then
     n:=(p_data->>'open_hour')::integer; affected:=(p_data->>'close_hour')::integer; amt:=(p_data->>'hourly_rate')::bigint;
     if n is null or affected is null or amt is null or n<0 or n>22 or affected>24 or affected<=n or amt<=0 or amt>2147483647 then raise exception 'INVALID_SETTINGS'; end if;
     perform public.expire_pending_bookings();
     if exists(select 1 from public.bookings x where x.status in ('PENDING','APPROVED','PLAYING') and x.end_at>clock_timestamp() and ((x.start_at at time zone 'Asia/Jakarta')<(x.start_at at time zone 'Asia/Jakarta')::date::timestamp+make_interval(hours=>n) or (x.end_at at time zone 'Asia/Jakarta')>(x.start_at at time zone 'Asia/Jakarta')::date::timestamp+make_interval(hours=>affected))) then raise exception 'ACTIVE_BOOKING_CONFLICT'; end if;
     update public.website_settings set open_hour=n,close_hour=affected,hourly_rate=amt::integer,version=version+1,updated_at=now() where id=1;
   else
     if coalesce(p_data->>'whatsapp','') !~ '^\+628[0-9]{8,11}$' then raise exception 'INVALID_WHATSAPP'; end if;
     if p_action='PROFILE_SAVE' then
       if nullif(btrim(p_data->>'display_name'),'') is null or length(btrim(p_data->>'display_name'))>80 then raise exception 'INVALID_PROFILE'; end if;
       if path is not null then perform public.admin_v323_asset('admin-avatars',path); end if;
       update public.admin_profiles set display_name=btrim(p_data->>'display_name'),avatar_url=coalesce(path,avatar_url),updated_at=now() where auth_user_id=uid;
       update public.website_settings set whatsapp_number=p_data->>'whatsapp',version=version+1,updated_at=now() where id=1;
     else
       if path is not null then
         perform public.admin_v323_asset('graha-hero-images',path);
         -- Relative public URL is built by the client with its configured Supabase origin; validate it matches uploaded path.
         if coalesce(p_data->>'hero_url','') !~ '^https://[a-z0-9]+\.supabase\.co/storage/v1/object/public/graha-hero-images/admin/' or right(p_data->>'hero_url',length(path))<>path then raise exception 'INVALID_HERO_URL'; end if;
       end if;
       update public.website_settings set hero_image_url=case when path is not null then p_data->>'hero_url' else hero_image_url end,hero_greeting=coalesce(p_data->>'greeting',''),venue_address=coalesce(p_data->>'address',''),venue_description=coalesce(p_data->>'description',''),whatsapp_number=p_data->>'whatsapp',version=version+1,updated_at=now() where id=1;
     end if;
   end if;
   select to_jsonb(x) into newj from public.website_settings x where x.id=1;
 elsif p_action in ('EVENT_SAVE','EVENT_DELETE','SERVICE_SAVE','SERVICE_DELETE') then
   entity:=case when p_action like 'EVENT%' then 'EVENT' else 'RACKET_SERVICE' end;
   if p_action like 'EVENT%' then
     if idv is not null then select to_jsonb(x),x.image_asset_id into oldj,asset from public.events x where x.id=idv for update; if not found then raise exception 'EVENT_NOT_FOUND'; end if; if expected is null or (oldj->>'updated_at')::timestamptz<>expected then raise exception 'VERSION_CONFLICT'; end if; end if;
     if p_action='EVENT_DELETE' then
       if idv is null then raise exception 'EVENT_NOT_FOUND'; end if;
       update public.events set is_deleted=true,is_published=false,updated_at=now() where id=idv returning id,to_jsonb(events) into result_id,newj;
     else
       if path is not null then asset:=public.admin_v323_asset('event-images',path); end if;
       d0:=(p_data->>'start_date')::date; d1:=(p_data->>'end_date')::date;
       if d0 is null or d1 is null or d1<d0 then raise exception 'INVALID_EVENT_DATE_RANGE'; end if;
       if idv is null then insert into public.events(title,description,image_asset_id,start_date,end_date,is_published,sort_order) values(btrim(p_data->>'title'),coalesce(p_data->>'description',''),asset,d0,d1,(p_data->>'is_published')::boolean,(p_data->>'sort_order')::integer) returning id,to_jsonb(events) into result_id,newj;
       else update public.events set title=btrim(p_data->>'title'),description=coalesce(p_data->>'description',''),image_asset_id=asset,start_date=d0,end_date=d1,is_published=(p_data->>'is_published')::boolean,is_deleted=false,sort_order=(p_data->>'sort_order')::integer,updated_at=now() where id=idv returning id,to_jsonb(events) into result_id,newj; end if;
     end if;
   else
     if idv is not null then select to_jsonb(x),x.image_asset_id into oldj,asset from public.racket_services x where x.id=idv and not x.is_deleted for update; if not found then raise exception 'SERVICE_NOT_FOUND'; end if; if expected is null or (oldj->>'updated_at')::timestamptz<>expected then raise exception 'VERSION_CONFLICT'; end if; end if;
     if p_action='SERVICE_DELETE' then
       if idv is null then raise exception 'SERVICE_NOT_FOUND'; end if;
       update public.racket_services set is_deleted=true,is_published=false,updated_at=now() where id=idv returning id,to_jsonb(racket_services) into result_id,newj;
     else
       if path is not null then asset:=public.admin_v323_asset('racket-service-images',path); end if;
       if idv is null then insert into public.racket_services(title,description,image_asset_id,price_text,is_published,sort_order) values(btrim(p_data->>'title'),coalesce(p_data->>'description',''),asset,p_data->>'price_text',(p_data->>'is_published')::boolean,(p_data->>'sort_order')::integer) returning id,to_jsonb(racket_services) into result_id,newj;
       else update public.racket_services set title=btrim(p_data->>'title'),description=coalesce(p_data->>'description',''),image_asset_id=asset,price_text=p_data->>'price_text',is_published=(p_data->>'is_published')::boolean,sort_order=(p_data->>'sort_order')::integer,updated_at=now() where id=idv returning id,to_jsonb(racket_services) into result_id,newj; end if;
     end if;
   end if;
 elsif p_action in ('EXPENSE_SAVE','EXPENSE_DELETE') then
   entity:='EXPENSE';
   if idv is not null then select to_jsonb(x) into oldj from public.expenses x where x.id=idv and not x.is_deleted for update; if not found then raise exception 'EXPENSE_NOT_FOUND'; end if; if expected is null or (oldj->>'updated_at')::timestamptz<>expected then raise exception 'VERSION_CONFLICT'; end if; end if;
   if p_action='EXPENSE_DELETE' then
     if idv is null then raise exception 'EXPENSE_NOT_FOUND'; end if;
     update public.expenses set is_deleted=true,deleted_at=now(),deletion_reason='Dihapus admin',updated_at=now() where id=idv returning id,to_jsonb(expenses) into result_id,newj;
   else
     if path is not null then perform public.admin_v323_asset('expense-proofs',path); end if;
     if idv is null then insert into public.expenses(name,category,amount,description,proof_storage_path,created_by) values(btrim(p_data->>'name'),p_data->>'category',(p_data->>'amount')::bigint,coalesce(p_data->>'description',''),path,uid) returning id,to_jsonb(expenses) into result_id,newj;
     else update public.expenses set name=btrim(p_data->>'name'),category=p_data->>'category',amount=(p_data->>'amount')::bigint,description=coalesce(p_data->>'description',''),proof_storage_path=coalesce(path,proof_storage_path),updated_at=now() where id=idv returning id,to_jsonb(expenses) into result_id,newj; end if;
   end if;
 elsif p_action in ('RECEIPT_SAVE','RECEIPT_DELETE','RECEIPT_CORRECT') then
   entity:='RECEIPT';
   if idv is not null then select * into strict r from public.receipts where id=idv and not is_deleted for update; oldj:=to_jsonb(r); if expected is null or r.updated_at<>expected then raise exception 'VERSION_CONFLICT'; end if; end if;
   if p_action='RECEIPT_CORRECT' then
     amt:=(p_data->>'amount')::bigint;
     if idv is null or r.source='MANUAL' or amt is null or amt<0 or reason is null then raise exception 'INVALID_CORRECTION'; end if;
     select r.total_amount+coalesce(sum(a.delta),0) into previous_amt from public.admin_receipt_adjustments a where a.receipt_id=idv;
     if amt=previous_amt then raise exception 'NO_CORRECTION_NEEDED'; end if;
     insert into public.admin_receipt_adjustments(receipt_id,previous_amount,corrected_amount,reason,created_by) values(idv,previous_amt,amt,reason,uid) returning id,to_jsonb(admin_receipt_adjustments) into result_id,newj;
     update public.receipts set updated_at=now() where id=idv;
   elsif p_action='RECEIPT_DELETE' then
     if idv is null or r.source<>'MANUAL' then raise exception 'ONLY_MANUAL_RECEIPT'; end if;
     update public.receipts set is_deleted=true,deleted_at=now(),deletion_reason='Dihapus admin',updated_at=now() where id=idv returning id,to_jsonb(receipts) into result_id,newj;
   else
     amt:=(p_data->>'amount')::bigint; target:=p_data->>'manual_kind';
     if amt is null or amt<=0 or target not in ('DIRECT_SALE','RACKET_REPAIR') or nullif(btrim(p_data->>'title'),'') is null then raise exception 'INVALID_RECEIPT'; end if;
     if idv is null then
       insert into public.receipts(receipt_code,source,manual_kind,description,total_amount,created_by) values('NT-MAN-'||replace(gen_random_uuid()::text,'-',''),'MANUAL',target,coalesce(p_data->>'description',''),0,uid) returning id into result_id;
     else
       if r.source<>'MANUAL' then raise exception 'ONLY_MANUAL_RECEIPT'; end if;
       update public.receipts set manual_kind=target,description=coalesce(p_data->>'description',''),updated_at=now() where id=idv; result_id:=idv;
       delete from public.receipt_items where receipt_id=idv;
     end if;
     insert into public.receipt_items(receipt_id,item_name,quantity,unit_price) values(result_id,btrim(p_data->>'title'),1,amt);
     select to_jsonb(x) into newj from public.receipts x where x.id=result_id;
     if (newj->>'total_amount')::bigint<>amt then raise exception 'RECEIPT_TOTAL_MISMATCH'; end if;
   end if;
 else raise exception 'UNSUPPORTED_ACTION';
 end if;
 insert into public.audit_logs(actor_id,actor_type,action,entity_type,entity_id,old_data,new_data,reason) values(uid,'ADMIN',p_action,entity,coalesce(idv,result_id),oldj,newj,reason);
 return jsonb_build_object('success',true,'id',result_id,'affected',affected);
end;$$;
revoke all on function public.admin_v323_mutate(text,jsonb) from public,anon,authenticated;
grant execute on function public.admin_v323_mutate(text,jsonb) to authenticated;
commit;
select 'B8.9' as migration,
 has_function_privilege('authenticated','public.admin_v323_snapshot()','execute') as admin_read_enabled,
 has_function_privilege('authenticated','public.admin_v323_mutate(text,jsonb)','execute') as admin_rpc_enabled,
 not has_function_privilege('anon','public.admin_v323_snapshot()','execute') as anon_read_blocked,
 not has_function_privilege('anon','public.admin_v323_mutate(text,jsonb)','execute') as anon_rpc_blocked;
