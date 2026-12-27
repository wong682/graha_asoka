import {NextRequest,NextResponse} from 'next/server';
import {createServerSupabaseClient} from '@/lib/server/supabase';
import {checkRateLimit,verifyMutationOrigin,getCookieFromRequest,GUEST_COOKIE_NAME,sha256Hex} from '@/lib/server/security';
import {createOrderSchema} from '@/lib/validation/schemas';
import {loadOrders} from '@/lib/server/order-data';
import {mapBooking} from '@/lib/server/booking-data';
export async function POST(req:NextRequest){
 if(!verifyMutationOrigin(req))return NextResponse.json({error:'Asal permintaan tidak diizinkan.'},{status:403});
 if(!checkRateLimit(req,'guest_order',20))return NextResponse.json({error:'Terlalu banyak percobaan.'},{status:429});
 const token=getCookieFromRequest(req,GUEST_COOKIE_NAME);if(!token)return NextResponse.json({error:'Sesi tidak ditemukan.'},{status:401});
 try{const parsed=createOrderSchema.safeParse(await req.json());if(!parsed.success||parsed.data.items.length>50)return NextResponse.json({error:'Keranjang tidak valid.'},{status:400});
 const db=createServerSupabaseClient();const hash=sha256Hex(token);
 const s=await db.from('guest_sessions').select('id,customer_id,customers(name,whatsapp_number)').eq('token_hash',hash).is('revoked_at',null).gt('expires_at',new Date().toISOString()).maybeSingle();if(s.error)throw s.error;if(!s.data)return NextResponse.json({error:'Sesi tidak valid.'},{status:401});
 const c=Array.isArray(s.data.customers)?s.data.customers[0]:s.data.customers;if(!c)throw new Error('Customer missing');
 const a=await db.from('guest_booking_access').select('booking_id').eq('guest_session_id',s.data.id).eq('booking_id',parsed.data.booking_id).maybeSingle();if(a.error)throw a.error;if(!a.data)return NextResponse.json({error:'Booking tidak ditemukan.'},{status:404});
 const b=await db.from('bookings').select('*').eq('id',parsed.data.booking_id).eq('customer_id',s.data.customer_id).single();if(b.error)throw b.error;
 const r=await db.rpc('create_guest_order',{p_booking_id:parsed.data.booking_id,p_token_hash:hash,p_items:parsed.data.items});if(r.error){console.error('Order RPC',r.error.code,r.error.message);return NextResponse.json({error:'Pesanan gagal. Pastikan sesi aktif dan produk tersedia.'},{status:409});}
 const orders=await loadOrders(db,[mapBooking(b.data,s.data.id,c.name,c.whatsapp_number)],s.data.id,c.name);const order=orders.find(x=>x.id===r.data?.order_id);if(!order)return NextResponse.json({success:true,message:'Pesanan tersimpan. Periksa riwayat.'},{status:201});return NextResponse.json({order},{status:201});
 }catch(e){console.error('Order API',e);return NextResponse.json({error:'Gagal memuat hasil pesanan. Periksa riwayat sebelum mencoba lagi.'},{status:500});}
}
