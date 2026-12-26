import { parsePhoneNumberFromString } from 'libphonenumber-js/max';

export interface PhoneValidationResult {
  valid: boolean;
  e164: string | null;
  error: string | null;
}

const ALLOWED_INPUT_CHARS = /^[+\d\s()-]+$/;

/**
 * Strips whitespace and formatting separators while preserving a leading '+'.
 */
export function sanitizePhoneInput(raw: string): string {
  const trimmed = raw.trim();
  const hasPlus = trimmed.startsWith('+');
  const digits = trimmed.replace(/\D/g, '');
  return hasPlus ? `+${digits}` : digits;
}

/**
 * Conservative check against obviously fabricated repeating or placeholder numbers.
 * Designed to avoid false positives on genuine customer numbers.
 */
function isObviouslyInvalidSubscriber(nationalDigits: string): boolean {
  if (!nationalDigits) return true;
  // Reject 7+ consecutive identical digits (e.g. 8111111111, 8000000000, 8999999999)
  if (/(\d)\1{6,}/.test(nationalDigits)) return true;
  // Reject all identical digits (e.g. 000000000000, 111111111111)
  if (/^(\d)\1+$/.test(nationalDigits)) return true;
  // Reject pure ascending/descending full placeholder sequences
  const knownFakes = new Set([
    '123456789',
    '1234567890',
    '12345678901',
    '8123456789',
    '81234567890',
    '9876543210',
    '89876543210',
  ]);
  if (knownFakes.has(nationalDigits)) return true;
  return false;
}

/**
 * Validates and normalizes an Indonesian mobile WhatsApp number to strict E.164 (+628...).
 * Used identically on both client form validation and server-side booking APIs.
 *
 * NOTE: Format validation does NOT prove the number is active or registered on WhatsApp.
 */
export function validateIndonesianWhatsApp(raw: string): PhoneValidationResult {
  const trimmed = (raw ?? '').trim();

  if (!trimmed) {
    return {
      valid: false,
      e164: null,
      error: 'Nomor WhatsApp wajib diisi.',
    };
  }

  // Reject disallowed symbols or letters (e.g. 123abc456)
  if (!ALLOWED_INPUT_CHARS.test(trimmed)) {
    return {
      valid: false,
      e164: null,
      error: 'Masukkan nomor WhatsApp Indonesia yang valid.',
    };
  }

  // Reject '+' anywhere other than the very beginning
  if (trimmed.indexOf('+', 1) !== -1) {
    return {
      valid: false,
      e164: null,
      error: 'Masukkan nomor WhatsApp Indonesia yang valid.',
    };
  }

  const sanitized = sanitizePhoneInput(trimmed);
  const digitsOnly = sanitized.replace(/\D/g, '');

  if (digitsOnly.length < 9) {
    return {
      valid: false,
      e164: null,
      error: 'Nomor WhatsApp terlalu pendek.',
    };
  }

  if (digitsOnly.length > 15) {
    return {
      valid: false,
      e164: null,
      error: 'Nomor WhatsApp terlalu panjang.',
    };
  }

  // Must start with valid Indonesian mobile prefixes before parsing
  const looksIndonesianMobile =
    sanitized.startsWith('+628') ||
    sanitized.startsWith('628') ||
    sanitized.startsWith('08');

  if (!looksIndonesianMobile) {
    return {
      valid: false,
      e164: null,
      error: 'Masukkan nomor WhatsApp Indonesia yang valid.',
    };
  }

  // Normalize to E.164 candidate for libphonenumber-js strict verification
  const candidate = sanitized.startsWith('+62')
    ? sanitized
    : sanitized.startsWith('62')
      ? `+${sanitized}`
      : `+62${sanitized.slice(1)}`;

  const parsed = parsePhoneNumberFromString(candidate, 'ID');
  if (!parsed || parsed.country !== 'ID' || !parsed.isValid()) {
    return {
      valid: false,
      e164: null,
      error: 'Masukkan nomor WhatsApp Indonesia yang valid.',
    };
  }

  // Reject non-mobile numbers (fixed-line, toll-free, premium-rate, etc.)
  const phoneType = parsed.getType();
  if (phoneType !== 'MOBILE' && phoneType !== 'FIXED_LINE_OR_MOBILE') {
    return {
      valid: false,
      e164: null,
      error: 'Gunakan nomor seluler Indonesia yang aktif di WhatsApp.',
    };
  }

  const national = parsed.nationalNumber;
  if (!national.startsWith('8') || national.length < 9 || national.length > 13) {
    return {
      valid: false,
      e164: null,
      error: 'Periksa kembali nomor WhatsApp Anda.',
    };
  }

  if (isObviouslyInvalidSubscriber(national)) {
    return {
      valid: false,
      e164: null,
      error: 'Periksa kembali nomor WhatsApp Anda.',
    };
  }

  return {
    valid: true,
    e164: parsed.number, // Strict E.164: +6285230012179
    error: null,
  };
}

/**
 * Convenience helper returning E.164 (+628...) if valid, otherwise null.
 */
export function normalizeIndonesianPhoneE164(raw: string): string | null {
  return validateIndonesianWhatsApp(raw).e164;
}

/**
 * Normalizes legacy stored digit-only or E.164 phone strings for identity comparisons.
 */
export function canonicalComparePhone(stored: string): string {
  const digits = (stored ?? '').replace(/\D/g, '');
  if (digits.startsWith('62')) return `+${digits}`;
  if (digits.startsWith('0')) return `+62${digits.slice(1)}`;
  return digits ? `+${digits}` : '';
}
