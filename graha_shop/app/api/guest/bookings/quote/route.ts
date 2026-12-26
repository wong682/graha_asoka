import { NextRequest, NextResponse } from 'next/server';
import {
  addDaysToWibDate,
  calculateBookingTotal,
  getMaxAvailableDuration,
  getWibDateString,
  MAX_BOOKING_DAYS_AHEAD,
  wibDateHourToIsoUtc,
} from '@/lib/domain/rules';
import { readStore } from '@/lib/server/store';
import { quoteBookingSchema } from '@/lib/validation/schemas';

export async function POST(req: NextRequest) {
  try {
    const body = await req.json().catch(() => null);
    const parsed = quoteBookingSchema.safeParse(body);
    if (!parsed.success) {
      return NextResponse.json(
        { error: parsed.error.issues[0]?.message || 'Input tidak valid.' },
        { status: 400 }
      );
    }

    const { court_id, date_wib, start_hour, duration_hours } = parsed.data;
    const state = await readStore();
    const now = new Date();
    const todayWib = getWibDateString(now);
    const maxDateWib = addDaysToWibDate(todayWib, MAX_BOOKING_DAYS_AHEAD);

    if (date_wib < todayWib || date_wib > maxDateWib) {
      return NextResponse.json(
        { error: 'Tanggal booking harus antara hari ini hingga 20 hari ke depan.' },
        { status: 400 }
      );
    }

    if (start_hour < state.settings.open_hour || start_hour >= state.settings.close_hour) {
      return NextResponse.json(
        { error: 'Jam mulai di luar jam operasional GOR.' },
        { status: 400 }
      );
    }

    const startIso = wibDateHourToIsoUtc(date_wib, start_hour);
    if (new Date(startIso).getTime() <= now.getTime()) {
      return NextResponse.json(
        { error: 'Tidak dapat memilih waktu yang sudah lewat.' },
        { status: 400 }
      );
    }

    const maxAvailable = getMaxAvailableDuration(
      court_id,
      date_wib,
      start_hour,
      state.settings.close_hour,
      state.bookings,
      state.maintenance_blocks
    );

    if (maxAvailable === 0) {
      return NextResponse.json(
        { error: 'Slot waktu ini sudah terisi atau sedang perawatan.' },
        { status: 409 }
      );
    }

    if (duration_hours > maxAvailable) {
      return NextResponse.json(
        { error: `Durasi maksimal berurutan pada slot ini adalah ${maxAvailable} jam.` },
        { status: 409 }
      );
    }

    const total = calculateBookingTotal(
      duration_hours,
      state.settings.hourly_rate,
      state.settings.minimum_booking_charge
    );

    return NextResponse.json({
      court_id,
      date_wib,
      start_hour,
      duration_hours,
      end_hour: start_hour + duration_hours,
      hourly_rate: state.settings.hourly_rate,
      minimum_booking_charge: state.settings.minimum_booking_charge,
      total_amount: total,
      max_available_duration: maxAvailable,
    });
  } catch {
    return NextResponse.json({ error: 'Gagal menghitung estimasi tarif.' }, { status: 500 });
  }
}
