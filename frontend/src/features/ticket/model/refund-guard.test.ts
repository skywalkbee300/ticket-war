import { beforeEach, describe, expect, it } from "vitest";
import { clearRefundGuard, guardRefundedTicket, hasAcceptedRefund, markRefundAccepted } from "./refund-guard";
import type { TicketSummary } from "./types";

describe("accepted refund guard", () => {
  beforeEach(clearRefundGuard);
  it("suppresses stale QR and gift actions for every ticket sharing the cancelled payment", () => {
    markRefundAccepted("pay_1");
    const stale = { paymentRequestId: "pay_1", status: "ISSUED", qrToken: "stale", canAcceptGift: true } as TicketSummary;
    expect(guardRefundedTicket(stale)).toMatchObject({ status: "ISSUED", qrToken: null, canAcceptGift: false, paymentDisplayText: "취소 처리 중" });
    expect(guardRefundedTicket({ ...stale, status: "CANCELLED" }).paymentDisplayText).toBe("취소됨");
    const other = { ...stale, paymentRequestId: "pay_2" };
    expect(guardRefundedTicket(other)).toBe(other);
  });
  it("restores persisted cancellation guards and ignores malformed storage", () => {
    sessionStorage.setItem("ticket-war:accepted-refunds", '["pay_3",null]');
    expect(hasAcceptedRefund("pay_3")).toBe(true);
    sessionStorage.setItem("ticket-war:accepted-refunds", "{");
    expect(hasAcceptedRefund("pay_3")).toBe(true);
    clearRefundGuard();
    expect(hasAcceptedRefund("pay_3")).toBe(false);
  });
});
