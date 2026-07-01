import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { SeasonPassPortalPage } from "./SeasonPassPortalPage";

const getSeasonPassPortalApiMock = vi.fn();

vi.mock("@/features/membership/api/membership-api", () => ({
  getSeasonPassPortalApi: (...args: unknown[]) => getSeasonPassPortalApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/memberships/season-pass"]}>
      <Routes>
        <Route path="/memberships/season-pass" element={<SeasonPassPortalPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("SeasonPassPortalPage", () => {
  beforeEach(() => {
    getSeasonPassPortalApiMock.mockReset();
  });

  it("renders season pass ticket summary", async () => {
    getSeasonPassPortalApiMock.mockResolvedValueOnce({
      totalTicketCount: 1,
      usedTicketCount: 0,
      unusedTicketCount: 1,
      tickets: [
        {
          ticketNumber: "tk_1",
          gameId: 1,
          homeTeam: "두산",
          awayTeam: "LG",
          stadiumName: "잠실",
          startsAt: "2026-07-10T18:30:00+09:00",
          gameStatus: "SCHEDULED",
          seatId: 101,
          section: "1루",
          rowLabel: "A",
          seatNumber: 1,
          ticketStatus: "ISSUED",
          used: false,
          transferable: true,
          policyGuide: "모바일 QR 시즌권 티켓은 경기 전까지 선물할 수 있습니다.",
        },
      ],
    });

    renderPage();

    expect(await screen.findByText("시즌권 포털")).toBeTruthy();
    expect(screen.getByText("두산 vs LG")).toBeTruthy();
    expect(screen.getByText("양도 가능")).toBeTruthy();
  });
});
