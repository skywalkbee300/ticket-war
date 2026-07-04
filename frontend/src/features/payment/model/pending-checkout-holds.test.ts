import { afterEach, describe, expect, it, vi } from "vitest";
import {
  clearPendingCheckoutHoldReservationIds,
  consumePendingCheckoutHoldReservationIds,
  storePendingCheckoutHoldReservationIds,
} from "@/features/payment/model/pending-checkout-holds";

describe("pending checkout holds storage", () => {
  afterEach(() => {
    vi.restoreAllMocks();
    window.sessionStorage.clear();
  });

  it("stores unique reservation ids and consumes them once", () => {
    storePendingCheckoutHoldReservationIds(1, [9001, 9001, 9002]);

    expect(consumePendingCheckoutHoldReservationIds(1)).toEqual([9001, 9002]);
    expect(consumePendingCheckoutHoldReservationIds(1)).toEqual([]);
  });

  it("clears pending reservation ids", () => {
    storePendingCheckoutHoldReservationIds(1, [9001]);

    clearPendingCheckoutHoldReservationIds(1);

    expect(consumePendingCheckoutHoldReservationIds(1)).toEqual([]);
  });

  it("ignores sessionStorage failures without breaking checkout flow", () => {
    vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => {
      throw new Error("storage blocked");
    });
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => {
      throw new Error("storage blocked");
    });
    vi.spyOn(Storage.prototype, "removeItem").mockImplementation(() => {
      throw new Error("storage blocked");
    });

    expect(() => storePendingCheckoutHoldReservationIds(1, [9001])).not.toThrow();
    expect(() => clearPendingCheckoutHoldReservationIds(1)).not.toThrow();
    expect(consumePendingCheckoutHoldReservationIds(1)).toEqual([]);
  });
});
