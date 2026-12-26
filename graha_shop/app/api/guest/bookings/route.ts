import { exceedsConcurrentLimit } from '@/lib/domain/intervals';
import crypto from 'node:crypto';
import { NextRequest, NextResponse } from 'next/server';
import {
  addDaysToWibDate,
  calculateBookingTotal,
  generatePublicBookingRef,
  getCancelEligibility,
  getWibDateString,
  isBlockingReservationStatus,
  MAX_BOOKING_DAYS_AHEAD,
  MAX_CONCURRENT_COURTS_PER_CUSTOMER,
  rangesOverlap,
  wibDateHourToIsoUtc,
} from '@/lib/domain/rules';
import { canonicalComparePhone } from '@/lib/validation/phone';
import {
  checkRateLimit,
  generateOpaqueToken,
  getCookieFromRequest,
  GUEST_COOKIE_NAME,
  setGuestCookie,
  sha256Hex,
  verifyMutationOrigin,
} from '@/lib/server/security';
import {
  appendAudit,
  findValidGuestSession,
  mutateStore,
  pushNotification,
} from '@/lib/server/store';
import { createBookingSchema } from '@/lib/validation/schemas';
import type { Booking, GuestSession } from '@/types/contracts';

export async function POST(req: NextRequest) {
  if (!verifyMutationOrigin(req)) {
    return NextResponse.json({ error: 'Asal permintaan tidak diizinkan.' }, { status: 403 });
  }
  if (!checkRateLimit(req, 'guest_booking', 20, 60_000)) {
    return NextResponse.json(
      { error: 'Terlalu banyak percobaan booking. Coba lagi sebentar.' },
      { status: 429 }
    );
  }

  const body = await req.json().catch(() => null);
  const parsed = createBookingSchema.safeParse(body);
  if (!parsed.success) {
    const firstIssue = parsed.error.issues[0];
    return NextResponse.json(
      {
        error: firstIssue?.message || 'Data booking tidak valid.',
        field: firstIssue?.path?.[0] || null,
      },
      { status: 400 }
    );
  }

  // whatsapp is strictly validated & normalized to E.164 (+628...) by whatsappPhoneSchema
  const {
    court_id,
    date_wib,
    start_hour,
    duration_hours,
    customer_name,
    whatsapp: waNormalized,
  } = parsed.data;

  const rawExistingToken = getCookieFromRequest(req, GUEST_COOKIE_NAME);

  const outcome = await mutateStore((state, now) => {
    const todayWib = getWibDateString(now);
    const maxDateWib = addDaysToWibDate(todayWib, MAX_BOOKING_DAYS_AHEAD);

    if (date_wib < todayWib || date_wib > maxDateWib) {
      return {
        ok: false as const,
        status: 400,
        error: 'Tanggal harus antara hari ini hingga 20 hari ke depan.',
      };
    }

    const endHour = start_hour + duration_hours;
    if (start_hour < state.settings.open_hour || endHour > state.settings.close_hour) {
      return { ok: false as const, status: 400, error: 'Jadwal di luar jam operasional GOR.' };
    }

    const startIso = wibDateHourToIsoUtc(date_wib, start_hour);
    const endIso = wibDateHourToIsoUtc(date_wib, endHour);
    if (new Date(startIso).getTime() <= now.getTime()) {
      return { ok: false as const, status: 400, error: 'Tidak dapat memesan jam yang sudah lewat.' };
    }

    // Check maintenance overlap atomically
    const blockConflict = state.maintenance_blocks.find(
      (b) =>
        b.court_id === court_id &&
        b.date_wib === date_wib &&
        rangesOverlap(start_hour, endHour, b.start_hour, b.end_hour)
    );
    if (blockConflict) {
      return {
        ok: false as const,
        status: 409,
        error: `Lapangan ${court_id} sedang dalam perawatan pada jam tersebut.`,
      };
    }

    // Check booking overlap atomically (adjacent slots e.g. 10-12 and 12-14 are allowed)
    const bookingConflict = state.bookings.find(
      (bk) =>
        bk.court_id === court_id &&
        bk.date_wib === date_wib &&
        isBlockingReservationStatus(bk.reservation_status) &&
        rangesOverlap(start_hour, endHour, bk.start_hour, bk.end_hour)
    );
    if (bookingConflict) {
      return {
        ok: false as const,
        status: 409,
        error: `Slot Lapangan ${court_id} baru saja terisi. Silakan pilih jam atau lapangan lain.`,
      };
    }

    // Enforce max 3 concurrent overlapping courts per customer (canonical E.164 comparison)
    const targetCompareWa = canonicalComparePhone(waNormalized);
    const intervals = state.bookings.filter(bk =>
      canonicalComparePhone(bk.whatsapp_normalized) === targetCompareWa &&
      bk.date_wib === date_wib && isBlockingReservationStatus(bk.reservation_status)
    ).map(bk => [bk.start_hour, bk.end_hour] as const);
    if (exceedsConcurrentLimit(intervals, start_hour, endHour, MAX_CONCURRENT_COURTS_PER_CUSTOMER)) {
      return {
        ok: false as const,
        status: 409,
        error: 'Batas maksimal 3 lapangan pada waktu bersamaan per nomor WhatsApp telah tercapai.',
      };
    }

    // Resolve or issue secure opaque guest session token
    let guestSession = findValidGuestSession(state, rawExistingToken);
    let newCookieToken: string | null = null;
    const nowIso = now.toISOString();

    if (!guestSession) {
      newCookieToken = generateOpaqueToken(32);
      guestSession = {
        id: crypto.randomUUID(),
        token_hash: sha256Hex(newCookieToken),
        customer_name,
        whatsapp_normalized: waNormalized,
        created_at: nowIso,
        expires_at: new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000).toISOString(),
        revoked_at: null,
      } satisfies GuestSession;
      state.guest_sessions.push(guestSession);
    }

    // Server-authoritative snapshot pricing (client price is never trusted/accepted)
    const hourlyRate = state.settings.hourly_rate;
    const minCharge = state.settings.minimum_booking_charge;
    const totalAmount = calculateBookingTotal(duration_hours, hourlyRate, minCharge);

    const booking: Booking = {
      id: crypto.randomUUID(),
      public_ref: generatePublicBookingRef(),
      source: 'ONLINE',
      court_id,
      date_wib,
      start_hour,
      duration_hours,
      end_hour: endHour,
      start_at: startIso,
      end_at: endIso,
      customer_name,
      whatsapp_normalized: waNormalized, // Strict E.164 (+628...)
      guest_session_id: guestSession.id,
      hourly_rate_snapshot: hourlyRate,
      minimum_charge_snapshot: minCharge,
      total_amount: totalAmount,
      reservation_status: 'PENDING_APPROVAL',
      session_status: 'NOT_STARTED',
      payment_status: 'UNPAID',
      actual_start_at: null,
      actual_end_at: null,
      rejection_reason: null,
      cancel_reason: null,
      payment_confirmed_at: null,
      nota_id: null,
      late_note: null,
      created_at: nowIso,
      updated_at: nowIso,
    };

    state.bookings.unshift(booking);
    pushNotification(
      state,
      guestSession.id,
      `Booking ${booking.public_ref} diterima`,
      `Lapangan ${court_id} pada ${date_wib} (${String(start_hour).padStart(2, '0')}:00–${String(endHour).padStart(2, '0')}:00 WIB) menunggu persetujuan admin. Bayar di GOR setelah bermain.`
    );
    appendAudit(
      state,
      'GUEST',
      'BOOKING_CREATED',
      'BOOKING',
      booking.id,
      `${booking.public_ref} · Lapangan ${court_id} · ${date_wib} ${start_hour}:00-${endHour}:00`
    );

    return {
      ok: true as const,
      booking: {
        ...booking,
        cancel_eligibility: getCancelEligibility(booking, now),
      },
      newCookieToken,
    };
  });

  if (!outcome.ok) {
    return NextResponse.json({ error: outcome.error }, { status: outcome.status });
  }

  const res = NextResponse.json({ booking: outcome.booking }, { status: 201 });
  if (outcome.newCookieToken) {
    setGuestCookie(res, outcome.newCookieToken);
  }
  return res;
}
