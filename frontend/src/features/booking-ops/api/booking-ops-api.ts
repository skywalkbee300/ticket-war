import { request } from "@/shared/api/http-client";
import { ApiError } from "@/shared/api/errors";
import { getAccessToken, notifyAuthFailure, refreshAccessToken } from "@/shared/auth/session";
import { env } from "@/shared/config/env";
import type {
  AdminApproval,
  AdminApprovalDecisionRequest,
  AdminApprovalListResponse,
  AdminApprovalRequest,
  AdminBookingCalendarItem,
  AdminBookingCalendarResponse,
  AdminBookingCalendarUpdateRequest,
  AdminBookingOpsContentRequest,
  AdminBookingOpsNoticeRequest,
  AdminCsvJob,
  AdminCsvJobListResponse,
  AdminCsvPreviewRequest,
  BookingNoticeTargetScreen,
  BookingOpsContent,
  BookingOpsContentListResponse,
  BookingOpsNotice,
  BookingOpsNoticeListResponse,
} from "@/features/booking-ops/model/types";

function appendQuery(path: string, params: Record<string, string | null | undefined>): string {
  const searchParams = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value) {
      searchParams.set(key, value);
    }
  });
  const query = searchParams.toString();
  return query ? `${path}?${query}` : path;
}

export function getActiveBookingNoticesApi(
  screen: BookingNoticeTargetScreen
): Promise<BookingOpsNoticeListResponse> {
  return request<BookingOpsNoticeListResponse>(appendQuery("/api/v1/notices", { screen }), {
    auth: true,
  });
}

export function getActiveBookingContentsApi(
  screen: BookingNoticeTargetScreen
): Promise<BookingOpsContentListResponse> {
  return request<BookingOpsContentListResponse>(
    appendQuery("/api/v1/notices/contents", { screen }),
    {
      auth: true,
    }
  );
}

export function getAdminBookingCalendarApi(): Promise<AdminBookingCalendarResponse> {
  return request<AdminBookingCalendarResponse>("/api/v1/admin/booking-ops/calendar", {
    auth: true,
  });
}

export function updateAdminBookingCalendarApi(
  gameId: number,
  payload: AdminBookingCalendarUpdateRequest
): Promise<AdminBookingCalendarItem> {
  return request<AdminBookingCalendarItem>(`/api/v1/admin/booking-ops/calendar/${gameId}`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function getAdminBookingNoticesApi(): Promise<BookingOpsNoticeListResponse> {
  return request<BookingOpsNoticeListResponse>("/api/v1/admin/booking-ops/notices", {
    auth: true,
  });
}

export function createAdminBookingNoticeApi(
  payload: AdminBookingOpsNoticeRequest
): Promise<BookingOpsNotice> {
  return request<BookingOpsNotice>("/api/v1/admin/booking-ops/notices", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function updateAdminBookingNoticeApi(
  noticeId: number,
  payload: AdminBookingOpsNoticeRequest
): Promise<BookingOpsNotice> {
  return request<BookingOpsNotice>(`/api/v1/admin/booking-ops/notices/${noticeId}`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function getAdminBookingContentsApi(): Promise<BookingOpsContentListResponse> {
  return request<BookingOpsContentListResponse>("/api/v1/admin/booking-ops/contents", {
    auth: true,
  });
}

export function createAdminBookingContentApi(
  payload: AdminBookingOpsContentRequest
): Promise<BookingOpsContent> {
  return request<BookingOpsContent>("/api/v1/admin/booking-ops/contents", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function updateAdminBookingContentApi(
  contentId: number,
  payload: AdminBookingOpsContentRequest
): Promise<BookingOpsContent> {
  return request<BookingOpsContent>(`/api/v1/admin/booking-ops/contents/${contentId}`, {
    method: "PUT",
    body: payload,
    auth: true,
  });
}

export function getAdminApprovalsApi(status?: string): Promise<AdminApprovalListResponse> {
  return request<AdminApprovalListResponse>(
    appendQuery("/api/v1/admin/booking-ops/approvals", { status }),
    { auth: true }
  );
}

export function createAdminApprovalApi(payload: AdminApprovalRequest): Promise<AdminApproval> {
  return request<AdminApproval>("/api/v1/admin/booking-ops/approvals", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function approveAdminApprovalApi(
  approvalId: number,
  payload: AdminApprovalDecisionRequest
): Promise<AdminApproval> {
  return request<AdminApproval>(`/api/v1/admin/booking-ops/approvals/${approvalId}/approve`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function rejectAdminApprovalApi(
  approvalId: number,
  payload: AdminApprovalDecisionRequest
): Promise<AdminApproval> {
  return request<AdminApproval>(`/api/v1/admin/booking-ops/approvals/${approvalId}/reject`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function applyAdminApprovalApi(approvalId: number): Promise<AdminApproval> {
  return request<AdminApproval>(`/api/v1/admin/booking-ops/approvals/${approvalId}/apply`, {
    method: "POST",
    auth: true,
  });
}

export function previewAdminCsvApi(payload: AdminCsvPreviewRequest): Promise<AdminCsvJob> {
  return request<AdminCsvJob>("/api/v1/admin/booking-ops/csv/preview", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function getAdminCsvJobsApi(): Promise<AdminCsvJobListResponse> {
  return request<AdminCsvJobListResponse>("/api/v1/admin/booking-ops/csv", {
    auth: true,
  });
}

export function applyAdminCsvApi(jobId: number): Promise<AdminCsvJob> {
  return request<AdminCsvJob>(`/api/v1/admin/booking-ops/csv/${jobId}/apply`, {
    method: "POST",
    auth: true,
  });
}

export async function downloadAdminCsvReportApi(jobId: number): Promise<Blob> {
  const path = `/api/v1/admin/booking-ops/csv/${jobId}/download`;
  let accessToken = getAccessToken();
  let response = await fetch(`${env.apiBaseUrl}${path}`, {
    headers: accessToken ? { Authorization: `Bearer ${accessToken}` } : undefined,
    credentials: "include",
  });

  if (response.status === 401) {
    accessToken = await refreshAccessToken();
    if (accessToken) {
      response = await fetch(`${env.apiBaseUrl}${path}`, {
        headers: { Authorization: `Bearer ${accessToken}` },
        credentials: "include",
      });
    } else {
      notifyAuthFailure();
    }
  }

  if (!response.ok) {
    throw new ApiError(response.status, "CSV 리포트 다운로드 중 오류가 발생했습니다.");
  }

  return response.blob();
}
