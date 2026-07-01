import { request } from "@/shared/api/http-client";
import type {
  AdminSupportInquirySearchParams,
  SupportInquiryAnswerRequest,
  SupportInquiryCreateRequest,
  SupportInquiryItem,
  SupportInquiryListResponse,
  SupportInquiryStatusUpdateRequest,
} from "@/features/support/model/types";

function buildQuery(params: AdminSupportInquirySearchParams): string {
  const query = new URLSearchParams();
  if (params.status) {
    query.set("status", params.status);
  }
  if (params.type) {
    query.set("type", params.type);
  }
  if (params.keyword?.trim()) {
    query.set("keyword", params.keyword.trim());
  }
  if (params.size) {
    query.set("size", String(params.size));
  }
  const value = query.toString();
  return value ? `?${value}` : "";
}

export function getMySupportInquiriesApi(): Promise<SupportInquiryListResponse> {
  return request<SupportInquiryListResponse>("/api/v1/support/inquiries", {
    auth: true,
  });
}

export function createSupportInquiryApi(
  body: SupportInquiryCreateRequest
): Promise<SupportInquiryItem> {
  return request<SupportInquiryItem>("/api/v1/support/inquiries", {
    method: "POST",
    body,
    auth: true,
  });
}

export function getAdminSupportInquiriesApi(
  params: AdminSupportInquirySearchParams = {}
): Promise<SupportInquiryListResponse> {
  return request<SupportInquiryListResponse>(`/api/v1/admin/support/inquiries${buildQuery(params)}`, {
    auth: true,
  });
}

export function answerAdminSupportInquiryApi(
  inquiryId: number,
  body: SupportInquiryAnswerRequest
): Promise<SupportInquiryItem> {
  return request<SupportInquiryItem>(`/api/v1/admin/support/inquiries/${inquiryId}/answer`, {
    method: "POST",
    body,
    auth: true,
  });
}

export function updateAdminSupportInquiryStatusApi(
  inquiryId: number,
  body: SupportInquiryStatusUpdateRequest
): Promise<SupportInquiryItem> {
  return request<SupportInquiryItem>(`/api/v1/admin/support/inquiries/${inquiryId}/status`, {
    method: "PATCH",
    body,
    auth: true,
  });
}