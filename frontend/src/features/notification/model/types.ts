export type NotificationType =
  | "PAYMENT_SUCCESS"
  | "PAYMENT_CANCELLED"
  | "REFUND_COMPLETED"
  | "GAME_CANCELED"
  | "GAME_POSTPONED"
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
