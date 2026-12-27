import 'server-only';
import { createServerSupabaseClient } from '@/lib/server/supabase';
import { resolveOfficialWhatsAppNumber } from '@/lib/config/contact';
import { addDaysToWibDate, getWibDateString, MAX_BOOKING_DAYS_AHEAD } from '@/lib/domain/rules';
import type { PublicBootstrapData, ContentItem, Product, WebsiteSettings, Court } from '@/types/contracts';

export async function getPublicSettings(): Promise<{settings: WebsiteSettings; courts: Court[]}> {
  const db = createServerSupabaseClient();
  const [s,c] = await Promise.all([
    db.from('website_settings').select('venue_name,venue_address,venue_description,hero_title,hero_greeting,hero_image_url,whatsapp_number,open_hour,close_hour,hourly_rate,minimum_booking_charge,facilities,updated_at,version').eq('id',1).single(),
    db.from('courts').select('id,name,floor_type,is_active').order('id')
  ]);
  if (s.error || c.error || !s.data || !c.data) throw new Error('Public settings unavailable');
  return {settings: {...s.data, whatsapp_number: resolveOfficialWhatsAppNumber(s.data.whatsapp_number)}, courts:c.data};
}

export async function getPublicBootstrapData(): Promise<PublicBootstrapData> {
  const db = createServerSupabaseClient();
  const now = new Date();
  const today = getWibDateString(now);
  const [base,e,r] = await Promise.all([
    getPublicSettings(),
    db.from('events').select('id,title,description,image_asset_id,start_date,end_date,sort_order,created_at,updated_at').eq('is_published',true).eq('is_deleted',false).lte('start_date',today).gte('end_date',today).order('sort_order'),
    db.from('racket_services').select('id,title,description,image_asset_id,price_text,sort_order,created_at,updated_at').eq('is_published',true).eq('is_deleted',false).order('sort_order')
  ]);
  if(e.error || r.error || !e.data || !r.data) throw new Error('Public content unavailable');
  const ids = [...new Set([...e.data,...r.data].map(x=>x.image_asset_id).filter(Boolean))];
  const images = new Map<string,string>();
  if(ids.length){
    const a = await db.from('media_assets').select('id,bucket_id,storage_path').in('id',ids);
    if(a.error) throw new Error('Media unavailable');
    for(const x of a.data ?? []) {
      const signed = await db.storage.from(x.bucket_id).createSignedUrl(x.storage_path, 600);
      if(!signed.error && signed.data) images.set(x.id,signed.data.signedUrl);
    }
  }
  const events: ContentItem[] = e.data.map(x=>({id:x.id,title:x.title,description:x.description,image_url:images.get(x.image_asset_id) ?? '',start_date:x.start_date,end_date:x.end_date,price_text:null,kind:'EVENT',status:'PUBLISHED',sort_order:x.sort_order,version:1,created_at:x.created_at,updated_at:x.updated_at,deleted_at:null}));
  const services: ContentItem[] = r.data.map(x=>({id:x.id,title:x.title,description:x.description,image_url:images.get(x.image_asset_id) ?? '',start_date:null,end_date:null,price_text:x.price_text,kind:'SERVICE',status:'PUBLISHED',sort_order:x.sort_order,version:1,created_at:x.created_at,updated_at:x.updated_at,deleted_at:null}));
  return {...base,events,services,server_now:now.toISOString(),today_wib:today,max_date_wib:addDaysToWibDate(today,MAX_BOOKING_DAYS_AHEAD)};
}

export async function getPublicProducts(): Promise<Product[]> {
  const db = createServerSupabaseClient();
  const p = await db.from('products').select('id,name,description,price,category,is_available,sort_order,created_at,updated_at').eq('is_deleted',false).order('sort_order').order('name');
  if(p.error || !p.data) throw new Error('Products unavailable');
  const categories: Record<string,Product['category']> = {FOOD:'Makanan',DRINK:'Minuman',EQUIPMENT:'Perlengkapan'};
  if (!p.data.length) return [];

  // The Android repository stores product photos in product_images.storage_path,
  // in the private product-images bucket. Only sign photos for listed products.
  const rows = await db.from('product_images')
    .select('id,product_id,storage_path,is_primary,sort_order')
    .in('product_id', p.data.map(x => x.id))
    .order('is_primary', { ascending: false })
    .order('sort_order')
    .order('id');
  if (rows.error || !rows.data) throw new Error('Product images unavailable');
  const paths = new Map<string, string>();
  for (const row of rows.data) {
    if (!paths.has(row.product_id) && typeof row.storage_path === 'string' && row.storage_path.trim()) {
      paths.set(row.product_id, row.storage_path);
    }
  }
  const images = new Map<string, string>();
  await Promise.all([...paths].map(async ([id, path]) => {
    const signed = await db.storage.from('product-images').createSignedUrl(path, 600);
    if (!signed.error && signed.data?.signedUrl) images.set(id, signed.data.signedUrl);
    else console.warn('Product image signing failed');
  }));
  return p.data.map(x => ({ ...x, category: categories[x.category], image_url: images.get(x.id) ?? '', deleted_at: null }));
}
