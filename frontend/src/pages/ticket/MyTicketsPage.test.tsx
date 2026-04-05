import { render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { MyTicketsPage } from "./MyTicketsPage";

const getMyTicketsApiMock = vi.fn();

vi.mock("@/features/ticket/api/ticket-api", () => ({
  getMyTicketsApi: (...args: unknown[]) => getMyTicketsApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter
      initialEntries={["/tickets"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <Routes>
        <Route path="/tickets" element={<MyTicketsPage />} />
        <Route path="/tickets/:ticketNumber" element={<div>티켓 상세 화면</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("MyTicketsPage", () => {
  beforeEach(() => {
    getMyTicketsApiMock.mockReset();
  });

  it("renders my ticket list from api response", async () => {
    getMyTicketsApiMock.mockResolvedValueOnce({
      tickets: [
        {
          ticketNumber: "tk_1",
          paymentRequestId: "pay_1",
          gameId: 1,
          stadiumName: "잠실",
          homeTeam: "두산",
          awayTeam: "LG",
          startsAt: "2026-05-10T18:30:00+09:00",
          seatId: 101,
          section: "R",
          rowLabel: "A",
          seatNumber: 12,
          status: "ISSUED",
          issuedAt: "2026-05-10T18:20:00+09:00",
          checkedInAt: null,
          qrToken: "token",
        },
      ],
    });

    renderPage();

    await waitFor(() => {
      expect(getMyTicketsApiMock).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByText("두산 vs LG")).toBeTruthy();
    expect(screen.getByText("티켓 번호: tk_1")).toBeTruthy();
    expect(screen.getByRole("link", { name: "상세 보기" })).toBeTruthy();
  });

  it("shows empty message when no tickets exist", async () => {
    getMyTicketsApiMock.mockResolvedValueOnce({ tickets: [] });

    renderPage();

    await waitFor(() => {
      expect(screen.getByText("현재 발권된 티켓이 없습니다.")).toBeTruthy();
    });
  });
});
