import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import type {
  AuditLogEntry,
  Booking,
  DatabaseState,
  GuestNotification,
  GuestSession,
  NotaEntry,
  Product,
} from '@/types/contracts';
import {
  DEFAULT_ADMIN_WHATSAPP,
  resolveOfficialWhatsAppNumber,
} from '@/lib/config/contact';
import {
  addDaysToWibDate,
  getWibDateString,
  wibDateHourToIsoUtc,
} from '@/lib/domain/rules';
import { sha256Hex } from '@/lib/server/security';

const DATA_DIR = path.resolve(process.cwd(), '.data');
const DB_FILE = path.join(DATA_DIR, 'graha-db.json');

let memoryState: DatabaseState | null = null;
let writeQueue: Promise<unknown> = Promise.resolve();

function buildInitialSeed(): DatabaseState {
  const now = new Date();
  const today = getWibDateString(now);
  const nowIso = now.toISOString();

  // Sample realistic dummy data clearly marked for initial demo/dev exploration
  const sampleBookings: Booking[] = [
    {
      id: crypto.randomUUID(),
      public_ref: 'GA-DMO101',
      source: 'WALK_IN',
      court_id: '02',
      date_wib: today,
      start_hour: 19,
      duration_hours: 2,
      end_hour: 21,
      start_at: wibDateHourToIsoUtc(today, 19),
      end_at: wibDateHourToIsoUtc(today, 21),
      customer_name: 'Rizky Pratama (Sample)',
      whatsapp_normalized: '6280000000011',
      guest_session_id: null,
      hourly_rate_snapshot: 10000,
      minimum_charge_snapshot: 20000,
      total_amount: 20000,
      reservation_status: 'APPROVED',
      session_status: 'NOT_STARTED',
      payment_status: 'UNPAID',
      actual_start_at: null,
      actual_end_at: null,
      rejection_reason: null,
      cancel_reason: null,
      payment_confirmed_at: null,
      nota_id: null,
      late_note: null,
      created_at: nowIso,
      updated_at: nowIso,
    },
    {
      id: crypto.randomUUID(),
      public_ref: 'GA-DMO102',
      source: 'WALK_IN',
      court_id: '04',
      date_wib: today,
      start_hour: 20,
      duration_hours: 2,
      end_hour: 22,
      start_at: wibDateHourToIsoUtc(today, 20),
      end_at: wibDateHourToIsoUtc(today, 22),
      customer_name: 'Komunitas Sokosari (Sample)',
      whatsapp_normalized: '6280000000012',
      guest_session_id: null,
      hourly_rate_snapshot: 10000,
      minimum_charge_snapshot: 20000,
      total_amount: 20000,
      reservation_status: 'APPROVED',
      session_status: 'NOT_STARTED',
      payment_status: 'UNPAID',
      actual_start_at: null,
      actual_end_at: null,
      rejection_reason: null,
      cancel_reason: null,
      payment_confirmed_at: null,
      nota_id: null,
      late_note: null,
      created_at: nowIso,
      updated_at: nowIso,
    },
  ];

  const products: Product[] = [
    {
      id: 'prod-isotonic',
      name: 'Minuman Isotonik Dingin',
      description: 'Botol 350 ml dingin menyegarkan untuk mengembalikan cairan saat bermain.',
      price: 8000,
      category: 'Minuman',
      image_url: '/images/product-isotonic-drink.jpg',
      is_available: true,
      sort_order: 1,
      created_at: nowIso,
      updated_at: nowIso,
      deleted_at: null,
    },
    {
      id: 'prod-shuttlecock',
      name: 'Kok Bulu Angsa (1 Slop)',
      description: 'Isi 12 pcs kok bulu pilihan, terbang stabil dan awet untuk latihan maupun sparring.',
      price: 95000,
      category: 'Perlengkapan',
      image_url: '/images/product-shuttlecock-tube.jpg',
      is_available: true,
      sort_order: 2,
      created_at: nowIso,
      updated_at: nowIso,
      deleted_at: null,
    },
    {
      id: 'prod-overgrip',
      name: 'Overgrip Perforated',
      description: 'Pegangan raket berpori anti-selip, nyaman menyerap keringat. Tersedia pilihan warna.',
      price: 15000,
      category: 'Perlengkapan',
      image_url: '/images/product-overgrip-tape.jpg',
      is_available: true,
      sort_order: 3,
      created_at: nowIso,
      updated_at: nowIso,
      deleted_at: null,
    },
    {
      id: 'prod-mineral',
      name: 'Air Mineral Dingin',
      description: 'Botol 600 ml dingin dari kulkas kantin GOR, diantar langsung ke lapangan.',
      price: 5000,
      category: 'Minuman',
      image_url: '',
      is_available: true,
      sort_order: 4,
      created_at: nowIso,
      updated_at: nowIso,
      deleted_at: null,
    },
    {
      id: 'prod-snack-roti',
      name: 'Roti Panggang Energi',
      description: 'Camilan hangat ringan di sela set permainan, disajikan langsung dari kantin GOR.',
      price: 10000,
      category: 'Makanan',
      image_url: '',
      is_available: true,
      sort_order: 5,
      created_at: nowIso,
      updated_at: nowIso,
      deleted_at: null,
    },
    {
      id: 'prod-mie-goreng',
      name: 'Mie Goreng Kantin',
      description: 'Disajikan hangat dengan telur dan sawi segar setelah sesi bermain selesai.',
      price: 14000,
      category: 'Makanan',
      image_url: '',
      is_available: false,
      sort_order: 6,
      created_at: nowIso,
      updated_at: nowIso,
      deleted_at: null,
    },
  ];

  return {
    settings: {
      venue_name: 'GOR Badminton Graha Asoka',
      venue_address: 'Sokosari, Indonesia (alamat lengkap dapat diubah admin)',
      venue_description:
        'Enam lapangan badminton indoor bernomor 01–06 dengan lantai sintetis hijau matte, pencahayaan merata, kantin, dan parkir luas. Semua booking dan pembelian dibayar langsung di GOR.',
      hero_title: 'Main badminton nyaman di Graha Asoka',
      hero_greeting:
        'Pilih jadwal lapangan 01–06 langsung tanpa perlu membuat akun. Konfirmasi cepat oleh petugas GOR dan bayar di tempat setelah bermain.',
      hero_image_url: '/images/hero-badminton-hall.jpg',
      whatsapp_number: DEFAULT_ADMIN_WHATSAPP,
      open_hour: 8,
      close_hour: 23,
      hourly_rate: 10000,
      minimum_booking_charge: 20000,
      facilities: [
        '6 lapangan indoor sintetis (01–06)',
        'Pencahayaan LED merata anti-silau',
        'Kantin minuman dingin & camilan',
        'Area duduk & parkir kendaraan luas',
      ],
      updated_at: nowIso,
      version: 1,
    },
    courts: ['01', '02', '03', '04', '05', '06'].map((id) => ({
      id,
      name: `Lapangan ${id}`,
      floor_type: 'Karpet sintetis hijau',
      is_active: true,
    })),
    maintenance_blocks: [
      {
        id: 'block-sample-1',
        court_id: '06',
        date_wib: today,
        start_hour: 13,
        end_hour: 15,
        start_at: wibDateHourToIsoUtc(today, 13),
        end_at: wibDateHourToIsoUtc(today, 15),
        reason: 'Pembersihan & pengecekan net rutin',
        created_at: nowIso,
      },
    ],
    guest_sessions: [],
    bookings: sampleBookings,
    products,
    orders: [],
    contents: [
      {
        id: 'evt-sparring-sokosari',
        kind: 'EVENT',
        title: 'Sparring Akhir Pekan Graha Asoka',
        description:
          'Sesi bermain bersama terbuka untuk pemain pemula hingga menengah di GOR Graha Asoka Sokosari. Informasi jadwal pertandingan dan pendaftaran dilakukan langsung melalui admin WhatsApp.',
        image_url: '/images/event-turnamen-banner.jpg',
        start_date: addDaysToWibDate(today, 2),
        end_date: addDaysToWibDate(today, 16),
        price_text: null,
        status: 'PUBLISHED',
        sort_order: 1,
        version: 1,
        created_at: nowIso,
        updated_at: nowIso,
        deleted_at: null,
      },
      {
        id: 'srv-repair-frame',
        kind: 'SERVICE',
        title: 'Perbaikan Frame Raket & Pengecekan',
        description:
          'Penanganan retak ringan, penguatan frame karbon, dan inspeksi kondisi senar sebelum tarik ulang. Konsultasi kerusakan, estimasi biaya, dan kesepakatan jadwal dilakukan langsung melalui admin WhatsApp.',
        image_url: '/images/service-frame-repair.jpg',
        start_date: null,
        end_date: null,
        price_text: 'Estimasi mulai Rp50.000 (sesuai kerusakan)',
        status: 'PUBLISHED',
        sort_order: 1,
        version: 1,
        created_at: nowIso,
        updated_at: nowIso,
        deleted_at: null,
      },
      {
        id: 'srv-restring-check',
        kind: 'SERVICE',
        title: 'Konsultasi Pasang Senar & Grip',
        description:
          'Diskusikan rekomendasi tarikan senar sesuai gaya bermain Anda. Layanan dikerjakan di GOR dan dicatat di nota saat penyerahan langsung.',
        image_url: '',
        start_date: null,
        end_date: null,
        price_text: 'Tanyakan via WhatsApp',
        status: 'PUBLISHED',
        sort_order: 2,
        version: 1,
        created_at: nowIso,
        updated_at: nowIso,
        deleted_at: null,
      },
    ],
    notas: [],
    expenses: [],
    notifications: [],
    audit_logs: [
      {
        id: 'audit-init',
        actor: 'SYSTEM',
        action: 'SEED_INITIAL_DATA',
        entity_type: 'DATABASE',
        entity_id: 'v3.2',
        summary: 'Data awal contoh v3.2 dibuat dengan kontak WhatsApp resmi 085230012179.',
        created_at: nowIso,
      },
    ],
    recovery_tokens: [],
  };
}

