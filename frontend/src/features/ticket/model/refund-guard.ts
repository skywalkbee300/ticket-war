import type { TicketSummary } from "./types";

const KEY = "ticket-war:accepted-refunds";
const accepted = new Set<string>();

export function hasAcceptedRefund(paymentRequestId: string): boolean {
  try {
    const stored: unknown = JSON.parse(sessionStorage.getItem(KEY) ?? "[]");
    if (Array.isArray(stored)) for (const id of stored) if (typeof id === "string") accepted.add(id);
  } catch { /* Keep the in-memory guard when storage is unavailable. */ }
  return accepted.has(paymentRequestId);
}

export function markRefundAccepted(paymentRequestId: string): void {
  hasAcceptedRefund(paymentRequestId);
  accepted.add(paymentRequestId);
  try { sessionStorage.setItem(KEY, JSON.stringify([...accepted])); } catch { /* Guard remains active in this window. */ }
}

export function clearRefundGuard(): void {
  accepted.clear();
  try { sessionStorage.removeItem(KEY); } catch { /* Ignore unavailable storage. */ }
}

// A lagging read model must never restore entry credentials after cancellation was accepted.
export function guardRefundedTicket(ticket: TicketSummary): TicketSummary {
  if (!hasAcceptedRefund(ticket.paymentRequestId)) return ticket;
  return { ...ticket, qrToken: null, canAcceptGift: false, canDeclineGift: false, canRevokeGift: false, canReturnGift: false,
    paymentDisplayText: ticket.status === "CANCELLED" ? "취소됨" : "취소 처리 중" };
}
