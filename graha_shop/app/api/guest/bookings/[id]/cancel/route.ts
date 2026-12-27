import { NextRequest, NextResponse } from 'next/server';
import { createServerSupabaseClient } from '@/lib/server/supabase';
import { checkRateLimit, verifyMutationOrigin, getCookieFromRequest, GUEST_COOKIE_NAME, sha256Hex } from '@/lib/server/security';
export async function POST(req: NextRequest, context: { params: Promise<{ id: string }> }) {
  if (!verifyMutationOrigin(req)) return NextResponse.json({error:'Asal permintaan tidak diizinkan.'},{status:403});
  if (!checkRateLimit(req,'guest_cancel_booking',20)) return NextResponse.json({error:'Terlalu banyak percobaan.'},{status:429});
  const token = getCookieFromRequest(req,GUEST_COOKIE_NAME);
  if (!token) return NextResponse.json({error:'Sesi pelanggan tidak ditemukan.'},{status:401});
  try {
    const {id} = await context.params;
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)) return NextResponse.json({error:'Booking tidak ditemukan.'},{status:404});
    const result = await createServerSupabaseClient().rpc('cancel_guest_booking',{p_booking_id:id,p_token_hash:sha256Hex(token)});
    if (result.error) {
      const errors: Record<string,[number,string]> = {
        INVALID_GUEST_SESSION:[401,'Sesi pelanggan tidak valid.'],
        BOOKING_NOT_FOUND:[404,'Booking tidak ditemukan.'],
        INVALID_BOOKING_STATUS:[409,'Booking tidak dapat dibatalkan.'],
        BOOKING_ALREADY_STARTED:[409,'Jadwal sudah dimulai.'],
        CANCELLATION_WINDOW_EXPIRED:[409,'Batas pembatalan dua jam telah berakhir.'],
        SESSION_ALREADY_STARTED:[409,'Sesi sudah dimulai.']
      };
      const known=errors[result.error.message];
      if (known) return NextResponse.json({error:known[1]},{status:known[0]});
      console.error('Cancel booking RPC',result.error.code,result.error.message);
      return NextResponse.json({error:'Gagal membatalkan booking.'},{status:500});
    }
    if (result.data?.success !== true) throw new Error('Invalid cancellation response');
    return NextResponse.json({success:true,booking_id:id,status:'CANCELLED'});
  } catch { return NextResponse.json({error:'Gagal membatalkan booking.'},{status:500}); }
}
