'use client';

import { useCallback, useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { motion, AnimatePresence } from 'motion/react';
import { ArrowRight, ExternalLink, RefreshCw, X } from 'lucide-react';
import { getWhatsAppUrl } from '@/lib/config/contact';
import {
  formatHourWIB,
  formatIDR,
  formatIndonesianDate,
} from '@/lib/domain/rules';
import { MediaFrame } from '@/components/ui/media-frame';
import { SiteShell } from '@/components/ui/site-shell';
import type { ContentItem, PublicBootstrapData } from '@/types/contracts';

interface HomeViewProps {
  initialData: PublicBootstrapData;
}

export function HomeView({ initialData }: HomeViewProps) {
  const [data, setData] = useState<PublicBootstrapData>(initialData);
  const [selectedItem, setSelectedItem] = useState<ContentItem | null>(null);
  const [refreshError, setRefreshError] = useState<string | null>(null);
  const [reloading, setReloading] = useState(false);

  const { settings, events, services } = data;
  const waHref = getWhatsAppUrl(settings.whatsapp_number);
  const hasEvents = events.length > 0;
  const hasServices = services.length > 0;
  const showEventAndServices = hasEvents || hasServices;

  const refreshing = useRef(false);
  const refreshContent = useCallback(async () => {
    if (refreshing.current) return;
    refreshing.current = true;
    setReloading(true);
    setRefreshError(null);
    try {
      const res = await fetch('/api/public/bootstrap', { cache: 'no-store' });
      if (!res.ok) throw new Error('Gagal memuat ulang informasi GOR.');
      const next = (await res.json()) as PublicBootstrapData;
      setData(next);
      setSelectedItem(previous => previous ? [...next.events, ...next.services].find(item => item.id === previous.id) ?? null : null);
    } catch (err) {
      setRefreshError(err instanceof Error ? err.message : 'Koneksi terganggu.');
    } finally {
      refreshing.current = false;
      setReloading(false);
    }
  }, []);

  useEffect(() => {
    const refresh = () => { if (!document.hidden) void refreshContent(); };
    const timer = window.setInterval(refresh, 30000);
    window.addEventListener("focus", refresh);
    document.addEventListener("visibilitychange", refresh);
    return () => { window.clearInterval(timer); window.removeEventListener("focus", refresh); document.removeEventListener("visibilitychange", refresh); };
  }, [refreshContent]);

  return (
    <SiteShell settings={settings}>
      <div className="max-w-6xl mx-auto px-4 md:px-6">
        {/* Hero Split — items-stretch for balanced desktop geometry */}
        <section className="pt-6 md:pt-10 pb-8 md:pb-12">
          <motion.div
            initial={{ opacity: 0, y: 12 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.28, ease: [0.16, 1, 0.3, 1] }}
            className="grid grid-cols-1 lg:grid-cols-12 gap-6 lg:gap-8 items-stretch"
          >
            {/* Copy Column */}
            <div className="lg:col-span-5 flex flex-col justify-center bg-white rounded-3xl p-6 sm:p-8 border border-[#E4E4E7]">
              <p className="text-xs font-medium text-[#52525B] mb-3">
                {settings.venue_name} · Sokosari
              </p>
              <h1
                className="text-[clamp(1.85rem,3.6vw,2.75rem)] font-bold leading-[1.12] tracking-tight text-[#18181B]"
                style={{ textWrap: 'balance' }}
              >
                {settings.hero_title}
              </h1>
              <p className="mt-4 text-[15px] leading-relaxed text-[#52525B] max-w-[44ch]">
                {settings.hero_greeting}
              </p>
              <div className="mt-7 flex flex-col sm:flex-row sm:items-center gap-3">
                <Link
                  href="/booking"
                  className="inline-flex items-center justify-center gap-2 min-h-[48px] px-6 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] active:scale-[0.98] text-white text-sm font-semibold transition-all duration-150 whitespace-nowrap"
                >
                  <span>Booking Lapangan</span>
                  <ArrowRight className="w-4 h-4" />
                </Link>
                <a
                  href={waHref}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center justify-center gap-1.5 min-h-[48px] px-5 rounded-xl bg-[#F5F7F8] hover:bg-[#E7F4ED] text-[#18181B] text-sm font-medium transition-colors duration-150 whitespace-nowrap"
                >
                  <span>Hubungi Admin</span>
                  <ExternalLink className="w-3.5 h-3.5 text-[#52525B]" />
                </a>
              </div>
            </div>

            {/* Hero Photography Column */}
            <div className="lg:col-span-7 overflow-hidden rounded-3xl border border-[#E4E4E7] bg-white">
              <MediaFrame
                src={settings.hero_image_url}
                alt={settings.venue_name}
                aspectClass="aspect-[16/10] lg:aspect-auto lg:h-full lg:min-h-[380px]"
                fallbackVariant="court"
                priority
              />
            </div>
          </motion.div>

          {/* 4-Column Quick Facts Strip (full-width row below hero split) */}
          <div className="mt-6 grid grid-cols-2 lg:grid-cols-4 gap-px bg-[#E4E4E7] rounded-2xl overflow-hidden border border-[#E4E4E7]">
            <div className="bg-white px-5 py-4">
              <p className="text-xs text-[#52525B]">Jam Operasional</p>
              <p className="mt-1 text-base font-semibold text-[#18181B] tabular-nums">
                {formatHourWIB(settings.open_hour)}–{formatHourWIB(settings.close_hour)} WIB
              </p>
            </div>
            <div className="bg-white px-5 py-4">
              <p className="text-xs text-[#52525B]">Lapangan Tersedia</p>
              <p className="mt-1 text-base font-semibold text-[#18181B] tabular-nums">
                6 Lapangan (01–06)
              </p>
            </div>
            <div className="bg-white px-5 py-4">
              <p className="text-xs text-[#52525B]">Tarif 1–2 Jam / Lebih</p>
              <p className="mt-1 text-base font-semibold text-[#18181B] tabular-nums">
                {formatIDR(settings.minimum_booking_charge)} · +{formatIDR(settings.hourly_rate)}/jam
              </p>
            </div>
            <div className="bg-white px-5 py-4">
              <p className="text-xs text-[#52525B]">Pembayaran</p>
              <p className="mt-1 text-base font-semibold text-[#18181B]">
                Bayar di GOR
              </p>
            </div>
          </div>
        </section>

        {/* Fasilitas & Aturan Singkat */}
        <section className="py-8 md:py-10 border-t border-[#E4E4E7]">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
            <div className="lg:col-span-5">
              <h2 className="text-2xl font-bold tracking-tight text-[#18181B]">
                Fasilitas &amp; Cara Main
              </h2>
              <p className="mt-3 text-[15px] leading-relaxed text-[#52525B]">
                {settings.venue_description}
              </p>
            </div>
            <div className="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 gap-x-8 gap-y-5">
              {settings.facilities.map((facility, idx) => (
                <div
                  key={facility}
                  className="pt-3 border-t border-[#E4E4E7]"
                >
                  <p className="text-xs font-mono tabular-nums text-[#399873]">
                    0{idx + 1}.
                  </p>
                  <p className="mt-1 text-sm font-medium text-[#18181B]">
                    {facility}
                  </p>
                </div>
              ))}
              <div className="pt-3 border-t border-[#E4E4E7]">
                <p className="text-xs font-mono tabular-nums text-[#399873]">
                  05.
                </p>
                <p className="mt-1 text-sm font-medium text-[#18181B]">
                  Maksimal 3 lapangan pada waktu bersamaan per nomor WhatsApp
                </p>
              </div>
              <div className="pt-3 border-t border-[#E4E4E7]">
                <p className="text-xs font-mono tabular-nums text-[#399873]">
                  06.
                </p>
                <p className="mt-1 text-sm font-medium text-[#18181B]">
                  Pesan kantin langsung ke lapangan saat sesi booking online aktif
                </p>
              </div>
            </div>
          </div>
        </section>

        {/* Retry Banner if background refresh failed (never hide section due to error) */}
        {refreshError && (
          <div className="my-4 p-4 rounded-2xl bg-white border border-[#E4E4E7] flex items-center justify-between gap-4">
            <p className="text-sm text-[#52525B]">{refreshError}</p>
            <button
              type="button"
              onClick={refreshContent}
              disabled={reloading}
              className="inline-flex items-center gap-1.5 min-h-[40px] px-4 rounded-xl bg-[#F5F7F8] hover:bg-[#E7F4ED] text-sm font-medium text-[#18181B] whitespace-nowrap"
            >
              <RefreshCw className={`w-4 h-4 ${reloading ? 'animate-spin' : ''}`} />
              <span>Coba Lagi</span>
            </button>
          </div>
        )}

        {/* Dynamic Content Section v3.2 §9: Event & Perbaikan Frame Raket */}
        {showEventAndServices && (
          <section className="py-8 md:py-12 border-t border-[#E4E4E7]">
            <div className="flex flex-col sm:flex-row sm:items-end sm:justify-between gap-3 mb-8">
              <div>
                <h2 className="text-2xl font-bold tracking-tight text-[#18181B]">
                  Event &amp; Layanan
                </h2>
                <p className="mt-1 text-sm text-[#52525B]">
                  Informasi kegiatan dan perbaikan frame raket. Pendaftaran dan konsultasi dilayani langsung melalui WhatsApp admin tanpa checkout online.
                </p>
              </div>
              <button
                type="button"
                onClick={refreshContent}
                disabled={reloading}
                className="self-start sm:self-auto inline-flex items-center gap-1.5 text-xs font-medium text-[#52525B] hover:text-[#18181B] min-h-[36px]"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${reloading ? 'animate-spin' : ''}`} />
                <span>Segarkan Info</span>
              </button>
            </div>

            {/* Group 1: Event (banner cards) */}
            {hasEvents && (
              <div className={hasServices ? 'mb-10' : ''}>
                <h3 className="text-sm font-semibold text-[#18181B] mb-4">
                  Event GOR
                </h3>
                <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
                  {events.map((evt) => (
                    <article
                      key={evt.id}
                      className="bg-white rounded-3xl overflow-hidden border border-[#E4E4E7] flex flex-col"
                    >
                      <MediaFrame
                        src={evt.image_url}
                        alt={evt.title}
                        aspectClass="aspect-[16/9]"
                        fallbackVariant="event"
                      />
                      <div className="p-5 sm:p-6 flex flex-col flex-1">
                        <p className="text-xs text-[#52525B]">
                          Event
                          {evt.start_date
                            ? ` · ${formatIndonesianDate(evt.start_date, 'short')}${
                                evt.end_date && evt.end_date !== evt.start_date
                                  ? ` – ${formatIndonesianDate(evt.end_date, 'short')}`
                                  : ''
                              }`
                            : ''}
                        </p>
                        <h4 className="mt-1.5 text-lg font-semibold text-[#18181B]">
                          {evt.title}
                        </h4>
                        <p className="mt-2 text-sm text-[#52525B] leading-relaxed line-clamp-3 flex-1">
                          {evt.description}
                        </p>
                        <div className="mt-5 flex flex-wrap items-center gap-3">
                          <a
                            href={waHref}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex items-center justify-center gap-1.5 min-h-[44px] px-4 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] text-white text-sm font-semibold transition-colors whitespace-nowrap"
                          >
                            <span>Hubungi Admin</span>
                            <ExternalLink className="w-3.5 h-3.5" />
                          </a>
                          <button
                            type="button"
                            onClick={() => setSelectedItem(evt)}
                            className="inline-flex items-center justify-center min-h-[44px] px-4 rounded-xl bg-[#F5F7F8] hover:bg-[#E7F4ED] text-[#18181B] text-sm font-medium transition-colors whitespace-nowrap"
                          >
                            Detail
                          </button>
                        </div>
                      </div>
                    </article>
                  ))}
                </div>
              </div>
            )}

            {/* Group 2: Perbaikan Frame Raket (compact cards) */}
            {hasServices && (
              <div>
                <h3 className="text-sm font-semibold text-[#18181B] mb-4">
                  Perbaikan Frame Raket
                </h3>
                <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
                  {services.map((srv) => (
                    <article
                      key={srv.id}
                      className="bg-white rounded-2xl overflow-hidden border border-[#E4E4E7] flex flex-col"
                    >
                      <MediaFrame
                        src={srv.image_url}
                        alt={srv.title}
                        aspectClass="aspect-[4/3]"
                        fallbackVariant="service"
                      />
                      <div className="p-5 flex flex-col flex-1">
                        <p className="text-xs text-[#52525B]">
                          Layanan Raket
                          {srv.price_text ? ` · ${srv.price_text}` : ''}
                        </p>
                        <h4 className="mt-1.5 text-base font-semibold text-[#18181B]">
                          {srv.title}
                        </h4>
                        <p className="mt-2 text-sm text-[#52525B] leading-relaxed line-clamp-3 flex-1">
                          {srv.description}
                        </p>
                        <div className="mt-4 flex items-center gap-2.5">
                          <a
                            href={waHref}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="inline-flex items-center justify-center gap-1.5 min-h-[44px] px-4 rounded-xl bg-[#E7F4ED] hover:bg-[#399873] hover:text-white text-[#18181B] text-sm font-semibold transition-colors whitespace-nowrap flex-1"
                          >
                            <span>Hubungi Admin</span>
                            <ExternalLink className="w-3.5 h-3.5" />
                          </a>
                          <button
                            type="button"
                            onClick={() => setSelectedItem(srv)}
                            className="inline-flex items-center justify-center min-h-[44px] px-4 rounded-xl bg-[#F5F7F8] hover:bg-[#E4E4E7] text-[#18181B] text-sm font-medium transition-colors whitespace-nowrap"
                          >
                            Detail
                          </button>
                        </div>
                      </div>
                    </article>
                  ))}
                </div>
              </div>
            )}
          </section>
        )}

        {/* Detail Modal (Desktop) / Bottom Sheet (Mobile) */}
        <AnimatePresence>
          {selectedItem && (
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.16 }}
              onClick={() => setSelectedItem(null)}
              className="fixed inset-0 z-50 bg-black/40 backdrop-blur-[2px] flex items-end sm:items-center justify-center p-0 sm:p-4"
            >
              <motion.div
                initial={{ y: 32, opacity: 0 }}
                animate={{ y: 0, opacity: 1 }}
                exit={{ y: 24, opacity: 0 }}
                transition={{ duration: 0.2, ease: [0.16, 1, 0.3, 1] }}
                onClick={(e) => e.stopPropagation()}
                role="dialog"
                aria-modal="true"
                aria-labelledby="content-detail-title"
                className="w-full sm:max-w-lg bg-white rounded-t-3xl sm:rounded-3xl overflow-hidden max-h-[88vh] flex flex-col border border-[#E4E4E7]"
              >
                <div className="sm:hidden flex justify-center pt-3 pb-1">
                  <div className="w-10 h-1 bg-[#E4E4E7] rounded-full" />
                </div>
                <div className="relative">
                  <MediaFrame
                    src={selectedItem.image_url}
                    alt={selectedItem.title}
                    aspectClass="aspect-[16/9]"
                    fallbackVariant={selectedItem.kind === 'EVENT' ? 'event' : 'service'}
                  />
                  <button
                    type="button"
                    onClick={() => setSelectedItem(null)}
                    aria-label="Tutup detail"
                    className="absolute top-3 right-3 w-10 h-10 rounded-full bg-white/95 text-[#18181B] flex items-center justify-center border border-[#E4E4E7]"
                  >
                    <X className="w-5 h-5" />
                  </button>
                </div>
                <div className="p-6 overflow-y-auto space-y-3">
                  <p className="text-xs text-[#52525B]">
                    {selectedItem.kind === 'EVENT' ? 'Event GOR' : 'Layanan Perbaikan Raket'}
                    {selectedItem.kind === 'EVENT' && selectedItem.start_date
                      ? ` · ${formatIndonesianDate(selectedItem.start_date, 'long')}${
                          selectedItem.end_date && selectedItem.end_date !== selectedItem.start_date
                            ? ` – ${formatIndonesianDate(selectedItem.end_date, 'long')}`
                            : ''
                        }`
                      : ''}
                    {selectedItem.kind === 'SERVICE' && selectedItem.price_text
                      ? ` · ${selectedItem.price_text}`
                      : ''}
                  </p>
                  <h3 id="content-detail-title" className="text-xl font-bold text-[#18181B]">
                    {selectedItem.title}
                  </h3>
                  <p className="text-sm leading-relaxed text-[#52525B] whitespace-pre-line">
                    {selectedItem.description}
                  </p>
                  <p className="text-xs text-[#52525B] pt-2 border-t border-[#E4E4E7]">
                    Seluruh konsultasi, pendaftaran event, dan kesepakatan harga dilakukan manual melalui WhatsApp resmi admin GOR. Transaksi layanan onsite dicatat di nota.
                  </p>
                </div>
                <div className="p-4 sm:p-5 border-t border-[#E4E4E7] bg-[#F5F7F8] flex items-center gap-3 pb-safe">
                  <a
                    href={waHref}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="flex-1 inline-flex items-center justify-center gap-2 min-h-[48px] px-5 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] text-white text-sm font-semibold transition-colors"
                  >
                    <span>Hubungi Admin (WhatsApp)</span>
                    <ExternalLink className="w-4 h-4" />
                  </a>
                  <button
                    type="button"
                    onClick={() => setSelectedItem(null)}
                    className="min-h-[48px] px-4 rounded-xl bg-white border border-[#E4E4E7] text-sm font-medium text-[#18181B]"
                  >
                    Tutup
                  </button>
                </div>
              </motion.div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>
    </SiteShell>
  );
}
