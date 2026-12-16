import { fireEvent, render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import {
  readCheckoutResult,
  readCheckoutSummary,
  storeCheckoutResult,
  storeCheckoutSummary,
} from "@/features/payment/model/checkout-result-storage";
import { PaymentCompletePage } from "./PaymentCompletePage";

function renderPage(path = "/payments/complete?gameId=1") {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/payments/complete" element={<PaymentCompletePage />} />
        <Route path="/tickets" element={<div>내 티켓 화면</div>} />
        <Route path="/bookings" element={<div>마이 예매 화면</div>} />
        <Route path="/games/:gameId/seats" element={<div>좌석 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("PaymentCompletePage", () => {
  beforeEach(() => {
    window.sessionStorage.clear();
  });

  it("renders success result with checkout summary and action links", () => {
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
      storedAt: "2026-06-28T00:00:00.000Z",
    });

    renderPage();

    expect(screen.getByText("예매가 완료되었습니다")).toBeTruthy();
    expect(screen.getByText("총 금액: 120,000원")).toBeTruthy();
    expect(screen.getByText("A-1-1 · 120,000원")).toBeTruthy();
    expect(screen.queryByText(/TICKET_WAR_SANDBOX|pay-1|SUCCESS|CONFIRMED|BOOKED/)).toBeNull();
    expect(screen.queryByText(/처리 상세/)).toBeNull();
    expect(screen.getByText("총 금액: 120,000원").closest("details")).toBeNull();
    expect(screen.getAllByRole("button", { name: "내 티켓 확인" }).length).toBeGreaterThan(0);
    expect(screen.getAllByRole("button", { name: "마이 예매 확인" }).length).toBeGreaterThan(0);
    expect(screen.getAllByRole("button", { name: "알림 확인" }).length).toBeGreaterThan(0);
  });
  it("renders the server-confirmed response from navigation state if local persistence failed", () => {
    render(<MemoryRouter initialEntries={[{ pathname: "/payments/complete", search: "?gameId=1", state: {
      storageUnavailable: true, checkoutResult: { gameId: 1, checkoutResult: "SUCCESS", allApplied: true, appliedCount: 0, payments: [] },
    } }]}><Routes><Route path="/payments/complete" element={<PaymentCompletePage />} /></Routes></MemoryRouter>);
    expect(screen.getByText("예매가 완료되었습니다")).toBeTruthy();
    expect(screen.getByRole("status").textContent).toContain("다시 결제하지 말고");
  });

  it("keeps result available after rerender until user dismisses it", () => {
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "FAIL",
      allApplied: true,
      appliedCount: 1,
      payments: [],
    });

    const { rerender } = render(
      <MemoryRouter initialEntries={["/payments/complete?gameId=1"]}>
        <Routes>
          <Route path="/payments/complete" element={<PaymentCompletePage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText("결제가 실패 처리되었습니다")).toBeTruthy();

    rerender(
      <MemoryRouter initialEntries={["/payments/complete?gameId=1"]}>
        <Routes>
          <Route path="/payments/complete" element={<PaymentCompletePage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText("결제가 실패 처리되었습니다")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "안내 닫기" }));

    expect(screen.getByText("최근 결제 결과를 찾지 못했습니다")).toBeTruthy();
  });

  it("guides the user to booking status while reservation confirmation is pending", () => {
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
          reservationStatus: "PAYMENT_PENDING",
          seatStatus: "HELD",
          reservationStatePending: true,
          applied: true,
          ignoredReason: null,
        },
      ],
    });

    renderPage();

    expect(screen.getByText("결제가 접수되었습니다")).toBeTruthy();
    expect(screen.getByText(/예매 확정 처리를 진행 중/)).toBeTruthy();
    expect(screen.getByRole("button", { name: "예매 상태 확인" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "내 티켓 확인" })).toBeNull();
  });

  it("shows recovery actions when stored result is missing", () => {
    renderPage();

    expect(screen.getByText("최근 결제 결과를 찾지 못했습니다")).toBeTruthy();
    expect(screen.getByRole("button", { name: "마이 예매 확인" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "좌석 화면으로 이동" })).toBeTruthy();
  });

  it("does not suggest retrying payment when a successful result is partially applied", () => {
    storeCheckoutResult({ gameId: 1, checkoutResult: "SUCCESS", allApplied: false, appliedCount: 0, payments: [] });
    renderPage();
    expect(screen.getByRole("button", { name: "예매 상태 확인" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "좌석 다시 선택" })).toBeNull();
    expect(screen.getByText(/다시 결제하지 마세요/)).toBeTruthy();
  });

  it("clears stored result before retrying seat selection", () => {
    storeCheckoutResult({
      gameId: 1,
      checkoutResult: "FAIL",
      allApplied: true,
      appliedCount: 0,
      payments: [],
    });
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

    renderPage();

    fireEvent.click(screen.getByRole("button", { name: "좌석 다시 선택" }));

    expect(readCheckoutResult(1)).toBeNull();
    expect(readCheckoutSummary(1)).toBeNull();
    expect(screen.getByText("좌석 화면")).toBeTruthy();
  });
});
