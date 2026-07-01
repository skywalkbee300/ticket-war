import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MyPage } from "./MyPage";

const getMyMembershipsApiMock = vi.fn();
const getUnreadNotificationCountApiMock = vi.fn();
const getAccessTokenMock = vi.fn();

vi.mock("@/features/membership/api/membership-api", () => ({
  getMyMembershipsApi: (...args: unknown[]) => getMyMembershipsApiMock(...args),
}));

vi.mock("@/features/notification/api/notification-api", () => ({
  getUnreadNotificationCountApi: (...args: unknown[]) => getUnreadNotificationCountApiMock(...args),
}));

vi.mock("@/shared/auth/session", () => ({
  getAccessToken: () => getAccessTokenMock(),
}));

function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: "HS256", typ: "JWT" }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/my"]}>
      <Routes>
        <Route path="/my" element={<MyPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MyPage", () => {
  beforeEach(() => {
    window.localStorage.clear();
    getMyMembershipsApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockReset();
    getAccessTokenMock.mockReturnValue(
      makeToken({ sub: "42", email: "fan@example.com", role: "USER" })
    );
    getMyMembershipsApiMock.mockResolvedValue({
      memberships: [
        {
          id: 1,
          planCode: "PRESALE",
          planName: "선예매 멤버십",
          startsAt: "2026-07-01T00:00:00+09:00",
          endsAt: "2027-07-01T00:00:00+09:00",
          status: "ACTIVE",
          benefits: ["PRESALE"],
        },
      ],
    });
    getUnreadNotificationCountApiMock.mockResolvedValue({ unreadCount: 3 });
  });

  it("renders session profile and membership summary", async () => {
    renderPage();

    expect(await screen.findByText("fan@example.com")).toBeTruthy();
    expect(screen.getByText("일반 사용자")).toBeTruthy();
    expect(screen.getAllByText(/선예매 멤버십/).length).toBeGreaterThan(0);
    expect(screen.getByRole("button", { name: "내 알림 (3)" })).toBeTruthy();
  });

  it("saves local profile preferences", async () => {
    renderPage();
    await screen.findByText("fan@example.com");

    fireEvent.change(screen.getByLabelText("표시 이름"), {
      target: { value: "잠실 1루 팬" },
    });
    fireEvent.change(screen.getByLabelText("연락처"), {
      target: { value: "010-1234-5678" },
    });
    fireEvent.click(screen.getByRole("button", { name: "설정 저장" }));

    await waitFor(() => {
      expect(screen.getByText("마이페이지 설정을 저장했습니다.")).toBeTruthy();
    });
    expect(screen.getByText("잠실 1루 팬")).toBeTruthy();
  });
});
