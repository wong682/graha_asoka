import { ProductsView } from '@/components/products/products-view';
import { getPublicSettings, getPublicProducts } from '@/lib/server/public-data';

export const dynamic = 'force-dynamic';

export default async function ProductsPage() {
  const [data, products] = await Promise.all([getPublicSettings(), getPublicProducts()]);
  return <ProductsView initialSettings={data.settings} initialProducts={products} />;
}
