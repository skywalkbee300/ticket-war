import { beforeEach, describe, expect, it } from "vitest";
import { clearUserBookingState, synchronizeBookingOwner } from "./clear-booking-state";
import { hasAcceptedRefund, markRefundAccepted } from "@/features/ticket/model/refund-guard";

const token = (sub: string) => `header.${btoa(JSON.stringify({ sub, role: "USER" }))}.signature`;

describe("user booking state", () => {
  beforeEach(() => { sessionStorage.clear(); clearUserBookingState(); });

  it("clears private drafts and refund guards but preserves window identity and unrelated preferences", () => {
    for (const key of ["ticket-war:last-payment-checkout-result", "ticket-war:last-payment-checkout-summary",
      "ticket-war:checkout-draft:7", "ticket-war:pending-checkout-holds:7", "ticket-war:payment-deadline:7",
      "ticket-war:seat-room-expires-at:7", "ticket-war:booking-window-game:holds:7"]) sessionStorage.setItem(key, "private");
    sessionStorage.setItem("ticket-war:booking-window-game", "7");
    sessionStorage.setItem("theme", "light");
    markRefundAccepted("pay_1");
    clearUserBookingState();
    expect(Object.keys(sessionStorage).sort()).toEqual(["theme", "ticket-war:booking-window-game"]);
    expect(hasAcceptedRefund("pay_1")).toBe(false);
  });

  it("retains same-user drafts on refresh and clears them when the refreshed account changes", () => {
    synchronizeBookingOwner(token("1"));
    sessionStorage.setItem("ticket-war:checkout-draft:7", "draft");
    synchronizeBookingOwner(token("1"));
    expect(sessionStorage.getItem("ticket-war:checkout-draft:7")).toBe("draft");
    synchronizeBookingOwner(token("2"));
    expect(sessionStorage.getItem("ticket-war:checkout-draft:7")).toBeNull();
    expect(sessionStorage.getItem("ticket-war:booking-state-owner")).toBe("2");
  });
});
