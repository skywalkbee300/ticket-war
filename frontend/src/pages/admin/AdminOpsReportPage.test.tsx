import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminOpsReportPage } from "./AdminOpsReportPage";

const getAdminOpsReportApiMock = vi.fn();

vi.mock("@/features/admin-report/api/admin-report-api", () => ({
  getAdminOpsReportApi: (...args: unknown[]) => getAdminOpsReportApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/reports/ops"]}>
      <Routes>
        <Route path="/admin/reports/ops" element={<AdminOpsReportPage />} />
      </Routes>
    </MemoryRouter>
  );
}

function mockReport(gameOverrides: Partial<{ homeTeam: string; awayTeam: string }> = {}) {
  return {
    from: null,
    to: null,
    gameStatus: null,
    totals: {
      gameCount: 1,
      soldTicketCount: 12,
      cancelledTicketCount: 2,
      grossRevenue: 1200000,
      refundAmount: 150000,
      netRevenue: 1050000,
    },
    games: [
      {
        gameId: 1,
        homeTeam: gameOverrides.homeTeam ?? "두산 베어스",
        awayTeam: gameOverrides.awayTeam ?? "LG 트윈스",
        stadiumName: "잠실 야구장",
        startsAt: "2026-06-20T18:30:00+09:00",
        status: "SCHEDULED",
        totalSeatCount: 100,
        soldTicketCount: 12,
        cancelledTicketCount: 2,
        grossRevenue: 1200000,
        refundAmount: 150000,
        netRevenue: 1050000,
        channelReports: [
          {
            channel: "ONLINE",
            soldTicketCount: 10,
            cancelledTicketCount: 1,
            grossRevenue: 1000000,
            refundAmount: 50000,
            netRevenue: 950000,
          },
          {
            channel: "BOX_OFFICE",
            soldTicketCount: 2,
            cancelledTicketCount: 1,
            grossRevenue: 200000,
            refundAmount: 100000,
            netRevenue: 100000,
          },
        ],
        seatGradeReports: [
          {
            grade: "R",
            totalSeatCount: 40,
            soldSeatCount: 10,
            salesRate: 25,
            grossRevenue: 1000000,
            refundAmount: 50000,
            netRevenue: 950000,
          },
        ],
      },
    ],
  };
}

function deferred<T>() {
  let resolve!: (value: T) => void;
  const promise = new Promise<T>((promiseResolve) => {
    resolve = promiseResolve;
  });
  return { promise, resolve };
}

describe("AdminOpsReportPage", () => {
  beforeEach(() => {
    getAdminOpsReportApiMock.mockReset();
  });

  it("renders ops report summary and game details", async () => {
    getAdminOpsReportApiMock.mockResolvedValueOnce(mockReport());

    renderPage();

    expect(await screen.findByText("운영 통계/정산 리포트")).toBeTruthy();
    expect(getAdminOpsReportApiMock).toHaveBeenCalledWith({
      from: expect.any(String),
      to: expect.any(String),
    });
    expect(screen.getAllByText("1,050,000원").length).toBeGreaterThan(0);
    expect(screen.getByText("#1 두산 베어스 vs LG 트윈스")).toBeTruthy();
    expect(screen.getByText("온라인")).toBeTruthy();
    expect(screen.getByText("현장")).toBeTruthy();
    expect(screen.getByText("25.00%")).toBeTruthy();
  });

  it("submits filters", async () => {
    getAdminOpsReportApiMock.mockResolvedValue(mockReport());

    renderPage();

    expect(await screen.findByText("#1 두산 베어스 vs LG 트윈스")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("경기 상태"), {
      target: { value: "SCHEDULED" },
    });
    fireEvent.change(screen.getByLabelText("시작일시"), {
      target: { value: "2026-06-01T00:00" },
    });
    fireEvent.click(screen.getByRole("button", { name: "리포트 조회" }));

    await waitFor(() => {
      expect(getAdminOpsReportApiMock).toHaveBeenLastCalledWith({
        from: expect.any(String),
        to: expect.any(String),
        status: "SCHEDULED",
      });
    });
  });

  it("ignores stale report responses", async () => {
    const firstRequest = deferred<ReturnType<typeof mockReport>>();
    const secondRequest = deferred<ReturnType<typeof mockReport>>();
    getAdminOpsReportApiMock
      .mockReturnValueOnce(firstRequest.promise)
      .mockReturnValueOnce(secondRequest.promise);

    renderPage();

    fireEvent.change(screen.getByLabelText("경기 상태"), {
      target: { value: "SCHEDULED" },
    });
    fireEvent.submit(screen.getByLabelText("경기 상태").closest("form")!);

    await act(async () => {
      secondRequest.resolve(mockReport({ homeTeam: "최신 홈" }));
      await secondRequest.promise;
    });

    expect(await screen.findByText("#1 최신 홈 vs LG 트윈스")).toBeTruthy();

    await act(async () => {
      firstRequest.resolve(mockReport({ homeTeam: "이전 홈" }));
      await firstRequest.promise;
    });

    await waitFor(() => {
      expect(screen.queryByText("#1 이전 홈 vs LG 트윈스")).toBeNull();
      expect(screen.getByText("#1 최신 홈 vs LG 트윈스")).toBeTruthy();
    });
  });
});
