import { request } from "@/shared/api/http-client";
import type {
  PaymentBatchActionRequest,
  PaymentBatchEntryRequest,
  PaymentBatchEntryResponse,
  PaymentBatchResultResponse,
  PaymentCheckoutCompleteRequest,
  PaymentCheckoutCompleteResponse,
  PaymentCheckoutPrepareRequest,
  PaymentCheckoutPrepareResponse,
  PaymentEntryRequest,
  PaymentEntryResponse,
  PaymentFailRequest,
  RefundablePaymentListResponse,
  PaymentResultResponse,
} from "@/features/payment/model/types";

export function paymentEntryApi(payload: PaymentEntryRequest): Promise<PaymentEntryResponse> {
  return paymentEntryApiWithOptions(payload);
}

function paymentEntryApiWithOptions(
  payload: PaymentEntryRequest,
  options: PaymentEntryOptions = {}
): Promise<PaymentEntryResponse> {
  const headers = options.queueToken ? { "X-Queue-Token": options.queueToken } : undefined;

  return request<PaymentEntryResponse>("/api/v1/payments/entry", {
    method: "POST",
    body: payload,
    ...(headers ? { headers } : {}),
    auth: true,
  });
}

interface PaymentEntryOptions {
  queueToken?: string;
}

export function paymentBatchEntryApi(
  payload: PaymentBatchEntryRequest,
  options: PaymentEntryOptions = {}
): Promise<PaymentBatchEntryResponse> {
  const headers = options.queueToken ? { "X-Queue-Token": options.queueToken } : undefined;

  const held = payload.items.length > 0 && payload.items.every((item) => Number.isSafeInteger(item.reservationId) && (item.reservationId ?? 0) > 0);
  return request<PaymentBatchEntryResponse>(held ? "/api/v1/payments/entry/held/batch" : "/api/v1/payments/entry/batch", {
    method: "POST",
    body: payload,
    ...(headers ? { headers } : {}),
    auth: true,
  });
}

export function paymentCheckoutPrepareApi(
  payload: PaymentCheckoutPrepareRequest
): Promise<PaymentCheckoutPrepareResponse> {
  return request<PaymentCheckoutPrepareResponse>("/api/v1/payments/checkout/prepare", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function paymentCheckoutCompleteApi(
  payload: PaymentCheckoutCompleteRequest
): Promise<PaymentCheckoutCompleteResponse> {
  return request<PaymentCheckoutCompleteResponse>("/api/v1/payments/checkout/complete", {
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

export function paymentCancelApi(
  paymentRequestId: string,
  payload: PaymentFailRequest = {}
): Promise<PaymentResultResponse> {
  return request<PaymentResultResponse>(`/api/v1/payments/${paymentRequestId}/cancel`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function paymentBatchCancelApi(
  payload: PaymentBatchActionRequest
): Promise<PaymentBatchResultResponse> {
  return request<PaymentBatchResultResponse>("/api/v1/payments/cancel/batch", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function getRefundablePaymentsApi(gameId?: number): Promise<RefundablePaymentListResponse> {
  const query = typeof gameId === "number" ? `?gameId=${encodeURIComponent(gameId)}` : "";
  return request<RefundablePaymentListResponse>(`/api/v1/payments/refundable${query}`, {
    auth: true,
  });
}
