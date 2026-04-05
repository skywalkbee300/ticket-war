import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { TicketDetailPage } from "./TicketDetailPage";

const getMyTicketApiMock = vi.fn();

vi.mock("@/features/ticket/api/ticket-api", () => ({
  getMyTicketApi: (...args: unknown[]) => getMyTicketApiMock(...args),
}));

function renderPage(path = "/tickets/tk_1") {
  render(
    <MemoryRouter
      initialEntries={[path]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <Routes>
        <Route path="/tickets/:ticketNumber" element={<TicketDetailPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("TicketDetailPage", () => {
  beforeEach(() => {
    getMyTicketApiMock.mockReset();
  });

  it("renders ticket detail and qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce({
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
      qrToken: "signed-qr-token",
    });

    const writeTextMock = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(window.navigator, "clipboard", {
      configurable: true,
      value: {
        writeText: writeTextMock,
      },
    });

    renderPage();

    await waitFor(() => {
      expect(getMyTicketApiMock).toHaveBeenCalledWith("tk_1");
    });
    expect(screen.getByText("티켓 번호:")).toBeTruthy();
    expect(screen.getByDisplayValue("signed-qr-token")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "QR 토큰 복사" }));
    await waitFor(() => {
      expect(writeTextMock).toHaveBeenCalledWith("signed-qr-token");
    });
  });

  it("shows qr unavailable message when ticket has no qr token", async () => {
    getMyTicketApiMock.mockResolvedValueOnce({
      ticketNumber: "tk_2",
      paymentRequestId: "pay_2",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-05-10T18:30:00+09:00",
      seatId: 102,
      section: "R",
      rowLabel: "A",
      seatNumber: 13,
      status: "CHECKED_IN",
      issuedAt: "2026-05-10T18:20:00+09:00",
      checkedInAt: "2026-05-10T18:28:00+09:00",
      qrToken: null,
    });

    renderPage("/tickets/tk_2");

    await waitFor(() => {
      expect(screen.getByText("현재 상태에서는 QR 토큰이 없습니다. (취소/검표 완료 티켓일 수 있습니다.)")).toBeTruthy();
    });
  });
});
