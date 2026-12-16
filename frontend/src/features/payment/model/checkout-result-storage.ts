import type { PaymentCheckoutCompleteResponse } from "@/features/payment/model/types";

const STORAGE_KEY = "ticket-war:last-payment-checkout-result";
const SUMMARY_STORAGE_KEY = "ticket-war:last-payment-checkout-summary";

function isRecord(value: unknown): value is Record<string, unknown> {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}
const positiveId = (value: unknown): value is number => typeof value === "number" && Number.isSafeInteger(value) && value > 0;
const nonNegative = (value: unknown): value is number => typeof value === "number" && Number.isFinite(value) && value >= 0;
const optionalString = (value: unknown) => value == null || typeof value === "string";

export function isCheckoutResult(value: unknown): value is PaymentCheckoutCompleteResponse {
  return isRecord(value) && positiveId(value.gameId)
    && typeof value.checkoutResult === "string" && ["SUCCESS", "FAIL", "CANCEL"].includes(value.checkoutResult)
    && typeof value.allApplied === "boolean" && nonNegative(value.appliedCount) && Number.isInteger(value.appliedCount)
    && Array.isArray(value.payments) && value.payments.every((item: unknown) => isRecord(item)
      && typeof item.paymentRequestId === "string" && item.paymentRequestId.length > 0 && typeof item.applied === "boolean"
      && (item.seatId == null || positiveId(item.seatId))
      && [item.paymentStatus, item.reservationStatus, item.seatStatus, item.ignoredReason].every(optionalString)
      && (item.reservationStatePending === undefined || typeof item.reservationStatePending === "boolean"));
}

function readValidated<T>(key: string, valid: (value: unknown) => value is T): T | null {
  try {
    const raw = window.sessionStorage.getItem(key);
    if (!raw) return null;
    const value: unknown = JSON.parse(raw);
    if (valid(value)) return value;
  } catch { /* Recover from unavailable storage and incompatible persisted data. */ }
  removeItem(key);
  return null;
}

function removeItem(key: string): void {
  try { window.sessionStorage.removeItem(key); } catch { /* Ignore unavailable storage. */ }
}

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
  const parsed = readValidated(STORAGE_KEY, isCheckoutResult);
  return parsed?.gameId === gameId ? parsed : null;
}

export function consumeCheckoutResult(gameId: number): PaymentCheckoutCompleteResponse | null {
  const parsed = readCheckoutResult(gameId);
  if (parsed) {
    removeItem(STORAGE_KEY);
    return parsed;
  }
  return null;
}

export function clearCheckoutResult(): void {
  removeItem(STORAGE_KEY);
}

export function storeCheckoutSummary(summary: PaymentCheckoutSummary): boolean {
  try {
    window.sessionStorage.setItem(SUMMARY_STORAGE_KEY, JSON.stringify(summary));
    return true;
  } catch {
    // The optional display summary must not block a server-prepared checkout.
    removeItem(SUMMARY_STORAGE_KEY);
    return false;
  }
}

export function readCheckoutSummary(gameId: number): PaymentCheckoutSummary | null {
  const parsed = readValidated(SUMMARY_STORAGE_KEY, isCheckoutSummary);
  return parsed?.gameId === gameId ? parsed : null;
}

export function clearCheckoutSummary(): void {
  removeItem(SUMMARY_STORAGE_KEY);
}

function isCheckoutSummary(value: unknown): value is PaymentCheckoutSummary {
  return isRecord(value) && positiveId(value.gameId) && typeof value.provider === "string"
    && typeof value.checkoutExpiresAt === "string" && Number.isFinite(Date.parse(value.checkoutExpiresAt))
    && typeof value.storedAt === "string" && Number.isFinite(Date.parse(value.storedAt))
    && nonNegative(value.paymentRequestCount) && Number.isInteger(value.paymentRequestCount) && nonNegative(value.totalAmount)
    && (value.refundDeadlineMinutes === null || nonNegative(value.refundDeadlineMinutes))
    && Array.isArray(value.seats) && value.seats.every((seat: unknown) => isRecord(seat)
      && positiveId(seat.seatId) && typeof seat.label === "string" && nonNegative(seat.price)
      && [seat.ticketType, seat.deliveryMethod, seat.promotionCode].every(optionalString));
}
