import { request } from "@/shared/api/http-client";
import type {
  AdminTrafficBlockReleaseRequest,
  AdminTrafficBlockRule,
  AdminTrafficBlockRuleListResponse,
  AdminTrafficBlockRuleRequest,
} from "@/features/traffic-security/model/types";

export function getAdminTrafficBlocksApi(): Promise<AdminTrafficBlockRuleListResponse> {
  return request<AdminTrafficBlockRuleListResponse>("/api/v1/admin/traffic/blocks", {
    auth: true,
  });
}

export function createAdminTrafficBlockApi(
  payload: AdminTrafficBlockRuleRequest
): Promise<AdminTrafficBlockRule> {
  return request<AdminTrafficBlockRule>("/api/v1/admin/traffic/blocks", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function releaseAdminTrafficBlockApi(
  blockId: number,
  payload: AdminTrafficBlockReleaseRequest
): Promise<AdminTrafficBlockRule> {
  return request<AdminTrafficBlockRule>(`/api/v1/admin/traffic/blocks/${blockId}/release`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}
