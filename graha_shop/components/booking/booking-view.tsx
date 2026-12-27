'use client';

import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import Link from 'next/link';
import { motion } from 'motion/react';
import {
  AlertCircle,
  CheckCircle2,
  ChevronRight,
  RefreshCw,
} from 'lucide-react';
import { formatAdminPhoneDisplay, getWhatsAppUrl } from '@/lib/config/contact';
import {
  formatHourWIB,
  formatIDR,
  formatIndonesianDate,
  formatTimeRangeWIB,
  getBookableDates,
} from '@/lib/domain/rules';
import { validateIndonesianWhatsApp } from '@/lib/validation/phone';
import { SiteShell } from '@/components/ui/site-shell';
import type {
  BookingHistoryItem,
  BookingQuote,
  Court,
  SanitizedScheduleSlot,
  WebsiteSettings,
} from '@/types/contracts';

interface ScheduleResponse {
  date_wib: string;
  today_wib: string;
  max_date_wib: string;
  current_hour_wib: number;
  open_hour: number;
  close_hour: number;
  hourly_rate: number;
  minimum_booking_charge: number;
  courts: Court[];
  slots: SanitizedScheduleSlot[];
}

interface BookingViewProps {
  initialSettings: WebsiteSettings;
  initialTodayWib: string;
}

