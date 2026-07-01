import { request } from "@/shared/api/http-client";
import type {
  AdminOpsReportResponse,
  AdminOpsReportSearchParams,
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
