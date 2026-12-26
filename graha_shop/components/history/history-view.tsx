'use client';

import { useCallback, useEffect, useState } from 'react';
import Link from 'next/link';
import { Bell, KeyRound, RefreshCw } from 'lucide-react';
import { formatAdminPhoneDisplay, getWhatsAppUrl } from '@/lib/config/contact';
import {
  formatDateTimeWIB,
  formatIDR,
  formatIndonesianDate,
  formatTimeRangeWIB,
  getOrderStatusLabel,
  getPaymentStatusLabel,
  getReservationStatusLabel,
  getSessionStatusLabel,
} from '@/lib/domain/rules';
import { SiteShell } from '@/components/ui/site-shell';
import type {
  BookingHistoryItem,
  GuestNotification,
  ProductOrder,
  WebsiteSettings,
} from '@/types/contracts';

interface HistoryPayload {
  authenticated: boolean;
  customer_name: string | null;
  bookings: BookingHistoryItem[];
  orders: ProductOrder[];
  notifications: GuestNotification[];
  unread_count: number;
}

interface HistoryViewProps {
  initialSettings: WebsiteSettings;
}

export function HistoryView({ initialSettings }: HistoryViewProps) {
  const [tab, setTab] = useState<'BOOKING' | 'ORDER' | 'NOTIF'>('BOOKING');
  const [data, setData] = useState<HistoryPayload | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionMsg, setActionMsg] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);

  const [recoveryToken, setRecoveryToken] = useState('');
  const [recovering, setRecovering] = useState(false);

  const loadHistory = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await fetch('/api/guest/history', { cache: 'no-store' });
      const json = await res.json();
      if (!res.ok) throw new Error(json.error || 'Gagal memuat riwayat.');
      setData(json as HistoryPayload);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Koneksi terganggu.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    const run = async () => {
      try {
        const res = await fetch('/api/guest/history', { cache: 'no-store' });
        const json = await res.json();
        if (!active) return;
        if (!res.ok) throw new Error(json.error || 'Gagal memuat riwayat.');
        setData(json as HistoryPayload);
        setError(null);
      } catch (err) {
        if (active) {
          setError(err instanceof Error ? err.message : 'Koneksi terganggu.');
        }
      } finally {
        if (active) setLoading(false);
      }
    };
    void run();
    return () => {
      active = false;
    };
  }, []);

  const handleCancelBooking = async (bookingId: string) => {
    setBusyId(bookingId);
    setActionMsg(null);
    try {
      const res = await fetch(`/api/guest/bookings/${encodeURIComponent(bookingId)}/cancel`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Requested-With': 'GrahaShop',
        },
        body: JSON.stringify({ reason: 'Dibatalkan oleh pelanggan' }),
      });
      const json = await res.json();
      if (!res.ok) throw new Error(json.error || 'Tidak dapat membatalkan booking.');
      setActionMsg('Booking berhasil dibatalkan dan slot telah dilepas.');
      await loadHistory();
    } catch (err) {
      setActionMsg(err instanceof Error ? err.message : 'Gagal membatalkan.');
    } finally {
      setBusyId(null);
    }
  };

  const handleCancelOrder = async (orderId: string) => {
    setBusyId(orderId);
    setActionMsg(null);
    try {
      const res = await fetch(`/api/guest/orders/${encodeURIComponent(orderId)}/cancel`, {
        method: 'POST',
        headers: {
          'X-Requested-With': 'GrahaShop',
        },
      });
      const json = await res.json();
      if (!res.ok) throw new Error(json.error || 'Tidak dapat membatalkan pesanan.');
      setActionMsg('Pesanan berhasil dibatalkan.');
      await loadHistory();
    } catch (err) {
      setActionMsg(err instanceof Error ? err.message : 'Gagal membatalkan pesanan.');
    } finally {
      setBusyId(null);
    }
  };

  const handleMarkRead = async () => {
    await fetch('/api/guest/notifications/read', {
      method: 'POST',
      headers: { 'X-Requested-With': 'GrahaShop' },
    });
    await loadHistory();
  };

  const handleRecover = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!recoveryToken.trim()) return;
    setRecovering(true);
    setActionMsg(null);
    try {
      const res = await fetch('/api/guest/recover', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Requested-With': 'GrahaShop',
        },
        body: JSON.stringify({ recovery_token: recoveryToken.trim() }),
      });
      const json = await res.json();
      if (!res.ok) throw new Error(json.error || 'Token pemulihan tidak valid.');
      setRecoveryToken('');
      setActionMsg(`Sesi berhasil dipulihkan untuk ${json.customer_name}.`);
      await loadHistory();
    } catch (err) {
      setActionMsg(err instanceof Error ? err.message : 'Gagal memulihkan sesi.');
    } finally {
      setRecovering(false);
    }
  };

  return (
    <SiteShell settings={initialSettings} unreadNotifications={data?.unread_count || 0}>
      <div className="max-w-5xl mx-auto px-4 md:px-6 pt-6 md:pt-8 space-y-6">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[#18181B]">
              Riwayat &amp; Notifikasi
            </h1>
            <p className="mt-1 text-sm text-[#52525B]">
              {data?.authenticated
                ? `Terhubung sebagai ${data.customer_name} melalui sesi perangkat aman.`
                : 'Riwayat dilindungi token perangkat aman. Nomor booking atau WhatsApp tidak digunakan sebagai login.'}
            </p>
          </div>
          <button
            type="button"
            onClick={loadHistory}
            disabled={loading}
            className="inline-flex items-center gap-1.5 min-h-[40px] px-4 rounded-xl bg-white border border-[#E4E4E7] text-xs font-medium text-[#18181B]"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Segarkan</span>
          </button>
        </div>

        {actionMsg && (
          <div className="p-4 rounded-2xl bg-white border border-[#399873]/40 text-sm text-[#18181B]">
            {actionMsg}
          </div>
        )}

        {/* Navigation Tabs */}
        <div className="flex items-center gap-1 p-1 bg-white border border-[#E4E4E7] rounded-xl w-fit">
          <button
            type="button"
            onClick={() => setTab('BOOKING')}
            className={`min-h-[40px] px-4 rounded-lg text-xs font-semibold transition-colors ${
              tab === 'BOOKING' ? 'bg-[#399873] text-white' : 'text-[#52525B] hover:text-[#18181B]'
            }`}
          >
            Booking ({data?.bookings.length || 0})
          </button>
          <button
            type="button"
            onClick={() => setTab('ORDER')}
            className={`min-h-[40px] px-4 rounded-lg text-xs font-semibold transition-colors ${
              tab === 'ORDER' ? 'bg-[#399873] text-white' : 'text-[#52525B] hover:text-[#18181B]'
            }`}
          >
            Pesanan ({data?.orders.length || 0})
          </button>
          <button
            type="button"
            onClick={() => setTab('NOTIF')}
            className={`min-h-[40px] px-4 rounded-lg text-xs font-semibold transition-colors ${
              tab === 'NOTIF' ? 'bg-[#399873] text-white' : 'text-[#52525B] hover:text-[#18181B]'
            }`}
          >
            Notifikasi ({data?.unread_count || 0})
          </button>
        </div>

        {loading && !data ? (
          <div className="space-y-3">
            <div className="h-28 rounded-2xl bg-white border border-[#E4E4E7] animate-pulse" />
            <div className="h-28 rounded-2xl bg-white border border-[#E4E4E7] animate-pulse" />
          </div>
        ) : error ? (
          <div className="p-8 rounded-3xl bg-white border border-[#E4E4E7] text-center space-y-3">
            <p className="text-sm text-[#52525B]">{error}</p>
            <button
              type="button"
              onClick={loadHistory}
              className="min-h-[44px] px-5 rounded-xl bg-[#399873] text-white text-sm font-semibold"
            >
              Coba Lagi
            </button>
          </div>
        ) : (
          <>
            {tab === 'BOOKING' && (
              <div className="space-y-4">
                {!data?.bookings.length ? (
                  <div className="p-8 rounded-3xl bg-white border border-[#E4E4E7] text-center">
                    <p className="text-sm font-medium text-[#18181B]">
                      Belum ada riwayat booking pada perangkat ini.
                    </p>
                    <Link
                      href="/booking"
                      className="inline-flex items-center justify-center mt-4 min-h-[44px] px-5 rounded-xl bg-[#399873] text-white text-sm font-semibold"
                    >
                      Pesan Lapangan Sekarang
                    </Link>
                  </div>
                ) : (
                  data.bookings.map((bk) => (
                    <article
                      key={bk.id}
                      className="bg-white rounded-3xl border border-[#E4E4E7] p-5 sm:p-6 space-y-3"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-3">
                        <div>
                          <p className="text-xs font-mono text-[#52525B]">
                            {bk.public_ref} · Lapangan {bk.court_id}
                          </p>
                          <h2 className="mt-1 text-base font-bold text-[#18181B]">
                            {formatIndonesianDate(bk.date_wib, 'long')} · {formatTimeRangeWIB(bk.start_hour, bk.end_hour)}
                          </h2>
                        </div>
                        <span className="text-base font-bold font-mono tabular-nums text-[#18181B]">
                          {formatIDR(bk.total_amount)}
                        </span>
                      </div>

                      {/* Three separate statuses (v3.2 FINAL requirement) */}
                      <div className="text-xs text-[#52525B] flex flex-wrap gap-x-3 gap-y-1 pt-2 border-t border-[#E4E4E7]">
                        <span>
                          Reservasi: <strong className="text-[#18181B]">{getReservationStatusLabel(bk.reservation_status)}</strong>
                        </span>
                        <span aria-hidden="true">·</span>
                        <span>
                          Sesi: <strong className="text-[#18181B]">{getSessionStatusLabel(bk.session_status)}</strong>
                        </span>
                        <span aria-hidden="true">·</span>
                        <span>
                          Pembayaran: <strong className={bk.payment_status === 'PAID' ? 'text-[#399873]' : 'text-[#18181B]'}>{getPaymentStatusLabel(bk.payment_status)}</strong>
                        </span>
                      </div>

                      {bk.rejection_reason && (
                        <p className="text-xs text-red-700 bg-red-50 border border-red-200 rounded-xl p-3">
                          Alasan penolakan: {bk.rejection_reason}
                        </p>
                      )}

                      <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
                        <p className="text-xs text-[#52525B]">
                          {bk.cancel_eligibility.can_cancel
                            ? bk.cancel_eligibility.reason
                            : 'Pembayaran dilakukan langsung di GOR setelah bermain.'}
                        </p>
                        <div className="flex items-center gap-2">
                          {bk.session_status === 'ACTIVE' && bk.source === 'ONLINE' && (
                            <Link
                              href="/products"
                              className="inline-flex items-center min-h-[40px] px-4 rounded-xl bg-[#E7F4ED] text-[#18181B] text-xs font-semibold"
                            >
                              Pesan Kantin
                            </Link>
                          )}
                          {bk.cancel_eligibility.can_cancel && (
                            <button
                              type="button"
                              disabled={busyId === bk.id}
                              onClick={() => handleCancelBooking(bk.id)}
                              className="min-h-[40px] px-4 rounded-xl bg-white border border-[#E4E4E7] hover:border-red-300 hover:text-red-700 text-xs font-semibold text-[#18181B]"
                            >
                              {busyId === bk.id ? 'Membatalkan...' : 'Batalkan Booking'}
                            </button>
                          )}
                        </div>
                      </div>
                    </article>
                  ))
                )}
              </div>
            )}

            {tab === 'ORDER' && (
              <div className="space-y-4">
                {!data?.orders.length ? (
                  <div className="p-8 rounded-3xl bg-white border border-[#E4E4E7] text-center">
                    <p className="text-sm font-medium text-[#18181B]">
                      Belum ada pesanan produk.
                    </p>
                  </div>
                ) : (
                  data.orders.map((ord) => (
                    <article
                      key={ord.id}
                      className="bg-white rounded-3xl border border-[#E4E4E7] p-5 sm:p-6 space-y-3"
                    >
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <p className="text-xs font-mono text-[#52525B]">
                            {ord.public_order_id} · Antar ke Lapangan {ord.court_id}
                          </p>
                          <p className="mt-1 text-xs text-[#52525B]">
                            Status Order: <strong className="text-[#18181B]">{getOrderStatusLabel(ord.status)}</strong>
                            <span aria-hidden="true"> · </span>
                            Pembayaran: <strong className={ord.payment_status === 'PAID' ? 'text-[#399873]' : 'text-[#18181B]'}>{getPaymentStatusLabel(ord.payment_status)}</strong>
                          </p>
                        </div>
                        <span className="text-base font-bold font-mono tabular-nums text-[#18181B]">
                          {formatIDR(ord.total_amount)}
                        </span>
                      </div>

                      <div className="space-y-1.5 pt-2 border-t border-[#E4E4E7] text-sm">
                        {ord.items.map((item) => (
                          <div key={item.id} className="flex items-center justify-between gap-3">
                            <span
                              className={
                                item.item_status === 'CANCELLED'
                                  ? 'line-through text-[#A1A1AA]'
                                  : 'text-[#18181B]'
                              }
                            >
                              {item.quantity}× {item.product_name_snapshot}
                              {item.item_status === 'CANCELLED' && item.cancel_reason
                                ? ` (${item.cancel_reason})`
                                : ''}
                            </span>
                            <span className="font-mono text-xs tabular-nums text-[#52525B]">
                              {formatIDR(item.subtotal)}
                            </span>
                          </div>
                        ))}
                      </div>

                      {ord.status === 'MENUNGGU' && (
                        <div className="flex justify-end pt-2">
                          <button
                            type="button"
                            disabled={busyId === ord.id}
                            onClick={() => handleCancelOrder(ord.id)}
                            className="min-h-[40px] px-4 rounded-xl bg-white border border-[#E4E4E7] hover:border-red-300 hover:text-red-700 text-xs font-semibold text-[#18181B]"
                          >
                            {busyId === ord.id ? 'Membatalkan...' : 'Batalkan Pesanan'}
                          </button>
                        </div>
                      )}
                    </article>
                  ))
                )}
              </div>
            )}

            {tab === 'NOTIF' && (
              <div className="bg-white rounded-3xl border border-[#E4E4E7] p-5 sm:p-6">
                <div className="flex items-center justify-between pb-4 border-b border-[#E4E4E7]">
                  <h2 className="text-sm font-semibold text-[#18181B] inline-flex items-center gap-2">
                    <Bell className="w-4 h-4 text-[#399873]" />
                    <span>Pemberitahuan Dalam Website</span>
                  </h2>
                  {(data?.unread_count || 0) > 0 && (
                    <button
                      type="button"
                      onClick={handleMarkRead}
                      className="text-xs font-semibold text-[#399873] hover:underline"
                    >
                      Tandai semua dibaca
                    </button>
                  )}
                </div>
                {!data?.notifications.length ? (
                  <p className="py-8 text-center text-sm text-[#52525B]">
                    Belum ada notifikasi.
                  </p>
                ) : (
                  <div className="divide-y divide-[#E4E4E7]">
                    {data.notifications.map((n) => (
                      <div key={n.id} className={`py-4 ${n.read_at ? 'opacity-75' : ''}`}>
                        <div className="flex items-baseline justify-between gap-2">
                          <p className="text-sm font-semibold text-[#18181B]">{n.title}</p>
                          <span className="text-[11px] text-[#52525B] whitespace-nowrap">
                            {formatDateTimeWIB(n.created_at)}
                          </span>
                        </div>
                        <p className="mt-1 text-xs text-[#52525B] leading-relaxed">{n.message}</p>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}
          </>
        )}

        {/* Recovery via Admin-Issued Token (v3.2 §4) */}
        <section className="bg-white rounded-3xl border border-[#E4E4E7] p-5 sm:p-6">
          <div className="flex items-start gap-3">
            <KeyRound className="w-5 h-5 text-[#399873] shrink-0 mt-0.5" />
            <div className="flex-1 min-w-0">
              <h2 className="text-sm font-semibold text-[#18181B]">
                Pulihkan Riwayat di Perangkat Baru
              </h2>
              <p className="mt-1 text-xs text-[#52525B] leading-relaxed">
                Jika Anda mengganti browser atau HP,{' '}
                <a
                  href={getWhatsAppUrl(initialSettings.whatsapp_number)}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="text-[#399873] font-semibold hover:underline"
                >
                  hubungi admin GOR ({formatAdminPhoneDisplay(initialSettings.whatsapp_number)})
                </a>{' '}
                untuk verifikasi kepemilikan nomor WhatsApp dan mendapatkan token pemulihan sekali pakai.
              </p>
              <form onSubmit={handleRecover} className="mt-4 flex flex-col sm:flex-row gap-2.5">
                <input
                  type="text"
                  value={recoveryToken}
                  onChange={(e) => setRecoveryToken(e.target.value)}
                  placeholder="Masukkan token pemulihan (GRH-...)"
                  className="flex-1 min-h-[44px] px-3.5 rounded-xl bg-[#F5F7F8] border border-[#E4E4E7] text-sm font-mono text-[#18181B]"
                />
                <button
                  type="submit"
                  disabled={recovering || !recoveryToken.trim()}
                  className="min-h-[44px] px-5 rounded-xl bg-[#18181B] hover:bg-[#27272A] disabled:bg-[#E4E4E7] disabled:text-[#52525B] text-white text-sm font-semibold whitespace-nowrap"
                >
                  {recovering ? 'Memulihkan...' : 'Pulihkan Sesi'}
                </button>
              </form>
            </div>
          </div>
        </section>
      </div>
    </SiteShell>
  );
}
