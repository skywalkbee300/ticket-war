import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation, useNavigate } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { SportsPage } from "./SportsPage";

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

function LocationProbe() {
  const location = useLocation();
  const navigate = useNavigate();
  return <><span data-testid="location">{location.search}</span><button onClick={() => navigate(-1)}>뒤로</button></>;
}

function renderPage(url = "/sports") {
  render(
    <MemoryRouter initialEntries={[url]}>
      <LocationProbe />
      <Routes>
        <Route path="/sports" element={<SportsPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("SportsPage", () => {
  afterEach(() => vi.restoreAllMocks());
  beforeEach(() => {
    vi.spyOn(Date, "now").mockReturnValue(Date.parse("2026-07-08T00:00:00+09:00"));
    getGamesApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockReset();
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

  it("filters games by search and status", async () => {
    renderPage();

    await screen.findByRole("button", { name: "두산" });
    expect(screen.queryByRole("heading", { name: "두산 vs LG" })).toBeNull();
    expect(screen.queryByRole("heading", { name: "키움 vs SSG" })).toBeNull();
    expect(screen.queryByRole("option", { name: "전체 팀" })).toBeNull();
    expect(screen.queryByText("MATCH SCHEDULE")).toBeNull();
    expect(document.querySelector(".eyebrow")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "두산" }));
    expect(screen.getByRole("heading", { name: "두산 vs LG" })).toBeTruthy();
    expect(screen.getByText("로그인 후 알림 확인")).toBeTruthy();
    expect(getUnreadNotificationCountApiMock).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText("경기 검색"), {
      target: { value: "SSG" },
    });

    expect(screen.queryByRole("heading", { name: "두산 vs LG" })).toBeNull();
    expect(screen.queryByRole("heading", { name: "키움 vs SSG" })).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "필터 초기화" }));
    expect(screen.getByRole("button", { name: "두산" }).getAttribute("aria-pressed")).toBe("false");
    expect(screen.queryByRole("heading", { name: "두산 vs LG" })).toBeNull();
    expect(screen.getByText(/먼저 홈팀을 선택해 주세요/)).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "키움" }));

    fireEvent.change(screen.getByLabelText("상태"), {
      target: { value: "CANCELED" },
    });

    expect(screen.queryByRole("heading", { name: "두산 vs LG" })).toBeNull();
    expect(screen.getByRole("heading", { name: "키움 vs SSG" })).toBeTruthy();
  });

  it("selects a teams home games rather than away games", async () => {
    getGamesApiMock.mockResolvedValue({ games: [
      { gameId: 1, homeTeam: "두산", awayTeam: "LG", startsAt: "2026-07-10T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" },
      { gameId: 2, homeTeam: "LG", awayTeam: "두산", startsAt: "2026-07-11T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" },
      { gameId: 3, homeTeam: "두산", awayTeam: "SSG", startsAt: "2026-08-01T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" },
    ] });
    renderPage();
    await screen.findByRole("button", { name: "두산" });
    fireEvent.click(screen.getByRole("button", { name: "두산" }));
    expect(screen.getByRole("heading", { name: "두산 vs LG" })).toBeTruthy();
    expect(screen.queryByRole("heading", { name: "LG vs 두산" })).toBeNull();
    expect(screen.queryByRole("heading", { name: "두산 vs SSG" })).toBeNull();
  });

  it("exposes advanced filter expansion without hiding game search", async () => {
    renderPage();
    await screen.findByRole("button", { name: "두산" });
    const toggle = screen.getByRole("button", { name: "상세 조건 펼치기" });
    expect(toggle.getAttribute("aria-expanded")).toBe("false");
    expect(screen.getByLabelText("경기 검색")).toBeTruthy();
    fireEvent.click(toggle);
    expect(screen.getByRole("button", { name: "상세 조건 접기" }).getAttribute("aria-expanded")).toBe("true");
  });

  it("restores the selected home team from the URL", async () => {
    renderPage(`/sports?homeTeam=${encodeURIComponent("두산")}`);
    expect(await screen.findByRole("heading", { name: "두산 vs LG" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "두산" }).getAttribute("aria-pressed")).toBe("true");
    expect(screen.queryByRole("heading", { name: "키움 vs SSG" })).toBeNull();
  });

  it("updates URL selection, supports back navigation and preserves unrelated params", async () => {
    renderPage("/sports?source=home");
    await screen.findByRole("button", { name: "두산" });
    fireEvent.click(screen.getByRole("button", { name: "두산" }));
    expect(new URLSearchParams(screen.getByTestId("location").textContent ?? "").get("homeTeam")).toBe("두산");
    fireEvent.click(screen.getByRole("button", { name: "키움" }));
    fireEvent.click(screen.getByRole("button", { name: "뒤로" }));
    expect(screen.getByRole("heading", { name: "두산 vs LG" })).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "필터 초기화" }));
    expect(screen.getByTestId("location").textContent).toBe("?source=home");
  });

  it("does not display schedules for an unknown URL team", async () => {
    renderPage("/sports?homeTeam=unknown");
    await screen.findByRole("button", { name: "두산" });
    expect(screen.getByRole("button", { name: "두산" }).getAttribute("aria-pressed")).toBe("false");
    expect(screen.queryByRole("heading", { name: "두산 vs LG" })).toBeNull();
  });

  it("clears detail filters when the home team changes", async () => {
    renderPage("/sports?homeTeam=두산");
    await screen.findByRole("heading", { name: "두산 vs LG" });
    fireEvent.change(screen.getByLabelText("경기 검색"), { target: { value: "두산" } });
    fireEvent.change(screen.getByLabelText("구장"), { target: { value: "잠실" } });
    fireEvent.change(screen.getByLabelText("상태"), { target: { value: "OPEN" } });
    fireEvent.change(screen.getByLabelText("날짜"), { target: { value: "2026-07-10" } });
    fireEvent.click(screen.getByRole("button", { name: "키움" }));
    expect(screen.getByRole("heading", { name: "키움 vs SSG" })).toBeTruthy();
    expect((screen.getByLabelText("경기 검색") as HTMLInputElement).value).toBe("");
    expect((screen.getByLabelText("날짜") as HTMLInputElement).value).toBe("");
  });

  it("distinguishes general booking, presale and unopened games", async () => {
    const games = [
      { gameId: 1, homeTeam: "두산", awayTeam: "LG", startsAt: "2026-07-10T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" },
      { gameId: 2, homeTeam: "두산", awayTeam: "SSG", startsAt: "2026-07-20T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" },
      { gameId: 3, homeTeam: "두산", awayTeam: "키움", startsAt: "2026-07-11T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED", presaleOpenAt: "2026-07-07T23:00:00+09:00", generalOpenAt: "2026-07-08T01:00:00+09:00" },
    ];
    getGamesApiMock.mockResolvedValue({ games });
    renderPage("/sports?homeTeam=두산");
    await screen.findByRole("heading", { name: "두산 vs LG" });
    for (const [value, visible, hidden] of [["OPEN", "두산 vs LG", "두산 vs SSG"], ["UPCOMING", "두산 vs SSG", "두산 vs LG"], ["PRESALE", "두산 vs 키움", "두산 vs LG"]]) {
      fireEvent.change(screen.getByLabelText("상태"), { target: { value } });
      expect(screen.getByRole("heading", { name: visible })).toBeTruthy();
      expect(screen.queryByRole("heading", { name: hidden })).toBeNull();
    }
  });

  it("renders the date tile in Korea time, including a midnight boundary", async () => {
    getGamesApiMock.mockResolvedValue({ games: [{ gameId: 1, homeTeam: "두산", awayTeam: "LG", startsAt: "2026-07-10T00:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" }] });
    renderPage("/sports?homeTeam=두산");
    await screen.findByRole("heading", { name: "두산 vs LG" });
    expect(document.querySelector(".match-day")?.textContent).toBe("10");
    expect(document.querySelector(".match-date")?.textContent).toContain("금");
  });

  it("shows loading rather than empty results while a request is pending", () => {
    getGamesApiMock.mockReturnValue(new Promise(() => {}));
    renderPage();
    expect(screen.getByRole("status").textContent).toContain("불러오는 중");
    expect(screen.queryByText(/먼저 홈팀을 선택해 주세요/)).toBeNull();
  });

  it("can clear only detail filters while preserving the selected home team", async () => {
    renderPage("/sports?homeTeam=두산");
    await screen.findByRole("heading", { name: "두산 vs LG" });
    fireEvent.change(screen.getByLabelText("경기 검색"), { target: { value: "없는 경기" } });
    fireEvent.click(screen.getByRole("button", { name: "상세 조건만 초기화" }));
    expect(screen.getByRole("heading", { name: "두산 vs LG" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "두산" }).getAttribute("aria-pressed")).toBe("true");
    expect(new URLSearchParams(screen.getByTestId("location").textContent ?? "").get("homeTeam")).toBe("두산");
  });

  it("retries a failed game request without losing the URL team", async () => {
    const response = await getGamesApiMock();
    getGamesApiMock.mockReset().mockRejectedValueOnce(new Error("offline")).mockResolvedValueOnce(response);
    renderPage("/sports?homeTeam=두산");
    expect(await screen.findByRole("alert")).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "다시 불러오기" }));
    expect(await screen.findByRole("heading", { name: "두산 vs LG" })).toBeTruthy();
    expect(getGamesApiMock).toHaveBeenCalledTimes(2);
  });

  it("distinguishes no upcoming team schedule from hidden filter results", async () => {
    getGamesApiMock.mockResolvedValue({ games: [{ gameId: 1, homeTeam: "두산", awayTeam: "LG", startsAt: "2026-06-01T18:30:00+09:00", stadiumName: "잠실", status: "SCHEDULED" }] });
    renderPage("/sports?homeTeam=두산");
    expect(await screen.findByText("두산의 2주 이내 예매 가능한 홈 경기 일정이 없습니다.")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "상세 조건만 초기화" })).toBeNull();
    expect(screen.queryByText(/조건으로 숨겨졌습니다/)).toBeNull();
  });
});
