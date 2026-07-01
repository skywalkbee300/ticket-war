import { request } from "@/shared/api/http-client";
import type {
  AdminApproval,
  AdminApprovalDecisionRequest,
  AdminApprovalListResponse,
  AdminApprovalRequest,
  AdminBookingCalendarItem,
  AdminBookingCalendarResponse,
  AdminBookingCalendarUpdateRequest,
  AdminBookingOpsNoticeRequest,
  AdminCsvJob,
  AdminCsvJobListResponse,
  AdminCsvPreviewRequest,
  BookingNoticeTargetScreen,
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

export function getAdminCsvDownloadUrl(jobId: number): string {
  return `/api/v1/admin/booking-ops/csv/${jobId}/download`;
}
