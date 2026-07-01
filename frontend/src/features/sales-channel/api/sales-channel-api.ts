import { request } from "@/shared/api/http-client";
import type {
  AdminGroupBookingAssignPayload,
  AdminGroupBookingActionReasonPayload,
  AdminGroupBookingBlockExtendPayload,
  AdminGroupBookingBlockPayload,
  AdminGroupBookingRecommendationResponse,
  AdminGroupBookingRejectPayload,
  AdminSpecialBookingCancelPayload,
  AdminSpecialBookingCreatePayload,
  AdminSpecialBookingItem,
  AdminSpecialBookingListResponse,
  GroupBookingListResponse,
  GroupBookingRequestItem,
  GroupBookingRequestPayload,
  GroupBookingStatus,
} from "@/features/sales-channel/model/types";

type QueryParamValue = string | number | null | undefined;
type QueryParams = Record<string, QueryParamValue>;

interface AdminGroupBookingSearchParams extends QueryParams {
  gameId?: number | null;
  status?: GroupBookingStatus | null;
  userId?: number | null;
}

interface AdminSpecialBookingSearchParams extends QueryParams {
  gameId?: number | null;
  channel?: string | null;
  status?: string | null;
  userId?: number | null;
}

function toQuery(params: QueryParams): string {
  const searchParams = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== null && value !== undefined && value !== "") {
      searchParams.set(key, String(value));
    }
  });
  const query = searchParams.toString();
  return query ? `?${query}` : "";
}

export function createGroupBookingRequestApi(
  payload: GroupBookingRequestPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>("/api/v1/group-bookings", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function getMyGroupBookingRequestsApi(): Promise<GroupBookingListResponse> {
  return request<GroupBookingListResponse>("/api/v1/group-bookings", { auth: true });
}

export function getAdminGroupBookingRequestsApi(
  params: AdminGroupBookingSearchParams = {}
): Promise<GroupBookingListResponse> {
  return request<GroupBookingListResponse>(`/api/v1/admin/group-bookings${toQuery(params)}`, {
    auth: true,
  });
}

export function assignAdminGroupBookingRequestApi(
  requestId: number,
  payload: AdminGroupBookingAssignPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>(`/api/v1/admin/group-bookings/${requestId}/assign`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function recommendAdminGroupBookingSeatsApi(
  requestId: number
): Promise<AdminGroupBookingRecommendationResponse> {
  return request<AdminGroupBookingRecommendationResponse>(
    `/api/v1/admin/group-bookings/${requestId}/recommendations`,
    { auth: true }
  );
}

export function blockAdminGroupBookingRequestApi(
  requestId: number,
  payload: AdminGroupBookingBlockPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>(`/api/v1/admin/group-bookings/${requestId}/block`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function extendAdminGroupBookingBlockApi(
  requestId: number,
  payload: AdminGroupBookingBlockExtendPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>(
    `/api/v1/admin/group-bookings/${requestId}/block/extend`,
    {
      method: "POST",
      body: payload,
      auth: true,
    }
  );
}

export function releaseAdminGroupBookingBlockApi(
  requestId: number,
  payload: AdminGroupBookingActionReasonPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>(
    `/api/v1/admin/group-bookings/${requestId}/block/release`,
    {
      method: "POST",
      body: payload,
      auth: true,
    }
  );
}

export function confirmAdminGroupBookingPaymentApi(
  requestId: number,
  payload: AdminGroupBookingActionReasonPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>(
    `/api/v1/admin/group-bookings/${requestId}/payment/confirm`,
    {
      method: "POST",
      body: payload,
      auth: true,
    }
  );
}

export function expireAdminGroupBookingPaymentRequestsApi(): Promise<number> {
  return request<number>("/api/v1/admin/group-bookings/payment-requests/expire", {
    method: "POST",
    auth: true,
  });
}

export function rejectAdminGroupBookingRequestApi(
  requestId: number,
  payload: AdminGroupBookingRejectPayload
): Promise<GroupBookingRequestItem> {
  return request<GroupBookingRequestItem>(`/api/v1/admin/group-bookings/${requestId}/reject`, {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function createAdminSpecialBookingApi(
  payload: AdminSpecialBookingCreatePayload
): Promise<AdminSpecialBookingItem> {
  return request<AdminSpecialBookingItem>("/api/v1/admin/special-bookings", {
    method: "POST",
    body: payload,
    auth: true,
  });
}

export function cancelAdminSpecialBookingApi(
  reservationId: number,
  payload: AdminSpecialBookingCancelPayload
): Promise<AdminSpecialBookingItem> {
  return request<AdminSpecialBookingItem>(
    `/api/v1/admin/special-bookings/${reservationId}/cancel`,
    {
      method: "POST",
      body: payload,
      auth: true,
    }
  );
}

export function getAdminSpecialBookingsApi(
  params: AdminSpecialBookingSearchParams = {}
): Promise<AdminSpecialBookingListResponse> {
  return request<AdminSpecialBookingListResponse>(
    `/api/v1/admin/special-bookings${toQuery(params)}`,
    { auth: true }
  );
}
