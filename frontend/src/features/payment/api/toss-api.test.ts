import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { cancelToss, confirmToss, getTossContext } from "./toss-api";

vi.mock("@/shared/api/http-client", () => ({ request: vi.fn() }));

describe("Toss checkout API", () => {
  const requestMock = vi.mocked(request);
  beforeEach(() => requestMock.mockReset());

  it("loads the checkout context through the authenticated API", async () => {
    const context = { orderId: "demo-order", amount: 32000 };
    requestMock.mockResolvedValueOnce(context);

    await expect(getTossContext("demo-checkout")).resolves.toEqual(context);
    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/checkout/toss/context", {
      method: "POST", body: { checkoutToken: "demo-checkout" }, auth: true,
    });
  });

  it("preserves the approval identifiers and amount", async () => {
    const body = { checkoutToken: "demo-checkout", paymentKey: "demo-payment", orderId: "demo-order", amount: 32000 };
    requestMock.mockResolvedValueOnce({});

    await confirmToss(body);
    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/checkout/toss/confirm", {
      method: "POST", body, auth: true,
    });
  });

  it("passes every selected payment and the reason to the cancellation endpoint", async () => {
    const paymentRequestIds = ["demo-payment-1", "demo-payment-2"];
    requestMock.mockResolvedValueOnce({});

    await cancelToss(paymentRequestIds, "사용자 요청");
    expect(requestMock).toHaveBeenCalledWith("/api/v1/payments/checkout/toss/cancel", {
      method: "POST", body: { paymentRequestIds, reason: "사용자 요청" }, auth: true,
    });
  });
});
