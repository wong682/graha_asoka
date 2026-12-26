'use client';

import { useCallback, useEffect, useMemo, useState } from 'react';
import Link from 'next/link';
import { motion, AnimatePresence } from 'motion/react';
import {
  AlertCircle,
  CheckCircle2,
  Minus,
  Plus,
  ShoppingBag,
  X,
} from 'lucide-react';
import { formatAdminPhoneDisplay, getWhatsAppUrl } from '@/lib/config/contact';
import { formatHourWIB, formatIDR } from '@/lib/domain/rules';
import { MediaFrame } from '@/components/ui/media-frame';
import { SiteShell } from '@/components/ui/site-shell';
import type { Product, ProductCategory, ProductOrder, WebsiteSettings } from '@/types/contracts';

interface ActiveOrderSession {
  id: string;
  public_ref: string;
  court_id: string;
  date_wib: string;
  start_hour: number;
  end_hour: number;
}

interface ProductsViewProps {
  initialSettings: WebsiteSettings;
  initialProducts: Product[];
}

const CATEGORIES: Array<'Semua' | ProductCategory> = [
  'Semua',
  'Makanan',
  'Minuman',
  'Perlengkapan',
];

export function ProductsView({ initialSettings, initialProducts }: ProductsViewProps) {
  const [products, setProducts] = useState<Product[]>(initialProducts);
  const [activeCategory, setActiveCategory] = useState<'Semua' | ProductCategory>('Semua');
  const [activeSessions, setActiveSessions] = useState<ActiveOrderSession[]>([]);
  const [selectedSessionId, setSelectedSessionId] = useState<string>('');
  const [unreadCount, setUnreadCount] = useState(0);

  const [cart, setCart] = useState<Record<string, number>>({});
  const [cartOpen, setCartOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [orderError, setOrderError] = useState<string | null>(null);
  const [createdOrder, setCreatedOrder] = useState<ProductOrder | null>(null);

  const refreshAll = useCallback(async () => {
    try {
      const [prodRes, histRes] = await Promise.all([
        fetch('/api/public/products', { cache: 'no-store' }),
        fetch('/api/guest/history', { cache: 'no-store' }),
      ]);
      if (prodRes.ok) {
        const pJson = await prodRes.json();
        setProducts(pJson.products || []);
      }
      if (histRes.ok) {
        const hJson = await histRes.json();
        const sessions: ActiveOrderSession[] = hJson.active_order_sessions || [];
        setActiveSessions(sessions);
        setUnreadCount(hJson.unread_count || 0);
        setSelectedSessionId((prev) => {
          if (sessions.some((s) => s.id === prev)) return prev;
          return sessions[0]?.id || '';
        });
      }
    } catch {
      // Keep existing state safely
    }
  }, []);

  useEffect(() => {
    let active = true;
    const run = async () => {
      try {
        const [prodRes, histRes] = await Promise.all([
          fetch('/api/public/products', { cache: 'no-store' }),
          fetch('/api/guest/history', { cache: 'no-store' }),
        ]);
        if (!active) return;
        if (prodRes.ok) {
          const pJson = await prodRes.json();
          setProducts(pJson.products || []);
        }
        if (histRes.ok) {
          const hJson = await histRes.json();
          const sessions: ActiveOrderSession[] = hJson.active_order_sessions || [];
          setActiveSessions(sessions);
          setUnreadCount(hJson.unread_count || 0);
          setSelectedSessionId((prev) => {
            if (sessions.some((s) => s.id === prev)) return prev;
            return sessions[0]?.id || '';
          });
        }
      } catch {
        // Keep existing state safely
      }
    };
    void run();
    return () => {
      active = false;
    };
  }, []);

  const filteredProducts = useMemo(() => {
    if (activeCategory === 'Semua') return products;
    return products.filter((p) => p.category === activeCategory);
  }, [products, activeCategory]);

  const cartItems = useMemo(() => {
    return Object.entries(cart)
      .map(([productId, qty]) => {
        const product = products.find((p) => p.id === productId);
        if (!product || qty <= 0) return null;
        return { product, quantity: qty, subtotal: product.price * qty };
      })
      .filter((x): x is { product: Product; quantity: number; subtotal: number } => Boolean(x));
  }, [cart, products]);

  const cartCount = cartItems.reduce((sum, i) => sum + i.quantity, 0);
  const cartTotal = cartItems.reduce((sum, i) => sum + i.subtotal, 0);
  const canOrderOnline = activeSessions.length > 0;

  const updateQty = (productId: string, delta: number) => {
    setOrderError(null);
    setCart((prev) => {
      const nextQty = (prev[productId] || 0) + delta;
      if (nextQty <= 0) {
        const copy = { ...prev };
        delete copy[productId];
        return copy;
      }
      return { ...prev, [productId]: Math.min(50, nextQty) };
    });
  };

  const handleCheckout = async () => {
    if (!canOrderOnline || !selectedSessionId || cartItems.length === 0) return;
    setSubmitting(true);
    setOrderError(null);
    try {
      const res = await fetch('/api/guest/orders', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Requested-With': 'GrahaShop',
        },
        body: JSON.stringify({
          booking_id: selectedSessionId,
          items: cartItems.map((ci) => ({
            product_id: ci.product.id,
            quantity: ci.quantity,
          })),
        }),
      });
      const json = await res.json();
      if (!res.ok) throw new Error(json.error || 'Gagal mengirim pesanan.');
      setCreatedOrder(json.order as ProductOrder);
      setCart({});
      setCartOpen(false);
      await refreshAll();
    } catch (err) {
      setOrderError(err instanceof Error ? err.message : 'Gagal mengirim pesanan.');
      await refreshAll();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <SiteShell settings={initialSettings} unreadNotifications={unreadCount}>
      <div className="max-w-6xl mx-auto px-4 md:px-6 pt-6 md:pt-8">
        <div className="flex flex-col sm:flex-row sm:items-end sm:justify-between gap-4 mb-6">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[#18181B]">
              Produk &amp; Kantin
            </h1>
            <p className="mt-1.5 text-sm text-[#52525B]">
              Pesan minuman, makanan, atau perlengkapan untuk diantar ke lapangan. Bayar langsung kepada petugas saat diterima.
            </p>
          </div>
          {cartCount > 0 && (
            <button
              type="button"
              onClick={() => setCartOpen(true)}
              className="inline-flex items-center justify-center gap-2 min-h-[44px] px-5 rounded-xl bg-[#18181B] hover:bg-[#27272A] text-white text-sm font-semibold whitespace-nowrap self-start sm:self-auto"
            >
              <ShoppingBag className="w-4 h-4" />
              <span className="tabular-nums">
                Keranjang ({cartCount}) · {formatIDR(cartTotal)}
              </span>
            </button>
          )}
        </div>

        {/* Order Eligibility Notice (Strict v3.2 §5 rule) */}
        <div
          className={`mb-6 p-4 rounded-2xl border text-sm ${
            canOrderOnline
              ? 'bg-[#E7F4ED] border-[#399873]/40 text-[#18181B]'
              : 'bg-white border-[#E4E4E7] text-[#52525B]'
          }`}
        >
          {canOrderOnline ? (
            <p>
              <strong className="text-[#18181B]">Sesi bermain aktif terdeteksi.</strong> Anda dapat memesan langsung ke{' '}
              {activeSessions.map((s) => `Lapangan ${s.court_id} (${s.public_ref})`).join(', ')}.
            </p>
          ) : (
            <p>
              <strong className="text-[#18181B]">Mode Katalog.</strong> Pengiriman order ke lapangan hanya tersedia bagi booking online dengan sesi bermain yang sedang aktif (sudah dimulai petugas). Walk-in dan pengunjung tetap dapat membeli langsung di kantin GOR.
            </p>
          )}
        </div>

        {/* Success Order Notice */}
        {createdOrder && (
          <div className="mb-6 p-5 rounded-2xl bg-white border border-[#399873]/40 flex items-start gap-3">
            <CheckCircle2 className="w-5 h-5 text-[#399873] shrink-0 mt-0.5" />
            <div className="flex-1 min-w-0 text-sm">
              <p className="font-semibold text-[#18181B]">
                Pesanan <span className="font-mono">{createdOrder.public_order_id}</span> dikirim
              </p>
              <p className="text-[#52525B] mt-0.5">
                Lapangan {createdOrder.court_id} · Total{' '}
                <strong className="font-mono tabular-nums text-[#18181B]">
                  {formatIDR(createdOrder.total_amount)}
                </strong>{' '}
                · Bayar saat pesanan diterima dari petugas.
              </p>
              <Link
                href="/history"
                className="inline-block mt-2 text-xs font-semibold text-[#399873] hover:underline"
              >
                Pantau status pesanan di Riwayat →
              </Link>
            </div>
          </div>
        )}

        {/* Interactive Category Segmented Filter */}
        <div className="flex items-center gap-1 p-1 bg-white border border-[#E4E4E7] rounded-xl overflow-x-auto mb-6 w-fit max-w-full">
          {CATEGORIES.map((cat) => {
            const active = activeCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setActiveCategory(cat)}
                className={`min-h-[40px] px-4 rounded-lg text-xs font-semibold transition-colors whitespace-nowrap shrink-0 ${
                  active
                    ? 'bg-[#399873] text-white'
                    : 'text-[#52525B] hover:text-[#18181B] hover:bg-[#F5F7F8]'
                }`}
              >
                {cat}
              </button>
            );
          })}
        </div>

        {/* Product Grid */}
        {filteredProducts.length === 0 ? (
          <div className="py-16 text-center bg-white rounded-3xl border border-[#E4E4E7]">
            <p className="text-sm font-medium text-[#18181B]">
              Belum ada produk pada kategori ini.
            </p>
          </div>
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {filteredProducts.map((product) => {
              const qty = cart[product.id] || 0;
              return (
                <article
                  key={product.id}
                  className="bg-white rounded-3xl overflow-hidden border border-[#E4E4E7] flex flex-col"
                >
                  <MediaFrame
                    src={product.image_url}
                    alt={product.name}
                    aspectClass="aspect-[4/3]"
                    fallbackVariant="product"
                  />
                  <div className="p-5 flex flex-col flex-1">
                    <p className="text-xs text-[#52525B]">
                      {product.category}
                      <span aria-hidden="true"> · </span>
                      <span className={product.is_available ? 'text-[#399873] font-medium' : 'text-[#52525B]'}>
                        {product.is_available ? 'Tersedia' : 'Stok Habis'}
                      </span>
                    </p>
                    <h2 className="mt-1.5 text-base font-semibold text-[#18181B]">
                      {product.name}
                    </h2>
                    <p className="mt-1.5 text-sm text-[#52525B] leading-relaxed flex-1">
                      {product.description}
                    </p>
                    <div className="mt-4 pt-4 border-t border-[#E4E4E7] flex items-center justify-between gap-3">
                      <span className="text-base font-bold font-mono tabular-nums text-[#18181B]">
                        {formatIDR(product.price)}
                      </span>
                      {!product.is_available ? (
                        <span className="text-xs font-medium text-[#A1A1AA]">
                          Tidak tersedia
                        </span>
                      ) : qty === 0 ? (
                        <button
                          type="button"
                          onClick={() => updateQty(product.id, 1)}
                          className="inline-flex items-center gap-1 min-h-[40px] px-4 rounded-xl bg-[#E7F4ED] hover:bg-[#399873] hover:text-white text-[#18181B] text-xs font-semibold transition-colors whitespace-nowrap"
                        >
                          <Plus className="w-3.5 h-3.5" />
                          <span>Tambah</span>
                        </button>
                      ) : (
                        <div className="inline-flex items-center gap-1 bg-[#F5F7F8] rounded-xl p-1 border border-[#E4E4E7]">
                          <button
                            type="button"
                            aria-label={`Kurangi ${product.name}`}
                            onClick={() => updateQty(product.id, -1)}
                            className="w-8 h-8 rounded-lg bg-white border border-[#E4E4E7] flex items-center justify-center text-[#18181B]"
                          >
                            <Minus className="w-3.5 h-3.5" />
                          </button>
                          <span className="min-w-[28px] text-center text-xs font-mono font-semibold tabular-nums">
                            {qty}
                          </span>
                          <button
                            type="button"
                            aria-label={`Tambah ${product.name}`}
                            onClick={() => updateQty(product.id, 1)}
                            className="w-8 h-8 rounded-lg bg-[#399873] text-white flex items-center justify-center"
                          >
                            <Plus className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </div>

      {/* Cart Drawer */}
      <AnimatePresence>
        {cartOpen && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={() => setCartOpen(false)}
            className="fixed inset-0 z-50 bg-black/40 backdrop-blur-[2px] flex justify-end"
          >
            <motion.aside
              initial={{ x: '100%' }}
              animate={{ x: 0 }}
              exit={{ x: '100%' }}
              transition={{ duration: 0.22, ease: [0.16, 1, 0.3, 1] }}
              onClick={(e) => e.stopPropagation()}
              className="w-full max-w-md bg-white h-full flex flex-col border-l border-[#E4E4E7]"
            >
              <div className="px-5 py-4 border-b border-[#E4E4E7] flex items-center justify-between">
                <h2 className="text-base font-bold text-[#18181B]">Keranjang Pesanan</h2>
                <button
                  type="button"
                  onClick={() => setCartOpen(false)}
                  aria-label="Tutup keranjang"
                  className="w-10 h-10 rounded-xl bg-[#F5F7F8] flex items-center justify-center text-[#18181B]"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              <div className="flex-1 overflow-y-auto p-5 space-y-4">
                {cartItems.length === 0 ? (
                  <p className="text-sm text-[#52525B] py-10 text-center">Keranjang masih kosong.</p>
                ) : (
                  <>
                    {cartItems.map(({ product, quantity, subtotal }) => (
                      <div
                        key={product.id}
                        className="flex items-center justify-between gap-3 pb-4 border-b border-[#E4E4E7]"
                      >
                        <div className="min-w-0">
                          <p className="text-sm font-semibold text-[#18181B] truncate">
                            {product.name}
                          </p>
                          <p className="text-xs text-[#52525B] font-mono tabular-nums mt-0.5">
                            {formatIDR(product.price)} × {quantity} = {formatIDR(subtotal)}
                          </p>
                        </div>
                        <div className="inline-flex items-center gap-1 shrink-0">
                          <button
                            type="button"
                            onClick={() => updateQty(product.id, -1)}
                            className="w-9 h-9 rounded-lg bg-[#F5F7F8] border border-[#E4E4E7] flex items-center justify-center"
                          >
                            <Minus className="w-3.5 h-3.5" />
                          </button>
                          <span className="w-7 text-center text-xs font-mono font-semibold tabular-nums">
                            {quantity}
                          </span>
                          <button
                            type="button"
                            onClick={() => updateQty(product.id, 1)}
                            className="w-9 h-9 rounded-lg bg-[#399873] text-white flex items-center justify-center"
                          >
                            <Plus className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      </div>
                    ))}

                    {canOrderOnline ? (
                      <div className="pt-2">
                        <label
                          htmlFor="active-session-select"
                          className="block text-xs font-medium text-[#18181B] mb-1.5"
                        >
                          Antar ke Lapangan (Sesi Online Aktif)
                        </label>
                        <select
                          id="active-session-select"
                          value={selectedSessionId}
                          onChange={(e) => setSelectedSessionId(e.target.value)}
                          className="w-full min-h-[46px] px-3 rounded-xl bg-white border border-[#E4E4E7] text-sm text-[#18181B]"
                        >
                          {activeSessions.map((s) => (
                            <option key={s.id} value={s.id}>
                              Lapangan {s.court_id} · {s.public_ref} ({formatHourWIB(s.start_hour)}–{formatHourWIB(s.end_hour)})
                            </option>
                          ))}
                        </select>
                      </div>
                    ) : (
                      <div className="p-3.5 rounded-xl bg-[#F5F7F8] border border-[#E4E4E7] text-xs text-[#52525B] flex items-start gap-2">
                        <AlertCircle className="w-4 h-4 shrink-0 mt-0.5 text-[#52525B]" />
                        <span>
                          Pemesanan antar ke lapangan memerlukan booking online dengan sesi bermain aktif. Silakan beli langsung di kantin GOR.
                        </span>
                      </div>
                    )}

                    {orderError && (
                      <div className="p-3 rounded-xl bg-red-50 border border-red-200 text-xs text-red-700 space-y-1">
                        <p>{orderError}</p>
                        <p>
                          <a
                            href={getWhatsAppUrl(initialSettings.whatsapp_number)}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="underline font-semibold"
                          >
                            Hubungi Admin ({formatAdminPhoneDisplay(initialSettings.whatsapp_number)})
                          </a>
                        </p>
                      </div>
                    )}
                  </>
                )}
              </div>

              <div className="p-5 border-t border-[#E4E4E7] bg-[#F5F7F8] space-y-3 pb-safe">
                <div className="flex items-baseline justify-between">
                  <span className="text-sm font-medium text-[#52525B]">Total Pesanan</span>
                  <span className="text-xl font-bold font-mono tabular-nums text-[#18181B]">
                    {formatIDR(cartTotal)}
                  </span>
                </div>
                <p className="text-xs text-[#52525B]">
                  Bayar langsung kepada petugas saat pesanan diterima.
                </p>
                <button
                  type="button"
                  disabled={!canOrderOnline || cartItems.length === 0 || submitting}
                  onClick={handleCheckout}
                  className="w-full min-h-[48px] rounded-xl bg-[#399873] hover:bg-[#2C7A5B] disabled:bg-[#E4E4E7] disabled:text-[#52525B] text-white text-sm font-semibold transition-colors"
                >
                  {submitting
                    ? 'Mengirim Pesanan...'
                    : canOrderOnline
                      ? 'Kirim Pesanan ke Lapangan'
                      : 'Khusus Sesi Online Aktif'}
                </button>
              </div>
            </motion.aside>
          </motion.div>
        )}
      </AnimatePresence>
    </SiteShell>
  );
}
