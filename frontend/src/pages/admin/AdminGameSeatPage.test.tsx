import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminGameSeatPage } from "./AdminGameSeatPage";

const cancelAdminGameApiMock = vi.fn();
const createAdminGameApiMock = vi.fn();
const createAdminStadiumSeatTemplateApiMock = vi.fn();
const generateAdminSeatTemplateApiMock = vi.fn();
const getAdminGamesApiMock = vi.fn();
const getAdminGameSeatsApiMock = vi.fn();
const getAdminStadiumSeatTemplatesApiMock = vi.fn();
const postponeAdminGameApiMock = vi.fn();
const previewAdminSeatTemplateApiMock = vi.fn();
const updateAdminGameApiMock = vi.fn();
const updateAdminGameSeatPriceApiMock = vi.fn();
const updateAdminStadiumSeatTemplateApiMock = vi.fn();
const upsertAdminGameSeatsApiMock = vi.fn();

vi.mock("@/features/admin-game/api/admin-game-api", () => ({
  cancelAdminGameApi: (...args: unknown[]) => cancelAdminGameApiMock(...args),
  createAdminGameApi: (...args: unknown[]) => createAdminGameApiMock(...args),
  createAdminStadiumSeatTemplateApi: (...args: unknown[]) =>
    createAdminStadiumSeatTemplateApiMock(...args),
  generateAdminSeatTemplateApi: (...args: unknown[]) => generateAdminSeatTemplateApiMock(...args),
  getAdminGamesApi: (...args: unknown[]) => getAdminGamesApiMock(...args),
  getAdminGameSeatsApi: (...args: unknown[]) => getAdminGameSeatsApiMock(...args),
  getAdminStadiumSeatTemplatesApi: (...args: unknown[]) =>
    getAdminStadiumSeatTemplatesApiMock(...args),
  postponeAdminGameApi: (...args: unknown[]) => postponeAdminGameApiMock(...args),
  previewAdminSeatTemplateApi: (...args: unknown[]) => previewAdminSeatTemplateApiMock(...args),
  updateAdminGameApi: (...args: unknown[]) => updateAdminGameApiMock(...args),
  updateAdminGameSeatPriceApi: (...args: unknown[]) => updateAdminGameSeatPriceApiMock(...args),
  updateAdminStadiumSeatTemplateApi: (...args: unknown[]) =>
    updateAdminStadiumSeatTemplateApiMock(...args),
  upsertAdminGameSeatsApi: (...args: unknown[]) => upsertAdminGameSeatsApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/games"]}>
      <Routes>
        <Route path="/admin/games" element={<AdminGameSeatPage />} />
      </Routes>
    </MemoryRouter>
  );
}

function mockInitialData() {
  getAdminGamesApiMock.mockResolvedValue({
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
  getAdminGameSeatsApiMock.mockResolvedValue({ gameId: 1, seats: [] });
  getAdminStadiumSeatTemplatesApiMock.mockResolvedValue({
    templates: [
      {
        templateId: 3,
        name: "잠실 기본 좌석",
        stadiumName: "잠실 야구장",
        description: "MVP용 템플릿",
        active: true,
        totalSeatCount: 20,
        rules: [
          {
            ruleId: 5,
            section: "1루",
            rowStart: 1,
            rowEnd: 2,
            seatStart: 1,
            seatEnd: 10,
            grade: "R",
            price: 120000,
            seatCount: 20,
          },
        ],
      },
    ],
  });
}

describe("AdminGameSeatPage", () => {
  beforeEach(() => {
    cancelAdminGameApiMock.mockReset();
    createAdminGameApiMock.mockReset();
    createAdminStadiumSeatTemplateApiMock.mockReset();
    generateAdminSeatTemplateApiMock.mockReset();
    getAdminGamesApiMock.mockReset();
    getAdminGameSeatsApiMock.mockReset();
    getAdminStadiumSeatTemplatesApiMock.mockReset();
    postponeAdminGameApiMock.mockReset();
    previewAdminSeatTemplateApiMock.mockReset();
    updateAdminGameApiMock.mockReset();
    updateAdminGameSeatPriceApiMock.mockReset();
    updateAdminStadiumSeatTemplateApiMock.mockReset();
    upsertAdminGameSeatsApiMock.mockReset();
    vi.restoreAllMocks();
  });

  it("previews and generates seats from a stadium seat template", async () => {
    mockInitialData();
    previewAdminSeatTemplateApiMock.mockResolvedValueOnce({
      gameId: 1,
      templateId: 3,
      templateName: "잠실 기본 좌석",
      totalSeatCount: 20,
      blocked: false,
      blockedReason: null,
      rules: [
        {
          ruleId: 5,
          section: "1루",
          rowStart: 1,
          rowEnd: 2,
          seatStart: 1,
          seatEnd: 10,
          grade: "R",
          price: 120000,
          seatCount: 20,
        },
      ],
    });
    generateAdminSeatTemplateApiMock.mockResolvedValueOnce({
      gameId: 1,
      templateId: 3,
      createdCount: 1,
      seats: [
        {
          seatId: 101,
          section: "1루",
          rowLabel: "1",
          seatNumber: 1,
          grade: "R",
          price: 120000,
          status: "AVAILABLE",
        },
      ],
    });
    vi.spyOn(window, "confirm").mockReturnValue(true);

    renderPage();

    expect(await screen.findByText("경기장 좌석 템플릿")).toBeTruthy();
    expect(await screen.findAllByText(/잠실 기본 좌석/)).not.toHaveLength(0);

    fireEvent.click(screen.getByRole("button", { name: "생성 미리보기" }));

    await waitFor(() => {
      expect(previewAdminSeatTemplateApiMock).toHaveBeenCalledWith(1, { templateId: 3 });
    });
    expect(await screen.findByText("생성 가능 상태입니다.")).toBeTruthy();

    fireEvent.click(screen.getByRole("button", { name: "선택 경기 좌석 생성" }));

    await waitFor(() => {
      expect(generateAdminSeatTemplateApiMock).toHaveBeenCalledWith(1, { templateId: 3 });
    });
    expect(await screen.findByText("템플릿 좌석 생성 완료: 1석")).toBeTruthy();
    expect(screen.getByText("AVAILABLE")).toBeTruthy();
  });
});
