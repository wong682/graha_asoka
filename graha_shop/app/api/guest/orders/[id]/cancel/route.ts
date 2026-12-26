import { NextRequest, NextResponse } from 'next/server';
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
  const result = await mutateStore((state, now) => {
    const session = findValidGuestSession(state, rawToken);
    if (!session) {
      return { ok: false as const, status: 401, error: 'Sesi tidak valid.' };
    }

    const order = state.orders.find((o) => o.id === id && o.guest_session_id === session.id);
    if (!order) {
      return { ok: false as const, status: 404, error: 'Pesanan tidak ditemukan.' };
    }

    if (order.status !== 'MENUNGGU') {
      return {
        ok: false as const,
        status: 409,
        error: 'Pesanan hanya dapat dibatalkan saat berstatus Menunggu.',
      };
    }

    order.status = 'CANCEL';
    order.cancel_reason = 'Dibatalkan oleh pelanggan';
    order.updated_at = now.toISOString();

    pushNotification(
      state,
      session.id,
      `Pesanan ${order.public_order_id} dibatalkan`,
      `Anda telah membatalkan pesanan untuk Lapangan ${order.court_id}.`
    );
    appendAudit(
      state,
      'GUEST',
      'ORDER_CANCELLED_BY_GUEST',
      'ORDER',
      order.id,
      `${order.public_order_id} dibatalkan pelanggan`
    );

    return { ok: true as const, order };
  });

  if (!result.ok) {
    return NextResponse.json({ error: result.error }, { status: result.status });
  }

  return NextResponse.json({ order: result.order });
}
