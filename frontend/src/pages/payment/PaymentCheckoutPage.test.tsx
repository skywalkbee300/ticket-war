import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { PaymentCheckoutPage } from "./PaymentCheckoutPage";

const paymentCheckoutCompleteApiMock = vi.fn();
const storeCheckoutResultMock = vi.fn();
const clearPendingCheckoutHoldReservationIdsMock = vi.fn();

vi.mock("@/features/payment/api/payment-api", () => ({
  paymentCheckoutCompleteApi: (...args: unknown[]) => paymentCheckoutCompleteApiMock(...args),
}));

vi.mock("@/features/payment/model/checkout-result-storage", () => ({
  storeCheckoutResult: (...args: unknown[]) => storeCheckoutResultMock(...args),
}));

vi.mock("@/features/payment/model/pending-checkout-holds", () => ({
  clearPendingCheckoutHoldReservationIds: (...args: unknown[]) =>
    clearPendingCheckoutHoldReservationIdsMock(...args),
}));

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location">{`${location.pathname}${location.search}`}</div>;
}

function renderPage(path: string) {
  render(
    <MemoryRouter
      initialEntries={[path]}
    >
      <Routes>
        <Route path="/payments/checkout" element={<PaymentCheckoutPage />} />
        <Route path="/payments/checkout/sandbox" element={<div>샌드박스 화면</div>} />
        <Route
          path="/payments/complete"
          element={
            <>
              <div>예매 완료 화면</div>
              <LocationProbe />
            </>
          }
        />
        <Route
          path="/games/:gameId/seats"
          element={
            <>
              <div>좌석 화면</div>
              <LocationProbe />
            </>
          }
        />
      </Routes>
    </MemoryRouter>
  );
}

describe("PaymentCheckoutPage", () => {
  beforeEach(() => {
    paymentCheckoutCompleteApiMock.mockReset();
    storeCheckoutResultMock.mockReset();
    clearPendingCheckoutHoldReservationIdsMock.mockReset();
  });

  it("shows token required message when token is missing", () => {
    renderPage("/payments/checkout?gameId=1");

    expect(
      screen.getByText("결제창 세션 토큰이 없습니다. 좌석 화면에서 결제를 다시 시작해 주세요.")
    ).toBeTruthy();
  });

  it("shows invalid outcome message when callback outcome is missing", () => {
    renderPage("/payments/checkout?token=checkout-token-1&gameId=1");

    expect(
      screen.getByText(
        "결제 콜백 결과(outcome/status)가 없어 처리할 수 없습니다. PG 화면에서 다시 시도해 주세요."
      )
    ).toBeTruthy();
  });

  it("submits callback outcome and navigates to complete page", async () => {
    paymentCheckoutCompleteApiMock.mockResolvedValueOnce({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [],
    });

    renderPage(
      "/payments/checkout?token=checkout-token-1&gameId=1&outcome=SUCCESS&provider=TICKET_WAR_SANDBOX&txId=tx_1"
    );

    await waitFor(() => {
      expect(paymentCheckoutCompleteApiMock).toHaveBeenCalledWith({
        checkoutToken: "checkout-token-1",
        outcome: "SUCCESS",
        provider: "TICKET_WAR_SANDBOX",
        providerTransactionId: "tx_1",
      });
    });
    expect(storeCheckoutResultMock).toHaveBeenCalledTimes(1);
    expect(clearPendingCheckoutHoldReservationIdsMock).toHaveBeenCalledWith(1);
    await waitFor(() => {
      expect(screen.getByText("예매 완료 화면")).toBeTruthy();
      expect(screen.getByTestId("location").textContent).toContain("/payments/complete?gameId=1");
    });
  });

  it("submits provider status callback without explicit outcome", async () => {
    paymentCheckoutCompleteApiMock.mockResolvedValueOnce({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [],
    });

    renderPage(
      "/payments/checkout?token=checkout-token-1&gameId=1&status=APPROVED&provider=REAL_PG&txId=tx_approved"
    );

    await waitFor(() => {
      expect(paymentCheckoutCompleteApiMock).toHaveBeenCalledWith({
        checkoutToken: "checkout-token-1",
        provider: "REAL_PG",
        providerStatus: "APPROVED",
        providerTransactionId: "tx_approved",
      });
    });
  });

  it("shows recovery guide when callback processing fails", async () => {
    paymentCheckoutCompleteApiMock.mockRejectedValueOnce({
      status: 409,
      message: "이미 처리된 결제 세션입니다.",
      code: "PAYMENT_CHECKOUT_TOKEN_REUSED",
    });

    renderPage(
      "/payments/checkout?token=checkout-token-1&gameId=1&outcome=SUCCESS&provider=TICKET_WAR_SANDBOX"
    );

    await waitFor(() => {
      expect(
        screen.getByText(/이미 결제가 반영되었거나 세션이 만료된 경우/)
      ).toBeTruthy();
    });
  });
});
