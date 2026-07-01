import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { MyNotificationsPage } from "./MyNotificationsPage";

const getMyNotificationsApiMock = vi.fn();
const getUnreadNotificationCountApiMock = vi.fn();
const getNotificationPreferencesApiMock = vi.fn();
const updateNotificationPreferencesApiMock = vi.fn();
const markNotificationReadApiMock = vi.fn();
const markAllNotificationsReadApiMock = vi.fn();

vi.mock("@/features/notification/api/notification-api", () => ({
  getMyNotificationsApi: (...args: unknown[]) => getMyNotificationsApiMock(...args),
  getUnreadNotificationCountApi: (...args: unknown[]) => getUnreadNotificationCountApiMock(...args),
  getNotificationPreferencesApi: (...args: unknown[]) => getNotificationPreferencesApiMock(...args),
  updateNotificationPreferencesApi: (...args: unknown[]) =>
    updateNotificationPreferencesApiMock(...args),
  markNotificationReadApi: (...args: unknown[]) => markNotificationReadApiMock(...args),
  markAllNotificationsReadApi: (...args: unknown[]) => markAllNotificationsReadApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/notifications"]}>
      <Routes>
        <Route path="/notifications" element={<MyNotificationsPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MyNotificationsPage", () => {
  beforeEach(() => {
    getMyNotificationsApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockReset();
    getNotificationPreferencesApiMock.mockReset();
    updateNotificationPreferencesApiMock.mockReset();
    markNotificationReadApiMock.mockReset();
    markAllNotificationsReadApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockResolvedValue({ unreadCount: 0 });
    getNotificationPreferencesApiMock.mockResolvedValue({
      emailEnabled: true,
      smsEnabled: false,
      phoneNumber: null,
      paymentNotificationsEnabled: true,
      refundNotificationsEnabled: true,
      resaleOfferNotificationsEnabled: true,
      gameChangeNotificationsEnabled: true,
      inquiryNotificationsEnabled: true,
    });
  });

  it("renders notifications from api response", async () => {
    getMyNotificationsApiMock.mockResolvedValueOnce({
      notifications: [
        {
          notificationId: 1,
          type: "PAYMENT_SUCCESS",
          title: "결제가 완료되었습니다",
          body: "두산 vs LG 경기 결제가 완료되었습니다.",
          targetType: "PAYMENT",
          targetId: "pay_1",
          read: false,
          readAt: null,
          createdAt: "2026-06-10T18:00:00+09:00",
        },
      ],
    });
    getUnreadNotificationCountApiMock.mockResolvedValueOnce({ unreadCount: 1 });

    renderPage();

    await waitFor(() => {
      expect(getMyNotificationsApiMock).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByText("결제가 완료되었습니다")).toBeTruthy();
    expect(screen.getByText("결제 완료")).toBeTruthy();
    expect(screen.getByText("미읽음 1개")).toBeTruthy();
    expect(screen.getByRole("button", { name: "읽음 처리" })).toBeTruthy();
  });

  it("marks unread notification as read", async () => {
    getMyNotificationsApiMock.mockResolvedValueOnce({
      notifications: [
        {
          notificationId: 1,
          type: "GAME_CANCELED",
          title: "경기가 취소되었습니다",
          body: "우천으로 경기가 취소되었습니다.",
          targetType: "GAME",
          targetId: "1",
          read: false,
          readAt: null,
          createdAt: "2026-06-10T18:00:00+09:00",
        },
      ],
    });
    getUnreadNotificationCountApiMock.mockResolvedValueOnce({ unreadCount: 1 });
    markNotificationReadApiMock.mockResolvedValueOnce({
      notificationId: 1,
      read: true,
      readAt: "2026-06-10T18:05:00+09:00",
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByRole("button", { name: "읽음 처리" })).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "읽음 처리" }));

    await waitFor(() => {
      expect(markNotificationReadApiMock).toHaveBeenCalledWith(1);
    });
    expect(screen.getByText("읽음")).toBeTruthy();
    expect(screen.getByText("미읽음 0개")).toBeTruthy();
  });

  it("marks all notifications as read", async () => {
    getMyNotificationsApiMock.mockResolvedValueOnce({
      notifications: [
        {
          notificationId: 1,
          type: "TICKET_ISSUED",
          title: "티켓이 발권되었습니다",
          body: "티켓이 발권되었습니다.",
          targetType: "TICKET",
          targetId: "tk_1",
          read: false,
          readAt: null,
          createdAt: "2026-06-10T18:00:00+09:00",
        },
        {
          notificationId: 2,
          type: "REFUND_COMPLETED",
          title: "환불 완료",
          body: "환불이 완료되었습니다.",
          targetType: "PAYMENT",
          targetId: "pay_1",
          read: false,
          readAt: null,
          createdAt: "2026-06-10T18:01:00+09:00",
        },
      ],
    });
    getUnreadNotificationCountApiMock.mockResolvedValueOnce({ unreadCount: 2 });
    markAllNotificationsReadApiMock.mockResolvedValueOnce({
      updatedCount: 2,
      readAt: "2026-06-10T18:05:00+09:00",
    });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("미읽음 2개")).toBeTruthy();
    });

    fireEvent.click(screen.getByRole("button", { name: "전체 읽음 처리" }));

    await waitFor(() => {
      expect(markAllNotificationsReadApiMock).toHaveBeenCalledTimes(1);
    });
    expect(screen.getAllByText("읽음")).toHaveLength(2);
    expect(screen.getByText("미읽음 0개")).toBeTruthy();
  });

  it("shows empty message when notification list is empty", async () => {
    getMyNotificationsApiMock.mockResolvedValueOnce({ notifications: [] });
    getUnreadNotificationCountApiMock.mockResolvedValueOnce({ unreadCount: 0 });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("현재 알림이 없습니다.")).toBeTruthy();
    });
  });

  it("updates notification preferences", async () => {
    getMyNotificationsApiMock.mockResolvedValueOnce({ notifications: [] });
    updateNotificationPreferencesApiMock.mockImplementation(async (body) => body);

    renderPage();

    await screen.findByText("알림 수신 설정");
    fireEvent.click(screen.getByLabelText("SMS 수신"));
    fireEvent.change(screen.getByPlaceholderText("01012345678"), {
      target: { value: "01012345678" },
    });
    fireEvent.click(screen.getByRole("button", { name: "알림 설정 저장" }));

    await waitFor(() => {
      expect(updateNotificationPreferencesApiMock).toHaveBeenCalledWith(
        expect.objectContaining({
          smsEnabled: true,
          phoneNumber: "01012345678",
        })
      );
    });
    expect(screen.getByText("알림 수신 설정을 저장했습니다.")).toBeTruthy();
  });
});
