import Link from 'next/link';
import { getWhatsAppUrl, DEFAULT_ADMIN_PHONE_DISPLAY } from '@/lib/config/contact';
import { SiteShell } from '@/components/ui/site-shell';

export default function NotFound() {
  return (
    <SiteShell>
      <div className="max-w-xl mx-auto px-4 py-20 text-center">
        <p className="text-xs font-mono text-[#52525B] tabular-nums">404</p>
        <h1 className="mt-2 text-2xl sm:text-3xl font-bold tracking-tight text-[#18181B]">
          Halaman tidak ditemukan
        </h1>
        <p className="mt-3 text-sm text-[#52525B] leading-relaxed">
          Halaman yang Anda buka tidak tersedia pada Graha Shop. Website ini khusus untuk layanan pelanggan GOR Badminton Graha Asoka Sokosari.
        </p>
        <div className="mt-7 flex flex-wrap items-center justify-center gap-3">
          <Link
            href="/"
            className="inline-flex items-center justify-center min-h-[44px] px-5 rounded-xl bg-[#399873] hover:bg-[#2C7A5B] text-white text-sm font-semibold transition-colors"
          >
            Kembali ke Beranda
          </Link>
          <a
            href={getWhatsAppUrl()}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center justify-center min-h-[44px] px-5 rounded-xl bg-white border border-[#E4E4E7] hover:bg-[#E7F4ED] text-[#18181B] text-sm font-medium transition-colors"
          >
            Hubungi Admin ({DEFAULT_ADMIN_PHONE_DISPLAY})
          </a>
        </div>
      </div>
    </SiteShell>
  );
}
