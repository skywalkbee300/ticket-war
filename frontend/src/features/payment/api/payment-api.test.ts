import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  getRefundablePaymentsApi,
  paymentBatchCancelApi,
  paymentCheckoutCompleteApi,
  paymentCheckoutPrepareApi,
  paymentBatchEntryApi,
  paymentBatchFailApi,
  paymentBatchSuccessApi,
  paymentCancelApi,
  paymentEntryApi,
  paymentFailApi,
  paymentSuccessApi,
} from "./payment-api";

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

  it("calls payment batch entry endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "p-1",
          reservationId: 10,
          seatId: 20,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2026-01-01T00:00:00.000Z",
        },
      ],
    });

    await paymentBatchEntryApi(
      {
        gameId: 1,
        items: [
          {
            seatId: 20,
            amount: 10000,
            idempotencyKey: "idem-key-20",
          },
        ],
      },
      { queueToken: "queue-token-1" }
    );

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/entry/batch", {
      method: "POST",
      body: {
        gameId: 1,
        items: [
          {
            seatId: 20,
            amount: 10000,
            idempotencyKey: "idem-key-20",
          },
        ],
      },
      headers: { "X-Queue-Token": "queue-token-1" },
      auth: true,
    });
  });

  it("calls payment checkout prepare endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      checkoutToken: "checkout-token-1",
      expiresAt: "2026-04-05T00:00:00.000Z",
      provider: "TICKET_WAR_SANDBOX",
      checkoutUrl:
        "/payments/checkout/sandbox?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      callbackUrl:
        "/payments/checkout?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      paymentRequestCount: 2,
      totalAmount: 240000,
    });

    await paymentCheckoutPrepareApi({
      gameId: 1,
      paymentRequestIds: ["p-1", "p-2"],
      paymentMethodType: "EASY_PAY",
      paymentMethodLabel: "간편결제",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/checkout/prepare", {
      method: "POST",
      body: {
        gameId: 1,
        paymentRequestIds: ["p-1", "p-2"],
        paymentMethodType: "EASY_PAY",
        paymentMethodLabel: "간편결제",
      },
      auth: true,
    });
  });

  it("calls payment checkout complete endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 2,
      payments: [],
    });

    await paymentCheckoutCompleteApi({
      checkoutToken: "checkout-token-1",
      outcome: "SUCCESS",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/checkout/complete", {
      method: "POST",
      body: {
        checkoutToken: "checkout-token-1",
        outcome: "SUCCESS",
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

  it("calls payment batch success endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "p-1",
          paymentStatus: "SUCCESS",
          reservationStatus: "CONFIRMED",
          seatStatus: "BOOKED",
          respondedAt: null,
        },
      ],
    });

    await paymentBatchSuccessApi({
      paymentRequestIds: ["p-1", "p-2"],
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/success/batch", {
      method: "POST",
      body: {
        paymentRequestIds: ["p-1", "p-2"],
      },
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

  it("calls payment batch fail endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "p-1",
          paymentStatus: "FAILED",
          reservationStatus: "FAILED",
          seatStatus: "AVAILABLE",
          respondedAt: null,
        },
      ],
    });

    await paymentBatchFailApi({
      paymentRequestIds: ["p-1", "p-2"],
      reason: "사용자 결제 취소",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/fail/batch", {
      method: "POST",
      body: {
        paymentRequestIds: ["p-1", "p-2"],
        reason: "사용자 결제 취소",
      },
      auth: true,
    });
  });

  it("calls payment cancel endpoint with reason payload", async () => {
    requestMock.mockResolvedValueOnce({
      paymentRequestId: "p-3",
      paymentStatus: "CANCELLED",
      reservationStatus: "CANCELLED",
      seatStatus: "AVAILABLE",
      respondedAt: null,
    });

    await paymentCancelApi("p-3", {
      reason: "사용자 환불 요청",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/p-3/cancel", {
      method: "POST",
      body: {
        reason: "사용자 환불 요청",
      },
      auth: true,
    });
  });

  it("calls payment batch cancel endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "p-1",
          paymentStatus: "CANCELLED",
          reservationStatus: "CANCELLED",
          seatStatus: "AVAILABLE",
          respondedAt: null,
        },
      ],
    });

    await paymentBatchCancelApi({
      paymentRequestIds: ["p-1", "p-2"],
      reason: "사용자 환불 요청",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/cancel/batch", {
      method: "POST",
      body: {
        paymentRequestIds: ["p-1", "p-2"],
        reason: "사용자 환불 요청",
      },
      auth: true,
    });
  });

  it("calls refundable payments endpoint with game filter", async () => {
    requestMock.mockResolvedValueOnce({ payments: [] });

    await getRefundablePaymentsApi(1);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/refundable?gameId=1", {
      auth: true,
    });
  });
});
