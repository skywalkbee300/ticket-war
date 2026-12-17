import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { MyBookingsPage } from "./MyBookingsPage";

const getMyBookingsApiMock = vi.fn();
const paymentCancelApiMock = vi.fn();

vi.mock("@/features/booking/api/booking-api", () => ({
  getMyBookingsApi: (...args: unknown[]) => getMyBookingsApiMock(...args),
}));

vi.mock("@/features/payment/api/payment-api", () => ({
  paymentCancelApi: (...args: unknown[]) => paymentCancelApiMock(...args),
}));

function bookingFixture(overrides = {}) {
  return {
    reservationId: 1001,
    bookingStatus: "CONFIRMED",
    gameId: 1,
    stadiumName: "잠실",
    homeTeam: "두산",
    awayTeam: "LG",
    startsAt: "2026-05-10T18:30:00+09:00",
    gameStatus: "SCHEDULED",
    gameStatusReason: null,
    seatId: 101,
    section: "R",
    rowLabel: "A",
    seatNumber: 12,
    seatGrade: "R",
    price: 120000,
    reservationStatus: "CONFIRMED",
    holdExpiresAt: null,
    reservedAt: "2026-05-10T18:10:00",
    paymentRequestId: "pay_1",
    paymentStatus: "SUCCESS",
    paymentAmount: 120000,
    paymentRequestedAt: "2026-05-10T18:12:00+09:00",
    paymentRespondedAt: "2026-05-10T18:13:00+09:00",
    ticketNumber: "tk_1",
    ticketStatus: "ISSUED",
    ticketIssuedAt: "2026-05-10T18:13:10+09:00",
    ticketCheckedInAt: null,
    refundable: true,
    refundableUntil: "2026-05-10T18:00:00+09:00",
    actionMessage: "취소/환불 가능 시간이 남아 있습니다.",
    timeline: [
      {
        type: "PAYMENT_SUCCESS",
        label: "결제가 완료되었습니다.",
        occurredAt: "2026-05-10T18:13:00+09:00",
      },
    ],
    ...overrides,
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/bookings"]}>
      <Routes>
        <Route path="/bookings" element={<MyBookingsPage />} />
        <Route path="/tickets/:ticketNumber" element={<div>티켓 상세 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MyBookingsPage", () => {
  beforeEach(() => {
    getMyBookingsApiMock.mockReset();
    paymentCancelApiMock.mockReset();
  });

  it("renders booking history from api response", async () => {
    getMyBookingsApiMock.mockResolvedValueOnce({
      bookings: [bookingFixture()],
    });

    renderPage();

    await waitFor(() => {
      expect(getMyBookingsApiMock).toHaveBeenCalledWith("ALL");
    });
    expect(await screen.findByText("두산 vs LG")).toBeTruthy();
    expect(screen.getAllByText("예매 확정").length).toBeGreaterThan(0);
    expect(screen.getByText("결제 상태: 결제 완료")).toBeTruthy();
    expect(screen.getByText("티켓 상태: 발권 완료")).toBeTruthy();
    expect(screen.queryByText(/CONFIRMED|SUCCESS|ISSUED/)).toBeNull();
    expect(screen.getByRole("button", { name: "취소/환불" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "티켓 상세" })).toBeTruthy();
  });

  it("renders special booking payment display text instead of zero amount", async () => {
    getMyBookingsApiMock.mockResolvedValueOnce({
      bookings: [
        bookingFixture({
          bookingChannel: "SEASON_TICKET",
          bookingChannelLabel: "시즌권",
          bookingChannelGuide: "시즌권 혜택으로 발급된 티켓입니다.",
          paymentDisplayText: "시즌권 발급",
          paymentAmount: 0,
          refundable: false,
        }),
      ],
    });

    renderPage();

    expect(await screen.findByText("시즌권")).toBeTruthy();
    expect(screen.getByText("시즌권 혜택으로 발급된 티켓입니다.")).toBeTruthy();
    expect(screen.getByText("결제/발급: 시즌권 발급")).toBeTruthy();
    expect(screen.queryByText("결제 금액: 0원")).toBeNull();
  });

  it("renders game cancellation guide", async () => {
    getMyBookingsApiMock.mockResolvedValueOnce({
      bookings: [
        bookingFixture({
          gameStatus: "CANCELED",
          gameStatusReason: "우천 취소",
        }),
      ],
    });

    renderPage();

    expect(
      await screen.findByText(/경기 취소로 운영자가 일괄 취소\/환불 대상을 처리할 수 있습니다/)
    ).toBeTruthy();
  });

  it("calls api with selected status filter", async () => {
    getMyBookingsApiMock.mockResolvedValue({ bookings: [] });

    renderPage();

    await waitFor(() => {
      expect(getMyBookingsApiMock).toHaveBeenCalledWith("ALL");
    });

    fireEvent.change(screen.getByLabelText("상태 필터"), {
      target: { value: "REFUNDED" },
    });

    await waitFor(() => {
      expect(getMyBookingsApiMock).toHaveBeenCalledWith("REFUNDED");
    });
  });

  it("calls cancel api for refundable booking", async () => {
    getMyBookingsApiMock
      .mockResolvedValueOnce({
        bookings: [bookingFixture()],
      })
      .mockResolvedValueOnce({
        bookings: [bookingFixture({ bookingStatus: "REFUNDED", refundable: false })],
      });
    paymentCancelApiMock.mockResolvedValueOnce({
      paymentRequestId: "pay_1",
      paymentStatus: "CANCELLED",
      reservationStatus: "CANCELLED",
      seatStatus: "AVAILABLE",
      respondedAt: "2026-05-10T18:20:00+09:00",
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "취소/환불" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "취소/환불" }));

    await waitFor(() => {
      expect(paymentCancelApiMock).toHaveBeenCalledWith("pay_1", { reason: "사용자 환불 요청" });
    });
    expect(await screen.findByText("예약 1001번 취소/환불을 완료했습니다.")).toBeTruthy();
  });
});
