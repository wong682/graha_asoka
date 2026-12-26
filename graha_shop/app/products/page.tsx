import { ProductsView } from '@/components/products/products-view';
import { getPublicBootstrapData } from '@/lib/server/public-data';
import { readStore } from '@/lib/server/store';

export const dynamic = 'force-dynamic';

export default async function ProductsPage() {
  const [data, state] = await Promise.all([getPublicBootstrapData(), readStore()]);
  const products = state.products
    .filter((p) => !p.deleted_at)
    .sort((a, b) => a.sort_order - b.sort_order || a.name.localeCompare(b.name));

  return (
    <ProductsView
      initialSettings={data.settings}
      initialProducts={products}
    />
  );
}
