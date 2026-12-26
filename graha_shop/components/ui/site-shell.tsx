'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { CalendarDays, Clock3, Home, ShoppingBag } from 'lucide-react';
import { formatAdminPhoneDisplay, getWhatsAppUrl } from '@/lib/config/contact';
import type { WebsiteSettings } from '@/types/contracts';

const NAV_ITEMS = [
  { href: '/', label: 'Beranda', icon: Home },
  { href: '/booking', label: 'Booking', icon: CalendarDays },
  { href: '/products', label: 'Produk', icon: ShoppingBag },
  { href: '/history', label: 'Riwayat', icon: Clock3 },
] as const;

interface SiteShellProps {
  children: React.ReactNode;
  settings?: Pick<WebsiteSettings, 'venue_name' | 'venue_address' | 'whatsapp_number'>;
  unreadNotifications?: number;
}

export function SiteShell({ children, settings, unreadNotifications = 0 }: SiteShellProps) {
  const pathname = usePathname();

  const isActive = (href: string) => {
    if (href === '/') return pathname === '/';
    return pathname.startsWith(href);
  };

  return (
    <div className="min-h-screen flex flex-col bg-[#F5F7F8] text-[#18181B]">
      {/* Desktop & Mobile Top Navigation — Strict 3-zone contract */}
      <header className="sticky top-0 z-40 h-14 md:h-16 bg-white/90 backdrop-blur-md border-b border-[#E4E4E7] no-print">
        <div className="max-w-6xl mx-auto h-full px-4 md:px-6 flex items-center justify-between gap-8">
          {/* Zone 1: Single text wordmark */}
          <Link
            href="/"
            className="text-lg font-bold tracking-tight text-[#18181B] whitespace-nowrap shrink-0"
          >
            Graha Shop
          </Link>

          {/* Zone 2: 4 clean single-line text nav links (Desktop) */}
          <nav
            aria-label="Navigasi utama"
            className="hidden md:flex items-center gap-7 text-sm font-medium"
          >
            {NAV_ITEMS.map((item) => {
              const active = isActive(item.href);
              return (
                <Link
                  key={item.href}
                  href={item.href}
                  className={`relative py-1 whitespace-nowrap shrink-0 transition-colors duration-150 ${
                    active ? 'text-[#399873] font-semibold' : 'text-[#52525B] hover:text-[#18181B]'
                  }`}
                >
                  {item.label}
                  {item.href === '/history' && unreadNotifications > 0 && (
                    <span className="ml-1.5 text-xs font-mono tabular-nums text-[#399873]">
                      ({unreadNotifications})
                    </span>
                  )}
                  {active && (
                    <span className="absolute left-0 right-0 -bottom-[17px] h-0.5 bg-[#399873]" />
                  )}
                </Link>
              );
            })}
          </nav>

          {/* Zone 3: 1 primary action */}
          <div className="flex items-center shrink-0">
            <Link
              href="/booking"
              className="inline-flex items-center justify-center min-h-[40px] md:min-h-[42px] px-4 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] active:scale-[0.98] text-white text-sm font-semibold transition-all duration-150 whitespace-nowrap shrink-0"
            >
              Pesan Lapangan
            </Link>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 pb-24 md:pb-12">{children}</main>

      {/* Clean Minimal Footer */}
      <footer className="border-t border-[#E4E4E7] bg-white mb-16 md:mb-0 no-print">
        <div className="max-w-6xl mx-auto px-4 md:px-6 py-8 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 text-sm text-[#52525B]">
          <div className="space-y-1">
            <p className="font-semibold text-[#18181B]">
              {settings?.venue_name || 'GOR Badminton Graha Asoka'}
            </p>
            <p className="text-xs text-[#52525B]">
              {settings?.venue_address || 'Sokosari, Indonesia'} · Pembayaran langsung di GOR
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-5 text-xs">
            <a
              href={getWhatsAppUrl(settings?.whatsapp_number)}
              target="_blank"
              rel="noopener noreferrer"
              className="text-[#399873] hover:text-[#2C7A5B] font-medium whitespace-nowrap"
            >
              Hubungi Admin ({formatAdminPhoneDisplay(settings?.whatsapp_number)})
            </a>
          </div>
        </div>
      </footer>

      {/* Mobile Fixed Bottom Tab Bar (4 items, compact height for <=15% sticky cap) */}
      <nav
        aria-label="Navigasi bawah mobile"
        className="md:hidden fixed bottom-0 left-0 right-0 z-40 bg-white/95 backdrop-blur-md border-t border-[#E4E4E7] pb-safe no-print"
      >
        <div className="grid grid-cols-4 h-14 max-w-lg mx-auto">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = isActive(item.href);
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`relative flex flex-col items-center justify-center min-h-[44px] transition-colors duration-150 ${
                  active ? 'text-[#399873]' : 'text-[#52525B] hover:text-[#18181B]'
                }`}
              >
                <Icon className="w-5 h-5" strokeWidth={active ? 2.25 : 1.75} />
                <span className="text-[11px] font-medium mt-0.5 leading-none whitespace-nowrap">
                  {item.label}
                  {item.href === '/history' && unreadNotifications > 0
                    ? ` (${unreadNotifications})`
                    : ''}
                </span>
              </Link>
            );
          })}
        </div>
      </nav>
    </div>
  );
}
