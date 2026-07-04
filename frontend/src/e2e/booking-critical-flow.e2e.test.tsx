import { fireEvent, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import {
  createAvailableSeat,
  createHeldSeat,
  getSeatsApiMock,
  holdSeatBatchApiMock,
  paymentBatchEntryApiMock,
  paymentCheckoutPrepareApiMock,
  releaseQueueSessionApiMock,
  renderSeatPageForTest,
  resetSeatPageTestMocks,
} from "@/test/seat-page-test-utils";

describe("critical booking flow e2e smoke", () => {
  beforeEach(() => {
    resetSeatPageTestMocks();
  });

  it("enters seat room, selects adjacent seats and confirms batch hold", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(101, 11), createAvailableSeat(102, 12)],
    });
    holdSeatBatchApiMock.mockResolvedValueOnce({
      gameId: 1,
      holds: [
        {
          reservationId: 9001,
          gameId: 1,
          seatId: 101,
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
        {
          reservationId: 9002,
          gameId: 1,
          seatId: 102,
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
      ],
    });
    paymentBatchEntryApiMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "pay-1",
          reservationId: 9001,
          seatId: 101,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
        {
          paymentRequestId: "pay-2",
          reservationId: 9002,
          seatId: 102,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
      ],
    });
    paymentCheckoutPrepareApiMock.mockResolvedValueOnce({
      checkoutToken: "checkout-token-1",
      expiresAt: "2099-01-01T00:00:00.000Z",
      provider: "TICKET_WAR_SANDBOX",
      checkoutUrl:
        "/payments/checkout/sandbox?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      callbackUrl:
        "/payments/checkout?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      paymentRequestCount: 2,
      totalAmount: 240000,
    });

    renderSeatPageForTest();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "11" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "11" }));
    fireEvent.click(screen.getByRole("button", { name: "12" }));
    fireEvent.click(screen.getByRole("button", { name: "결제하기 (2석)" }));

    expect(paymentBatchEntryApiMock).not.toHaveBeenCalled();

    await waitFor(() => {
      expect(holdSeatBatchApiMock).toHaveBeenCalledWith(
        {
          gameId: 1,
          seatIds: [101, 102],
          ticketType: "ADULT",
          promotionCode: null,
          deliveryMethod: "MOBILE_QR",
        },
        { queueToken: "queue-token-1" }
      );
    });
    await waitFor(() => {
      expect(screen.getByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();
    });
    fireEvent.click(screen.getByRole("button", { name: "다음단계" }));
    fireEvent.click(screen.getByRole("button", { name: "결제하기" }));

    await waitFor(() => {
      expect(paymentBatchEntryApiMock).toHaveBeenCalledTimes(1);
    });
    expect(paymentCheckoutPrepareApiMock).toHaveBeenCalledWith({
      gameId: 1,
      paymentRequestIds: ["pay-1", "pay-2"],
      paymentMethodType: "CARD",
      paymentMethodLabel: "신용/체크카드",
    });
    expect(releaseQueueSessionApiMock).toHaveBeenCalledWith(1);
    await waitFor(() => {
      expect(screen.getByText("샌드박스 결제창 화면")).toBeTruthy();
    });
  });

  it("moves held seats into checkout and releases seat room slot", async () => {
    getSeatsApiMock.mockResolvedValue({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createHeldSeat()],
    });
    paymentBatchEntryApiMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "pay-1",
          reservationId: 9001,
          seatId: 101,
          paymentStatus: "READY",
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          holdExpiresAt: "2099-01-01T00:00:00.000Z",
        },
      ],
    });
    paymentCheckoutPrepareApiMock.mockResolvedValueOnce({
      checkoutToken: "checkout-token-1",
      expiresAt: "2099-01-01T00:00:00.000Z",
      provider: "TICKET_WAR_SANDBOX",
      checkoutUrl:
        "/payments/checkout/sandbox?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      callbackUrl:
        "/payments/checkout?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX",
      paymentRequestCount: 1,
      totalAmount: 120000,
    });

    renderSeatPageForTest();

    await waitFor(() => {
      expect(screen.getByRole("heading", { name: "티켓종류, 할인, 매수 선택" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "다음단계" }));
    fireEvent.click(screen.getByRole("button", { name: "결제하기" }));

    await waitFor(() => {
      expect(paymentBatchEntryApiMock).toHaveBeenCalledTimes(1);
    });
    expect(paymentCheckoutPrepareApiMock).toHaveBeenCalledWith({
      gameId: 1,
      paymentRequestIds: ["pay-1"],
      paymentMethodType: "CARD",
      paymentMethodLabel: "신용/체크카드",
    });
    expect(releaseQueueSessionApiMock).toHaveBeenCalledWith(1);
    await waitFor(() => {
      expect(screen.getByText("샌드박스 결제창 화면")).toBeTruthy();
    });
  });
});
