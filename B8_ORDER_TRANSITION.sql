begin;
create or replace function public.admin_live_order_transition(p_order_id uuid,p_target text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare o public.orders%rowtype;
begin
 if not coalesce(public.is_graha_admin(),false) or auth.uid() is null then raise exception 'ADMIN_REQUIRED'; end if;
 select * into o from public.orders where id=p_order_id for update;
 if not found then raise exception 'ORDER_NOT_FOUND'; end if;
 if not ((o.status='WAITING' and p_target='PROCESSING') or (o.status='PROCESSING' and p_target='COMPLETED')) then raise exception 'INVALID_TRANSITION'; end if;
 update public.orders set status=p_target, processing_at=case when p_target='PROCESSING' then now() else processing_at end, completed_at=case when p_target='COMPLETED' then now() else completed_at end, updated_at=now() where id=p_order_id returning * into o;
 insert into public.audit_logs(actor_id,actor_type,action,entity_type,entity_id,new_data) values(auth.uid(),'ADMIN','ORDER_TRANSITION','ORDER',p_order_id,jsonb_build_object('status',p_target));
 return to_jsonb(o);
end;$$;
revoke all on function public.admin_live_order_transition(uuid,text) from public,anon,authenticated;
grant execute on function public.admin_live_order_transition(uuid,text) to authenticated;
commit;
