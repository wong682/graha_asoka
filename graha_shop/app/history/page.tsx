import { HistoryView } from '@/components/history/history-view';
import { getPublicBootstrapData } from '@/lib/server/public-data';

export const dynamic = 'force-dynamic';

export default async function HistoryPage() {
  const data = await getPublicBootstrapData();
  return <HistoryView initialSettings={data.settings} />;
}
