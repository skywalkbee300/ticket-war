import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { PaymentCheckoutSandboxPage } from "./PaymentCheckoutSandboxPage";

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
        <Route path="/payments/checkout/sandbox" element={<PaymentCheckoutSandboxPage />} />
        <Route
          path="/payments/checkout"
          element={
            <>
              <div>결제 콜백 화면</div>
              <LocationProbe />
            </>
          }
        />
      </Routes>
    </MemoryRouter>
  );
}

describe("PaymentCheckoutSandboxPage", () => {
  it("redirects to callback page when success button is clicked", async () => {
    renderPage(
      "/payments/checkout/sandbox?token=checkout-token-1&gameId=1&provider=TICKET_WAR_SANDBOX&method=EASY_PAY&methodLabel=%EA%B0%84%ED%8E%B8%EA%B2%B0%EC%A0%9C"
    );

    expect(screen.getByText("결제수단: 간편결제")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "결제 승인 (샌드박스)" }));

    await waitFor(() => {
      expect(screen.getByText("결제 콜백 화면")).toBeTruthy();
      const location = screen.getByTestId("location").textContent ?? "";
      expect(location).toContain("/payments/checkout?");
      expect(location).toContain("token=checkout-token-1");
      expect(location).toContain("gameId=1");
      expect(location).toContain("outcome=SUCCESS");
      expect(location).toContain("status=PAID");
      expect(location).toContain("provider=TICKET_WAR_SANDBOX");
      expect(location).toContain("txId=");
      expect(location).toContain("method=EASY_PAY");
      expect(location).toContain("methodLabel=%EA%B0%84%ED%8E%B8%EA%B2%B0%EC%A0%9C");
      expect(location).toContain("receiptNo=");
    });
  });
});
