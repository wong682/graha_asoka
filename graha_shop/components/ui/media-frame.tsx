'use client';

import { useState } from 'react';
import { CalendarDays, Image as ImageIcon, Package, Wrench } from 'lucide-react';

interface MediaFrameProps {
  src: string | null | undefined;
  alt: string;
  aspectClass?: string;
  className?: string;
  fallbackVariant?: 'court' | 'event' | 'service' | 'product';
  priority?: boolean;
}

export function MediaFrame({
  src,
  alt,
  aspectClass = 'aspect-[4/3]',
  className = '',
  fallbackVariant = 'product',
  priority = false,
}: MediaFrameProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);

  const safeSrc = src?.trim() || '';
  const showFallback = !safeSrc || failedSrc === safeSrc;

  const Icon =
    fallbackVariant === 'event'
      ? CalendarDays
      : fallbackVariant === 'service'
        ? Wrench
        : fallbackVariant === 'court'
          ? ImageIcon
          : Package;

  return (
    <div
      className={`relative overflow-hidden bg-[#E7F4ED]/60 ${aspectClass} ${className}`}
    >
      {showFallback ? (
        <div className="w-full h-full flex flex-col items-center justify-center p-4 text-center bg-gradient-to-br from-[#F5F7F8] via-[#E7F4ED]/70 to-[#E4E4E7]/60">
          <Icon className="w-7 h-7 text-[#399873]" strokeWidth={1.6} />
          <span className="mt-2 text-xs text-[#52525B] line-clamp-2 max-w-[16ch]">
            {alt}
          </span>
        </div>
      ) : (
        <img
          key={safeSrc}
          src={safeSrc}
          alt={alt}
          referrerPolicy="no-referrer"
          loading={priority ? 'eager' : 'lazy'}
          onError={() => setFailedSrc(safeSrc)}
          className="w-full h-full object-cover transition-transform duration-300"
        />
      )}
    </div>
  );
}
