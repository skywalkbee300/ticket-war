import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { PaymentCheckoutPage } from "./PaymentCheckoutPage";

const paymentCheckoutCompleteApiMock = vi.fn();
const storeCheckoutResultMock = vi.fn();

vi.mock("@/features/payment/api/payment-api", () => ({
  paymentCheckoutCompleteApi: (...args: unknown[]) => paymentCheckoutCompleteApiMock(...args),
}));

vi.mock("@/features/payment/model/checkout-result-storage", () => ({
  storeCheckoutResult: (...args: unknown[]) => storeCheckoutResultMock(...args),
}));

function renderPage(path: string) {
  render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <Routes>
        <Route path="/payments/checkout" element={<PaymentCheckoutPage />} />
        <Route path="/games/:gameId/seats" element={<div>좌석 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("PaymentCheckoutPage", () => {
  beforeEach(() => {
    paymentCheckoutCompleteApiMock.mockReset();
    storeCheckoutResultMock.mockReset();
  });

  it("shows token required message when token is missing", () => {
    renderPage("/payments/checkout?gameId=1");

    expect(
      screen.getByText("결제창 세션 토큰이 없습니다. 좌석 화면에서 결제를 다시 시작해 주세요.")
    ).toBeTruthy();
  });

  it("submits success outcome and navigates to seat page", async () => {
    paymentCheckoutCompleteApiMock.mockResolvedValueOnce({
      gameId: 1,
      checkoutResult: "SUCCESS",
      allApplied: true,
      appliedCount: 1,
      payments: [],
    });

    renderPage("/payments/checkout?token=checkout-token-1&gameId=1");

    fireEvent.click(screen.getByRole("button", { name: "결제 승인" }));

    await waitFor(() => {
      expect(paymentCheckoutCompleteApiMock).toHaveBeenCalledWith({
        checkoutToken: "checkout-token-1",
        outcome: "SUCCESS",
      });
    });
    expect(storeCheckoutResultMock).toHaveBeenCalledTimes(1);
    await waitFor(() => {
      expect(screen.getByText("좌석 화면")).toBeTruthy();
    });
  });
});
