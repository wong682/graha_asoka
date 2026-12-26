import { NextResponse } from 'next/server';
import { readStore } from '@/lib/server/store';

export const dynamic = 'force-dynamic';

export async function GET() {
  try {
    const state = await readStore();
    const products = state.products
      .filter((p) => !p.deleted_at)
      .sort((a, b) => a.sort_order - b.sort_order || a.name.localeCompare(b.name));

    return NextResponse.json(
      { products },
      { headers: { 'Cache-Control': 'no-store, max-age=0' } }
    );
  } catch {
    return NextResponse.json({ error: 'Gagal memuat katalog produk.' }, { status: 500 });
  }
}
