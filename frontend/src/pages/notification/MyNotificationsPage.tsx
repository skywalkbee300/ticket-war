import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router";
import {
  getNotificationPreferencesApi,
  getMyNotificationsApi,
  getUnreadNotificationCountApi,
  markAllNotificationsReadApi,
  markNotificationReadApi,
  updateNotificationPreferencesApi,
} from "@/features/notification/api/notification-api";
import type {
  NotificationPreference,
  UserNotificationItem,
} from "@/features/notification/model/types";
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
  const [notice, setNotice] = useState<string | null>(null);
  const [preference, setPreference] = useState<NotificationPreference | null>(null);
  const [savingPreference, setSavingPreference] = useState(false);
  const [readingId, setReadingId] = useState<number | null>(null);
  const [markingAllRead, setMarkingAllRead] = useState(false);

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    try {
      const [notificationResponse, unreadCountResponse, preferenceResponse] = await Promise.all([
        getMyNotificationsApi(),
        getUnreadNotificationCountApi(),
        getNotificationPreferencesApi(),
      ]);
      setNotifications(notificationResponse.notifications);
      setUnreadCount(unreadCountResponse.unreadCount);
      setPreference(preferenceResponse);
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

  const handlePreferenceChange = useCallback(
    <TKey extends keyof NotificationPreference>(key: TKey, value: NotificationPreference[TKey]) => {
      setPreference((current) => (current ? { ...current, [key]: value } : current));
      setNotice(null);
      setErrorMessage(null);
    },
    []
  );

  const handleSavePreference = useCallback(async () => {
    if (!preference || savingPreference) {
      return;
    }
    setSavingPreference(true);
    setErrorMessage(null);
    setNotice(null);
    try {
      const response = await updateNotificationPreferencesApi(preference);
      setPreference(response);
      setNotice("알림 수신 설정을 저장했습니다.");
    } catch (error) {
      setErrorMessage(getApiErrorMessage(error, "알림 수신 설정 저장 중 오류가 발생했습니다."));
    } finally {
      setSavingPreference(false);
    }
  }, [preference, savingPreference]);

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

      <Card
        title="알림 수신 설정"
        description="이메일/SMS 수신 여부와 알림 종류를 관리합니다."
        className="mt-4"
      >
        {!preference ? (
          <p className="text-sm text-ink-700">알림 설정을 불러오는 중입니다...</p>
        ) : (
          <div className="space-y-4">
            <div className="grid gap-3 md:grid-cols-3">
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.emailEnabled}
                  onChange={(event) =>
                    handlePreferenceChange("emailEnabled", event.target.checked)
                  }
                />
                이메일 수신
              </label>
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.smsEnabled}
                  onChange={(event) => handlePreferenceChange("smsEnabled", event.target.checked)}
                />
                SMS 수신
              </label>
              <label className="text-sm">
                <span className="mb-1 block text-xs font-semibold text-ink-600">SMS 번호</span>
                <input
                  className="h-10 w-full rounded-xl border border-line-200 bg-white px-3 text-sm text-ink-900 outline-none transition focus:ring-2 focus:ring-brand-100"
                  value={preference.phoneNumber ?? ""}
                  onChange={(event) => handlePreferenceChange("phoneNumber", event.target.value)}
                  placeholder="01012345678"
                />
              </label>
            </div>

            <div className="grid gap-2 md:grid-cols-2">
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.paymentNotificationsEnabled}
                  onChange={(event) =>
                    handlePreferenceChange("paymentNotificationsEnabled", event.target.checked)
                  }
                />
                결제/티켓 발권 알림
              </label>
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.refundNotificationsEnabled}
                  onChange={(event) =>
                    handlePreferenceChange("refundNotificationsEnabled", event.target.checked)
                  }
                />
                취소/환불 알림
              </label>
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.resaleOfferNotificationsEnabled}
                  onChange={(event) =>
                    handlePreferenceChange("resaleOfferNotificationsEnabled", event.target.checked)
                  }
                />
                취소표 offer 알림
              </label>
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.gameChangeNotificationsEnabled}
                  onChange={(event) =>
                    handlePreferenceChange("gameChangeNotificationsEnabled", event.target.checked)
                  }
                />
                경기 취소/연기 알림
              </label>
              <label className="flex items-center gap-2 rounded-xl border border-line-200 p-3 text-sm">
                <input
                  type="checkbox"
                  checked={preference.inquiryNotificationsEnabled}
                  onChange={(event) =>
                    handlePreferenceChange("inquiryNotificationsEnabled", event.target.checked)
                  }
                />
                문의 답변 알림
              </label>
            </div>

            {notice ? <p className="text-sm text-blue-700">{notice}</p> : null}
            <Button
              type="button"
              onClick={() => void handleSavePreference()}
              disabled={savingPreference}
            >
              {savingPreference ? "저장 중..." : "알림 설정 저장"}
            </Button>
          </div>
        )}
      </Card>
    </main>
  );
}
