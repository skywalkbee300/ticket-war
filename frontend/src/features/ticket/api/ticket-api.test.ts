import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  acceptTicketGiftApi,
  adminVerifyTicketApi,
  declineTicketGiftApi,
  getAdminTicketCheckInStatsApi,
  getMyTicketApi,
  getMyTicketsApi,
  giftTicketApi,
  revokeTicketGiftApi,
} from "./ticket-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("ticket api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls my tickets endpoint", async () => {
    requestMock.mockResolvedValueOnce({ tickets: [] });

    await getMyTicketsApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/tickets", {
      auth: true,
    });
  });

  it("calls my ticket detail endpoint with encoded ticket number", async () => {
    requestMock.mockResolvedValueOnce({
      ticketNumber: "tk_a",
      paymentRequestId: "pay_a",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-01-01T18:30:00+09:00",
      seatId: 1,
      section: "R",
      rowLabel: "A",
      seatNumber: 12,
      status: "ISSUED",
      issuedAt: "2026-01-01T17:50:00+09:00",
      checkedInAt: null,
      gifted: false,
      giftedFromUserId: null,
      giftedToUserId: null,
      giftedAt: null,
      giftMessage: null,
      qrToken: null,
    });

    await getMyTicketApi("tk_/a");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/tickets/tk_%2Fa", {
      auth: true,
    });
  });

  it("calls admin verify endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      ticketNumber: "tk_a",
      verified: true,
      status: "CHECKED_IN",
      gameId: 1,
      seatId: 1,
      gate: "GATE-A",
      checkedInAt: "2026-01-01T18:20:00+09:00",
    });

    await adminVerifyTicketApi({
      qrToken: "qr-token",
      gate: "GATE-A",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/tickets/verify", {
      method: "POST",
      body: {
        qrToken: "qr-token",
        gate: "GATE-A",
      },
      auth: true,
    });
  });

  it("calls admin check-in stats endpoint with filters", async () => {
    requestMock.mockResolvedValueOnce({
      totalCount: 0,
      gateStats: [],
      adminStats: [],
      recentFailures: [],
    });

    await getAdminTicketCheckInStatsApi({
      from: "2026-07-01T00:00:00.000Z",
      to: "2026-07-02T00:00:00.000Z",
    });

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/tickets/check-in/stats?from=2026-07-01T00%3A00%3A00.000Z&to=2026-07-02T00%3A00%3A00.000Z",
      {
        auth: true,
      }
    );
  });

  it("calls ticket gift endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      ticketNumber: "tk_a",
      paymentRequestId: "pay_a",
      gameId: 1,
      stadiumName: "잠실",
      homeTeam: "두산",
      awayTeam: "LG",
      startsAt: "2026-01-01T18:30:00+09:00",
      seatId: 1,
      section: "R",
      rowLabel: "A",
      seatNumber: 12,
      status: "ISSUED",
      issuedAt: "2026-01-01T17:50:00+09:00",
      checkedInAt: null,
      gifted: true,
      giftedFromUserId: 1,
      giftedToUserId: 2,
      giftedAt: "2026-01-01T17:55:00+09:00",
      giftMessage: "선물",
      qrToken: "token",
    });

    await giftTicketApi("tk_/a", {
      recipientEmail: "friend@example.com",
      message: "선물",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/tickets/tk_%2Fa/gift", {
      method: "POST",
      body: {
        recipientEmail: "friend@example.com",
        message: "선물",
      },
      auth: true,
    });
  });

  it("calls ticket gift accept endpoint", async () => {
    requestMock.mockResolvedValueOnce({ ticketNumber: "tk_a" });

    await acceptTicketGiftApi("tk_/a");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/tickets/tk_%2Fa/gift/accept", {
      method: "POST",
      auth: true,
    });
  });

  it("calls ticket gift decline endpoint", async () => {
    requestMock.mockResolvedValueOnce({ ticketNumber: "tk_a" });

    await declineTicketGiftApi("tk_/a");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/tickets/tk_%2Fa/gift/decline", {
      method: "POST",
      auth: true,
    });
  });

  it("calls ticket gift revoke endpoint", async () => {
    requestMock.mockResolvedValueOnce({ ticketNumber: "tk_a" });

    await revokeTicketGiftApi("tk_/a");

    expect(requestMock).toHaveBeenCalledWith("/api/v1/tickets/tk_%2Fa/gift/revoke", {
      method: "POST",
      auth: true,
    });
  });
});
