import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import {
  createAvailableSeat,
  getSeatsApiMock,
  renderSeatPageForTest,
  resetSeatPageTestMocks,
} from "@/test/seat-page-test-utils";
import { expectNoBasicA11yViolations } from "@/test/accessibility";
import {
  storeCheckoutResult,
  storeCheckoutSummary,
} from "@/features/payment/model/checkout-result-storage";
import { PaymentCompletePage } from "@/pages/payment/PaymentCompletePage";

describe("booking accessibility smoke", () => {
  beforeEach(() => {
    resetSeatPageTestMocks();
  });

  it("keeps seat map controls named and keyboard focusable", async () => {
    getSeatsApiMock.mockResolvedValueOnce({
      gameId: 1,
      cancellationDeadlineMinutesBeforeGame: 30,
      seats: [createAvailableSeat(101, 11), createAvailableSeat(102, 12)],
    });

    const { container } = renderSeatPageForTest();

    const firstSeatButton = await screen.findByRole("button", { name: "11" });
    expectNoBasicA11yViolations(container);

    firstSeatButton.focus();
    expect(document.activeElement).toBe(firstSeatButton);

    fireEvent.click(firstSeatButton);
    await waitFor(() => {
      expect(screen.getByText("A-1-11")).toBeTruthy();
    });
  });

  it("keeps checkout completion actions accessible", () => {
    window.sessionStorage.clear();
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [
        {
          paymentRequestId: "pay-1",
          seatId: 101,
          paymentStatus: "SUCCESS",
          reservationStatus: "CONFIRMED",
          seatStatus: "BOOKED",
          applied: true,
          ignoredReason: null,
        },
      ],
    });
    storeCheckoutSummary({
      gameId: 1,
      provider: "TICKET_WAR_SANDBOX",
      checkoutExpiresAt: "2099-01-01T00:00:00.000Z",
      paymentRequestCount: 1,
      totalAmount: 120000,
      refundDeadlineMinutes: 30,
      seats: [{ seatId: 101, label: "A-1-1", price: 120000 }],
      storedAt: "2026-07-01T00:00:00.000Z",
    });

    const { container } = render(
      <MemoryRouter initialEntries={["/payments/complete?gameId=1"]}>
        <Routes>
          <Route path="/payments/complete" element={<PaymentCompletePage />} />
          <Route path="/tickets" element={<div>내 티켓 화면</div>} />
          <Route path="/bookings" element={<div>마이 예매 화면</div>} />
          <Route path="/notifications" element={<div>알림 화면</div>} />
          <Route path="/games/:gameId/seats" element={<div>좌석 화면</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText("예매가 완료되었습니다")).toBeTruthy();
    expectNoBasicA11yViolations(container);
    expect(screen.getAllByRole("button", { name: "내 티켓 확인" }).length).toBeGreaterThan(0);
    expect(screen.getAllByRole("button", { name: "마이 예매 확인" }).length).toBeGreaterThan(0);
  });
});
