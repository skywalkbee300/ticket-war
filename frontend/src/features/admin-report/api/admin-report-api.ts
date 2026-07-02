import { request } from "@/shared/api/http-client";
import type {
  AdminPaymentReconciliationRequest,
  AdminPaymentReconciliationResponse,
  AdminOpsDashboardResponse,
  AdminOpsReportResponse,
  AdminOpsReportSearchParams,
  AdminSettlementResponse,
  AdminSettlementValidationResponse,
} from "@/features/admin-report/model/types";

function toQuery(params: AdminOpsReportSearchParams = {}): string {
  const query = new URLSearchParams();
  if (params.from) query.set("from", params.from);
  if (params.to) query.set("to", params.to);
  if (params.status) query.set("status", params.status);
  const queryString = query.toString();
  return queryString ? `?${queryString}` : "";
}

export function getAdminOpsReportApi(
  params: AdminOpsReportSearchParams = {}
): Promise<AdminOpsReportResponse> {
  return request<AdminOpsReportResponse>(`/api/v1/admin/reports/ops${toQuery(params)}`, {
    auth: true,
  });
}

export function getAdminOpsDashboardApi(): Promise<AdminOpsDashboardResponse> {
  return request<AdminOpsDashboardResponse>("/api/v1/admin/reports/ops/dashboard", {
    auth: true,
  });
}

export function validateAdminSettlementApi(
  gameId: number
): Promise<AdminSettlementValidationResponse> {
  return request<AdminSettlementValidationResponse>(
    `/api/v1/admin/reports/ops/settlements/${gameId}/validate`,
    {
      method: "POST",
      auth: true,
    }
  );
}

export function closeAdminSettlementApi(
  gameId: number,
  reason: string
): Promise<AdminSettlementResponse> {
  return request<AdminSettlementResponse>(`/api/v1/admin/reports/ops/settlements/${gameId}/close`, {
    method: "POST",
    body: { reason },
    auth: true,
  });
}

export function reopenAdminSettlementApi(
  gameId: number,
  reason: string
): Promise<AdminSettlementResponse> {
  return request<AdminSettlementResponse>(
    `/api/v1/admin/reports/ops/settlements/${gameId}/reopen`,
    {
      method: "POST",
      body: { reason },
      auth: true,
    }
  );
}

export function reconcileAdminPaymentsApi(
  payload: AdminPaymentReconciliationRequest
): Promise<AdminPaymentReconciliationResponse> {
  return request<AdminPaymentReconciliationResponse>("/api/v1/admin/reports/ops/reconciliation", {
    method: "POST",
    body: payload,
    auth: true,
  });
}
