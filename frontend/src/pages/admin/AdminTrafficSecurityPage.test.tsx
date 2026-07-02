import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { MemoryRouter, Route, Routes } from "react-router";
import { AdminTrafficSecurityPage } from "./AdminTrafficSecurityPage";

const getAdminTrafficBlocksApiMock = vi.fn();
const createAdminTrafficBlockApiMock = vi.fn();
const releaseAdminTrafficBlockApiMock = vi.fn();

vi.mock("@/features/traffic-security/api/traffic-security-api", () => ({
  createAdminTrafficBlockApi: (...args: unknown[]) => createAdminTrafficBlockApiMock(...args),
  getAdminTrafficBlocksApi: (...args: unknown[]) => getAdminTrafficBlocksApiMock(...args),
  releaseAdminTrafficBlockApi: (...args: unknown[]) => releaseAdminTrafficBlockApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/traffic-security"]}>
      <Routes>
        <Route path="/admin/traffic-security" element={<AdminTrafficSecurityPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("AdminTrafficSecurityPage", () => {
  beforeEach(() => {
    getAdminTrafficBlocksApiMock.mockReset();
    createAdminTrafficBlockApiMock.mockReset();
    releaseAdminTrafficBlockApiMock.mockReset();
  });

  it("renders traffic blocks and releases active block", async () => {
    getAdminTrafficBlocksApiMock
      .mockResolvedValueOnce({
        blocks: [
          {
            blockId: 7,
            targetType: "IP",
            targetValue: "203.0.113.10",
            reason: "비정상 좌석 클릭 패턴",
            riskScore: 100,
            active: true,
            expiresAt: "2099-01-01T00:00:00.000Z",
            createdBy: null,
            createdAt: "2026-07-02T10:00:00.000Z",
            releasedBy: null,
            releasedAt: null,
            releaseReason: null,
          },
        ],
      })
      .mockResolvedValueOnce({ blocks: [] });
    releaseAdminTrafficBlockApiMock.mockResolvedValueOnce({});

    renderPage();

    await waitFor(() => {
      expect(screen.getByText(/203.0.113.10/)).toBeTruthy();
    });

    fireEvent.change(screen.getByLabelText("203.0.113.10 차단 해제 사유"), {
      target: { value: "오탐 해제" },
    });
    fireEvent.click(screen.getByRole("button", { name: "차단 해제" }));

    await waitFor(() => {
      expect(releaseAdminTrafficBlockApiMock).toHaveBeenCalledWith(7, {
        reason: "오탐 해제",
      });
    });
  });

  it("creates manual traffic block", async () => {
    getAdminTrafficBlocksApiMock.mockResolvedValue({ blocks: [] });
    createAdminTrafficBlockApiMock.mockResolvedValueOnce({});

    renderPage();

    await waitFor(() => {
      expect(getAdminTrafficBlocksApiMock).toHaveBeenCalled();
    });

    fireEvent.change(screen.getByLabelText("대상 값"), {
      target: { value: "198.51.100.22" },
    });
    fireEvent.change(screen.getByLabelText("차단 사유"), {
      target: { value: "macro" },
    });
    fireEvent.click(screen.getByRole("button", { name: "차단 생성" }));

    await waitFor(() => {
      expect(createAdminTrafficBlockApiMock).toHaveBeenCalledWith({
        targetType: "IP",
        targetValue: "198.51.100.22",
        reason: "macro",
        expiresInSeconds: 300,
      });
    });
  });
});
