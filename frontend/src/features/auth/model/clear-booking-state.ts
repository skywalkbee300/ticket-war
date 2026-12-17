import { clearRefundGuard } from "@/features/ticket/model/refund-guard";
import { getSessionProfileFromAccessToken } from "@/shared/auth/jwt";

const OWNER_KEY = "ticket-war:booking-state-owner";

const prefixes = [
  "ticket-war:last-payment-checkout-", "ticket-war:checkout-draft:",
  "ticket-war:pending-checkout-holds:", "ticket-war:payment-deadline:",
  "ticket-war:seat-room-expires-at:", "ticket-war:booking-window-game:holds:",
];

export function clearUserBookingState(): void {
  clearRefundGuard();
  try {
    const keys = Object.keys(window.sessionStorage);
    for (const key of keys) if (prefixes.some((prefix) => key.startsWith(prefix))) window.sessionStorage.removeItem(key);
    window.sessionStorage.removeItem(OWNER_KEY);
  } catch { /* Authentication must still work when browser storage is blocked. */ }
}

export function synchronizeBookingOwner(accessToken: string): void {
  const userId = getSessionProfileFromAccessToken(accessToken).userId;
  if (!userId) return;
  try {
    const owner = window.sessionStorage.getItem(OWNER_KEY);
    if (owner !== null && owner !== userId) clearUserBookingState();
    window.sessionStorage.setItem(OWNER_KEY, userId);
  } catch { /* Ignore unavailable storage. */ }
}
