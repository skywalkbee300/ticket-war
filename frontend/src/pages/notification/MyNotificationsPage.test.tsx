import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { MyNotificationsPage } from "./MyNotificationsPage";

const getMyNotificationsApiMock = vi.fn();
const markNotificationReadApiMock = vi.fn();

vi.mock("@/features/notification/api/notification-api", () => ({
  getMyNotificationsApi: (...args: unknown[]) => getMyNotificationsApiMock(...args),
  markNotificationReadApi: (...args: unknown[]) => markNotificationReadApiMock(...args),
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
    markNotificationReadApiMock.mockReset();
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

    renderPage();

    await waitFor(() => {
      expect(getMyNotificationsApiMock).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByText("결제가 완료되었습니다")).toBeTruthy();
    expect(screen.getByText("결제 완료")).toBeTruthy();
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
  });

  it("shows empty message when notification list is empty", async () => {
    getMyNotificationsApiMock.mockResolvedValueOnce({ notifications: [] });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("현재 알림이 없습니다.")).toBeTruthy();
    });
  });
});
