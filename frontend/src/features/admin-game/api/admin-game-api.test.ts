import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  cancelAdminGameApi,
  createAdminGameApi,
  getAdminGameSeatsApi,
  getAdminGamesApi,
  postponeAdminGameApi,
  updateAdminGameApi,
  updateAdminGameSeatPriceApi,
  upsertAdminGameSeatsApi,
} from "./admin-game-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("admin game api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls admin games endpoint", async () => {
    requestMock.mockResolvedValueOnce({ games: [] });

    await getAdminGamesApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games", { auth: true });
  });

  it("calls create admin game endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await createAdminGameApi({
      homeTeam: "두산 베어스",
      awayTeam: "LG 트윈스",
      startsAt: "2026-05-01T18:30:00+09:00",
      stadiumName: "잠실 야구장",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games", {
      method: "POST",
      body: {
        homeTeam: "두산 베어스",
        awayTeam: "LG 트윈스",
        startsAt: "2026-05-01T18:30:00+09:00",
        stadiumName: "잠실 야구장",
      },
      auth: true,
    });
  });

  it("calls update admin game endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await updateAdminGameApi(10, {
      homeTeam: "두산 베어스",
      awayTeam: "LG 트윈스",
      startsAt: "2026-05-02T18:30:00+09:00",
      stadiumName: "잠실 야구장",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/10", {
      method: "PUT",
      body: {
        homeTeam: "두산 베어스",
        awayTeam: "LG 트윈스",
        startsAt: "2026-05-02T18:30:00+09:00",
        stadiumName: "잠실 야구장",
      },
      auth: true,
    });
  });

  it("calls cancel admin game endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await cancelAdminGameApi(10, { reason: "우천 취소" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/10/cancel", {
      method: "POST",
      body: { reason: "우천 취소" },
      auth: true,
    });
  });

  it("calls postpone admin game endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await postponeAdminGameApi(10, {
      startsAt: "2026-05-03T18:30:00+09:00",
      reason: "우천 연기",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/10/postpone", {
      method: "POST",
      body: {
        startsAt: "2026-05-03T18:30:00+09:00",
        reason: "우천 연기",
      },
      auth: true,
    });
  });

  it("calls admin seats endpoint", async () => {
    requestMock.mockResolvedValueOnce({ gameId: 1, seats: [] });

    await getAdminGameSeatsApi(1);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/1/seats", {
      auth: true,
    });
  });

  it("calls upsert admin seats endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await upsertAdminGameSeatsApi(1, {
      seats: [{ section: "1루", rowLabel: "A", seatNumber: 1, grade: "R", price: 120000 }],
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/1/seats", {
      method: "PUT",
      body: {
        seats: [{ section: "1루", rowLabel: "A", seatNumber: 1, grade: "R", price: 120000 }],
      },
      auth: true,
    });
  });

  it("calls update grade price endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await updateAdminGameSeatPriceApi(1, {
      grade: "R",
      price: 100000,
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/1/seat-prices", {
      method: "PUT",
      body: {
        grade: "R",
        price: 100000,
      },
      auth: true,
    });
  });
});
