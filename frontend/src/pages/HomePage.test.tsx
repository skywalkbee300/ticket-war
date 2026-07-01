import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { HomePage } from "./HomePage";

const secureProbeApiMock = vi.fn();
const getGamesApiMock = vi.fn();
const getUnreadNotificationCountApiMock = vi.fn();

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({
    isAuthenticated: true,
    logout: vi.fn(),
    role: "USER",
  }),
}));

vi.mock("@/features/auth/api/secure-probe-api", () => ({
  secureProbeApi: () => secureProbeApiMock(),
}));

vi.mock("@/features/seat/api/seat-api", () => ({
  getGamesApi: () => getGamesApiMock(),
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
  beforeEach(() => {
    secureProbeApiMock.mockReset();
    getGamesApiMock.mockReset();
    getUnreadNotificationCountApiMock.mockReset();
    secureProbeApiMock.mockResolvedValue({ message: "ok" });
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

    expect(await screen.findByText("두산 vs LG")).toBeTruthy();
    expect(screen.getByText("키움 vs SSG")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("경기 검색"), {
      target: { value: "두산" },
    });

    expect(screen.getByText("두산 vs LG")).toBeTruthy();
    expect(screen.queryByText("키움 vs SSG")).toBeNull();

    fireEvent.click(screen.getByRole("button", { name: "필터 초기화" }));
    await waitFor(() => {
      expect(screen.getByText("키움 vs SSG")).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText("상태"), {
      target: { value: "CANCELED" },
    });

    expect(screen.queryByText("두산 vs LG")).toBeNull();
    expect(screen.getByText("키움 vs SSG")).toBeTruthy();
  });
});
