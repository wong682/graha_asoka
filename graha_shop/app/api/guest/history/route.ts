import { NextRequest, NextResponse } from 'next/server';
import { getCancelEligibility } from '@/lib/domain/rules';
import { getCookieFromRequest, GUEST_COOKIE_NAME } from '@/lib/server/security';
import { findValidGuestSession, readStore } from '@/lib/server/store';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const rawToken = getCookieFromRequest(req, GUEST_COOKIE_NAME);
    const state = await readStore();
    const session = findValidGuestSession(state, rawToken);

    if (!session) {
      return NextResponse.json(
        {
          authenticated: false,
          customer_name: null,
          bookings: [],
          active_order_sessions: [],
          orders: [],
          notifications: [],
          unread_count: 0,
        },
        { headers: { 'Cache-Control': 'no-store, max-age=0' } }
      );
    }

    const now = new Date();
    const bookings = state.bookings
      .filter((b) => b.guest_session_id === session.id)
      .sort((a, b) => b.created_at.localeCompare(a.created_at))
      .map((b) => ({
        ...b,
        cancel_eligibility: getCancelEligibility(b, now),
      }));

    // ONLY online bookings with ACTUAL ACTIVE session can place product orders
    const activeOrderSessions = bookings
      .filter(
        (b) =>
          b.source === 'ONLINE' &&
          b.reservation_status === 'APPROVED' &&
          b.session_status === 'ACTIVE'
      )
      .map((b) => ({
        id: b.id,
        public_ref: b.public_ref,
        court_id: b.court_id,
        date_wib: b.date_wib,
        start_hour: b.start_hour,
        end_hour: b.end_hour,
      }));

    const orders = state.orders
      .filter((o) => o.guest_session_id === session.id)
      .sort((a, b) => b.created_at.localeCompare(a.created_at));

    const notifications = state.notifications
      .filter((n) => n.guest_session_id === session.id)
      .sort((a, b) => b.created_at.localeCompare(a.created_at))
      .slice(0, 40);

    return NextResponse.json(
      {
        authenticated: true,
        customer_name: session.customer_name,
        bookings,
        active_order_sessions: activeOrderSessions,
        orders,
        notifications,
        unread_count: notifications.filter((n) => !n.read_at).length,
      },
      { headers: { 'Cache-Control': 'no-store, max-age=0' } }
    );
  } catch {
    return NextResponse.json({ error: 'Gagal memuat riwayat.' }, { status: 500 });
  }
}
