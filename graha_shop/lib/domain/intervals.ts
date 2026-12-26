export function isCalendarDate(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const date = new Date(value + 'T00:00:00Z');
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

export function exceedsConcurrentLimit(intervals: readonly (readonly [number, number])[], start: number, end: number, limit = 3): boolean {
  if (end <= start) return true;
  const events: [number, number][] = [[start, 1], [end, -1]];
  for (const [s, e] of intervals) {
    const lo = Math.max(s, start), hi = Math.min(e, end);
    if (lo < hi) events.push([lo, 1], [hi, -1]);
  }
  events.sort((a,b) => a[0]-b[0] || a[1]-b[1]);
  let count = 0;
  return events.some(([, delta]) => (count += delta) > limit);
}
