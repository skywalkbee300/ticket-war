import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router";
import {
  getMyNotificationsApi,
  getUnreadNotificationCountApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
} from "@/features/notification/api/notification-api";
import type { UserNotificationItem } from "@/features/notification/model/types";
import { getApiErrorMessage } from "@/shared/api";
import { Button, Card } from "@/shared/ui";

const NOTIFICATION_TYPE_LABEL: Record<string, string> = {
  PAYMENT_SUCCESS: "결제 완료",
  PAYMENT_CANCELLED: "결제 취소",
  REFUND_COMPLETED: "환불 완료",
  GAME_CANCELED: "경기 취소",
  GAME_POSTPONED: "경기 연기",
  TICKET_ISSUED: "티켓 발권",
};

function formatDateTime(value: string | null): string {
  if (!value) {
    return "-";
  }
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) {
    return value;
  }
  return parsed.toLocaleString();
}

function toTypeLabel(type: string): string {
  return NOTIFICATION_TYPE_LABEL[type] ?? type;
}

export function MyNotificationsPage() {
  const [notifications, setNotifications] = useState<UserNotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [readingId, setReadingId] = useState<number | null>(null);
  const [markingAllRead, setMarkingAllRead] = useState(false);

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    try {
      const [notificationResponse, unreadCountResponse] = await Promise.all([
        getMyNotificationsApi(),
        getUnreadNotificationCountApi(),
      ]);
      setNotifications(notificationResponse.notifications);
      setUnreadCount(unreadCountResponse.unreadCount);
      setErrorMessage(null);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "알림 목록 조회 중 오류가 발생했습니다."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadNotifications();
  }, [loadNotifications]);

  const handleMarkRead = useCallback(async (notificationId: number) => {
    setReadingId(notificationId);
    setErrorMessage(null);
    try {
      const response = await markNotificationReadApi(notificationId);
      setNotifications((current) =>
        current.map((notification) =>
          notification.notificationId === notificationId
            ? { ...notification, read: response.read, readAt: response.readAt }
            : notification
        )
      );
      if (response.read) {
        setUnreadCount((current) => Math.max(0, current - 1));
      }
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "알림 읽음 처리 중 오류가 발생했습니다."));
    } finally {
      setReadingId(null);
    }
  }, []);

  const handleMarkAllRead = useCallback(async () => {
    if (markingAllRead || unreadCount === 0) {
      return;
    }
    setMarkingAllRead(true);
    setErrorMessage(null);
    try {
      const response = await markAllNotificationsReadApi();
      setNotifications((current) =>
        current.map((notification) =>
          notification.read
            ? notification
            : { ...notification, read: true, readAt: response.readAt }
        )
      );
      setUnreadCount(0);
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "전체 알림 읽음 처리 중 오류가 발생했습니다."));
    } finally {
      setMarkingAllRead(false);
    }
  }, [markingAllRead, unreadCount]);

  return (
    <main className="app-shell">
      <header className="mb-8 rounded-2xl border border-brand-100 bg-brand-50 p-6">
        <p className="text-xs font-semibold uppercase tracking-[0.16em] text-brand-700">
          notifications
        </p>
        <h1 className="section-title mt-3">내 알림</h1>
        <p className="section-desc">
          결제 완료, 취소/환불, 경기 취소/연기 안내를 한 곳에서 확인합니다.
        </p>
        <p className="mt-3 inline-flex rounded-full bg-white px-3 py-1 text-sm font-semibold text-brand-700">
          미읽음 {unreadCount}개
        </p>
      </header>

      <div className="mb-4 flex flex-wrap gap-3">
        <Link to="/">
          <Button type="button" variant="ghost">
            홈으로
          </Button>
        </Link>
        <Link to="/bookings">
          <Button type="button" variant="ghost">
            마이 예매
          </Button>
        </Link>
        <Button type="button" variant="ghost" onClick={() => void loadNotifications()}>
          새로고침
        </Button>
        <Button
          type="button"
          variant="ghost"
          onClick={() => void handleMarkAllRead()}
          disabled={markingAllRead || unreadCount === 0}
        >
          {markingAllRead ? "전체 읽음 처리 중..." : "전체 읽음 처리"}
        </Button>
      </div>

      <Card title="알림 목록" description="읽지 않은 알림은 강조 표시됩니다.">
        {loading ? <p className="text-sm text-ink-700">알림 목록을 불러오는 중입니다...</p> : null}
        {errorMessage ? <p className="text-sm text-red-600">{errorMessage}</p> : null}

        {!loading && !errorMessage && notifications.length === 0 ? (
          <p className="text-sm text-ink-700">현재 알림이 없습니다.</p>
        ) : null}

        {!loading && !errorMessage && notifications.length > 0 ? (
          <ul className="space-y-3">
            {notifications.map((notification) => (
              <li
                key={notification.notificationId}
                className={`rounded-2xl border p-4 ${
                  notification.read
                    ? "border-line-200 bg-white"
                    : "border-brand-200 bg-brand-50"
                }`}
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <span className="rounded-full border border-line-200 bg-white px-2 py-1 text-xs font-semibold text-brand-700">
                      {toTypeLabel(notification.type)}
                    </span>
                    <p className="mt-2 text-sm font-semibold text-ink-900">
                      {notification.title}
                    </p>
                    <p className="mt-1 text-sm text-ink-700">{notification.body}</p>
                    <p className="mt-2 text-xs text-ink-500">
                      생성: {formatDateTime(notification.createdAt)}
                      {notification.readAt ? ` · 읽음: ${formatDateTime(notification.readAt)}` : ""}
                    </p>
                  </div>
                  <div className="flex flex-col items-end gap-2">
                    <span className="text-xs font-medium text-ink-600">
                      {notification.read ? "읽음" : "읽지 않음"}
                    </span>
                    {!notification.read ? (
                      <Button
                        type="button"
                        variant="ghost"
                        onClick={() => void handleMarkRead(notification.notificationId)}
                        disabled={readingId !== null}
                      >
                        {readingId === notification.notificationId ? "처리 중..." : "읽음 처리"}
                      </Button>
                    ) : null}
                  </div>
                </div>
              </li>
            ))}
          </ul>
        ) : null}
      </Card>
    </main>
  );
}
