import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { TransactionsPage } from "./TransactionsPage";

const getMyBookingsApiMock = vi.fn();

vi.mock("@/features/booking/api/booking-api", () => ({
  getMyBookingsApi: (...args: unknown[]) => getMyBookingsApiMock(...args),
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
    actionMessage: "취소/환불 가능",
    timeline: [],
    ...overrides,
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/transactions"]}>
      <Routes>
        <Route path="/transactions" element={<TransactionsPage />} />
        <Route path="/tickets/:ticketNumber" element={<div>티켓 상세</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("TransactionsPage", () => {
  beforeEach(() => {
    getMyBookingsApiMock.mockReset();
  });

  it("renders payment and receipt information", async () => {
    getMyBookingsApiMock.mockResolvedValue({
      bookings: [bookingFixture()],
    });

    renderPage();

    await waitFor(() => {
      expect(getMyBookingsApiMock).toHaveBeenCalledWith("ALL");
    });
    expect(await screen.findByText("TW-1-1001")).toBeTruthy();
    expect(screen.getByText("결제 완료")).toBeTruthy();
    expect(screen.getAllByText("120,000원").length).toBeGreaterThan(0);
  });

  it("filters refunded transactions", async () => {
    getMyBookingsApiMock.mockResolvedValue({
      bookings: [
        bookingFixture({ reservationId: 1001, paymentRequestId: "pay_1" }),
        bookingFixture({
          reservationId: 1002,
          paymentRequestId: "pay_2",
          bookingStatus: "REFUNDED",
          paymentStatus: "REFUNDED",
        }),
      ],
    });

    renderPage();
    await screen.findByText("TW-1-1001");

    fireEvent.change(screen.getByLabelText("보기"), {
      target: { value: "REFUND" },
    });

    expect(screen.queryByText("TW-1-1001")).toBeNull();
    expect(screen.getByText("TW-1-1002")).toBeTruthy();
  });
});
