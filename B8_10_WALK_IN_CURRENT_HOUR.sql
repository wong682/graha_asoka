-- B8.10: only WALK_IN may start at the beginning of the current WIB hour.
-- ONLINE still requires a strictly future start. No table/data modifications.
-- Fail closed if the live function differs from the inspected B7.3 guard.
begin;
do $migration$
declare
    v_oid regprocedure := to_regprocedure('public.create_graha_booking(text,text,text,timestamp with time zone,timestamp with time zone,bigint,text)');
    v_definition text;
    v_old constant text := 'or p_start_at <= clock_timestamp() then';
    v_new constant text := $guard$or (p_source = 'ONLINE' and p_start_at <= clock_timestamp())
       or (p_source = 'WALK_IN' and p_start_at < (date_trunc('hour', clock_timestamp() at time zone 'Asia/Jakarta') at time zone 'Asia/Jakarta')) then$guard$;
begin
    if v_oid is null then raise exception 'B8.10: create_graha_booking not found'; end if;
    v_definition := pg_get_functiondef(v_oid);
    if strpos(v_definition, v_new) > 0 then
        raise notice 'B8.10 already applied';
    elsif (length(v_definition) - length(replace(v_definition, v_old, ''))) = length(v_old) then
        execute replace(v_definition, v_old, v_new);
    else
        raise exception 'B8.10: live time guard differs; migration aborted without changes';
    end if;
    if has_function_privilege('anon', v_oid, 'EXECUTE')
       or not has_function_privilege('authenticated', v_oid, 'EXECUTE')
       or not has_function_privilege('service_role', v_oid, 'EXECUTE') then
        raise exception 'B8.10: unexpected RPC permissions; migration rolled back';
    end if;
end;
$migration$;
commit;
select 'B8.10' as migration, 'WALK_IN current WIB hour enabled; ONLINE future only' as result;
