import { z } from 'zod';
import { isCalendarDate } from '@/lib/domain/intervals';
import { validateIndonesianWhatsApp } from '@/lib/validation/phone';

const dateWibSchema = z
  .string()
  .refine(isCalendarDate, 'Tanggal kalender tidak valid.');

const courtIdSchema = z
  .string()
  .regex(/^0[1-6]$/, 'Nomor lapangan harus 01 sampai 06');

export const whatsappPhoneSchema = z
  .string()
  .trim()
  .superRefine((value, ctx) => {
    const result = validateIndonesianWhatsApp(value);
    if (!result.valid) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: result.error || 'Masukkan nomor WhatsApp Indonesia yang valid.',
      });
    }
  })
  .transform((value) => {
    const result = validateIndonesianWhatsApp(value);
    return result.e164 as string;
  });

export const quoteBookingSchema = z.object({
  court_id: courtIdSchema,
  date_wib: dateWibSchema,
  start_hour: z.number().int().min(0).max(23),
  duration_hours: z.number().int().min(1).max(16),
});

export const createBookingSchema = z.object({
  court_id: courtIdSchema,
  date_wib: dateWibSchema,
  start_hour: z.number().int().min(0).max(23),
  duration_hours: z.number().int().min(1).max(16),
  customer_name: z
    .string()
    .trim()
    .min(2, 'Nama lengkap minimal 2 karakter.')
    .max(80, 'Nama lengkap maksimal 80 karakter.'),
  whatsapp: whatsappPhoneSchema,
  start_new_session: z.boolean().optional(),
  test_code: z.string().regex(/^[a-f0-9]{32}$/, "Kode uji tidak valid.").optional(),
});

export const cancelBookingSchema = z.object({
  reason: z.string().trim().max(240).optional(),
});

export const createOrderSchema = z.object({
  booking_id: z.string().uuid('ID sesi booking tidak valid.'),
  items: z
    .array(
      z.object({
        product_id: z.string().min(1),
        quantity: z.number().int().min(1).max(50),
      })
    )
    .min(1, 'Keranjang belanja masih kosong.'),
});

export const recoverSessionSchema = z.object({
  recovery_token: z
    .string()
    .trim()
    .min(16, 'Token pemulihan tidak valid.')
    .max(128, 'Token pemulihan terlalu panjang.'),
});
