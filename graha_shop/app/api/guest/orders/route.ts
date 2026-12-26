import crypto from 'node:crypto';
import { NextRequest, NextResponse } from 'next/server';
import { generatePublicOrderId } from '@/lib/domain/rules';
import {
  checkRateLimit,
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
import { createOrderSchema } from '@/lib/validation/schemas';
import type { OrderItem, ProductOrder } from '@/types/contracts';

export async function POST(req: NextRequest) {
  if (!verifyMutationOrigin(req)) {
    return NextResponse.json({ error: 'Asal permintaan tidak diizinkan.' }, { status: 403 });
  }
  if (!checkRateLimit(req, 'guest_order', 20, 60_000)) {
    return NextResponse.json({ error: 'Terlalu banyak permintaan order.' }, { status: 429 });
  }

  const rawToken = getCookieFromRequest(req, GUEST_COOKIE_NAME);
  if (!rawToken) {
    return NextResponse.json(
      {
        error:
          'Pemesanan produk hanya tersedia bagi booking online dengan sesi bermain yang sedang aktif.',
      },
      { status: 401 }
    );
  }

  const body = await req.json().catch(() => null);
  const parsed = createOrderSchema.safeParse(body);
  if (!parsed.success) {
    return NextResponse.json(
      { error: parsed.error.issues[0]?.message || 'Data pesanan tidak valid.' },
      { status: 400 }
    );
  }

  const { booking_id, items } = parsed.data;

  const result = await mutateStore((state, now) => {
    const session = findValidGuestSession(state, rawToken);
    if (!session) {
      return {
        ok: false as const,
        status: 401,
        error: 'Sesi pelanggan tidak valid. Silakan pulihkan sesi melalui admin GOR.',
      };
    }

    // Strict v3.2 rule: ONLY online booking with ACTUAL ACTIVE session may order
    const booking = state.bookings.find(
      (b) =>
        b.id === booking_id &&
        b.guest_session_id === session.id &&
        b.source === 'ONLINE' &&
        b.reservation_status === 'APPROVED' &&
        b.session_status === 'ACTIVE'
    );
    if (!booking) {
      return {
        ok: false as const,
        status: 403,
        error:
          'Tidak dapat mengirim pesanan. Hanya booking online yang sesinya sedang aktif bermain yang dapat memesan ke lapangan. Pengunjung lain dapat membeli langsung di kantin.',
      };
    }

    // Deduplicate product quantities
    const qtyByProduct = new Map<string, number>();
    for (const reqItem of items) {
      qtyByProduct.set(
        reqItem.product_id,
        (qtyByProduct.get(reqItem.product_id) || 0) + reqItem.quantity
      );
    }

    const orderItems: OrderItem[] = [];
    for (const [productId, quantity] of qtyByProduct.entries()) {
      const product = state.products.find((p) => p.id === productId && !p.deleted_at);
      if (!product) {
        return {
          ok: false as const,
          status: 409,
          error: 'Salah satu produk sudah tidak tersedia di katalog.',
        };
      }
      if (!product.is_available) {
        return {
          ok: false as const,
          status: 409,
          error: `Produk "${product.name}" sedang habis. Silakan perbarui keranjang Anda.`,
        };
      }

      orderItems.push({
        id: crypto.randomUUID(),
        product_id: product.id,
        product_name_snapshot: product.name,
        unit_price_snapshot: product.price,
        quantity,
        subtotal: product.price * quantity,
        item_status: 'ACTIVE',
        cancel_reason: null,
      });
    }

    const total = orderItems.reduce((sum, i) => sum + i.subtotal, 0);
    const nowIso = now.toISOString();

    const order: ProductOrder = {
      id: crypto.randomUUID(),
      public_order_id: generatePublicOrderId(booking.court_id),
      booking_id: booking.id,
      court_id: booking.court_id,
      guest_session_id: session.id,
      customer_name: session.customer_name,
      items: orderItems,
      total_amount: total,
      status: 'MENUNGGU',
      payment_status: 'UNPAID',
      cancel_reason: null,
      nota_id: null,
      payment_confirmed_at: null,
      created_at: nowIso,
      updated_at: nowIso,
    };

    state.orders.unshift(order);
    pushNotification(
      state,
      session.id,
      `Pesanan ${order.public_order_id} terkirim`,
      `Pesanan untuk Lapangan ${order.court_id} menunggu diproses. Bayar langsung kepada petugas saat diterima.`
    );
    appendAudit(
      state,
      'GUEST',
      'ORDER_CREATED',
      'ORDER',
      order.id,
      `${order.public_order_id} · Lapangan ${order.court_id} · Rp${total.toLocaleString('id-ID')}`
    );

    return { ok: true as const, order };
  });

  if (!result.ok) {
    return NextResponse.json({ error: result.error }, { status: result.status });
  }

  return NextResponse.json({ order: result.order }, { status: 201 });
}
