import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  clearCheckoutResult,
  clearCheckoutSummary,
  consumeCheckoutResult,
  readCheckoutResult,
  readCheckoutSummary,
  storeCheckoutResult,
  storeCheckoutSummary,
} from "@/features/payment/model/checkout-result-storage";

describe("checkout result storage", () => {
  beforeEach(() => {
    window.sessionStorage.clear();
  });

  it("stores and consumes checkout result for matching game", () => {
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [
        {
          paymentRequestId: "pay_1",
          seatId: 101,
          paymentStatus: "SUCCESS",
          reservationStatus: "CONFIRMED",
          seatStatus: "BOOKED",
          applied: true,
          ignoredReason: null,
        },
      ],
    });

    expect(readCheckoutResult(1)?.checkoutResult).toBe("SUCCESS");

    const result = consumeCheckoutResult(1);

    expect(result?.checkoutResult).toBe("SUCCESS");
    expect(consumeCheckoutResult(1)).toBeNull();
  });

  it("keeps stored result when game id differs", () => {
    storeCheckoutResult({
      gameId: 2,
      checkoutResult: "FAIL",
      allApplied: false,
      appliedCount: 0,
      payments: [],
    });

    expect(consumeCheckoutResult(1)).toBeNull();
    expect(consumeCheckoutResult(2)?.checkoutResult).toBe("FAIL");
  });

  it("clears stored checkout result explicitly", () => {
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "CANCEL",
      allApplied: true,
      appliedCount: 0,
      payments: [],
    });

    clearCheckoutResult();

    expect(readCheckoutResult(1)).toBeNull();
  });

  it("clears and returns null when stored value is invalid json", () => {
    window.sessionStorage.setItem("ticket-war:last-payment-checkout-result", "{invalid-json");

    expect(consumeCheckoutResult(1)).toBeNull();
    expect(window.sessionStorage.getItem("ticket-war:last-payment-checkout-result")).toBeNull();
  });

  it("stores and reads checkout summary for matching game", () => {
    storeCheckoutSummary({
      gameId: 1,
      provider: "TICKET_WAR_SANDBOX",
      checkoutExpiresAt: "2099-01-01T00:00:00.000Z",
      paymentRequestCount: 1,
      totalAmount: 120000,
      refundDeadlineMinutes: 30,
      seats: [{ seatId: 101, label: "A-1-1", price: 120000 }],
      storedAt: "2026-06-28T00:00:00.000Z",
    });

    expect(readCheckoutSummary(1)?.totalAmount).toBe(120000);
    expect(readCheckoutSummary(2)).toBeNull();

    clearCheckoutSummary();

    expect(readCheckoutSummary(1)).toBeNull();
  });
  it.each([null, [], { gameId: 1 }, { gameId: 1, checkoutResult: "SUCCESS", allApplied: true, appliedCount: 0, payments: [null] },
    { gameId: 1, checkoutResult: "UNKNOWN", allApplied: true, appliedCount: 0, payments: [] }])("rejects incompatible persisted results: %j", (value) => {
    sessionStorage.setItem("ticket-war:last-payment-checkout-result", JSON.stringify(value));
    expect(readCheckoutResult(1)).toBeNull();
    expect(sessionStorage.getItem("ticket-war:last-payment-checkout-result")).toBeNull();
  });
  it("rejects incomplete summaries and safely handles unavailable storage", () => {
    sessionStorage.setItem("ticket-war:last-payment-checkout-summary", JSON.stringify({ gameId: 1, seats: null }));
    expect(readCheckoutSummary(1)).toBeNull();
    const blocked = vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => { throw new DOMException("blocked", "SecurityError"); });
    expect(readCheckoutResult(1)).toBeNull();
    expect(readCheckoutSummary(1)).toBeNull();
    blocked.mockRestore();
  });
});
