import { NextRequest, NextResponse } from 'next/server';
import { getCancelEligibility } from '@/lib/domain/rules';
import {
  getCookieFromRequest,
  GUEST_COOKIE_NAME,
  verifyMutationOrigin,
} from '@/lib/server/security';
import {
  appendAudit,
  findValidGuestSession,
  mutateStore,
  pushNotification,
} from '@/lib/server/store';
import { cancelBookingSchema } from '@/lib/validation/schemas';

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> }
) {
  if (!verifyMutationOrigin(req)) {
    return NextResponse.json({ error: 'Asal permintaan tidak diizinkan.' }, { status: 403 });
  }

  const rawToken = getCookieFromRequest(req, GUEST_COOKIE_NAME);
  if (!rawToken) {
    return NextResponse.json({ error: 'Sesi pelanggan tidak ditemukan.' }, { status: 401 });
  }

  const { id } = await context.params;
  const body = await req.json().catch(() => ({}));
  const parsed = cancelBookingSchema.safeParse(body);
  const reason = parsed.success ? parsed.data.reason || 'Dibatalkan oleh pelanggan' : 'Dibatalkan oleh pelanggan';

  const result = await mutateStore((state, now) => {
    const session = findValidGuestSession(state, rawToken);
    if (!session) {
      return { ok: false as const, status: 401, error: 'Sesi pelanggan tidak valid atau sudah dicabut.' };
    }

    const booking = state.bookings.find((b) => b.id === id && b.guest_session_id === session.id);
    if (!booking) {
      return { ok: false as const, status: 404, error: 'Booking tidak ditemukan.' };
    }

    const eligibility = getCancelEligibility(booking, now);
    if (!eligibility.can_cancel) {
      return { ok: false as const, status: 409, error: eligibility.reason };
    }

    booking.reservation_status = 'CANCELLED';
    booking.cancel_reason = reason;
    booking.updated_at = now.toISOString();

    pushNotification(
      state,
      session.id,
      `Booking ${booking.public_ref} dibatalkan`,
      `Slot Lapangan ${booking.court_id} telah dilepas. Tidak ada biaya pembatalan.`
    );
    appendAudit(
      state,
      'GUEST',
      'BOOKING_CANCELLED_BY_GUEST',
      'BOOKING',
      booking.id,
      `${booking.public_ref} dibatalkan mandiri oleh pelanggan`
    );

    return { ok: true as const, booking };
  });

  if (!result.ok) {
    return NextResponse.json({ error: result.error }, { status: result.status });
  }

  return NextResponse.json({ booking: result.booking });
}
