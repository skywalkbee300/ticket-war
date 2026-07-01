import { request } from "@/shared/api/http-client";
import type {
  AdminNotificationEmailFailureListResponse,
  AdminNotificationEmailRetryResponse,
  AdminNotificationSmsFailureListResponse,
  AdminNotificationSmsRetryResponse,
  NotificationPreference,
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

export function getNotificationPreferencesApi(): Promise<NotificationPreference> {
  return request<NotificationPreference>("/api/v1/notifications/preferences", {
    auth: true,
  });
}

export function updateNotificationPreferencesApi(
  body: NotificationPreference
): Promise<NotificationPreference> {
  return request<NotificationPreference>("/api/v1/notifications/preferences", {
    method: "PUT",
    body,
    auth: true,
  });
}

export function getAdminNotificationEmailFailuresApi(
  size = 50
): Promise<AdminNotificationEmailFailureListResponse> {
  const query = new URLSearchParams({ size: String(size) }).toString();
  return request<AdminNotificationEmailFailureListResponse>(
    `/api/v1/admin/notifications/emails/failures?${query}`,
    {
      auth: true,
    }
  );
}

export function retryAdminNotificationEmailApi(
  notificationId: number
): Promise<AdminNotificationEmailRetryResponse> {
  return request<AdminNotificationEmailRetryResponse>(
    `/api/v1/admin/notifications/emails/${notificationId}/retry`,
    {
      method: "POST",
      auth: true,
    }
  );
}

export function getAdminNotificationSmsFailuresApi(
  size = 50
): Promise<AdminNotificationSmsFailureListResponse> {
  const query = new URLSearchParams({ size: String(size) }).toString();
  return request<AdminNotificationSmsFailureListResponse>(
    `/api/v1/admin/notifications/sms/failures?${query}`,
    {
      auth: true,
    }
  );
}

export function retryAdminNotificationSmsApi(
  notificationId: number
): Promise<AdminNotificationSmsRetryResponse> {
  return request<AdminNotificationSmsRetryResponse>(
    `/api/v1/admin/notifications/sms/${notificationId}/retry`,
    {
      method: "POST",
      auth: true,
    }
  );
}
