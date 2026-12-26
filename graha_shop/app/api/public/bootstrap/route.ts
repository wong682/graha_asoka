import { NextResponse } from 'next/server';
import { getPublicBootstrapData } from '@/lib/server/public-data';

export const dynamic = 'force-dynamic';

export async function GET() {
  try {
    const data = await getPublicBootstrapData();
    return NextResponse.json(data, {
      headers: {
        'Cache-Control': 'no-store, max-age=0',
      },
    });
  } catch {
    return NextResponse.json(
      { error: 'Gagal memuat data GOR. Silakan coba lagi.' },
      { status: 500 }
    );
  }
}
