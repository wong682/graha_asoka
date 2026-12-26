import { isCalendarDate } from '@/lib/domain/intervals';
import { getWhatsAppUrl, resolveOfficialWhatsAppNumber } from '@/lib/config/contact';
import {
  normalizeIndonesianPhoneE164,
  validateIndonesianWhatsApp,
} from '@/lib/validation/phone';
import type {
  Booking,
  CancelEligibility,
  CourtOccupancy,
  MaintenanceBlock,
  OrderStatus,
  PaymentStatus,
  ReservationStatus,
  SessionStatus,
} from '@/types/contracts';

export const WIB_OFFSET_MS = 7 * 60 * 60 * 1000; // UTC+7
export const MAX_BOOKING_DAYS_AHEAD = 20; // Inclusive today + 20 = 21 calendar days
export const MAX_CONCURRENT_COURTS_PER_CUSTOMER = 3;
export const PENDING_CANCEL_WINDOW_MS = 2 * 60 * 60 * 1000; // 2 hours (exclusive)
export const LATE_TOLERANCE_MINUTES = 20;
export const MINIMUM_BOOKING_CHARGE = 20000;

export function formatIDR(amount: number): string {
  const safe = Math.round(Number.isFinite(amount) ? amount : 0);
  const abs = Math.abs(safe);
  const formatted = abs.toLocaleString('id-ID');
  return safe < 0 ? `-Rp${formatted}` : `Rp${formatted}`;
}

export function formatHourWIB(hour: number): string {
  return `${String(hour).padStart(2, '0')}:00`;
}

export function formatTimeRangeWIB(startHour: number, endHour: number): string {
  return `${formatHourWIB(startHour)}–${formatHourWIB(endHour)} WIB`;
}

/**
 * Returns YYYY-MM-DD in Asia/Jakarta (WIB, UTC+7).
 */
