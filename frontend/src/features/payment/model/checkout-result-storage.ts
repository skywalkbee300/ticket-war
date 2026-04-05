import type { PaymentCheckoutCompleteResponse } from "@/features/payment/model/types";

const STORAGE_KEY = "ticket-war:last-payment-checkout-result";

export function storeCheckoutResult(result: PaymentCheckoutCompleteResponse): void {
  window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(result));
}

export function consumeCheckoutResult(gameId: number): PaymentCheckoutCompleteResponse | null {
  const raw = window.sessionStorage.getItem(STORAGE_KEY);
  if (!raw) {
    return null;
  }

  try {
    const parsed = JSON.parse(raw) as PaymentCheckoutCompleteResponse;
    if (parsed.gameId !== gameId) {
      return null;
    }
    window.sessionStorage.removeItem(STORAGE_KEY);
    return parsed;
  } catch {
    window.sessionStorage.removeItem(STORAGE_KEY);
    return null;
  }
}
