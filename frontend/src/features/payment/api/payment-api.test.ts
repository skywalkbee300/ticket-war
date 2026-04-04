import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { paymentEntryApi, paymentFailApi, paymentSuccessApi } from "./payment-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("payment api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls payment entry endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      paymentRequestId: "p-1",
      reservationId: 10,
      seatId: 20,
      paymentStatus: "PENDING",
      reservationStatus: "HELD",
      seatStatus: "HELD",
      holdExpiresAt: "2026-01-01T00:00:00.000Z",
    });

    await paymentEntryApi({
      gameId: 1,
      seatId: 20,
      amount: 10000,
      idempotencyKey: "idem-key",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/entry", {
      method: "POST",
      body: {
        gameId: 1,
        seatId: 20,
        amount: 10000,
        idempotencyKey: "idem-key",
      },
      auth: true,
    });
  });

  it("calls payment success endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      paymentRequestId: "p-1",
      paymentStatus: "SUCCESS",
      reservationStatus: "CONFIRMED",
      seatStatus: "BOOKED",
      respondedAt: null,
    });

    await paymentSuccessApi("p-1");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/p-1/success", {
      method: "POST",
      auth: true,
    });
  });

  it("calls payment fail endpoint with default payload", async () => {
    requestMock.mockResolvedValueOnce({
      paymentRequestId: "p-2",
      paymentStatus: "FAILED",
      reservationStatus: "CANCELLED",
      seatStatus: "AVAILABLE",
      respondedAt: null,
    });

    await paymentFailApi("p-2");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/p-2/fail", {
      method: "POST",
      body: {},
      auth: true,
    });
  });
});
