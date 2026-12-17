import { request } from "@/shared/api/http-client";
import type { PaymentCheckoutCompleteResponse, PaymentBatchResultResponse } from "@/features/payment/model/types";

export interface TossContext {
  clientKey: string;
  orderId: string;
  orderName: string;
  amount: number;
  successUrl: string;
  failUrl: string;
  expiresAt?: string;
}
export function getTossContext(checkoutToken: string) {
  return request<TossContext>("/api/v1/payments/checkout/toss/context", {
    method: "POST", body: { checkoutToken }, auth: true,
  });
}
export function confirmToss(payload: {
  checkoutToken: string; paymentKey: string; orderId: string; amount: number;
}) {
  return request<PaymentCheckoutCompleteResponse>("/api/v1/payments/checkout/toss/confirm", {
    method: "POST", body: payload, auth: true,
  });
}
export function cancelToss(paymentRequestIds: string[], reason?: string) {
  return request<PaymentBatchResultResponse>("/api/v1/payments/checkout/toss/cancel", {
    method: "POST", body: { paymentRequestIds, reason }, auth: true,
  });
}
