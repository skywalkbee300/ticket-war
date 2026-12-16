import { useEffect, useState } from "react";

const key = (gameId: number) => `ticket-war:payment-deadline:${gameId}`;
export function readPaymentDeadline(gameId: number): string | null {
  try {
    const value = window.sessionStorage.getItem(key(gameId));
    return value && Number.isFinite(Date.parse(value)) ? value : null;
  } catch { return null; }
}
export function storePaymentDeadline(gameId: number, deadline: string): void {
  if (!Number.isFinite(Date.parse(deadline))) return;
  try { window.sessionStorage.setItem(key(gameId), deadline); } catch { /* Server remains authoritative. */ }
}
export function clearPaymentDeadline(gameId: number): void {
  try { window.sessionStorage.removeItem(key(gameId)); } catch { /* Ignore unavailable storage. */ }
}
export function usePaymentRemainingSeconds(deadline: string | null): number | null {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, [deadline]);
  return deadline ? Math.max(0, Math.ceil((Date.parse(deadline) - now) / 1000)) : null;
}
