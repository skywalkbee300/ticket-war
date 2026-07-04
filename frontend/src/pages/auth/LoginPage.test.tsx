import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LoginPage } from "./LoginPage";

const requestPasswordResetApiMock = vi.fn();
const confirmPasswordResetApiMock = vi.fn();
const loginMock = vi.fn();

vi.mock("@/features/account/api/account-api", () => ({
  requestPasswordResetApi: (...args: unknown[]) => requestPasswordResetApiMock(...args),
  confirmPasswordResetApi: (...args: unknown[]) => confirmPasswordResetApiMock(...args),
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({
    isAuthenticated: false,
    login: loginMock,
  }),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/login"]}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("LoginPage", () => {
  beforeEach(() => {
    requestPasswordResetApiMock.mockReset();
    confirmPasswordResetApiMock.mockReset();
    loginMock.mockReset();
    requestPasswordResetApiMock.mockResolvedValue({
      accepted: true,
      expiresInSeconds: 900,
    });
    confirmPasswordResetApiMock.mockResolvedValue(undefined);
  });

  it("requests and confirms password reset", async () => {
    renderPage();

    expect(screen.queryByPlaceholderText("가입 이메일")).toBeNull();
    expect(screen.queryByText("경기장 입장까지 이어지는 예매를 시작하세요.")).toBeNull();
    fireEvent.click(screen.getByRole("button", { name: "계정 복구" }));

    fireEvent.change(screen.getByPlaceholderText("가입 이메일"), {
      target: { value: "fan@example.com" },
    });
    fireEvent.click(screen.getByRole("button", { name: "재설정 요청" }));

    await waitFor(() => {
      expect(requestPasswordResetApiMock).toHaveBeenCalledWith({ email: "fan@example.com" });
    });
    expect(
      await screen.findByText("재설정 요청을 접수했습니다. 안내받은 재설정 토큰을 입력해 주세요.")
    ).toBeTruthy();

    fireEvent.change(screen.getByPlaceholderText("재설정 토큰"), {
      target: { value: "reset-token" },
    });
    fireEvent.change(screen.getByPlaceholderText("새 비밀번호"), {
      target: { value: "NewPassw0rd!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "새 비밀번호 저장" }));

    await waitFor(() => {
      expect(confirmPasswordResetApiMock).toHaveBeenCalledWith({
        resetToken: "reset-token",
        newPassword: "NewPassw0rd!",
      });
    });
    expect(screen.getByText("비밀번호를 재설정했습니다. 새 비밀번호로 로그인해 주세요.")).toBeTruthy();
  });
});
