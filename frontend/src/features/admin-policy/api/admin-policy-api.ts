import { request } from "@/shared/api/http-client";
import type {
  AdminStadiumPolicy,
  AdminUpsertStadiumPolicyRequest,
} from "@/features/admin-policy/model/types";

export function getAdminStadiumPolicyApi(stadiumName: string): Promise<AdminStadiumPolicy> {
  const params = new URLSearchParams({ stadiumName: stadiumName.trim() });
  return request<AdminStadiumPolicy>(`/api/v1/admin/reservation-policies/stadium?${params.toString()}`, {
    auth: true,
  });
}

export function upsertAdminStadiumPolicyApi(
  payload: AdminUpsertStadiumPolicyRequest
): Promise<AdminStadiumPolicy> {
  return request<AdminStadiumPolicy>("/api/v1/admin/reservation-policies/stadium", {
    method: "PUT",
    body: payload,
    auth: true,
  });
}
