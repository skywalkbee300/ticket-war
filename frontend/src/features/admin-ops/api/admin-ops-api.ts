import { request } from "@/shared/api/http-client";
import type {
  AdminForceReleaseRequest,
  AdminForceReleaseResponse,
  AdminPaymentBatchCancelRequest,
  AdminPaymentBatchCancelResponse,
  AdminPaymentCancelRequest,
  AdminPaymentCancelResponse,
} from "@/features/admin-ops/model/types";

export function adminForceReleaseReservationApi(
  reservationId: number,
  payload: AdminForceReleaseRequest
): Promise<AdminForceReleaseResponse> {
  return request<AdminForceReleaseResponse>(`/api/v1/admin/reservations/${reservationId}/force-release`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function adminCancelPaymentApi(
  paymentRequestId: string,
  payload: AdminPaymentCancelRequest
): Promise<AdminPaymentCancelResponse> {
  return request<AdminPaymentCancelResponse>(`/api/v1/admin/payments/${paymentRequestId}/cancel`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function adminCancelPaymentBatchApi(
  payload: AdminPaymentBatchCancelRequest
): Promise<AdminPaymentBatchCancelResponse> {
  return request<AdminPaymentBatchCancelResponse>("/api/v1/admin/payments/cancel/batch", {
    method: "POST",
    body: payload,
    auth: true,
  });
}
