import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { LoginPage } from "./LoginPage";

const requestPasswordResetApiMock = vi.fn();
const confirmPasswordResetApiMock = vi.fn();
const loginMock = vi.fn();
const auth = vi.hoisted(() => ({ isAuthenticated: false }));

vi.mock("@/features/account/api/account-api", () => ({
  requestPasswordResetApi: (...args: unknown[]) => requestPasswordResetApiMock(...args),
  confirmPasswordResetApi: (...args: unknown[]) => confirmPasswordResetApiMock(...args),
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({
    isAuthenticated: auth.isAuthenticated,
    login: loginMock,
  }),
}));

function Destination() {
  const location = useLocation();
  return <output data-testid="destination">{location.pathname}{location.search}|{JSON.stringify(location.state)}</output>;
}

function renderPage(state: unknown = null) {
  render(
    <MemoryRouter initialEntries={[{ pathname: "/login", state }]}>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/sports" element={<Destination />} />
        <Route path="/seat-window/games/:id" element={<Destination />} />
        <Route path="/" element={<Destination />} />
      </Routes>
    </MemoryRouter>
  );
}

describe("LoginPage", () => {
  beforeEach(() => {
    auth.isAuthenticated = false;
    requestPasswordResetApiMock.mockReset();
    confirmPasswordResetApiMock.mockReset();
    loginMock.mockReset();
    requestPasswordResetApiMock.mockResolvedValue({
      accepted: true,
      expiresInSeconds: 900,
    });
    confirmPasswordResetApiMock.mockResolvedValue(undefined);
  });

  it("returns to the original team schedule after successful login", async () => {
    loginMock.mockResolvedValue(undefined);
    renderPage({ from: "/sports?homeTeam=LG", bookingGameId: 7 });
    fireEvent.change(screen.getByLabelText("이메일"), { target: { value: "fan@example.com" } });
    fireEvent.change(screen.getByLabelText("비밀번호"), { target: { value: "password" } });
    fireEvent.click(screen.getByRole("button", { name: "로그인" }));
    expect((await screen.findByTestId("destination")).textContent).toBe('/sports?homeTeam=LG|{"bookingGameId":7}');
  });

  it("honors the protected seat destination when authentication changes during login", () => {
    auth.isAuthenticated = true;
    renderPage({ from: "/seat-window/games/7?reenter=1" });
    expect(screen.getByTestId("destination").textContent).toBe("/seat-window/games/7?reenter=1|null");
  });

  it("rejects protocol-relative redirect destinations", () => {
    auth.isAuthenticated = true;
    renderPage({ from: "//example.test" });
    expect(screen.getByTestId("destination").textContent).toBe("/|null");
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
