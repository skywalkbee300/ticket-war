import { request } from "@/shared/api/http-client";
import type {
  PaymentEntryRequest,
  PaymentEntryResponse,
  PaymentFailRequest,
  PaymentResultResponse,
} from "@/features/payment/model/types";

export function paymentEntryApi(payload: PaymentEntryRequest): Promise<PaymentEntryResponse> {
  return request<PaymentEntryResponse>("/api/v1/payments/entry", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function paymentSuccessApi(paymentRequestId: string): Promise<PaymentResultResponse> {
  return request<PaymentResultResponse>(`/api/v1/payments/${paymentRequestId}/success`, {
    method: "POST",
    auth: true,
  });
}

export function paymentFailApi(
  paymentRequestId: string,
  payload: PaymentFailRequest = {}
): Promise<PaymentResultResponse> {
  return request<PaymentResultResponse>(`/api/v1/payments/${paymentRequestId}/fail`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}
