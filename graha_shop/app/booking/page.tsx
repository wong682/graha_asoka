import { BookingView } from '@/components/booking/booking-view';
import { getPublicBootstrapData } from '@/lib/server/public-data';

export const dynamic = 'force-dynamic';

export default async function BookingPage() {
  const data = await getPublicBootstrapData();
  return (
    <BookingView
      initialSettings={data.settings}
      initialTodayWib={data.today_wib}
    />
  );
}
