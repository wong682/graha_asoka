import { HomeView } from '@/components/home/home-view';
import { getPublicBootstrapData } from '@/lib/server/public-data';

export const dynamic = 'force-dynamic';

export default async function HomePage() {
  const initialData = await getPublicBootstrapData();
  return <HomeView initialData={initialData} />;
}
