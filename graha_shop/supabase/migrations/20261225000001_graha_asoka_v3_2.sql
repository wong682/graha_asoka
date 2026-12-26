-- ============================================================================
-- GOR Badminton Graha Asoka Sokosari — Schema v3.2 (On-Site Payment MVP)
-- Single migration owner: supabase/migrations/
-- All timestamps stored as UTC timestamptz; UI/date windows use Asia/Jakarta (WIB).
-- RLS default deny; guest access strictly via verified BFF endpoints (service role server-side).
-- ============================================================================

create extension if not exists pgcrypto;
create extension if not exists btree_gist;

-- Enums
create type reservation_status_enum as enum ('PENDING_APPROVAL', 'APPROVED', 'REJECTED', 'CANCELLED', 'EXPIRED', 'NO_SHOW');
create type session_status_enum as enum ('NOT_STARTED', 'ACTIVE', 'ENDED');
create type payment_status_enum as enum ('UNPAID', 'PAID');
create type booking_source_enum as enum ('ONLINE', 'WALK_IN');
create type order_status_enum as enum ('MENUNGGU', 'DIPROSES', 'SELESAI', 'CANCEL');
create type order_item_status_enum as enum ('ACTIVE', 'CANCELLED');
create type product_category_enum as enum ('Makanan', 'Minuman', 'Perlengkapan');
create type content_kind_enum as enum ('EVENT', 'SERVICE');
create type content_status_enum as enum ('DRAFT', 'PUBLISHED', 'HIDDEN');
create type nota_source_enum as enum ('BOOKING', 'PRODUCT_ORDER', 'DIRECT_SALE', 'RACKET_REPAIR', 'CORRECTION');

-- 1. Global Website Settings
create table website_settings (
  id integer primary key default 1 check (id = 1),
  venue_name text not null,
  venue_address text not null,
  venue_description text not null,
  hero_title text not null,
  hero_greeting text not null,
  hero_image_url text not null default '',
  whatsapp_number text not null default '',
  open_hour integer not null default 8 check (open_hour between 0 and 22),
  close_hour integer not null default 23 check (close_hour between 1 and 24 and close_hour > open_hour),
  hourly_rate integer not null default 10000 check (hourly_rate >= 0),
  minimum_booking_charge integer not null default 20000 check (minimum_booking_charge >= 0),
  facilities jsonb not null default '[]'::jsonb,
  version integer not null default 1,
  updated_at timestamptz not null default now()
);

-- 2. Courts 01–06
create table courts (
  id text primary key check (id ~ '^0[1-6]$'),
  name text not null,
  floor_type text not null default 'Karpet sintetis hijau',
  is_active boolean not null default true
);

-- 3. Guest Sessions (hashed opaque token only)
create table guest_sessions (
  id uuid primary key default gen_random_uuid(),
  token_hash text not null unique,
  customer_name text not null,
  whatsapp_normalized text not null,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null,
  revoked_at timestamptz
);
create index idx_guest_sessions_wa on guest_sessions (whatsapp_normalized);

-- 4. Bookings (atomic overlap protection via EXCLUDE gist)
create table bookings (
  id uuid primary key default gen_random_uuid(),
  public_ref text not null unique,
  source booking_source_enum not null default 'ONLINE',
  court_id text not null references courts(id),
  date_wib date not null,
  start_hour integer not null check (start_hour between 0 and 23),
  duration_hours integer not null check (duration_hours >= 1),
  end_hour integer not null check (end_hour between 1 and 24 and end_hour > start_hour),
  start_at timestamptz not null,
  end_at timestamptz not null,
  customer_name text not null,
  whatsapp_normalized text not null,
  guest_session_id uuid references guest_sessions(id),
  hourly_rate_snapshot integer not null,
  minimum_charge_snapshot integer not null,
  total_amount integer not null check (total_amount >= 0),
  reservation_status reservation_status_enum not null default 'PENDING_APPROVAL',
  session_status session_status_enum not null default 'NOT_STARTED',
  payment_status payment_status_enum not null default 'UNPAID',
  actual_start_at timestamptz,
  actual_end_at timestamptz,
  rejection_reason text,
  cancel_reason text,
  payment_confirmed_at timestamptz,
  late_note text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint bookings_no_overlap exclude using gist (
    court_id with =,
    tstzrange(start_at, end_at, '[)') with &&
  ) where (reservation_status in ('PENDING_APPROVAL', 'APPROVED'))
);
create index idx_bookings_date_court on bookings (date_wib, court_id);
create index idx_bookings_wa_time on bookings (whatsapp_normalized, start_at, end_at);