function readStateSync(): DatabaseState {
  if (memoryState) return memoryState;

  try {
    if (fs.existsSync(DB_FILE)) {
      const raw = fs.readFileSync(DB_FILE, 'utf8');
      const parsed = JSON.parse(raw) as DatabaseState;
      if (parsed && parsed.settings && Array.isArray(parsed.courts)) {
        const resolvedWa = resolveOfficialWhatsAppNumber(parsed.settings.whatsapp_number);
        let needsPersist = false;
        if (parsed.settings.whatsapp_number !== resolvedWa) {
          parsed.settings.whatsapp_number = resolvedWa;
          needsPersist = true;
        }
        // Strip deprecated embedded-admin keys if present in older local store files
        const rawObj = parsed as unknown as Record<string, unknown>;
        if ('admin_credential' in rawObj || 'admin_sessions' in rawObj) {
          delete rawObj.admin_credential;
          delete rawObj.admin_sessions;
          needsPersist = true;
        }
        if (needsPersist) {
          persistStateSync(parsed);
        }
        memoryState = parsed;
        return memoryState;
      }
    }
  } catch {
    // Fallback to fresh seed if unreadable
  }

  memoryState = buildInitialSeed();
  persistStateSync(memoryState);
  return memoryState;
}

function persistStateSync(state: DatabaseState): void {
  try {
    if (!fs.existsSync(DATA_DIR)) {
      fs.mkdirSync(DATA_DIR, { recursive: true });
    }
    const tmp = `${DB_FILE}.tmp.${process.pid}.${Date.now()}`;
    fs.writeFileSync(tmp, JSON.stringify(state, null, 2), 'utf8');
    fs.renameSync(tmp, DB_FILE);
  } catch {
    // Non-fatal in read-only runtimes; memoryState stays active
  }
}

