import { NextResponse } from 'next/server';
import { getPublicProducts } from '@/lib/server/public-data';
export const dynamic = 'force-dynamic';
export async function GET() {
  try { return NextResponse.json({products:await getPublicProducts()}, {headers:{'Cache-Control':'no-store'}}); }
  catch { return NextResponse.json({error:'Gagal memuat katalog produk.'},{status:500}); }
}