-- 5. Maintenance Blocks
create table maintenance_blocks (
  id uuid primary key default gen_random_uuid(),
  court_id text not null references courts(id),
  date_wib date not null,
  start_hour integer not null,
  end_hour integer not null check (end_hour > start_hour),
  start_at timestamptz not null,
  end_at timestamptz not null,
  reason text not null,
  created_at timestamptz not null default now()
);

-- 6. Products (no numeric stock counts!)
create table products (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  description text not null default '',
  price integer not null check (price >= 0),
  category product_category_enum not null,
  image_url text not null default '',
  is_available boolean not null default true,
  sort_order integer not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz
);

-- 7. Product Orders & Items
create table product_orders (
  id uuid primary key default gen_random_uuid(),
  public_order_id text not null unique,
  booking_id uuid not null references bookings(id),
  court_id text not null references courts(id),
  guest_session_id uuid not null references guest_sessions(id),
  customer_name text not null,
  total_amount integer not null check (total_amount >= 0),
  status order_status_enum not null default 'MENUNGGU',
  payment_status payment_status_enum not null default 'UNPAID',
  cancel_reason text,
  payment_confirmed_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table product_order_items (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references product_orders(id) on delete cascade,
  product_id uuid not null references products(id),
  product_name_snapshot text not null,
  unit_price_snapshot integer not null,
  quantity integer not null check (quantity >= 1),
  subtotal integer not null check (subtotal >= 0),
  item_status order_item_status_enum not null default 'ACTIVE',
  cancel_reason text
);

-- 8. Dynamic Content (Event & Perbaikan Frame Raket — Informative Only)
create table website_contents (
  id uuid primary key default gen_random_uuid(),
  kind content_kind_enum not null,
  title text not null,
  description text not null,
  image_url text not null default '',
  start_date date,
  end_date date,
  price_text text,
  status content_status_enum not null default 'DRAFT',
  sort_order integer not null default 1,
  version integer not null default 1,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  deleted_at timestamptz,
  check (end_date is null or start_date is null or end_date >= start_date)
);

-- 9. Nota (idempotent auto-creation once per booking/order)
create table notas (
  id uuid primary key default gen_random_uuid(),
  nota_code text not null unique,
  source nota_source_enum not null,
  reference_id uuid,
  title text not null,
  description text not null default '',
  amount integer not null,
  is_auto boolean not null default false,
  is_correction boolean not null default false,
  correction_of_id uuid references notas(id),
  correction_reason text,
  recorded_at timestamptz not null default now(),
  deleted_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create unique index uq_auto_nota_once
  on notas (source, reference_id)
  where is_auto = true and reference_id is not null and deleted_at is null;

-- 10. Expenses
create table expenses (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  category text not null,
  amount integer not null check (amount > 0),
  date_wib date not null,
  note text not null default '',
  receipt_image_path text,
  deleted_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

-- 11. Guest Notifications & Audit Log & Outbox
create table guest_notifications (
  id uuid primary key default gen_random_uuid(),
  guest_session_id uuid not null references guest_sessions(id),
  title text not null,
  message text not null,
  read_at timestamptz,
  created_at timestamptz not null default now()
);

create table audit_logs (
  id uuid primary key default gen_random_uuid(),
  actor text not null,
  action text not null,
  entity_type text not null,
  entity_id text not null,
  summary text not null,
  created_at timestamptz not null default now()
);

create table notification_outbox (
  id uuid primary key default gen_random_uuid(),
  channel text not null, -- 'FCM_ADMIN' | 'REALTIME_GUEST'
  event_type text not null,
  dedup_key text not null unique,
  payload jsonb not null,
  sent_at timestamptz,
  created_at timestamptz not null default now()
);

-- Enable RLS Default Deny across all tables
alter table website_settings enable row level security;
alter table courts enable row level security;
alter table guest_sessions enable row level security;
alter table bookings enable row level security;
alter table maintenance_blocks enable row level security;
alter table products enable row level security;
alter table product_orders enable row level security;
alter table product_order_items enable row level security;
alter table website_contents enable row level security;
alter table notas enable row level security;
alter table expenses enable row level security;
alter table guest_notifications enable row level security;
alter table audit_logs enable row level security;
alter table notification_outbox enable row level security;

-- Public read-only sanitized policies for safe catalog/hero/content
create policy public_read_settings on website_settings for select using (true);
create policy public_read_courts on courts for select using (true);
create policy public_read_products on products for select using (deleted_at is null);
create policy public_read_contents on website_contents
  for select using (
    deleted_at is null
    and status = 'PUBLISHED'
    and (kind <> 'EVENT' or (start_date is not null and end_date is not null and start_date <= (now() at time zone 'Asia/Jakarta')::date and end_date >= (now() at time zone 'Asia/Jakarta')::date))
  );
