import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  cancelAdminGameApi,
  createAdminGameApi,
  createAdminStadiumSeatTemplateApi,
  generateAdminSeatTemplateApi,
  getAdminGameSeatsApi,
  getAdminGamesApi,
  getAdminStadiumSeatTemplatesApi,
  postponeAdminGameApi,
  previewAdminSeatTemplateApi,
  updateAdminGameApi,
  updateAdminGameSeatPriceApi,
  updateAdminStadiumSeatTemplateApi,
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

  it("calls stadium seat template list endpoint", async () => {
    requestMock.mockResolvedValueOnce({ templates: [] });

    await getAdminStadiumSeatTemplatesApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/stadium-seat-templates", {
      auth: true,
    });
  });

  it("calls create stadium seat template endpoint", async () => {
    requestMock.mockResolvedValueOnce({});
    const payload = {
      name: "잠실 기본 좌석",
      stadiumName: "잠실 야구장",
      description: "기본 템플릿",
      active: true,
      rules: [
        {
          section: "1루",
          rowStart: 1,
          rowEnd: 2,
          seatStart: 1,
          seatEnd: 10,
          grade: "R" as const,
          price: 120000,
        },
      ],
    };

    await createAdminStadiumSeatTemplateApi(payload);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/stadium-seat-templates", {
      method: "POST",
      body: payload,
      auth: true,
    });
  });

  it("calls update stadium seat template endpoint", async () => {
    requestMock.mockResolvedValueOnce({});
    const payload = {
      name: "잠실 수정 좌석",
      stadiumName: "잠실 야구장",
      active: false,
      rules: [
        {
          section: "중앙",
          rowStart: 1,
          rowEnd: 1,
          seatStart: 1,
          seatEnd: 5,
          grade: "VIP" as const,
          price: 180000,
        },
      ],
    };

    await updateAdminStadiumSeatTemplateApi(3, payload);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/stadium-seat-templates/3", {
      method: "PUT",
      body: payload,
      auth: true,
    });
  });

  it("calls preview seat template endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await previewAdminSeatTemplateApi(1, { templateId: 3 });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/1/seat-template/preview", {
      method: "POST",
      body: { templateId: 3 },
      auth: true,
    });
  });

  it("calls generate seat template endpoint", async () => {
    requestMock.mockResolvedValueOnce({});

    await generateAdminSeatTemplateApi(1, { templateId: 3 });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/games/1/seat-template/generate", {
      method: "POST",
      body: { templateId: 3 },
      auth: true,
    });
  });
});
