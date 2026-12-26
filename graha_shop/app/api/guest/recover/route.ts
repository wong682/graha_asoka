import crypto from 'node:crypto';
import { NextRequest, NextResponse } from 'next/server';
import {
  checkRateLimit,
  generateOpaqueToken,
  setGuestCookie,
  sha256Hex,
  verifyMutationOrigin,
} from '@/lib/server/security';
import { appendAudit, mutateStore } from '@/lib/server/store';
import { recoverSessionSchema } from '@/lib/validation/schemas';

export async function POST(req: NextRequest) {
  if (!verifyMutationOrigin(req)) {
    return NextResponse.json({ error: 'Asal permintaan tidak diizinkan.' }, { status: 403 });
  }
  if (!checkRateLimit(req, 'guest_recover', 10, 60_000)) {
    return NextResponse.json({ error: 'Terlalu banyak percobaan pemulihan.' }, { status: 429 });
  }

  const body = await req.json().catch(() => null);
  const parsed = recoverSessionSchema.safeParse(body);
  if (!parsed.success) {
    return NextResponse.json(
      { error: parsed.error.issues[0]?.message || 'Token pemulihan tidak valid.' },
      { status: 400 }
    );
  }

  const tokenHash = sha256Hex(parsed.data.recovery_token.trim());

  const result = await mutateStore((state, now) => {
    const nowMs = now.getTime();
    const record = state.recovery_tokens.find(
      (r) => r.token_hash === tokenHash && !r.used_at && new Date(r.expires_at).getTime() > nowMs
    );

    if (!record || !record.booking_ids?.length) {
      return {
        ok: false as const,
        status: 401,
        error: 'Token pemulihan tidak valid atau sudah kedaluwarsa.',
      };
    }

    const scope = new Set(record.booking_ids);
    const nowIso = now.toISOString();
    record.used_at = nowIso;

    // Issue new guest session and re-link existing bookings & orders for this WhatsApp number
    const newCookieToken = generateOpaqueToken(32);
    const newSession = {
      id: crypto.randomUUID(),
      token_hash: sha256Hex(newCookieToken),
      customer_name: record.customer_name,
      whatsapp_normalized: record.whatsapp_normalized,
      created_at: nowIso,
      expires_at: new Date(nowMs + 30 * 24 * 60 * 60 * 1000).toISOString(),
      revoked_at: null,
    };
    state.guest_sessions.push(newSession);

    let relinked = 0;
    for (const bk of state.bookings) {
      if (scope.has(bk.id) && bk.whatsapp_normalized === record.whatsapp_normalized) {
        bk.guest_session_id = newSession.id;
        relinked += 1;
      }
    }
    for (const ord of state.orders) {
      const parent = state.bookings.find((b) => b.id === ord.booking_id);
      if (parent && scope.has(parent.id) && parent.whatsapp_normalized === record.whatsapp_normalized) {
        ord.guest_session_id = newSession.id;
      }
    }

    appendAudit(
      state,
      'GUEST',
      'SESSION_RECOVERED',
      'GUEST_SESSION',
      newSession.id,
      `Sesi dipulihkan untuk ${record.customer_name} (${relinked} booking ditautkan)`
    );

    return { ok: true as const, newCookieToken, customer_name: record.customer_name };
  });

  if (!result.ok) {
    return NextResponse.json({ error: result.error }, { status: result.status });
  }

  const res = NextResponse.json({
    ok: true,
    customer_name: result.customer_name,
  });
  setGuestCookie(res, result.newCookieToken);
  return res;
}
