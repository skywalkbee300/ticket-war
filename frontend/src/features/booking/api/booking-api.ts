import { request } from "@/shared/api/http-client";
import type { BookingHistoryListResponse } from "@/features/booking/model/types";

export function getMyBookingsApi(status?: string): Promise<BookingHistoryListResponse> {
  const normalizedStatus = status?.trim();
  const query =
    normalizedStatus && normalizedStatus !== "ALL"
      ? `?status=${encodeURIComponent(normalizedStatus)}`
      : "";

  return request<BookingHistoryListResponse>(`/api/v1/bookings${query}`, {
    auth: true,
  });
}
