import { request } from "@/shared/api/http-client";
import type {
  AdminBookingAccessGrant,
  AdminBookingAccessGrantListResponse,
  AdminBookingAccessGrantRequest,
  AdminPromotionCode,
  AdminPromotionCodeListResponse,
  AdminPromotionCodeRequest,
  AdminPricingPolicy,
  AdminPricingPolicyListResponse,
  AdminPricingPolicyRequest,
} from "@/features/admin-pricing/model/types";

export function getAdminPricingPoliciesApi(): Promise<AdminPricingPolicyListResponse> {
  return request<AdminPricingPolicyListResponse>("/api/v1/admin/pricing/policies", {
    auth: true,
  });
}

export function createAdminPricingPolicyApi(
  payload: AdminPricingPolicyRequest
): Promise<AdminPricingPolicy> {
  return request<AdminPricingPolicy>("/api/v1/admin/pricing/policies", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function updateAdminPricingPolicyApi(
  policyId: number,
  payload: AdminPricingPolicyRequest
): Promise<AdminPricingPolicy> {
  return request<AdminPricingPolicy>(`/api/v1/admin/pricing/policies/${policyId}`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function getAdminBookingAccessGrantsApi(): Promise<AdminBookingAccessGrantListResponse> {
  return request<AdminBookingAccessGrantListResponse>("/api/v1/admin/pricing/access-grants", {
    auth: true,
  });
}

export function createAdminBookingAccessGrantApi(
  payload: AdminBookingAccessGrantRequest
): Promise<AdminBookingAccessGrant> {
  return request<AdminBookingAccessGrant>("/api/v1/admin/pricing/access-grants", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function getAdminPromotionCodesApi(): Promise<AdminPromotionCodeListResponse> {
  return request<AdminPromotionCodeListResponse>("/api/v1/admin/pricing/promotions", {
    auth: true,
  });
}

export function createAdminPromotionCodeApi(
  payload: AdminPromotionCodeRequest
): Promise<AdminPromotionCode> {
  return request<AdminPromotionCode>("/api/v1/admin/pricing/promotions", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function updateAdminPromotionCodeApi(
  promotionId: number,
  payload: AdminPromotionCodeRequest
): Promise<AdminPromotionCode> {
  return request<AdminPromotionCode>(`/api/v1/admin/pricing/promotions/${promotionId}`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}
