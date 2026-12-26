import type { Metadata, Viewport } from 'next';
import { Plus_Jakarta_Sans, JetBrains_Mono } from 'next/font/google';
import './globals.css';

const plusJakartaSans = Plus_Jakarta_Sans({
  subsets: ['latin'],
  weight: ['400', '500', '600', '700'],
  variable: '--font-plus-jakarta',
  display: 'swap',
});

const jetbrainsMono = JetBrains_Mono({
  subsets: ['latin'],
  weight: ['400', '500', '600'],
  variable: '--font-jetbrains-mono',
  display: 'swap',
});

export const metadata: Metadata = {
  title: 'Graha Shop — GOR Badminton Graha Asoka Sokosari',
  description:
    'Booking lapangan badminton 01–06 tanpa akun, pesan minuman & perlengkapan ke lapangan aktif, serta info event dan perbaikan frame raket. Bayar langsung di GOR.',
  openGraph: {
    title: 'Graha Shop — GOR Badminton Graha Asoka Sokosari',
    description:
      'Booking lapangan badminton 01–06 tanpa akun, pesan minuman & perlengkapan ke lapangan aktif. Bayar langsung di GOR.',
    type: 'website',
    locale: 'id_ID',
  },
  twitter: {
    card: 'summary_large_image',
    title: 'Graha Shop — GOR Badminton Graha Asoka Sokosari',
    description:
      'Booking lapangan badminton 01–06 tanpa akun di Sokosari. Bayar langsung di GOR.',
  },
};

export const viewport: Viewport = {
  themeColor: '#F5F7F8',
  width: 'device-width',
  initialScale: 1,
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="id" className={`${plusJakartaSans.variable} ${jetbrainsMono.variable}`}>
      <body
        suppressHydrationWarning
        className="min-h-screen bg-[#F5F7F8] text-[#18181B] font-sans antialiased selection:bg-[#E7F4ED] selection:text-[#18181B]"
      >
        {children}
      </body>
    </html>
  );
}
