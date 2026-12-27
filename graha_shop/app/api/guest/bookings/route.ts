import { NextRequest, NextResponse } from 'next/server';
import { quote, mapBooking, BookingError } from '@/lib/server/booking-data';
import { createServerSupabaseClient } from '@/lib/server/supabase';
import { createBookingSchema } from '@/lib/validation/schemas';
import { canonicalComparePhone } from '@/lib/validation/phone';
import { checkRateLimit, verifyMutationOrigin, getCookieFromRequest, GUEST_COOKIE_NAME, generateOpaqueToken, sha256Hex } from '@/lib/server/security';
import { wibDateHourToIsoUtc } from '@/lib/domain/rules';

export async function POST(req: NextRequest) {
  if (!verifyMutationOrigin(req)) return NextResponse.json({ error: 'Asal permintaan tidak diizinkan.' }, { status: 403 });
  if (!checkRateLimit(req, 'guest_booking', 20)) return NextResponse.json({ error: 'Terlalu banyak percobaan.' }, { status: 429 });
  try {
    const parsed = createBookingSchema.safeParse(await req.json());
    if (!parsed.success) return NextResponse.json({ error: parsed.error.issues[0]?.message, field: parsed.error.issues[0]?.path[0] }, { status: 400 });
    const x = parsed.data;
    const db = createServerSupabaseClient();
    let token = getCookieFromRequest(req, GUEST_COOKIE_NAME);
    if (token) {
      const s = await db.from('guest_sessions')
        .select('id,customers(whatsapp_number)')
        .eq('token_hash', sha256Hex(token))
        .is('revoked_at', null)
        .gt('expires_at', new Date().toISOString())
        .maybeSingle();
      if (s.error) throw new Error('Session lookup failed');
      if (!s.data) token = null;
      else {
        const c = Array.isArray(s.data.customers) ? s.data.customers[0] : s.data.customers;
        if (!c?.whatsapp_number) throw new Error('Session customer missing');
        if (canonicalComparePhone(c.whatsapp_number) !== canonicalComparePhone(x.whatsapp)) {
          if (x.start_new_session !== true) {
            return NextResponse.json({ code: 'SESSION_PHONE_CHANGED', error: 'Nomor berbeda dari sesi sebelumnya.' }, { status: 409, headers: { 'Cache-Control': 'no-store' } });
          }
          // Do not transfer booking access, change customer identity or revoke the old session.
          // Only install the new cookie after the atomic booking RPC succeeds.
          token = null;
        }
      }
    }
    const q = await quote(x);
    token = token || generateOpaqueToken();
    const args = {
      p_name: x.customer_name, p_whatsapp: x.whatsapp, p_court_id: x.court_id,
      p_start_at: wibDateHourToIsoUtc(x.date_wib, x.start_hour),
      p_end_at: wibDateHourToIsoUtc(x.date_wib, q.end_hour),
      p_expected_total: q.total_amount, p_token_hash: sha256Hex(token),
    };
    const result = x.test_code
      ? await db.rpc('create_guest_booking_b811_test', { ...args, p_test_code: x.test_code })
      : await db.rpc('create_guest_booking', args);
    if (result.error) {
      if (x.test_code && result.error.message.includes('INVALID_TEST_CODE')) throw new BookingError('Kode uji tidak valid, sudah dipakai, atau kedaluwarsa. Minta kode baru dari admin.', 409);
      console.error('Booking RPC', result.error.code);
      throw new BookingError('Booking ditolak. Periksa kembali jadwal dan harga.', 409);
    }
    const b = result.data?.booking;
    if (!b?.id) throw new Error('Invalid RPC response');
    const res = NextResponse.json({ booking: mapBooking(b, '', x.customer_name, x.whatsapp) }, { status: 201, headers: { 'Cache-Control': 'no-store' } });
    res.cookies.set(GUEST_COOKIE_NAME, token, { httpOnly: true, secure: process.env.NODE_ENV === 'production', sameSite: 'lax', path: '/', maxAge: 2592000 });
    return res;
  } catch (e) {
    return NextResponse.json({ error: e instanceof BookingError ? e.message : 'Gagal membuat booking.' }, { status: e instanceof BookingError ? e.status : 500 });
  }
}
