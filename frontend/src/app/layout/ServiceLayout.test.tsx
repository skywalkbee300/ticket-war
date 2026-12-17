import { fireEvent, render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ServiceLayout } from "./ServiceLayout";

const logoutMock = vi.fn();
const authState = vi.hoisted(() => ({
  isAuthenticated: true,
  role: "USER" as string | null,
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({
    isAuthenticated: authState.isAuthenticated,
    logout: logoutMock,
    role: authState.role,
  }),
}));

function renderLayout() {
  render(
    <MemoryRouter initialEntries={["/"]}>
      <Routes>
        <Route element={<ServiceLayout />}>
          <Route path="/" element={<div>홈 콘텐츠</div>} />
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

describe("ServiceLayout", () => {
  beforeEach(() => {
    logoutMock.mockReset();
    authState.isAuthenticated = true;
    authState.role = "USER";
  });

  it("renders service navigation and child content", () => {
    renderLayout();

    expect(screen.getByText("야구장 예매")).toBeTruthy();
    expect(screen.getByRole("link", { name: "야구장 예매" }).getAttribute("href")).toBe("/");
    expect(screen.queryByText("TW")).toBeNull();
    expect(screen.queryByText("ticket-war")).toBeNull();
    expect(screen.getByRole("link", { name: "홈" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "스포츠" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "예매" })).toBeTruthy();
    expect(screen.getByText("홈 콘텐츠")).toBeTruthy();
    expect(screen.queryByRole("button", { name: "관리자 콘솔" })).toBeNull();
  });

  it("shows admin console entry for admin role and can logout", () => {
    authState.role = "OPS_ADMIN";
    renderLayout();

    expect(screen.getByRole("button", { name: "관리자 콘솔" })).toBeTruthy();
    fireEvent.click(screen.getByRole("button", { name: "로그아웃" }));

    expect(logoutMock).toHaveBeenCalled();
  });

  it("links admin users to an accessible console entry", () => {
    authState.role = "PAYMENT_ADMIN";
    renderLayout();

    expect(screen.getByRole("link", { name: "관리자 콘솔" }).getAttribute("href")).toBe(
      "/admin/reports/ops"
    );
  });

  it("renders public navigation and auth actions for guests", () => {
    authState.isAuthenticated = false;
    authState.role = null;
    renderLayout();

    expect(screen.getByRole("link", { name: "홈" })).toBeTruthy();
    expect(screen.getByRole("link", { name: "스포츠" })).toBeTruthy();
    expect(screen.queryByRole("link", { name: "예매" })).toBeNull();
    expect(screen.getByRole("button", { name: "로그인" })).toBeTruthy();
    expect(screen.getByRole("button", { name: "회원가입" })).toBeTruthy();
    expect(screen.queryByRole("button", { name: "로그아웃" })).toBeNull();
  });
});
