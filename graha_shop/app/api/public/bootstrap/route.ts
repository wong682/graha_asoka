import { NextResponse } from 'next/server';
import { getPublicBootstrapData } from '@/lib/server/public-data';
export const dynamic = 'force-dynamic';
export async function GET() {
  try { return NextResponse.json(await getPublicBootstrapData(), {headers:{'Cache-Control':'no-store'}}); }
  catch { return NextResponse.json({error:'Gagal memuat data GOR. Silakan coba lagi.'},{status:500}); }
}
