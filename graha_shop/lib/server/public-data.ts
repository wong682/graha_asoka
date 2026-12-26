import { resolveOfficialWhatsAppNumber } from '@/lib/config/contact';
import {
  addDaysToWibDate,
  getWibDateString,
  isEventVisible,
  MAX_BOOKING_DAYS_AHEAD,
} from '@/lib/domain/rules';
import { readStore } from '@/lib/server/store';
import type { PublicBootstrapData } from '@/types/contracts';

export async function getPublicBootstrapData(): Promise<PublicBootstrapData> {
  const state = await readStore();
  const now = new Date();
  const todayWib = getWibDateString(now);

  const events = state.contents
    .filter(
      (c) =>
        c.kind === 'EVENT' &&
        c.status === 'PUBLISHED' &&
        !c.deleted_at &&
        isEventVisible(c.start_date, c.end_date, todayWib)
    )
    .sort((a, b) => a.sort_order - b.sort_order || a.created_at.localeCompare(b.created_at));

  const services = state.contents
    .filter((c) => c.kind === 'SERVICE' && c.status === 'PUBLISHED' && !c.deleted_at)
    .sort((a, b) => a.sort_order - b.sort_order || a.created_at.localeCompare(b.created_at));

  return {
    settings: {
      ...state.settings,
      whatsapp_number: resolveOfficialWhatsAppNumber(state.settings.whatsapp_number),
    },
    courts: state.courts,
    events,
    services,
    server_now: now.toISOString(),
    today_wib: todayWib,
    max_date_wib: addDaysToWibDate(todayWib, MAX_BOOKING_DAYS_AHEAD),
  };
}
