import type { PaymentCheckoutCompleteResponse } from "@/features/payment/model/types";

const STORAGE_KEY = "ticket-war:last-payment-checkout-result";
const SUMMARY_STORAGE_KEY = "ticket-war:last-payment-checkout-summary";

export interface PaymentCheckoutSummarySeat {
  seatId: number;
  label: string;
  price: number;
  ticketType?: string | null;
  deliveryMethod?: string | null;
  promotionCode?: string | null;
}

export interface PaymentCheckoutSummary {
  gameId: number;
  provider: string;
  checkoutExpiresAt: string;
  paymentRequestCount: number;
  totalAmount: number;
  refundDeadlineMinutes: number | null;
  seats: PaymentCheckoutSummarySeat[];
  storedAt: string;
}

export function storeCheckoutResult(result: PaymentCheckoutCompleteResponse): void {
  window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(result));
}

export function readCheckoutResult(gameId: number): PaymentCheckoutCompleteResponse | null {
  const raw = window.sessionStorage.getItem(STORAGE_KEY);
  if (!raw) {
    return null;
  }

  try {
    const parsed = JSON.parse(raw) as PaymentCheckoutCompleteResponse;
    return parsed.gameId === gameId ? parsed : null;
  } catch {
    window.sessionStorage.removeItem(STORAGE_KEY);
    return null;
  }
}

export function consumeCheckoutResult(gameId: number): PaymentCheckoutCompleteResponse | null {
  const parsed = readCheckoutResult(gameId);
  if (parsed) {
    window.sessionStorage.removeItem(STORAGE_KEY);
    return parsed;
  }
  return null;
}

export function clearCheckoutResult(): void {
  window.sessionStorage.removeItem(STORAGE_KEY);
}

export function storeCheckoutSummary(summary: PaymentCheckoutSummary): void {
  window.sessionStorage.setItem(SUMMARY_STORAGE_KEY, JSON.stringify(summary));
}

export function readCheckoutSummary(gameId: number): PaymentCheckoutSummary | null {
  const raw = window.sessionStorage.getItem(SUMMARY_STORAGE_KEY);
  if (!raw) {
    return null;
  }

  try {
    const parsed = JSON.parse(raw) as PaymentCheckoutSummary;
    return parsed.gameId === gameId ? parsed : null;
  } catch {
    window.sessionStorage.removeItem(SUMMARY_STORAGE_KEY);
    return null;
  }
}

export function clearCheckoutSummary(): void {
  window.sessionStorage.removeItem(SUMMARY_STORAGE_KEY);
}
