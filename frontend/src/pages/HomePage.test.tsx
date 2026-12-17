import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { HomePage } from "./HomePage";

const getGamesApiMock = vi.fn();
const getUnreadNotificationCountApiMock = vi.fn();

vi.mock("@/features/seat/api/seat-api", () => ({
  getGamesApi: () => getGamesApiMock(),
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({
    isAuthenticated: false,
  }),
}));

vi.mock("@/features/notification/api/notification-api", () => ({
  getUnreadNotificationCountApi: () => getUnreadNotificationCountApiMock(),
}));

vi.mock("@/features/booking-ops/ui/NoticeBanner", () => ({
  NoticeBanner: () => null,
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/"]}>
      <Routes>
        <Route path="/" element={<HomePage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("HomePage", () => {
  afterEach(() => vi.restoreAllMocks());
  beforeEach(() => {
    vi.spyOn(Date, "now").mockReturnValue(Date.parse("2026-07-08T00:00:00+09:00"));
    getUnreadNotificationCountApiMock.mockReset();
    getGamesApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockResolvedValue({ unreadCount: 2 });
    getGamesApiMock.mockResolvedValue({
      games: [
        {
          gameId: 1,
          homeTeam: "두산",
          awayTeam: "LG",
          startsAt: "2026-07-10T18:30:00+09:00",
          stadiumName: "잠실",
          status: "SCHEDULED",
          statusReason: null,
        },
        {
          gameId: 2,
          homeTeam: "키움",
          awayTeam: "SSG",
          startsAt: "2026-07-11T18:30:00+09:00",
          stadiumName: "고척",
          status: "CANCELED",
          statusReason: "우천",
        },
      ],
    });
  });

  it("renders public landing and game list without debug or admin cards", async () => {
    renderPage();

    expect(screen.getByText("스포츠 티켓 예매를 한 곳에서.")).toBeTruthy();
    expect(screen.getByRole("button", { name: "스포츠 예매 시작" })).toBeTruthy();
    expect(screen.getByRole("navigation", { name: "서비스 바로가기" })).toBeTruthy();
    expect(await screen.findByText("두산 vs LG")).toBeTruthy();
    expect(screen.getByText("로그인 후 내 알림을 확인")).toBeTruthy();
    expect(getUnreadNotificationCountApiMock).not.toHaveBeenCalled();
    expect(screen.queryByText("서비스 연결 상태")).toBeNull();
    expect(screen.queryByText("관리자 도구")).toBeNull();
    expect(screen.queryByText("GAME DAY / TICKET WAR")).toBeNull();
    expect(screen.queryByText(/authenticated/)).toBeNull();
  });

  it("separates loading and failure and allows retry", async () => {
    const response = await getGamesApiMock();
    getGamesApiMock.mockReset().mockRejectedValueOnce(new Error("offline")).mockResolvedValueOnce(response);
    renderPage();
    expect(screen.getByRole("status").textContent).toContain("불러오는 중");
    await screen.findByRole("alert");
    fireEvent.click(screen.getByRole("button", { name: "다시 불러오기" }));
    expect(await screen.findByText("두산 vs LG")).toBeTruthy();
  });

  it("labels presale entry separately from general booking", async () => {
    const response = await getGamesApiMock();
    response.games[0].presaleOpenAt = "2026-07-07T23:00:00+09:00";
    response.games[0].generalOpenAt = "2026-07-08T01:00:00+09:00";
    getGamesApiMock.mockResolvedValue(response);
    renderPage();
    expect(await screen.findByRole("button", { name: "선예매 좌석 선택" })).toBeTruthy();
  });
});