/**
 * Automatically expires overdue PENDING_APPROVAL bookings when server_now >= start_at.
 */
function sweepExpiredBookings(state: DatabaseState, now: Date = new Date()): boolean {
  const nowMs = now.getTime();
  let changed = false;
  const nowIso = now.toISOString();

  for (const bk of state.bookings) {
    if (bk.reservation_status === 'PENDING_APPROVAL') {
      const startMs = new Date(bk.start_at).getTime();
      if (nowMs >= startMs) {
        bk.reservation_status = 'EXPIRED';
        bk.updated_at = nowIso;
        if (bk.guest_session_id) {
          pushNotification(
            state,
            bk.guest_session_id,
            `Booking ${bk.public_ref} kedaluwarsa`,
            `Jadwal Lapangan ${bk.court_id} pada ${bk.date_wib} pukul ${String(bk.start_hour).padStart(2, '0')}:00 WIB telah lewat tanpa persetujuan. Slot otomatis dilepas.`
          );
        }
        changed = true;
      }
    }
  }
  return changed;
}

export async function readStore(): Promise<DatabaseState> {
  const state = readStateSync();
  if (sweepExpiredBookings(state)) {
    persistStateSync(state);
  }
  return state;
}

/**
 * Serialized atomic store mutation to guarantee overlap checks, max-3 limits,
 * Nota idempotency, and order cascades execute without race conditions.
 */
export async function mutateStore<T>(fn: (state: DatabaseState, now: Date) => T): Promise<T> {
  const run = async (): Promise<T> => {
    const state = readStateSync();
    const now = new Date();
    sweepExpiredBookings(state, now);
    const result = fn(state, now);
    persistStateSync(state);
    return result;
  };
  const next = writeQueue.then(run, run);
  writeQueue = next.then(
    () => undefined,
    () => undefined
  );
  return next;
}

