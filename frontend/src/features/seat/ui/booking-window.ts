

const KEY = "ticket-war:booking-window-game";

export function bookingWindowGameId(): number | null {
  try {
    const id = Number(window.sessionStorage.getItem(KEY));
    return Number.isSafeInteger(id) && id > 0 ? id : null;
  } catch { return null; }
}

export function markBookingWindow(gameId: number): void {
  try { window.sessionStorage.setItem(KEY, String(gameId)); } catch { /* Popup name remains a fallback. */ }
}

export function clearBookingWindow(): void {
  try { window.sessionStorage.removeItem(KEY); } catch { /* Ignore unavailable storage. */ }
}

export function readBookingWindowHolds(gameId: number): number[] {
  try {
    const ids: unknown = JSON.parse(window.sessionStorage.getItem(`${KEY}:holds:${gameId}`) ?? "[]");
    return Array.isArray(ids) ? ids.filter((id): id is number => Number.isSafeInteger(id) && id > 0) : [];
  } catch { return []; }
}

export function trackBookingWindowHolds(gameId: number, ids: number[]): void {
  try {
    const all = [...new Set([...readBookingWindowHolds(gameId), ...ids])];
    window.sessionStorage.setItem(`${KEY}:holds:${gameId}`, JSON.stringify(all));
  } catch { /* Server hold TTL remains the fallback. */ }
}

export function clearBookingWindowHolds(gameId: number): void {
  try { window.sessionStorage.removeItem(`${KEY}:holds:${gameId}`); } catch { /* Ignore unavailable storage. */ }
}

export function isBookingWindow(pathname = window.location.pathname): boolean {
  return pathname.startsWith("/seat-window/") || bookingWindowGameId() !== null || window.name.startsWith("ticket-war-seat-");
}

