import { request } from "@/shared/api/http-client";
import type {
  UserNotificationListResponse,
  UserNotificationReadResponse,
} from "@/features/notification/model/types";

export function getMyNotificationsApi(): Promise<UserNotificationListResponse> {
  return request<UserNotificationListResponse>("/api/v1/notifications", {
    auth: true,
  });
}

export function markNotificationReadApi(
  notificationId: number
): Promise<UserNotificationReadResponse> {
  return request<UserNotificationReadResponse>(`/api/v1/notifications/${notificationId}/read`, {
    method: "PATCH",
    auth: true,
  });
}