export function appendAudit(
  state: DatabaseState,
  actor: string,
  action: string,
  entityType: string,
  entityId: string,
  summary: string
): AuditLogEntry {
  const entry: AuditLogEntry = {
    id: crypto.randomUUID(),
    actor,
    action,
    entity_type: entityType,
    entity_id: entityId,
    summary,
    created_at: new Date().toISOString(),
  };
  state.audit_logs.unshift(entry);
  if (state.audit_logs.length > 500) {
    state.audit_logs.length = 500;
  }
  return entry;
}

export function pushNotification(
  state: DatabaseState,
  guestSessionId: string,
  title: string,
  message: string
): GuestNotification {
  const notif: GuestNotification = {
    id: crypto.randomUUID(),
    guest_session_id: guestSessionId,
    title,
    message,
    read_at: null,
    created_at: new Date().toISOString(),
  };
  state.notifications.unshift(notif);
  return notif;
}

export function createAutoNotaOnce(
  state: DatabaseState,
  source: 'BOOKING' | 'PRODUCT_ORDER',
  referenceId: string,
  title: string,
  description: string,
  amount: number
): NotaEntry {
  const existing = state.notas.find(
    (n) => n.is_auto && n.source === source && n.reference_id === referenceId && !n.deleted_at
  );
  if (existing) return existing;

  const nowIso = new Date().toISOString();
  const nota: NotaEntry = {
    id: crypto.randomUUID(),
    nota_code: `NT-${String(Date.now()).slice(-6)}${Math.floor(10 + Math.random() * 90)}`,
    source,
    reference_id: referenceId,
    title,
    description,
    amount,
    recorded_at: nowIso,
    is_auto: true,
    is_correction: false,
    correction_of_id: null,
    correction_reason: null,
    deleted_at: null,
    created_at: nowIso,
    updated_at: nowIso,
  };
  state.notas.unshift(nota);
  return nota;
}

/**
 * Resolves a verified guest session from raw opaque cookie token.
 */
export function findValidGuestSession(
  state: DatabaseState,
  rawToken: string | null
): GuestSession | null {
  if (!rawToken) return null;
  const hash = sha256Hex(rawToken);
  const nowMs = Date.now();
  return (
    state.guest_sessions.find(
      (s) => s.token_hash === hash && !s.revoked_at && new Date(s.expires_at).getTime() > nowMs
    ) ?? null
  );
}

/**
 * Recalculates a MENUNGGU order whenever a product becomes out of stock or soft-deleted.
 * Cancels matching items, recalculates total, cancels order if all items cancelled,
 * and notifies the customer.
 */
export function cascadeProductUnavailableToOrders(
  state: DatabaseState,
  productId: string,
  productName: string,
  reasonLabel: string
): number {
  const nowIso = new Date().toISOString();
  let affectedOrders = 0;

  for (const order of state.orders) {
    if (order.status !== 'MENUNGGU') continue;

    let changed = false;
    for (const item of order.items) {
      if (item.product_id === productId && item.item_status === 'ACTIVE') {
        item.item_status = 'CANCELLED';
        item.cancel_reason = reasonLabel;
        changed = true;
      }
    }

    if (!changed) continue;
    affectedOrders += 1;

    const remainingTotal = order.items
      .filter((i) => i.item_status === 'ACTIVE')
      .reduce((sum, i) => sum + i.subtotal, 0);
    const hasActiveItems = order.items.some((i) => i.item_status === 'ACTIVE');

    order.total_amount = remainingTotal;
    order.updated_at = nowIso;

    if (!hasActiveItems) {
      order.status = 'CANCEL';
      order.cancel_reason = `Semua item dibatalkan (${reasonLabel})`;
      pushNotification(
        state,
        order.guest_session_id,
        `Pesanan ${order.public_order_id} dibatalkan`,
        `Produk "${productName}" ${reasonLabel.toLowerCase()}. Tidak ada item tersisa sehingga pesanan otomatis dibatalkan.`
      );
    } else {
      pushNotification(
        state,
        order.guest_session_id,
        `Item pada ${order.public_order_id} dibatalkan`,
        `Produk "${productName}" ${reasonLabel.toLowerCase()}. Total tagihan terbaru diperbarui menjadi Rp${remainingTotal.toLocaleString('id-ID')}.`
      );
    }
  }

  return affectedOrders;
}
