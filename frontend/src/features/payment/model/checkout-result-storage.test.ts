import { beforeEach, describe, expect, it } from "vitest";
import {
  consumeCheckoutResult,
  storeCheckoutResult,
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

  it("clears and returns null when stored value is invalid json", () => {
    window.sessionStorage.setItem("ticket-war:last-payment-checkout-result", "{invalid-json");

    expect(consumeCheckoutResult(1)).toBeNull();
    expect(window.sessionStorage.getItem("ticket-war:last-payment-checkout-result")).toBeNull();
  });
});
