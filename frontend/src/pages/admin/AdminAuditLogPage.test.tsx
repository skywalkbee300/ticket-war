import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminAuditLogPage } from "./AdminAuditLogPage";

const getAdminAuditLogsApiMock = vi.fn();

vi.mock("@/features/admin-ops/api/admin-ops-api", () => ({
  getAdminAuditLogsApi: (...args: unknown[]) => getAdminAuditLogsApiMock(...args),
}));

function renderPage() {
  render(
    <MemoryRouter
      initialEntries={["/admin/audit-logs"]}
    >
      <Routes>
        <Route path="/admin/audit-logs" element={<AdminAuditLogPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("AdminAuditLogPage", () => {
  beforeEach(() => {
    getAdminAuditLogsApiMock.mockReset();
  });

  it("renders audit logs and submits filters", async () => {
    getAdminAuditLogsApiMock
      .mockResolvedValueOnce({
        logs: [
          {
            id: 1,
            actor: "OPS_ADMIN#99",
            action: "ADMIN_PAYMENT_CANCELLED",
            target: "PAYMENT:pay_1",
            channel: "ONLINE",
            scopeType: "GAME",
            scopeId: "1",
            reason: "웹훅 장애 보상",
            traceId: "trace-1",
            createdAt: "2026-06-01T12:00:00+09:00",
          },
        ],
        page: 0,
        size: 20,
        totalElements: 1,
        totalPages: 1,
      })
      .mockResolvedValueOnce({
        logs: [],
        page: 0,
        size: 20,
        totalElements: 0,
        totalPages: 0,
      });

    renderPage();

    expect(await screen.findByText("ADMIN_PAYMENT_CANCELLED")).toBeTruthy();
    expect(screen.getByText("PAYMENT:pay_1")).toBeTruthy();
    expect(screen.getByText("ONLINE")).toBeTruthy();
    expect(screen.getByText("GAME:1")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("키워드"), {
      target: { value: "trace-1" },
    });
    fireEvent.click(screen.getByRole("button", { name: "감사로그 조회" }));

    await waitFor(() => {
      expect(getAdminAuditLogsApiMock).toHaveBeenLastCalledWith({
        from: undefined,
        to: undefined,
        action: undefined,
        keyword: "trace-1",
        page: 0,
        size: 20,
      });
    });
  });
});
