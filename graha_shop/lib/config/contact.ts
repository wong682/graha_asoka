import { normalizeIndonesianPhoneE164 } from '@/lib/validation/phone';
/**
 * Single Source of Truth for official GOR Badminton Graha Asoka WhatsApp contact.
 * Dynamic values from Supabase `website_settings` take precedence when valid;
 * the official number below acts as the canonical fallback.
 */

export const DEFAULT_ADMIN_WHATSAPP = '6285230012179';
export const DEFAULT_ADMIN_WHATSAPP_E164 = '+6285230012179';
export const DEFAULT_ADMIN_PHONE_DISPLAY = '085230012179';

export function resolveOfficialWhatsAppNumber(raw?: string | null): string {
  return normalizeIndonesianPhoneE164(raw ?? '')?.slice(1) ?? DEFAULT_ADMIN_WHATSAPP;
}

/**
 * Returns local display format (e.g. 085230012179).
 */
export function formatAdminPhoneDisplay(raw?: string | null): string {
  const digits = resolveOfficialWhatsAppNumber(raw);
  if (digits.startsWith('62')) {
    return `0${digits.slice(2)}`;
  }
  return DEFAULT_ADMIN_PHONE_DISPLAY;
}

/**
 * Builds direct external WhatsApp URL WITHOUT any prefilled message text.
 * (Graha Asoka v3.2 FINAL rule for Event, Perbaikan Frame Raket, and general contact.)
 */
export function getWhatsAppUrl(phone: string | null | undefined = DEFAULT_ADMIN_WHATSAPP): string {
  const resolved = resolveOfficialWhatsAppNumber(phone);
  return `https://wa.me/${resolved}`;
}
