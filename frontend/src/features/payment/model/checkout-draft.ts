import type { TicketDeliveryMethod, TicketType } from "@/features/seat/model/types";
import { readPaymentDeadline } from "./payment-deadline";

export interface CheckoutDraft {
  deadline: string;
  ticketType: TicketType;
  promotionCode: string;
  deliveryMethod: TicketDeliveryMethod;
  paymentMethodType: "CARD" | "EASY_PAY" | "BANK_TRANSFER";
  step: "DISCOUNT" | "DELIVERY";
}

const key = (gameId: number) => `ticket-war:checkout-draft:${gameId}`;

export function readCheckoutDraft(gameId: number): CheckoutDraft | null {
  try {
    const draft: unknown = JSON.parse(window.sessionStorage.getItem(key(gameId)) ?? "null");
    if (!draft || typeof draft !== "object") return null;
    const value = draft as Record<string, unknown>;
    if (!["ticketType", "deliveryMethod", "paymentMethodType", "step"].every((field) => typeof value[field] === "string")) return null;
    const deadline = readPaymentDeadline(gameId);
    // Scope the draft to the original hold, not just the game or browser window.
    if (!deadline || typeof value.deadline !== "string" || Date.parse(value.deadline) !== Date.parse(deadline)
      || !["ADULT", "YOUTH", "CHILD", "SENIOR", "DISABLED", "MERIT"].includes(String(value.ticketType))
      || !["MOBILE_QR", "PAPER_PICKUP", "BOX_OFFICE_PAPER"].includes(String(value.deliveryMethod))
      || !["CARD", "EASY_PAY", "BANK_TRANSFER"].includes(String(value.paymentMethodType))
      || !["DISCOUNT", "DELIVERY"].includes(String(value.step))
      || typeof value.promotionCode !== "string") return null;
    return value as unknown as CheckoutDraft;
  } catch { return null; }
}

export function storeCheckoutDraft(gameId: number, draft: CheckoutDraft): void {
  try { window.sessionStorage.setItem(key(gameId), JSON.stringify(draft)); }
  catch { /* The server deadline and reservation remain authoritative. */ }
}

export function clearCheckoutDraft(gameId: number): void {
  try { window.sessionStorage.removeItem(key(gameId)); }
  catch { /* Ignore unavailable storage. */ }
}
