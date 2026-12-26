export type ReservationStatus =
  | 'PENDING_APPROVAL'
  | 'APPROVED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'EXPIRED'
  | 'NO_SHOW';

export type SessionStatus = 'NOT_STARTED' | 'ACTIVE' | 'ENDED';

export type PaymentStatus = 'UNPAID' | 'PAID';

export type BookingSource = 'ONLINE' | 'WALK_IN';

export type CourtOccupancy = 'KOSONG' | 'DIPESAN' | 'SEDANG_DIPAKAI' | 'MAINTENANCE';

export type OrderStatus = 'MENUNGGU' | 'DIPROSES' | 'SELESAI' | 'CANCEL';

export type OrderItemStatus = 'ACTIVE' | 'CANCELLED';

export type ProductCategory = 'Makanan' | 'Minuman' | 'Perlengkapan';

export type ContentKind = 'EVENT' | 'SERVICE';

export type ContentPublishStatus = 'DRAFT' | 'PUBLISHED' | 'HIDDEN';

export type NotaSource =
  | 'BOOKING'
  | 'PRODUCT_ORDER'
  | 'DIRECT_SALE'
  | 'RACKET_REPAIR'
  | 'CORRECTION';

export interface WebsiteSettings {
  venue_name: string;
  venue_address: string;
  venue_description: string;
  hero_title: string;
  hero_greeting: string;
  hero_image_url: string;
  whatsapp_number: string; // Digits only, e.g. 6281234567890 (no prefill allowed)
  open_hour: number; // Integer 0..23 WIB
  close_hour: number; // Integer 1..24 WIB
  hourly_rate: number; // IDR integer
  minimum_booking_charge: number; // IDR integer (default 20000)
  facilities: string[];
  updated_at: string;
  version: number;
}

export interface Court {
  id: string; // '01'..'06'
  name: string;
  floor_type: string;
  is_active: boolean;
}

export interface MaintenanceBlock {
  id: string;
  court_id: string;
  date_wib: string; // YYYY-MM-DD
  start_hour: number;
  end_hour: number;
  start_at: string; // ISO UTC
  end_at: string; // ISO UTC
  reason: string;
  created_at: string;
}

export interface GuestSession {
  id: string;
  token_hash: string;
  customer_name: string;
  whatsapp_normalized: string;
  created_at: string;
  expires_at: string;
  revoked_at: string | null;
}

export interface Booking {
  id: string;
  public_ref: string;
  source: BookingSource;
  court_id: string;
  date_wib: string; // YYYY-MM-DD
  start_hour: number;
  duration_hours: number;
  end_hour: number;
  start_at: string; // ISO UTC
  end_at: string; // ISO UTC
  customer_name: string;
  whatsapp_normalized: string;
  guest_session_id: string | null;
  hourly_rate_snapshot: number;
  minimum_charge_snapshot: number;
  total_amount: number;
  reservation_status: ReservationStatus;
  session_status: SessionStatus;
  payment_status: PaymentStatus;
  actual_start_at: string | null;
  actual_end_at: string | null;
  rejection_reason: string | null;
  cancel_reason: string | null;
  payment_confirmed_at: string | null;
  nota_id: string | null;
  late_note: string | null;
  created_at: string;
  updated_at: string;
}

export interface Product {
  id: string;
  name: string;
  description: string;
  price: number; // IDR integer
  category: ProductCategory;
  image_url: string;
  is_available: boolean; // Tersedia / Stok Habis — NO numeric stock
  sort_order: number;
  created_at: string;
  updated_at: string;
  deleted_at: string | null;
}

export interface OrderItem {
  id: string;
  product_id: string;
  product_name_snapshot: string;
  unit_price_snapshot: number;
  quantity: number;
  subtotal: number;
  item_status: OrderItemStatus;
  cancel_reason: string | null;
}

export interface ProductOrder {
  id: string;
  public_order_id: string; // e.g. [01]688187872178
  booking_id: string;
  court_id: string;
  guest_session_id: string;
  customer_name: string;
  items: OrderItem[];
  total_amount: number;
  status: OrderStatus;
  payment_status: PaymentStatus;
  cancel_reason: string | null;
  nota_id: string | null;
  payment_confirmed_at: string | null;
  created_at: string;
  updated_at: string;
}

export interface ContentItem {
  id: string;
  kind: ContentKind;
  title: string;
  description: string;
  image_url: string;
  start_date: string | null; // Event only YYYY-MM-DD
  end_date: string | null; // Event only YYYY-MM-DD
  price_text: string | null; // Service only (informational)
  status: ContentPublishStatus;
  sort_order: number;
  version: number;
  created_at: string;
  updated_at: string;
  deleted_at: string | null;
}

export interface NotaEntry {
  id: string;
  nota_code: string;
  source: NotaSource;
  reference_id: string | null; // Booking ID or Order ID for idempotency
  title: string;
  description: string;
  amount: number; // Signed IDR integer (negative for correction deductions)
  recorded_at: string;
  is_auto: boolean;
  is_correction: boolean;
  correction_of_id: string | null;
  correction_reason: string | null;
  deleted_at: string | null;
  created_at: string;
  updated_at: string;
}

export interface ExpenseEntry {
  id: string;
  name: string;
  category: string;
  amount: number; // Positive IDR integer
  date_wib: string; // YYYY-MM-DD
  note: string;
  receipt_image_url: string | null;
  deleted_at: string | null;
  created_at: string;
  updated_at: string;
}

export interface GuestNotification {
  id: string;
  guest_session_id: string;
  title: string;
  message: string;
  read_at: string | null;
  created_at: string;
}

export interface AuditLogEntry {
  id: string;
  actor: string;
  action: string;
  entity_type: string;
  entity_id: string;
  summary: string;
  created_at: string;
}

export interface RecoveryToken {
  booking_ids?: string[]; // explicit admin-verified scope; legacy tokens are rejected
  id: string;
  token_hash: string;
  whatsapp_normalized: string;
  customer_name: string;
  expires_at: string;
  used_at: string | null;
  created_at: string;
}

export interface DatabaseState {
  settings: WebsiteSettings;
  courts: Court[];
  maintenance_blocks: MaintenanceBlock[];
  guest_sessions: GuestSession[];
  bookings: Booking[];
  products: Product[];
  orders: ProductOrder[];
  contents: ContentItem[];
  notas: NotaEntry[];
  expenses: ExpenseEntry[];
  notifications: GuestNotification[];
  audit_logs: AuditLogEntry[];
  recovery_tokens: RecoveryToken[];
}

export interface SanitizedScheduleSlot {
  court_id: string;
  start_hour: number;
  end_hour: number;
  status: 'DIPESAN' | 'SEDANG_DIPAKAI' | 'MAINTENANCE';
  label: string;
}

export interface BookingQuote {
  court_id: string;
  date_wib: string;
  start_hour: number;
  duration_hours: number;
  end_hour: number;
  hourly_rate: number;
  minimum_booking_charge: number;
  total_amount: number;
  max_available_duration: number;
}

export interface CancelEligibility {
  can_cancel: boolean;
  reason: string;
  deadline_iso: string | null;
}

export interface BookingHistoryItem extends Booking {
  cancel_eligibility: CancelEligibility;
}

export interface PublicBootstrapData {
  settings: WebsiteSettings;
  courts: Court[];
  events: ContentItem[];
  services: ContentItem[];
  server_now: string;
  today_wib: string;
  max_date_wib: string;
}
