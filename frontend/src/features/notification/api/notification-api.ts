import { request } from "@/shared/api/http-client";
import type {
  UserNotificationListResponse,
  UserNotificationReadAllResponse,
  UserNotificationReadResponse,
  UserNotificationUnreadCountResponse,
} from "@/features/notification/model/types";

export function getMyNotificationsApi(): Promise<UserNotificationListResponse> {
  return request<UserNotificationListResponse>("/api/v1/notifications", {
    auth: true,
  });
}

export function getUnreadNotificationCountApi(): Promise<UserNotificationUnreadCountResponse> {
  return request<UserNotificationUnreadCountResponse>("/api/v1/notifications/unread-count", {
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

export function markAllNotificationsReadApi(): Promise<UserNotificationReadAllResponse> {
  return request<UserNotificationReadAllResponse>("/api/v1/notifications/read-all", {
    method: "PATCH",
    auth: true,
  });
}
