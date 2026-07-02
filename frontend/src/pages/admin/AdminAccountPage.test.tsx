import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AdminAccountPage } from "./AdminAccountPage";

const getAdminUsersApiMock = vi.fn();
const changeAdminUserRoleApiMock = vi.fn();

vi.mock("@/features/account/api/account-api", () => ({
  getAdminUsersApi: (...args: unknown[]) => getAdminUsersApiMock(...args),
  changeAdminUserRoleApi: (...args: unknown[]) => changeAdminUserRoleApiMock(...args),
}));

function adminUser(overrides = {}) {
  return {
    userId: 10,
    email: "ops@example.com",
    displayName: "운영 담당자",
    phoneNumberMasked: "010-****-1234",
    role: "USER",
    status: "ACTIVE",
    deactivatedAt: null,
    createdAt: "2026-07-01T00:00:00+09:00",
    ...overrides,
  };
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/accounts"]}>
      <Routes>
        <Route path="/admin/accounts" element={<AdminAccountPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("AdminAccountPage", () => {
  beforeEach(() => {
    getAdminUsersApiMock.mockReset();
    changeAdminUserRoleApiMock.mockReset();
    getAdminUsersApiMock.mockResolvedValue({ users: [adminUser()] });
  });

  it("renders account list and filters users", async () => {
    renderPage();

    expect(await screen.findByText("ops@example.com")).toBeTruthy();

    fireEvent.change(screen.getByLabelText("키워드"), {
      target: { value: "ops" },
    });
    fireEvent.click(screen.getByRole("button", { name: "검색" }));

    await waitFor(() => {
      expect(getAdminUsersApiMock).toHaveBeenLastCalledWith({
        keyword: "ops",
        role: undefined,
        status: undefined,
      });
    });
  });

  it("changes user role with reason", async () => {
    changeAdminUserRoleApiMock.mockResolvedValueOnce(adminUser({ role: "OPS_ADMIN" }));
    renderPage();

    await screen.findByText("ops@example.com");
    fireEvent.change(screen.getAllByRole("combobox")[2], {
      target: { value: "OPS_ADMIN" },
    });
    fireEvent.change(screen.getByPlaceholderText("예: 운영 담당자 권한 부여"), {
      target: { value: "운영 담당자 배정" },
    });
    fireEvent.click(screen.getByRole("button", { name: "권한 변경" }));

    await waitFor(() => {
      expect(changeAdminUserRoleApiMock).toHaveBeenCalledWith(10, {
        role: "OPS_ADMIN",
        reason: "운영 담당자 배정",
      });
    });
    expect(screen.getByText("ops@example.com 권한을 운영 관리자로 변경했습니다.")).toBeTruthy();
  });
});
