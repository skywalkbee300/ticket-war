export type NotificationType =
  | "PAYMENT_SUCCESS"
  | "PAYMENT_CANCELLED"
  | "REFUND_COMPLETED"
  | "GAME_CANCELED"
  | "GAME_POSTPONED"
  | "TICKET_ISSUED"
  | string;

export type NotificationEmailStatus =
  | "PENDING"
  | "RETRYING"
  | "SKIPPED"
  | "SENT"
  | "FAILED"
  | "PERMANENTLY_FAILED"
  | string;

export interface UserNotificationItem {
  notificationId: number;
  type: NotificationType;
  title: string;
  body: string;
  targetType: string | null;
  targetId: string | null;
  read: boolean;
  readAt: string | null;
  createdAt: string;
}

export interface UserNotificationListResponse {
  notifications: UserNotificationItem[];
}

export interface UserNotificationReadResponse {
  notificationId: number;
  read: boolean;
  readAt: string;
}

export interface UserNotificationUnreadCountResponse {
  unreadCount: number;
}

export interface UserNotificationReadAllResponse {
  updatedCount: number;
  readAt: string;
}

export interface AdminNotificationEmailFailureItem {
  notificationId: number;
  userId: number;
  type: NotificationType;
  title: string;
  targetType: string | null;
  targetId: string | null;
  emailStatus: NotificationEmailStatus;
  emailRetryCount: number;
  emailNextAttemptAt: string | null;
  emailLastAttemptAt: string | null;
  emailFailureMessage: string | null;
  createdAt: string;
}

export interface AdminNotificationEmailFailureListResponse {
  notifications: AdminNotificationEmailFailureItem[];
}

export interface AdminNotificationEmailRetryResponse {
  retried: boolean;
}
