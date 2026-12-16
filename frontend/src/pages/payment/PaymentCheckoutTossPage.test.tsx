import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { PaymentCheckoutTossPage } from "./PaymentCheckoutTossPage";
import { storePaymentDeadline, readPaymentDeadline } from "@/features/payment/model/payment-deadline";
import { storeCheckoutDraft, readCheckoutDraft } from "@/features/payment/model/checkout-draft";
const mocks = vi.hoisted(() => ({
  context: vi.fn(), confirm: vi.fn(), load: vi.fn(), setAmount: vi.fn(), renderMethods: vi.fn(),
  renderAgreement: vi.fn(), pay: vi.fn(), store: vi.fn(), clear: vi.fn(),
}));
vi.mock("@/features/payment/api/toss-api", () => ({ getTossContext: mocks.context, confirmToss: mocks.confirm }));
vi.mock("@/features/payment/model/toss-sdk", () => ({ loadTossSdk: mocks.load }));
vi.mock("@/features/payment/model/checkout-result-storage", () => ({ storeCheckoutResult: mocks.store, readCheckoutSummary: () => null }));
vi.mock("@/features/payment/model/pending-checkout-holds", () => ({ clearPendingCheckoutHoldReservationIds: mocks.clear }));
function renderPage(path: string) {
  render(<MemoryRouter initialEntries={[path]}><Routes>
    <Route path="/payments/checkout/toss" element={<PaymentCheckoutTossPage />} />
    <Route path="/payments/complete" element={<p>예매 결과 화면</p>} />
  </Routes></MemoryRouter>);
}
describe("Toss test checkout", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    window.sessionStorage.clear();
    mocks.context.mockResolvedValue({ clientKey: "test_gck_unit", orderId: "order_1", orderName: "티켓 2매",
      amount: 24000, successUrl: "https://example.test/success", failUrl: "https://example.test/fail" });
    mocks.renderMethods.mockResolvedValue({ destroy: vi.fn().mockResolvedValue(undefined) });
    mocks.renderAgreement.mockResolvedValue({ destroy: vi.fn().mockResolvedValue(undefined) });
    mocks.load.mockResolvedValue(() => ({ widgets: () => ({ setAmount: mocks.setAmount,
      renderPaymentMethods: mocks.renderMethods, renderAgreement: mocks.renderAgreement, requestPayment: mocks.pay }) }));
  });
  it("uses the server order and amount rather than URL values", async () => {
    renderPage("/payments/checkout/toss?token=token&gameId=1&amount=1");
    await waitFor(() => expect((screen.getByRole("button", { name: "결제하기" }) as HTMLButtonElement).disabled).toBe(false));
    expect(mocks.setAmount).toHaveBeenCalledWith({ currency: "KRW", value: 24000 });
    fireEvent.click(screen.getByRole("button", { name: "결제하기" }));
    expect(mocks.pay).toHaveBeenCalledWith(expect.objectContaining({ orderId: "order_1" }));
  });
  it("confirms the provider callback on the server before showing completion", async () => {
    mocks.confirm.mockResolvedValue({ gameId: 1, checkoutResult: "SUCCESS", allApplied: true, appliedCount: 1, payments: [] });
    renderPage("/payments/checkout/toss?token=token&gameId=1&result=success&paymentKey=key&orderId=order_1&amount=24000");
    await waitFor(() => expect(screen.getByText("예매 결과 화면")).toBeTruthy());
    expect(mocks.confirm).toHaveBeenCalledWith({ checkoutToken: "token", paymentKey: "key", orderId: "order_1", amount: 24000 });
    expect(mocks.store).toHaveBeenCalledOnce();
  });
  it("does not approve a failed callback", () => {
    renderPage("/payments/checkout/toss?token=token&gameId=1&result=fail");
    expect(screen.getByRole("alert").textContent).toContain("결제를 완료하지 못했습니다");
    expect(mocks.confirm).not.toHaveBeenCalled();
  });
  it("continues to completion without approving again when local result storage fails", async () => {
    mocks.confirm.mockResolvedValue({ gameId: 1, checkoutResult: "SUCCESS", allApplied: true, appliedCount: 1, payments: [] });
    mocks.store.mockImplementationOnce(() => { throw new DOMException("blocked", "SecurityError"); });
    renderPage("/payments/checkout/toss?token=token&gameId=1&result=success&paymentKey=key&orderId=order_1&amount=24000");
    expect(await screen.findByText("예매 결과 화면")).toBeTruthy();
    expect(mocks.confirm).toHaveBeenCalledOnce();
    expect(screen.queryByRole("button", { name: "다시 확인" })).toBeNull();
  });
  it("keeps cancellation feedback separate from navigation and the payment action", async () => {
    mocks.pay.mockRejectedValueOnce(new Error("결제가 취소되었습니다."));
    renderPage("/payments/checkout/toss?token=token&gameId=1");
    await waitFor(() => expect((screen.getByRole("button", { name: "결제하기" }) as HTMLButtonElement).disabled).toBe(false));
    fireEvent.click(screen.getByRole("button", { name: "결제하기" }));
    await waitFor(() => expect(screen.getByRole("alert")).toBeTruthy());
    expect(screen.getByRole("button", { name: "다시 확인" })).toBeTruthy();
    const navigation = screen.getByRole("navigation", { name: "결제 화면 이동" });
    expect(navigation.querySelectorAll("a")).toHaveLength(2);
    expect(navigation.contains(screen.getByRole("alert"))).toBe(false);
  });

  it("returns to option editing without resetting the hold deadline or saved choices", async () => {
    const deadline = new Date(Date.now() + 240000).toISOString();
    storePaymentDeadline(1, deadline);
    storeCheckoutDraft(1, { deadline, ticketType: "YOUTH", promotionCode: "OPENING10", deliveryMethod: "PAPER_PICKUP", paymentMethodType: "CARD", step: "DELIVERY" });
    renderPage("/payments/checkout/toss?token=token&gameId=1");
    await waitFor(() => expect((screen.getByRole("button", { name: "결제하기" }) as HTMLButtonElement).disabled).toBe(false));
    expect(screen.queryByRole("link", { name: "권종·할인 수정" })).toBeNull();
    expect(screen.getByRole("link", { name: "좌석 선택으로 돌아가기" }).getAttribute("href")).toBe("/games/1/seats?reenter=1");
    expect(readCheckoutDraft(1)).toMatchObject({ ticketType: "YOUTH", promotionCode: "OPENING10", deliveryMethod: "PAPER_PICKUP", step: "DELIVERY" });
    expect(readPaymentDeadline(1)).toBe(deadline);
    expect(mocks.pay).not.toHaveBeenCalled();
  });
});
