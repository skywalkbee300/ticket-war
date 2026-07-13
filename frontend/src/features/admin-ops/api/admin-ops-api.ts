import { request } from "@/shared/api/http-client";
import type {
  AdminForceReleaseRequest,
  AdminForceReleaseResponse,
  AdminAuditLogListResponse,
  AdminAuditLogSearchParams,
  AdminPaymentBatchCancelRequest,
  AdminPaymentBatchCancelResponse,
  AdminPaymentCancelRequest,
  AdminPaymentCancelResponse,
  AdminMsaKafkaOpsOverview,
  KafkaFailedEventRetryResponse,
  PaymentSagaListResponse,
  PaymentSagaStatus,
} from "@/features/admin-ops/model/types";

function toAuditLogQuery(params: AdminAuditLogSearchParams = {}): string {
  const query = new URLSearchParams();
  if (params.from) query.set("from", params.from);
  if (params.to) query.set("to", params.to);
  if (params.action) query.set("action", params.action);
  if (params.keyword) query.set("keyword", params.keyword);
  if (params.page !== undefined) query.set("page", String(params.page));
  if (params.size !== undefined) query.set("size", String(params.size));
  const queryString = query.toString();
  return queryString ? `?${queryString}` : "";
}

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

export function getAdminAuditLogsApi(
  params: AdminAuditLogSearchParams = {}
): Promise<AdminAuditLogListResponse> {
  return request<AdminAuditLogListResponse>(`/api/v1/admin/audit-logs${toAuditLogQuery(params)}`, {
    auth: true,
  });
}

export function getAdminPaymentSagasApi(
  status: PaymentSagaStatus | "" = "MANUAL_REQUIRED",
  limit = 50
): Promise<PaymentSagaListResponse> {
  const query = new URLSearchParams({ limit: String(limit) });
  if (status) query.set("status", status);
  return request<PaymentSagaListResponse>(`/api/v1/admin/msa/sagas?${query.toString()}`, {
    auth: true,
  });
}

export function retryAdminPaymentSagaApi(paymentRequestId: string): Promise<void> {
  return request<void>(
    `/api/v1/admin/msa/sagas/${encodeURIComponent(paymentRequestId)}/retry`,
    { method: "POST", auth: true }
  );
}

export function compensateAdminPaymentSagaApi(
  paymentRequestId: string,
  reason: string
): Promise<void> {
  return request<void>(
    `/api/v1/admin/msa/sagas/${encodeURIComponent(paymentRequestId)}/compensate`,
    { method: "POST", body: { reason }, auth: true }
  );
}

export function getAdminMsaKafkaOpsApi(limit = 50): Promise<AdminMsaKafkaOpsOverview> {
  return request<AdminMsaKafkaOpsOverview>(`/api/v1/admin/msa/kafka?limit=${limit}`, {
    auth: true,
  });
}

export function retryAdminMsaKafkaFailedEventApi(
  serviceName: string,
  failedEventId: number
): Promise<KafkaFailedEventRetryResponse> {
  return request<KafkaFailedEventRetryResponse>(
    `/api/v1/admin/msa/kafka/failed-events/${encodeURIComponent(serviceName)}/${failedEventId}/retry`,
    { method: "POST", auth: true }
  );
}
