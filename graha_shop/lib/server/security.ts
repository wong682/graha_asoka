import crypto from 'node:crypto';
import type { NextRequest, NextResponse } from 'next/server';

export const GUEST_COOKIE_NAME = 'graha_guest_session';
const GUEST_SESSION_TTL_SECONDS = 60 * 60 * 24 * 30; // 30 days

const EPHEMERAL_SECRET = crypto.randomBytes(32).toString('hex');

export function getServerSecret(): string {
  return process.env.SESSION_SECRET?.trim() || EPHEMERAL_SECRET;
}

export function generateOpaqueToken(bytes = 32): string {
  return crypto.randomBytes(bytes).toString('base64url');
}

export function sha256Hex(value: string): string {
  return crypto.createHash('sha256').update(value).digest('hex');
}

/**
 * Emits iframe-safe guest session cookies directly via Set-Cookie header:
 * HttpOnly; Secure; SameSite=None; Partitioned
 */
export function setSessionCookie(
  res: NextResponse,
  name: string,
  token: string,
  maxAgeSeconds: number
): void {
  const cookie = [
    `${name}=${encodeURIComponent(token)}`,
    'Path=/',
    `Max-Age=${maxAgeSeconds}`,
    'HttpOnly',
    'Secure',
    'SameSite=None',
    'Partitioned',
  ].join('; ');
  res.headers.append('Set-Cookie', cookie);
}

export function clearSessionCookie(res: NextResponse, name: string): void {
  const cookie = [
    `${name}=`,
    'Path=/',
    'Max-Age=0',
    'HttpOnly',
    'Secure',
    'SameSite=None',
    'Partitioned',
  ].join('; ');
  res.headers.append('Set-Cookie', cookie);
}

export function setGuestCookie(res: NextResponse, token: string): void {
  setSessionCookie(res, GUEST_COOKIE_NAME, token, GUEST_SESSION_TTL_SECONDS);
}

export function getCookieFromRequest(req: NextRequest, name: string): string | null {
  const raw = req.cookies.get(name)?.value;
  return raw ? decodeURIComponent(raw) : null;
}

/**
 * Verifies Origin/Host match or X-Requested-With custom header for CSRF protection
 * on cookie-authenticated mutations.
 */
export function verifyMutationOrigin(req: NextRequest): boolean {
  const xrw = req.headers.get('x-requested-with');
  if (xrw === 'GrahaShop') return true;

  const origin = req.headers.get('origin');
  if (!origin) return false;

  try {
    const originHost = new URL(origin).host.toLowerCase();
    const forwardedHost = req.headers.get('x-forwarded-host')?.split(',')[0]?.trim().toLowerCase();
    const host = req.headers.get('host')?.toLowerCase();
    return originHost === forwardedHost || originHost === host;
  } catch {
    return false;
  }
}

export function sanitizeImageUrl(url: string | undefined | null): string {
  if (!url) return '';
  const trimmed = url.trim();
  if (!trimmed) return '';
  if (trimmed.startsWith('/')) {
    return trimmed.startsWith('//') ? '' : trimmed;
  }
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      return parsed.toString();
    }
    return '';
  } catch {
    return '';
  }
}

// Lightweight sliding-window in-memory rate limiter
const rateBuckets = new Map<string, { count: number; resetAt: number }>();

export function checkRateLimit(
  req: NextRequest,
  bucket: string,
  maxRequests = 40,
  windowMs = 60_000
): boolean {
  const ip =
    req.headers.get('x-forwarded-for')?.split(',')[0]?.trim() ||
    req.headers.get('x-real-ip') ||
    'local';
  const key = `${bucket}:${ip}`;
  const now = Date.now();
  const entry = rateBuckets.get(key);

  if (!entry || now > entry.resetAt) {
    rateBuckets.set(key, { count: 1, resetAt: now + windowMs });
    return true;
  }
  if (entry.count >= maxRequests) {
    return false;
  }
  entry.count += 1;
  return true;
}
