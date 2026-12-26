import { NextRequest, NextResponse } from 'next/server';
import {
  getCookieFromRequest,
  GUEST_COOKIE_NAME,
  verifyMutationOrigin,
} from '@/lib/server/security';
import { findValidGuestSession, mutateStore } from '@/lib/server/store';

export async function POST(req: NextRequest) {
  if (!verifyMutationOrigin(req)) {
    return NextResponse.json({ error: 'Asal permintaan tidak diizinkan.' }, { status: 403 });
  }

  const rawToken = getCookieFromRequest(req, GUEST_COOKIE_NAME);
  if (!rawToken) {
    return NextResponse.json({ ok: true });
  }

  await mutateStore((state, now) => {
    const session = findValidGuestSession(state, rawToken);
    if (!session) return;
    const nowIso = now.toISOString();
    for (const notif of state.notifications) {
      if (notif.guest_session_id === session.id && !notif.read_at) {
        notif.read_at = nowIso;
      }
    }
  });

  return NextResponse.json({ ok: true });
}
