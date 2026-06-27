import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { TicketDetailPage } from "./TicketDetailPage";

const getMyTicketApiMock = vi.fn();
const giftTicketApiMock = vi.fn();
const getRefundablePaymentsApiMock = vi.fn();
const paymentCancelApiMock = vi.fn();

vi.mock("@/features/ticket/api/ticket-api", () => ({
  getMyTicketApi: (...args: unknown[]) => getMyTicketApiMock(...args),
  giftTicketApi: (...args: unknown[]) => giftTicketApiMock(...args),
}));

vi.mock("@/features/payment/api/payment-api", () => ({
  getRefundablePaymentsApi: (...args: unknown[]) => getRefundablePaymentsApiMock(...args),
  paymentCancelApi: (...args: unknown[]) => paymentCancelApiMock(...args),
}));

function renderPage(path = "/tickets/tk_1") {
  render(
    <MemoryRouter
      initialEntries={[path]}
    >
      <Routes>
        <Route path="/tickets/:ticketNumber" element={<TicketDetailPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("TicketDetailPage", () => {
  beforeEach(() => {
    getMyTicketApiMock.mockReset();
    giftTicketApiMock.mockReset();
    getRefundablePaymentsApiMock.mockReset();
    paymentCancelApiMock.mockReset();
    getRefundablePaymentsApiMock.mockResolvedValue({ payments: [] });
  });

  it("renders ticket detail and qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce({
      ticketNumber: "tk_1",
      paymentRequestId: "pay_1",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-05-10T18:30:00+09:00",
      seatId: 101,
      section: "R",
      rowLabel: "A",
      seatNumber: 12,
      status: "ISSUED",
      issuedAt: "2026-05-10T18:20:00+09:00",
      checkedInAt: null,
      gifted: true,
      giftedFromUserId: 20,
      giftedToUserId: 10,
      giftedAt: "2026-05-10T18:21:00+09:00",
      giftMessage: "좋은 경기 보고 와!",
      qrToken: "signed-qr-token",
    });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    const writeTextMock = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(window.navigator, "clipboard", {
      configurable: true,
      value: {
        writeText: writeTextMock,
      },
    });

    renderPage();

    await waitFor(() => {
      expect(getMyTicketApiMock).toHaveBeenCalledWith("tk_1");
    });
    expect(screen.getByText("티켓 번호:")).toBeTruthy();
    expect(screen.getByText(/선물 받은 티켓/)).toBeTruthy();
    expect(screen.getByText(/좋은 경기 보고 와!/)).toBeTruthy();
    expect(screen.getByDisplayValue("signed-qr-token")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "QR 토큰 복사" }));
    await waitFor(() => {
      expect(writeTextMock).toHaveBeenCalledWith("signed-qr-token");
    });
  });

  it("shows qr unavailable message when ticket has no qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce({
      ticketNumber: "tk_2",
      paymentRequestId: "pay_2",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-05-10T18:30:00+09:00",
      seatId: 102,
      section: "R",
      rowLabel: "A",
      seatNumber: 13,
      status: "CHECKED_IN",
      issuedAt: "2026-05-10T18:20:00+09:00",
      checkedInAt: "2026-05-10T18:28:00+09:00",
      gifted: false,
      giftedFromUserId: null,
      giftedToUserId: null,
      giftedAt: null,
      giftMessage: null,
      qrToken: null,
    });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });

    renderPage("/tickets/tk_2");

    await waitFor(() => {
      expect(screen.getByText("현재 상태에서는 QR 토큰이 없습니다. (취소/검표 완료 티켓일 수 있습니다.)")).toBeTruthy();
    });
  });

  it("shows refund button when payment is refundable and submits cancel", async () => {
    getMyTicketApiMock
      .mockResolvedValueOnce({
        ticketNumber: "tk_3",
        paymentRequestId: "pay_3",
        gameId: 1,
        stadiumName: "잠실",
        homeTeam: "두산",
        awayTeam: "LG",
        startsAt: "2026-05-10T18:30:00+09:00",
        seatId: 103,
        section: "R",
        rowLabel: "A",
        seatNumber: 14,
        status: "ISSUED",
        issuedAt: "2026-05-10T18:20:00+09:00",
        checkedInAt: null,
        gifted: false,
        giftedFromUserId: null,
        giftedToUserId: null,
        giftedAt: null,
        giftMessage: null,
        qrToken: "signed-qr-token",
      })
      .mockResolvedValueOnce({
        ticketNumber: "tk_3",
        paymentRequestId: "pay_3",
        gameId: 1,
        stadiumName: "잠실",
        homeTeam: "두산",
        awayTeam: "LG",
        startsAt: "2026-05-10T18:30:00+09:00",
        seatId: 103,
        section: "R",
        rowLabel: "A",
        seatNumber: 14,
        status: "CANCELLED",
        issuedAt: "2026-05-10T18:20:00+09:00",
        checkedInAt: null,
        gifted: false,
        giftedFromUserId: null,
        giftedToUserId: null,
        giftedAt: null,
        giftMessage: null,
        qrToken: null,
      });
    getRefundablePaymentsApiMock
      .mockResolvedValueOnce({
        payments: [
          {
            paymentRequestId: "pay_3",
            gameId: 1,
            seatId: 103,
            refundableUntil: "2099-01-01T00:00:00.000Z",
            respondedAt: "2026-05-10T18:21:00+09:00",
          },
        ],
      })
      .mockResolvedValueOnce({ payments: [] });
    paymentCancelApiMock.mockResolvedValueOnce({
      paymentRequestId: "pay_3",
      paymentStatus: "CANCELLED",
      reservationStatus: "CANCELLED",
      seatStatus: "AVAILABLE",
      respondedAt: "2026-05-10T18:22:00+09:00",
    });

    renderPage("/tickets/tk_3");

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "취소/환불" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "취소/환불" }));

    await waitFor(() => {
      expect(paymentCancelApiMock).toHaveBeenCalledWith("pay_3", { reason: "사용자 환불 요청" });
    });
  });

  it("submits ticket gift request and shows completion notice", async () => {
    getMyTicketApiMock.mockResolvedValueOnce({
      ticketNumber: "tk_4",
      paymentRequestId: "pay_4",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-05-10T18:30:00+09:00",
      seatId: 104,
      section: "R",
      rowLabel: "A",
      seatNumber: 15,
      status: "ISSUED",
      issuedAt: "2026-05-10T18:20:00+09:00",
      checkedInAt: null,
      gifted: false,
      giftedFromUserId: null,
      giftedToUserId: null,
      giftedAt: null,
      giftMessage: null,
      qrToken: "signed-qr-token",
    });
    getRefundablePaymentsApiMock.mockResolvedValueOnce({ payments: [] });
    giftTicketApiMock.mockResolvedValueOnce({
      ticketNumber: "tk_4",
      paymentRequestId: "pay_4",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-05-10T18:30:00+09:00",
      seatId: 104,
      section: "R",
      rowLabel: "A",
      seatNumber: 15,
      status: "ISSUED",
      issuedAt: "2026-05-10T18:20:00+09:00",
      checkedInAt: null,
      gifted: true,
      giftedFromUserId: 10,
      giftedToUserId: 20,
      giftedAt: "2026-05-10T18:25:00+09:00",
      giftMessage: "즐겁게 보고 와!",
      qrToken: "signed-qr-token",
    });

    renderPage("/tickets/tk_4");

    await waitFor(() => {
      expect(screen.getByLabelText("받는 사용자 이메일")).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText("받는 사용자 이메일"), {
      target: { value: "friend@example.com" },
    });
    fireEvent.change(screen.getByLabelText("선물 메시지 (선택)"), {
      target: { value: "즐겁게 보고 와!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "티켓 선물하기" }));

    await waitFor(() => {
      expect(giftTicketApiMock).toHaveBeenCalledWith("tk_4", {
        recipientEmail: "friend@example.com",
        message: "즐겁게 보고 와!",
      });
    });
    expect(screen.getByText("티켓 선물을 완료했습니다. 이제 받는 사용자의 내 티켓에서 확인할 수 있습니다.")).toBeTruthy();
  });
});
