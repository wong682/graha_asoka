import 'server-only';
import {createServerSupabaseClient} from './supabase';
import type {Booking,ProductOrder} from '@/types/contracts';
export async function loadOrders(db:ReturnType<typeof createServerSupabaseClient>, bookings:Booking[],sessionId:string,name:string):Promise<ProductOrder[]> {
 if(!bookings.length)return [];
 const o=await db.from('orders').select('*,order_items(*)').in('booking_id',bookings.map(b=>b.id)).order('created_at',{ascending:false});
 if(o.error)throw o.error;
 const rows=o.data??[]; if(!rows.length)return [];
 const p=await db.from('payments').select('order_id,status,paid_at').in('order_id',rows.map(x=>x.id)); if(p.error)throw p.error;
 const statuses:Record<string,ProductOrder['status']>={WAITING:'MENUNGGU',PROCESSING:'DIPROSES',COMPLETED:'SELESAI',CANCELLED:'CANCEL'};
 return rows.map(x=>{const b=bookings.find(b=>b.id===x.booking_id)!;const pay=p.data?.find(y=>y.order_id===x.id&&y.status==='PAID');if(!statuses[x.status])throw new Error('Unknown order status');return {id:x.id,public_order_id:x.order_code,booking_id:x.booking_id,court_id:b.court_id,guest_session_id:sessionId,customer_name:name,items:(x.order_items??[]).map((i:{id:string;product_id:string;product_name:string;unit_price:number;quantity:number;subtotal:number;is_cancelled:boolean;cancellation_reason:string|null})=>({id:i.id,product_id:i.product_id,product_name_snapshot:i.product_name,unit_price_snapshot:Number(i.unit_price),quantity:i.quantity,subtotal:Number(i.subtotal),item_status:i.is_cancelled?'CANCELLED':'ACTIVE',cancel_reason:i.cancellation_reason})),total_amount:Number(x.total_amount),status:statuses[x.status],payment_status:pay?'PAID':'UNPAID',cancel_reason:x.cancellation_reason,nota_id:null,payment_confirmed_at:pay?.paid_at??null,created_at:x.created_at,updated_at:x.updated_at};});
}
