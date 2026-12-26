import { NextRequest, NextResponse } from 'next/server';
import {
  addDaysToWibDate,
  blockOverlaps,
  getWibDateString,
  getWibHourNow,
  isBlockingReservationStatus,
  MAX_BOOKING_DAYS_AHEAD,
} from '@/lib/domain/rules';
import { readStore } from '@/lib/server/store';
import type { SanitizedScheduleSlot } from '@/types/contracts';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const state = await readStore();
    const now = new Date();
    const todayWib = getWibDateString(now);
    const maxDateWib = addDaysToWibDate(todayWib, MAX_BOOKING_DAYS_AHEAD);

    const requestedDate = req.nextUrl.searchParams.get('date') || todayWib;
    if (!/^\d{4}-\d{2}-\d{2}$/.test(requestedDate)) {
      return NextResponse.json({ error: 'Format tanggal tidak valid.' }, { status: 400 });
    }
    if (requestedDate < todayWib || requestedDate > maxDateWib) {
      return NextResponse.json(
        { error: 'Tanggal di luar rentang booking (hari ini hingga 20 hari ke depan).' },
        { status: 400 }
      );
    }

    // Sanitized schedule ONLY: never expose customer names, WA, booking UUIDs, or tokens.
    const slots: SanitizedScheduleSlot[] = [];

    for (const block of state.maintenance_blocks) {
      const hours = Array.from({length: 24}, (_, h) => h).filter(h => blockOverlaps(block, requestedDate, h, h + 1));
      if (!hours.length) continue;
      slots.push({
        court_id: block.court_id,
        start_hour: hours[0],
        end_hour: hours[hours.length - 1] + 1,
        status: 'MAINTENANCE',
        label: 'Nonaktif',
      });
    }

    for (const bk of state.bookings) {
      if (bk.date_wib !== requestedDate) continue;
      if (!isBlockingReservationStatus(bk.reservation_status)) continue;
      const isPlaying = bk.session_status === 'ACTIVE';
      slots.push({
        court_id: bk.court_id,
        start_hour: bk.start_hour,
        end_hour: bk.end_hour,
        status: isPlaying ? 'SEDANG_DIPAKAI' : 'DIPESAN',
        label: isPlaying ? 'Sedang Dipakai' : 'Dipesan',
      });
    }

    return NextResponse.json(
      {
        date_wib: requestedDate,
        today_wib: todayWib,
        max_date_wib: maxDateWib,
        current_hour_wib: requestedDate === todayWib ? getWibHourNow(now) : -1,
        open_hour: state.settings.open_hour,
        close_hour: state.settings.close_hour,
        hourly_rate: state.settings.hourly_rate,
        minimum_booking_charge: state.settings.minimum_booking_charge,
        courts: state.courts,
        slots,
      },
      { headers: { 'Cache-Control': 'no-store, max-age=0' } }
    );
  } catch {
    return NextResponse.json({ error: 'Gagal memuat jadwal lapangan.' }, { status: 500 });
  }
}
