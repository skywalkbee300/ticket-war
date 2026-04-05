import { request } from "@/shared/api/http-client";
import type {
  PaymentBatchActionRequest,
  PaymentBatchEntryRequest,
  PaymentBatchEntryResponse,
  PaymentBatchResultResponse,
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

export function paymentBatchEntryApi(payload: PaymentBatchEntryRequest): Promise<PaymentBatchEntryResponse> {
  return request<PaymentBatchEntryResponse>("/api/v1/payments/entry/batch", {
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

export function paymentBatchSuccessApi(
  payload: PaymentBatchActionRequest
): Promise<PaymentBatchResultResponse> {
  return request<PaymentBatchResultResponse>("/api/v1/payments/success/batch", {
    method: "POST",
    body: payload,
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

export function paymentBatchFailApi(payload: PaymentBatchActionRequest): Promise<PaymentBatchResultResponse> {
  return request<PaymentBatchResultResponse>("/api/v1/payments/fail/batch", {
    method: "POST",
    body: payload,
    auth: true,
  });
}
