import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { getGamesApi, getSeatsApi, holdSeatApi, holdSeatBatchApi, releaseHoldApi } from "./seat-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("seat api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls games endpoint", async () => {
    requestMock.mockResolvedValueOnce({ games: [] });

    await getGamesApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/games");
  });

  it("calls seats endpoint with auth", async () => {
    requestMock.mockResolvedValueOnce({ gameId: 1, seats: [] });

    await getSeatsApi(1);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/games/1/seats", {
      auth: true,
    });
  });

  it("calls hold endpoint with payload", async () => {
    requestMock.mockResolvedValueOnce({
      reservationId: 9,
      gameId: 1,
      seatId: 5,
      seatStatus: "HELD",
      holdExpiresAt: "2026-01-01T00:00:00.000Z",
    });

    await holdSeatApi({ gameId: 1, seatId: 5 });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/reservations/hold", {
      method: "POST",
      body: { gameId: 1, seatId: 5 },
      auth: true,
    });
  });

  it("passes queue token header to hold endpoint when provided", async () => {
    requestMock.mockResolvedValueOnce({
      reservationId: 9,
      gameId: 1,
      seatId: 5,
      seatStatus: "HELD",
      holdExpiresAt: "2026-01-01T00:00:00.000Z",
    });

    await holdSeatApi({ gameId: 1, seatId: 5 }, { queueToken: "queue-token-1" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/reservations/hold", {
      method: "POST",
      body: { gameId: 1, seatId: 5 },
      headers: { "X-Queue-Token": "queue-token-1" },
      auth: true,
    });
  });

  it("calls batch hold endpoint with payload and queue token header", async () => {
    requestMock.mockResolvedValueOnce({
      gameId: 1,
      holds: [
        {
          reservationId: 10,
          gameId: 1,
          seatId: 5,
          seatStatus: "HELD",
          holdExpiresAt: "2026-01-01T00:00:00.000Z",
        },
        {
          reservationId: 11,
          gameId: 1,
          seatId: 6,
          seatStatus: "HELD",
          holdExpiresAt: "2026-01-01T00:00:00.000Z",
        },
      ],
    });

    await holdSeatBatchApi(
      { gameId: 1, seatIds: [5, 6] },
      { queueToken: "queue-token-batch" }
    );

    expect(requestMock).toHaveBeenCalledWith("/api/v1/reservations/hold/batch", {
      method: "POST",
      body: { gameId: 1, seatIds: [5, 6] },
      headers: { "X-Queue-Token": "queue-token-batch" },
      auth: true,
    });
  });

  it("calls release hold endpoint", async () => {
    requestMock.mockResolvedValueOnce(undefined);

    await releaseHoldApi(7);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/reservations/7/hold", {
      method: "DELETE",
      auth: true,
    });
  });
});