export function BookingView({ initialSettings, initialTodayWib }: BookingViewProps) {
  const dates = useMemo(() => {
    const [y, m, d] = initialTodayWib.split('-').map(Number);
    const base = new Date(Date.UTC(y, m - 1, d, 5, 0, 0));
    return getBookableDates(base);
  }, [initialTodayWib]);

  const [selectedDate, setSelectedDate] = useState(initialTodayWib);
  const [schedule, setSchedule] = useState<ScheduleResponse | null>(null);
  const [loadingSchedule, setLoadingSchedule] = useState(true);
  const [scheduleError, setScheduleError] = useState<string | null>(null);

  const [selectedCourt, setSelectedCourt] = useState<string>('01');
  const [selectedStartHour, setSelectedStartHour] = useState<number | null>(null);
  const [selectedDuration, setSelectedDuration] = useState<number>(2);

  const [quote, setQuote] = useState<BookingQuote | null>(null);
  const [loadingQuote, setLoadingQuote] = useState(false);
  const [quoteError, setQuoteError] = useState<string | null>(null);

  const [webTest, setWebTest] = useState(false);
  const [testCode, setTestCode] = useState('');
  useEffect(() => { setWebTest(new URLSearchParams(window.location.search).get('test') === '1'); }, []);
  const [customerName, setCustomerName] = useState('');
  const [nameError, setNameError] = useState<string | null>(null);
  const [whatsapp, setWhatsapp] = useState('');
  const [waTouched, setWaTouched] = useState(false);
  const [waError, setWaError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [confirmNewSessionFor, setConfirmNewSessionFor] = useState<string | null>(null);
  const [createdBooking, setCreatedBooking] = useState<BookingHistoryItem | null>(null);

  const nameInputRef = useRef<HTMLInputElement | null>(null);
  const waInputRef = useRef<HTMLInputElement | null>(null);
  const submitLockRef = useRef(false);
  const adminWaUrl = getWhatsAppUrl(initialSettings.whatsapp_number);
  const adminPhoneDisplay = formatAdminPhoneDisplay(initialSettings.whatsapp_number);

  const loadSchedule = useCallback(async (dateWib: string) => {
    setLoadingSchedule(true);
    setScheduleError(null);
    try {
      const res = await fetch(`/api/public/schedule?date=${encodeURIComponent(dateWib)}`, {
        cache: 'no-store',
      });
      const json = await res.json();
      if (!res.ok) throw new Error(json.error || 'Gagal memuat jadwal.');
      setSchedule(json as ScheduleResponse);
    } catch (err) {
      setScheduleError(err instanceof Error ? err.message : 'Gagal memuat jadwal lapangan.');
    } finally {
      setLoadingSchedule(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    let busy = false;
    const run = async () => {
      if (busy || document.hidden) return;
      busy = true;
      try {
        const res = await fetch(`/api/public/schedule?date=${encodeURIComponent(selectedDate)}`, {
          cache: 'no-store',
        });
        const json = await res.json();
        if (!active) return;
        if (!res.ok) throw new Error(json.error || 'Gagal memuat jadwal.');
        setSchedule(json as ScheduleResponse);
        setScheduleError(null);
      } catch (err) {
        if (active) {
          setScheduleError(err instanceof Error ? err.message : 'Gagal memuat jadwal lapangan.');
        }
      } finally {
        busy = false;
        if (active) setLoadingSchedule(false);
      }
    };
    void run();
    const timer = window.setInterval(run, 15000);
    window.addEventListener("focus", run);
    document.addEventListener("visibilitychange", run);
    return () => {
      active = false;
      window.clearInterval(timer);
      window.removeEventListener("focus", run);
      document.removeEventListener("visibilitychange", run);
    };
  }, [selectedDate]);

  const hours = useMemo(() => {
    if (!schedule) return [];
    const list: number[] = [];
    for (let h = schedule.open_hour; h < schedule.close_hour; h++) {
      list.push(h);
    }
    return list;
  }, [schedule]);

  const getSlotStatus = useCallback(
    (courtId: string, hour: number): { status: 'KOSONG' | 'DIPESAN' | 'SEDANG_DIPAKAI' | 'MAINTENANCE' | 'LEWAT'; label: string } => {
      if (!schedule) return { status: 'KOSONG', label: 'Kosong' };
      if (schedule.date_wib === schedule.today_wib && hour <= schedule.current_hour_wib) {
        return { status: 'LEWAT', label: 'Lewat' };
      }
      const match = schedule.slots.find(
        (s) => s.court_id === courtId && hour >= s.start_hour && hour < s.end_hour
      );
      if (!match) return { status: 'KOSONG', label: 'Kosong' };
      return { status: match.status, label: match.label };
    },
    [schedule]
  );

  const maxConsecutive = useMemo(() => {
    if (!schedule || selectedStartHour === null) return 0;
    let count = 0;
    for (let h = selectedStartHour; h < schedule.close_hour; h++) {
      if (getSlotStatus(selectedCourt, h).status === 'KOSONG') {
        count++;
      } else {
        break;
      }
    }
    return count;
  }, [schedule, selectedCourt, selectedStartHour, getSlotStatus]);

  useEffect(() => {
    if (selectedStartHour === null || maxConsecutive === 0) return;
    const clampedDuration = Math.min(Math.max(1, selectedDuration), maxConsecutive);

    let cancelled = false;
    const fetchQuote = async () => {
      try {
        const res = await fetch('/api/guest/bookings/quote', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({
            court_id: selectedCourt,
            date_wib: selectedDate,
            start_hour: selectedStartHour,
            duration_hours: clampedDuration,
          }),
        });
        const json = await res.json();
        if (!res.ok) throw new Error(json.error || 'Gagal menghitung tarif.');
        if (!cancelled) {
          setQuote(json as BookingQuote);
          setQuoteError(null);
        }
      } catch (err) {
        if (!cancelled) {
          setQuote(null);
          setQuoteError(err instanceof Error ? err.message : 'Gagal menghitung tarif.');
        }
      } finally {
        if (!cancelled) setLoadingQuote(false);
      }
    };

    void fetchQuote();
    return () => {
      cancelled = true;
    };
  }, [selectedCourt, selectedDate, selectedStartHour, selectedDuration, maxConsecutive]);

  const handleSelectSlot = (courtId: string, hour: number) => {
    const info = getSlotStatus(courtId, hour);
    if (info.status !== 'KOSONG') return;
    const nextMax = schedule
      ? (() => {
          let c = 0;
          for (let h = hour; h < schedule.close_hour; h++) {
            if (getSlotStatus(courtId, h).status === 'KOSONG') c++;
            else break;
          }
          return c;
        })()
      : 1;
    setSelectedCourt(courtId);
    setSelectedStartHour(hour);
    setSelectedDuration((prev) => Math.min(Math.max(1, prev), Math.max(1, nextMax)));
    setLoadingQuote(true);
    setQuoteError(null);
    setSubmitError(null);
    setCreatedBooking(null);
  };

  const handleWhatsappChange = (value: string) => {
    setWhatsapp(value);
    setConfirmNewSessionFor(null);
    setSubmitError(null);
    if (waTouched || waError) {
      const result = validateIndonesianWhatsApp(value);
      setWaError(result.valid ? null : result.error);
    }
  };

  const handleWhatsappBlur = () => {
    if (!whatsapp.trim() && !waTouched) return;
    setWaTouched(true);
    const result = validateIndonesianWhatsApp(whatsapp);
    setWaError(result.valid ? null : result.error);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!quote || submitLockRef.current || submitting) return;

    const isTestRequest = webTest || new URLSearchParams(window.location.search).get('test') === '1';
    if (isTestRequest && !/^[a-f0-9]{32}$/.test(testCode.trim())) {
      setSubmitError('Masukkan kode uji sekali pakai dari Graha Admin. Booking uji tidak akan dibuat tanpa kode yang valid.');
      return;
    }
    // Validate name first
    const cleanName = customerName.trim();
    if (cleanName.length < 2) {
      setNameError('Nama lengkap minimal 2 karakter.');
      nameInputRef.current?.focus();
      return;
    }
    setNameError(null);

    // Strict Indonesian mobile WhatsApp validation (libphonenumber-js/max)
    setWaTouched(true);
    const waValidation = validateIndonesianWhatsApp(whatsapp);
    if (!waValidation.valid || !waValidation.e164) {
      setWaError(waValidation.error || 'Masukkan nomor WhatsApp Indonesia yang valid.');
      waInputRef.current?.focus();
      return;
    }
    setWaError(null);

    submitLockRef.current = true;
    setSubmitting(true);
    setSubmitError(null);

    try {
      const res = await fetch('/api/guest/bookings', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Requested-With': 'GrahaShop',
        },
        body: JSON.stringify({
          court_id: quote.court_id,
          date_wib: quote.date_wib,
          start_hour: quote.start_hour,
          duration_hours: quote.duration_hours,
          customer_name: cleanName,
          whatsapp: waValidation.e164,
          ...(confirmNewSessionFor === waValidation.e164 ? { start_new_session: true } : {}),
          ...(isTestRequest ? { test_code: testCode.trim() } : {}),
        }),
      });
      const json = await res.json();
      if (!res.ok) {
        if (res.status === 409 && json.code === 'SESSION_PHONE_CHANGED') {
          setConfirmNewSessionFor(waValidation.e164);
          return;
        }
        if (json.field === 'whatsapp') {
          setWaError(json.error || 'Masukkan nomor WhatsApp Indonesia yang valid.');
          waInputRef.current?.focus();
          return;
        }
        if (json.field === 'customer_name') {
          setNameError(json.error || 'Nama lengkap tidak valid.');
          nameInputRef.current?.focus();
          return;
        }
        throw new Error(json.error || 'Gagal mengirim booking.');
      }
      setCreatedBooking(json.booking as BookingHistoryItem);
      setTestCode('');
      setConfirmNewSessionFor(null);
      setSelectedStartHour(null);
      setQuote(null);
      setWhatsapp('');
      setWaTouched(false);
      setWaError(null);
      await loadSchedule(selectedDate);
    } catch (err) {
      setSubmitError(err instanceof Error ? err.message : 'Terjadi kesalahan saat submit booking.');
      await loadSchedule(selectedDate);
    } finally {
      submitLockRef.current = false;
      setSubmitting(false);
    }
  };

  return (
    <SiteShell settings={initialSettings}>
      <div className="max-w-6xl mx-auto px-4 md:px-6 pt-6 md:pt-8">
        <div className="mb-6">
          <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[#18181B]">
            Booking Lapangan
          </h1>
          <p className="mt-1.5 text-sm text-[#52525B]">
            Pilih tanggal (hari ini hingga 20 hari ke depan), lapangan, dan jam bermain. Reservasi langsung tercatat tanpa pembayaran online.
          </p>
        </div>

        {/* Success Receipt Card */}
        {createdBooking && (
          <motion.div
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            className="mb-8 p-6 rounded-3xl bg-white border border-[#399873]/40"
          >
            <div className="flex items-start gap-3">
              <CheckCircle2 className="w-6 h-6 text-[#399873] shrink-0 mt-0.5" />
              <div className="flex-1 min-w-0">
                <h2 className="text-lg font-bold text-[#18181B]">
                  Booking berhasil dikirim ({createdBooking.public_ref})
                </h2>
                <p className="mt-1 text-sm text-[#52525B]">
                  Lapangan {createdBooking.court_id} · {formatIndonesianDate(createdBooking.date_wib, 'long')} · {formatTimeRangeWIB(createdBooking.start_hour, createdBooking.end_hour)}
                </p>
                <p className="mt-2 text-sm text-[#18181B]">
                  Total: <strong className="font-mono tabular-nums">{formatIDR(createdBooking.total_amount)}</strong> · Bayar langsung di GOR setelah bermain.
                </p>
                <p className="mt-1.5 text-xs text-[#52525B]">
                  Status saat ini: Menunggu Konfirmasi Admin. Anda dapat membatalkan secara mandiri dalam batas 2 jam sejak pemesanan (dan sebelum jadwal mulai).
                </p>
                <div className="mt-4 flex flex-wrap gap-3">
                  <Link
                    href="/history"
                    className="inline-flex items-center gap-1.5 min-h-[44px] px-5 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] text-white text-sm font-semibold"
                  >
                    <span>Lihat di Riwayat</span>
                    <ChevronRight className="w-4 h-4" />
                  </Link>
                  <button
                    type="button"
                    onClick={() => setCreatedBooking(null)}
                    className="min-h-[44px] px-4 rounded-xl bg-[#F5F7F8] hover:bg-[#E4E4E7] text-sm font-medium text-[#18181B]"
                  >
                    Buat Booking Lain
                  </button>
                </div>
              </div>
            </div>
          </motion.div>
        )}

        {/* Date Picker Strip */}
        <section className="mb-6">
          <p className="text-xs font-medium text-[#52525B] mb-2.5">
            1. Pilih Tanggal (WIB)
          </p>
          <div className="flex gap-2 overflow-x-auto pb-2 -mx-1 px-1">
            {dates.map((d, idx) => {
              const active = d === selectedDate;
              const dayShort = formatIndonesianDate(d, 'short');
              return (
                <button
                  key={d}
                  type="button"
                  onClick={() => {
                    if (d !== selectedDate) {
                      setLoadingSchedule(true);
                      setSelectedDate(d);
                      setSelectedStartHour(null);
                      setQuote(null);
                      setQuoteError(null);
                    }
                  }}
                  className={`min-h-[52px] min-w-[84px] px-3 py-2 rounded-2xl border text-left shrink-0 transition-colors duration-150 ${
                    active
                      ? 'bg-[#399873] border-[#399873] text-white'
                      : 'bg-white border-[#E4E4E7] text-[#18181B] hover:border-[#399873]/50'
                  }`}
                >
                  <span className={`block text-[11px] leading-none ${active ? 'text-white/85' : 'text-[#52525B]'}`}>
                    {idx === 0 ? 'Hari ini' : idx === 1 ? 'Besok' : `H+${idx}`}
                  </span>
                  <span className="block text-xs font-semibold mt-1.5 whitespace-nowrap">
                    {dayShort}
                  </span>
                </button>
              );
            })}
          </div>
        </section>

        {/* Main 2-Column Workspace */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Left: Court Schedule Selector */}
          <section className="lg:col-span-7 bg-white rounded-3xl border border-[#E4E4E7] p-4 sm:p-6">
            <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
              <div>
                <h2 className="text-base font-semibold text-[#18181B]">
                  2. Pilih Lapangan &amp; Jam Mulai
                </h2>
                <p className="text-xs text-[#52525B] mt-0.5">
                  {formatIndonesianDate(selectedDate, 'long')} · Klik slot Kosong untuk mulai
                </p>
              </div>
              <button
                type="button"
                onClick={() => loadSchedule(selectedDate)}
                disabled={loadingSchedule}
                className="inline-flex items-center gap-1.5 min-h-[38px] px-3 rounded-xl bg-[#F5F7F8] hover:bg-[#E7F4ED] text-xs font-medium text-[#18181B]"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${loadingSchedule ? 'animate-spin' : ''}`} />
                <span>Segarkan</span>
              </button>
            </div>

            {/* Court Tabs (mobile-friendly quick focus) */}
            <div className="grid grid-cols-3 sm:grid-cols-6 gap-2 mb-5">
              {(schedule?.courts || ['01', '02', '03', '04', '05', '06'].map((id) => ({ id, name: `Lapangan ${id}` }))).map(
                (court) => {
                  const active = selectedCourt === court.id;
                  return (
                    <button
                      key={court.id}
                      type="button"
                      onClick={() => {
                        setSelectedCourt(court.id);
                        setSelectedStartHour(null);
                        setQuote(null);
                      }}
                      className={`min-h-[44px] px-2 rounded-xl border text-xs font-semibold transition-colors whitespace-nowrap ${
                        active
                          ? 'bg-[#E7F4ED] border-[#399873] text-[#18181B]'
                          : 'bg-white border-[#E4E4E7] text-[#52525B] hover:text-[#18181B]'
                      }`}
                    >
                      Lap {court.id}
                    </button>
                  );
                }
              )}
            </div>

            {/* Status Legend (text labels, never color only) */}
            <div className="flex flex-wrap items-center gap-x-4 gap-y-1.5 text-xs text-[#52525B] pb-4 border-b border-[#E4E4E7]">
              <span>Keterangan:</span>
              <span className="text-[#399873] font-medium">Kosong (dapat dipilih)</span>
              <span aria-hidden="true">·</span>
              <span>Dipesan</span>
              <span aria-hidden="true">·</span>
              <span>Sedang Dipakai</span>
              <span aria-hidden="true">·</span>
              <span>Perawatan</span>
            </div>

            {loadingSchedule ? (
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5 pt-4">
                {Array.from({ length: 9 }).map((_, i) => (
                  <div key={i} className="h-14 rounded-xl bg-[#F5F7F8] animate-pulse" />
                ))}
              </div>
            ) : scheduleError ? (
              <div className="py-10 text-center space-y-3">
                <p className="text-sm text-[#52525B]">{scheduleError}</p>
                <button
                  type="button"
                  onClick={() => loadSchedule(selectedDate)}
                  className="min-h-[44px] px-5 rounded-xl bg-[#399873] text-white text-sm font-semibold"
                >
                  Coba Lagi
                </button>
              </div>
            ) : (
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2.5 pt-4">
                {hours.map((hour) => {
                  const info = getSlotStatus(selectedCourt, hour);
                  const isDisabled = info.status !== 'KOSONG';
                  const isInSelectedRange =
                    selectedStartHour !== null &&
                    quote !== null &&
                    hour >= quote.start_hour &&
                    hour < quote.end_hour;
                  const isStartSelected = selectedStartHour === hour;

                  return (
                    <button
                      key={hour}
                      type="button"
                      disabled={isDisabled}
                      onClick={() => handleSelectSlot(selectedCourt, hour)}
                      className={`min-h-[56px] px-3 py-2 rounded-xl border text-left transition-all duration-150 ${
                        isStartSelected || isInSelectedRange
                          ? 'bg-[#399873] border-[#399873] text-white'
                          : isDisabled
                            ? 'bg-[#F5F7F8] border-[#E4E4E7] text-[#A1A1AA] cursor-not-allowed'
                            : 'bg-white border-[#E4E4E7] text-[#18181B] hover:border-[#399873] hover:bg-[#E7F4ED]/40'
                      }`}
                    >
                      <span className="block text-sm font-mono font-semibold tabular-nums">
                        {formatHourWIB(hour)}
                      </span>
                      <span
                        className={`block text-[11px] mt-0.5 ${
                          isStartSelected || isInSelectedRange
                            ? 'text-white/90'
                            : isDisabled
                              ? 'text-[#52525B]'
                              : 'text-[#399873]'
                        }`}
                      >
                        {isStartSelected
                          ? 'Jam mulai'
                          : isInSelectedRange
                            ? 'Dipilih'
                            : info.label}
                      </span>
                    </button>
                  );
                })}
              </div>
            )}
          </section>

          {/* Right: Duration, Server Quote & Guest Submission */}
          <section className="lg:col-span-5 bg-white rounded-3xl border border-[#E4E4E7] p-5 sm:p-6 lg:sticky lg:top-20">
            <h2 className="text-base font-semibold text-[#18181B]">
              3. Ringkasan &amp; Data Pemesan
            </h2>

            {selectedStartHour === null ? (
              <div className="mt-4 py-8 px-4 rounded-2xl bg-[#F5F7F8] text-center">
                <p className="text-sm font-medium text-[#18181B]">
                  Belum ada jam yang dipilih
                </p>
                <p className="mt-1 text-xs text-[#52525B]">
                  Pilih salah satu slot bertanda Kosong pada Lapangan {selectedCourt} untuk melihat durasi dan total tarif dari server.
                </p>
              </div>
            ) : (
              <form onSubmit={handleSubmit} noValidate className="mt-4 space-y-5">
                {webTest && (
                  <div className="p-3 rounded-xl border border-amber-300 bg-amber-50 space-y-2">
                    <label htmlFor="graha-test-code" className="block text-sm font-semibold text-amber-900">Booking pengujian — khusus admin</label>
                    <input id="graha-test-code" type="password" autoComplete="off" spellCheck={false} value={testCode} onChange={e => setTestCode(e.target.value.trim().toLowerCase().slice(0,32))} disabled={submitting} className="w-full min-h-[44px] rounded-lg border border-amber-300 bg-white px-3 text-sm" placeholder="Kode uji dari Graha Admin" />
                    <p className="text-xs text-amber-900">Kode berlaku 15 menit dan sekali pakai. Slot tetap dipesan; data pengujian dikecualikan dari laporan resmi.</p>
                  </div>
                )}
                {/* Duration Buttons */}
                <div>
                  <label className="block text-xs font-medium text-[#52525B] mb-2">
                    Durasi Bermain (maks. {maxConsecutive} jam berurutan)
                  </label>
                  <div className="flex flex-wrap gap-2">
                    {Array.from({ length: Math.min(maxConsecutive, 8) }).map((_, idx) => {
                      const hrs = idx + 1;
                      const active = selectedDuration === hrs;
                      return (
                        <button
                          key={hrs}
                          type="button"
                          onClick={() => {
                            if (hrs !== selectedDuration) {
                              setLoadingQuote(true);
                              setSelectedDuration(hrs);
                            }
                          }}
                          className={`min-h-[44px] min-w-[68px] px-3 rounded-xl border text-xs font-semibold tabular-nums transition-colors ${
                            active
                              ? 'bg-[#399873] border-[#399873] text-white'
                              : 'bg-white border-[#E4E4E7] text-[#18181B] hover:border-[#399873]'
                          }`}
                        >
                          {hrs} jam
                        </button>
                      );
                    })}
                  </div>
                </div>

                {/* Server Quote Summary */}
                <div className="p-4 rounded-2xl bg-[#F5F7F8] space-y-2 text-sm">
                  <div className="flex justify-between gap-2">
                    <span className="text-[#52525B]">Lapangan</span>
                    <span className="font-semibold text-[#18181B]">Lapangan {selectedCourt}</span>
                  </div>
                  <div className="flex justify-between gap-2">
                    <span className="text-[#52525B]">Tanggal</span>
                    <span className="font-medium text-[#18181B] text-right">
                      {formatIndonesianDate(selectedDate, 'short')}
                    </span>
                  </div>
                  <div className="flex justify-between gap-2">
                    <span className="text-[#52525B]">Jadwal</span>
                    <span className="font-mono font-medium text-[#18181B] tabular-nums">
                      {quote
                        ? formatTimeRangeWIB(quote.start_hour, quote.end_hour)
                        : formatTimeRangeWIB(selectedStartHour, selectedStartHour + selectedDuration)}
                    </span>
                  </div>
                  <div className="pt-2.5 border-t border-[#E4E4E7] flex items-baseline justify-between gap-2">
                    <span className="font-semibold text-[#18181B]">Total Tagihan</span>
                    <span className="text-xl font-bold font-mono tabular-nums text-[#399873]">
                      {loadingQuote ? 'Menghitung...' : quote ? formatIDR(quote.total_amount) : '-'}
                    </span>
                  </div>
                  <p className="text-xs text-[#52525B] pt-1">
                    {quote
                      ? `Tarif ${formatIDR(quote.hourly_rate)}/jam · minimal ${formatIDR(quote.minimum_booking_charge)}. `
                      : ''}
                    Bayar di GOR setelah bermain. Tanpa pembayaran online.
                  </p>
                </div>

                {quoteError && (
                  <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs text-red-700 flex items-start gap-2">
                    <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                    <span>{quoteError}</span>
                  </div>
                )}

                {/* Guest Identity (Name + WA, NO Account/OTP) */}
                <div className="space-y-3.5">
                  <div>
                    <label htmlFor="booking-name" className="block text-xs font-medium text-[#18181B] mb-1.5">
                      Nama Lengkap
                    </label>
                    <input
                      ref={nameInputRef}
                      id="booking-name"
                      type="text"
                      autoComplete="name"
                      maxLength={80}
                      value={customerName}
                      onChange={(e) => {
                        setCustomerName(e.target.value);
                        if (nameError && e.target.value.trim().length >= 2) {
                          setNameError(null);
                        }
                      }}
                      aria-invalid={Boolean(nameError)}
                      aria-describedby={nameError ? 'booking-name-error' : undefined}
                      placeholder="Contoh: Budi Santoso"
                      className={`w-full min-h-[46px] px-3.5 rounded-xl bg-white border text-sm text-[#18181B] placeholder:text-[#A1A1AA] transition-colors ${
                        nameError ? 'border-red-400 focus:outline-red-500' : 'border-[#E4E4E7]'
                      }`}
                    />
                    {nameError && (
                      <p
                        id="booking-name-error"
                        role="alert"
                        className="mt-1.5 text-xs text-red-600"
                      >
                        {nameError}
                      </p>
                    )}
                  </div>
                  <div>
                    <label htmlFor="booking-wa" className="block text-xs font-medium text-[#18181B] mb-1.5">
                      Nomor WhatsApp
                    </label>
                    <input
                      ref={waInputRef}
                      id="booking-wa"
                      type="tel"
                      inputMode="tel"
                      autoComplete="tel"
                      maxLength={22}
                      value={whatsapp}
                      onChange={(e) => handleWhatsappChange(e.target.value)}
                      onBlur={handleWhatsappBlur}
                      aria-invalid={Boolean(waError)}
                      aria-describedby={waError ? 'booking-wa-error booking-wa-helper' : 'booking-wa-helper'}
                      placeholder="08xxxxxxxxxx"
                      className={`w-full min-h-[46px] px-3.5 rounded-xl bg-white border text-sm text-[#18181B] font-mono placeholder:font-sans placeholder:text-[#A1A1AA] transition-colors ${
                        waError ? 'border-red-400 focus:outline-red-500' : 'border-[#E4E4E7]'
                      }`}
                    />
                    {waError ? (
                      <p
                        id="booking-wa-error"
                        role="alert"
                        className="mt-1.5 text-xs text-red-600 flex items-start gap-1.5"
                      >
                        <AlertCircle className="w-3.5 h-3.5 shrink-0 mt-0.5" />
                        <span>{waError}</span>
                      </p>
                    ) : null}
                    <p id="booking-wa-helper" className="mt-1.5 text-[11px] text-[#52525B] leading-relaxed">
                      Gunakan nomor WhatsApp aktif agar admin dapat menghubungi Anda terkait booking. Tanpa login atau OTP.
                    </p>
                  </div>
                </div>

                {confirmNewSessionFor && (
                  <div role="status" className="p-4 rounded-xl bg-[#E7F4ED] border border-[#C8E4D5] text-sm text-[#18181B] space-y-2">
                    <p className="font-semibold">Booking dengan nomor WhatsApp baru?</p>
                    <p className="text-xs leading-relaxed text-[#52525B]">Kamu dapat melanjutkan tanpa membuka browser lain. Booking sebelumnya tetap tersimpan, tetapi riwayat sesi lama tidak dapat dibuka dari sesi baru. Jika masih memerlukan akses ke riwayat lama, gunakan nomor sebelumnya atau buka booking baru di browser terpisah.</p>
                    <button type="button" disabled={submitting} onClick={() => { setConfirmNewSessionFor(null); waInputRef.current?.focus(); }} className="min-h-[44px] underline text-xs font-semibold text-[#287355]">Gunakan nomor sebelumnya</button>
                  </div>
                )}

                {submitError && (
                  <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs text-red-700 space-y-1.5">
                    <div className="flex items-start gap-2">
                      <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                      <span>{submitError}</span>
                    </div>
                    <p className="pl-6">
                      Butuh bantuan?{' '}
                      <a
                        href={adminWaUrl}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="underline font-semibold"
                      >
                        Hubungi Admin ({adminPhoneDisplay})
                      </a>
                    </p>
                  </div>
                )}

                <button
                  type="submit"
                  disabled={submitting || loadingQuote || !quote}
                  className="w-full min-h-[48px] px-5 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] disabled:bg-[#E4E4E7] disabled:text-[#52525B] text-white text-sm font-semibold transition-colors"
                >
                  {submitting
                    ? 'Mengirim Booking...'
                    : confirmNewSessionFor ? 'Lanjut dengan Nomor Baru (Bayar di GOR)' : 'Kirim Booking (Bayar di GOR)'}
                </button>
              </form>
            )}
          </section>
        </div>
      </div>
    </SiteShell>
  );
}
