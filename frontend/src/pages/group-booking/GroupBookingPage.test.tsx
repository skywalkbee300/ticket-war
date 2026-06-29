import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { GroupBookingPage } from "./GroupBookingPage";

const createGroupBookingRequestApiMock = vi.fn();
const getMyGroupBookingRequestsApiMock = vi.fn();
const getGamesApiMock = vi.fn();

vi.mock("@/features/sales-channel/api/sales-channel-api", () => ({
  createGroupBookingRequestApi: (...args: unknown[]) =>
    createGroupBookingRequestApiMock(...args),
  getMyGroupBookingRequestsApi: (...args: unknown[]) =>
    getMyGroupBookingRequestsApiMock(...args),
}));

vi.mock("@/features/seat/api/seat-api", () => ({
  getGamesApi: (...args: unknown[]) => getGamesApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/group-bookings"]}>
      <Routes>
        <Route path="/group-bookings" element={<GroupBookingPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("GroupBookingPage", () => {
  beforeEach(() => {
    createGroupBookingRequestApiMock.mockReset();
    getMyGroupBookingRequestsApiMock.mockReset();
    getGamesApiMock.mockReset();
  });

  it("submits group booking request and reloads list", async () => {
    getGamesApiMock.mockResolvedValue({
      games: [
        {
          gameId: 1,
          homeTeam: "두산 베어스",
          awayTeam: "LG 트윈스",
          startsAt: "2026-05-01T18:30:00+09:00",
          stadiumName: "잠실 야구장",
          status: "SCHEDULED",
          statusReason: null,
        },
      ],
    });
    getMyGroupBookingRequestsApiMock
      .mockResolvedValueOnce({ requests: [] })
      .mockResolvedValueOnce({
        requests: [
          {
            requestId: 10,
            userId: 20,
            gameId: 1,
            homeTeam: "두산 베어스",
            awayTeam: "LG 트윈스",
            startsAt: "2026-05-01T18:30:00+09:00",
            stadiumName: "잠실 야구장",
            requestedSeatCount: 12,
            preferredSection: "1루",
            preferredGrade: "R",
            budgetPerSeat: 50000,
            contactName: "홍길동",
            contactPhone: "010-0000-0000",
            memo: "회사 단체 관람",
            status: "REQUESTED",
            assignedReservationIds: [],
            assignedAt: null,
            assignedByAdminId: null,
            expiresAt: null,
            rejectedAt: null,
            rejectionReason: null,
            canceledAt: null,
            cancelReason: null,
            createdAt: "2026-06-01T00:00:00",
          },
        ],
      });
    createGroupBookingRequestApiMock.mockResolvedValueOnce({ requestId: 10 });

    renderPage();

    expect(await screen.findByRole("heading", { name: "단체 관람 신청" })).toBeTruthy();
    fireEvent.change(screen.getByLabelText("신청 좌석 수"), { target: { value: "12" } });
    fireEvent.change(screen.getByLabelText("희망 구역"), { target: { value: "1루" } });
    fireEvent.change(screen.getByLabelText("담당자 이름"), { target: { value: "홍길동" } });
    fireEvent.change(screen.getByLabelText("담당자 연락처"), {
      target: { value: "010-0000-0000" },
    });
    fireEvent.click(screen.getByRole("button", { name: "단체 관람 신청" }));

    await waitFor(() => {
      expect(createGroupBookingRequestApiMock).toHaveBeenCalledWith({
        gameId: 1,
        requestedSeatCount: 12,
        preferredSection: "1루",
        preferredGrade: null,
        budgetPerSeat: null,
        contactName: "홍길동",
        contactPhone: "010-0000-0000",
        memo: null,
      });
    });
    expect(await screen.findByText(/단체 관람 신청이 접수되었습니다/)).toBeTruthy();
    expect(await screen.findByText(/#10/)).toBeTruthy();
  });
});