export function getWibDateString(date: Date = new Date()): string {
  const wib = new Date(date.getTime() + WIB_OFFSET_MS);
  const y = wib.getUTCFullYear();
  const m = String(wib.getUTCMonth() + 1).padStart(2, '0');
  const d = String(wib.getUTCDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function getWibHourNow(date: Date = new Date()): number {
  const wib = new Date(date.getTime() + WIB_OFFSET_MS);
  return wib.getUTCHours();
}

export function addDaysToWibDate(dateWib: string, days: number): string {
  const [y, m, d] = dateWib.split('-').map(Number);
  const utc = new Date(Date.UTC(y, m - 1, d + days));
  const yy = utc.getUTCFullYear();
  const mm = String(utc.getUTCMonth() + 1).padStart(2, '0');
  const dd = String(utc.getUTCDate()).padStart(2, '0');
  return `${yy}-${mm}-${dd}`;
}

export function wibDateHourToIsoUtc(dateWib: string, hour: number): string {
  const [y, m, d] = dateWib.split('-').map(Number);
  const utcMs = Date.UTC(y, m - 1, d, hour, 0, 0) - WIB_OFFSET_MS;
  return new Date(utcMs).toISOString();
}

export function getBookableDates(now: Date = new Date()): string[] {
  const today = getWibDateString(now);
  const dates: string[] = [];
  for (let i = 0; i <= MAX_BOOKING_DAYS_AHEAD; i++) {
    dates.push(addDaysToWibDate(today, i));
  }
  return dates;
}

export function formatIndonesianDate(dateWib: string, style: 'short' | 'long' = 'long'): string {
  const [y, m, d] = dateWib.split('-').map(Number);
  const date = new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
  return date.toLocaleDateString('id-ID', {
    weekday: style === 'short' ? 'short' : 'long',
    day: 'numeric',
    month: style === 'short' ? 'short' : 'long',
    year: style === 'short' ? undefined : 'numeric',
    timeZone: 'UTC',
  });
}

export function formatDateTimeWIB(iso: string): string {
  const date = new Date(iso);
  return (
    date.toLocaleString('id-ID', {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
      timeZone: 'Asia/Jakarta',
    }) + ' WIB'
  );
}

/**
 * Re-exported Single Source of Truth WhatsApp validation & URL helpers.
 */
export function normalizeWhatsApp(raw: string): string {
  return normalizeIndonesianPhoneE164(raw) ?? resolveOfficialWhatsAppNumber(raw);
}

export function isValidIndonesianWhatsApp(raw: string): boolean {
  return validateIndonesianWhatsApp(raw).valid;
}

/**
 * Builds external WhatsApp link WITHOUT any prefilled message text (v3.2 FINAL rule).
 */
export function buildWhatsAppLink(whatsappNumber?: string | null): string {
  return getWhatsAppUrl(whatsappNumber);
}

export function calculateBookingTotal(
  hours: number,
  hourlyRate: number,
  minimumBookingCharge: number = MINIMUM_BOOKING_CHARGE
): number {
  const safeHours = Math.max(1, Math.floor(hours));
  const enforcedMin = Math.max(MINIMUM_BOOKING_CHARGE, minimumBookingCharge);
  return Math.max(enforcedMin, safeHours * hourlyRate);
}

export function rangesOverlap(
  aStart: number,
  aEnd: number,
  bStart: number,
  bEnd: number
): boolean {
  return aStart < bEnd && bStart < aEnd;
}

export function isBlockingReservationStatus(status: ReservationStatus): boolean {
  return status === 'PENDING_APPROVAL' || status === 'APPROVED';
}

export function getCancelEligibility(
  booking: Pick<Booking, 'reservation_status' | 'session_status' | 'created_at' | 'start_at'>,
  now: Date = new Date()
): CancelEligibility {
  const nowMs = now.getTime();
  const createdMs = new Date(booking.created_at).getTime();
  const startMs = new Date(booking.start_at).getTime();

  if (booking.reservation_status === 'PENDING_APPROVAL') {
    const deadlineMs = Math.min(createdMs + PENDING_CANCEL_WINDOW_MS, startMs);
    if (nowMs < deadlineMs) {
      return {
        can_cancel: true,
        reason: 'Dapat dibatalkan sebelum 2 jam sejak pemesanan dan sebelum jadwal mulai.',
        deadline_iso: new Date(deadlineMs).toISOString(),
      };
    }
    return {
      can_cancel: false,
      reason: 'Batas waktu pembatalan mandiri (2 jam sejak submit) telah berakhir.',
      deadline_iso: new Date(deadlineMs).toISOString(),
    };
  }

  if (booking.reservation_status === 'APPROVED') {
    if (booking.session_status !== 'NOT_STARTED') {
      return {
        can_cancel: false,
        reason: 'Sesi sudah dimulai. Hubungi admin GOR untuk penanganan operasional.',
        deadline_iso: booking.start_at,
      };
    }
    if (nowMs < startMs) {
      return {
        can_cancel: true,
        reason: 'Dapat dibatalkan sebelum jadwal mulai dan selama sesi belum berjalan.',
        deadline_iso: booking.start_at,
      };
    }
    return {
      can_cancel: false,
      reason: 'Jadwal sudah dimulai. Hubungi admin GOR untuk penanganan.',
      deadline_iso: booking.start_at,
    };
  }

  return {
    can_cancel: false,
    reason: 'Booking tidak dalam status yang dapat dibatalkan.',
    deadline_iso: null,
  };
}

export function getCourtOccupancyAtHour(
  courtId: string,
  dateWib: string,
  hour: number,
  bookings: Booking[],
  blocks: MaintenanceBlock[]
): CourtOccupancy {
  const hasBlock = blocks.some(
    (b) => b.court_id === courtId && blockOverlaps(b, dateWib, hour, hour + 1)
  );
  if (hasBlock) return 'MAINTENANCE';

  const activeSession = bookings.find(
    (bk) =>
      bk.court_id === courtId &&
      bk.date_wib === dateWib &&
      isBlockingReservationStatus(bk.reservation_status) &&
      bk.session_status === 'ACTIVE' &&
      hour >= bk.start_hour &&
      hour < bk.end_hour
  );
  if (activeSession) return 'SEDANG_DIPAKAI';

  const reserved = bookings.find(
    (bk) =>
      bk.court_id === courtId &&
      bk.date_wib === dateWib &&
      isBlockingReservationStatus(bk.reservation_status) &&
      hour >= bk.start_hour &&
      hour < bk.end_hour
  );
  if (reserved) return 'DIPESAN';

  return 'KOSONG';
}

export function getMaxAvailableDuration(
  courtId: string,
  dateWib: string,
  startHour: number,
  closeHour: number,
  bookings: Booking[],
  blocks: MaintenanceBlock[]
): number {
  let duration = 0;
  for (let h = startHour; h < closeHour; h++) {
    const occ = getCourtOccupancyAtHour(courtId, dateWib, h, bookings, blocks);
    if (occ === 'KOSONG') {
      duration++;
    } else {
      break;
    }
  }
  return duration;
}

export function getReservationStatusLabel(status: ReservationStatus): string {
  switch (status) {
    case 'PENDING_APPROVAL':
      return 'Menunggu Konfirmasi';
    case 'APPROVED':
      return 'Disetujui';
    case 'REJECTED':
      return 'Ditolak';
    case 'CANCELLED':
      return 'Dibatalkan';
    case 'EXPIRED':
      return 'Kedaluwarsa';
    case 'NO_SHOW':
      return 'Tidak Hadir';
  }
}

export function getSessionStatusLabel(status: SessionStatus): string {
  switch (status) {
    case 'NOT_STARTED':
      return 'Belum Mulai';
    case 'ACTIVE':
      return 'Sedang Bermain';
    case 'ENDED':
      return 'Selesai';
  }
}

export function getPaymentStatusLabel(status: PaymentStatus): string {
  return status === 'PAID' ? 'Lunas' : 'Belum Dibayar';
}

export function getOrderStatusLabel(status: OrderStatus): string {
  switch (status) {
    case 'MENUNGGU':
      return 'Menunggu';
    case 'DIPROSES':
      return 'Diproses';
    case 'SELESAI':
      return 'Selesai';
    case 'CANCEL':
      return 'Dibatalkan';
  }
}

export function getOccupancyLabel(occ: CourtOccupancy): string {
  switch (occ) {
    case 'KOSONG':
      return 'Kosong';
    case 'DIPESAN':
      return 'Dipesan';
    case 'SEDANG_DIPAKAI':
      return 'Sedang Dipakai';
    case 'MAINTENANCE':
      return 'Perawatan';
  }
}

export function isEventVisible(
  startDate: string | null,
  endDate: string | null,
  todayWib: string
): boolean {
  return !!startDate && !!endDate && isCalendarDate(startDate) && isCalendarDate(endDate) &&
    isCalendarDate(todayWib) && startDate <= todayWib && todayWib <= endDate;
}

export function generatePublicBookingRef(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let suffix = '';
  for (let i = 0; i < 6; i++) {
    suffix += chars[Math.floor(Math.random() * chars.length)];
  }
  return `GA-${suffix}`;
}

export function generatePublicOrderId(courtId: string): string {
  const cleanCourt = courtId.padStart(2, '0');
  const timePart = String(Date.now()).slice(-7);
  const randPart = String(Math.floor(10000 + Math.random() * 90000));
  return `[${cleanCourt}]${timePart}${randPart}`;
}

export function blockOverlaps(block: MaintenanceBlock, dateWib: string, startHour: number, endHour: number): boolean {
  return Date.parse(block.start_at) < Date.parse(wibDateHourToIsoUtc(dateWib, endHour)) &&
    Date.parse(block.end_at) > Date.parse(wibDateHourToIsoUtc(dateWib, startHour));
}
