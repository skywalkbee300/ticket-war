import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { TicketCheckInPage } from "./TicketCheckInPage";
import { ApiError } from "@/shared/api/errors";

const adminVerifyTicketApiMock = vi.fn();

vi.mock("@/features/ticket/api/ticket-api", () => ({
  adminVerifyTicketApi: (...args: unknown[]) => adminVerifyTicketApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter
      initialEntries={["/admin/tickets/check-in"]}
      future={{ v7_startTransition: true, v7_relativeSplatPath: true }}
    >
      <Routes>
        <Route path="/admin/tickets/check-in" element={<TicketCheckInPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("TicketCheckInPage", () => {
  beforeEach(() => {
    adminVerifyTicketApiMock.mockReset();
  });

  it("submits qr token and renders verify result", async () => {
    adminVerifyTicketApiMock.mockResolvedValueOnce({
      ticketNumber: "tk_1",
      verified: true,
      status: "CHECKED_IN",
      gameId: 1,
      seatId: 101,
      gate: "GATE-A",
      checkedInAt: "2026-05-10T18:28:00+09:00",
    });

    renderPage();

    fireEvent.change(screen.getByLabelText("QR 토큰"), {
      target: { value: "ticket-qr-token" },
    });
    fireEvent.change(screen.getByLabelText("게이트 (선택)"), {
      target: { value: "GATE-A" },
    });
    fireEvent.click(screen.getByRole("button", { name: "검표 처리" }));

    await waitFor(() => {
      expect(adminVerifyTicketApiMock).toHaveBeenCalledWith({
        qrToken: "ticket-qr-token",
        gate: "GATE-A",
      });
    });
    expect(
      screen.getByText((_, element) => element?.textContent?.trim() === "티켓 번호: tk_1")
    ).toBeTruthy();
  });

  it("maps invalid qr error code to user-friendly message", async () => {
    adminVerifyTicketApiMock.mockRejectedValueOnce(
      new ApiError(400, "유효하지 않은 QR 토큰입니다.", {
        code: "TICKET_QR_INVALID",
      })
    );

    renderPage();

    fireEvent.change(screen.getByLabelText("QR 토큰"), {
      target: { value: "invalid-token" },
    });
    fireEvent.click(screen.getByRole("button", { name: "검표 처리" }));

    await waitFor(() => {
      expect(screen.getByText("유효하지 않은 QR 토큰입니다.")).toBeTruthy();
    });
  });
});
