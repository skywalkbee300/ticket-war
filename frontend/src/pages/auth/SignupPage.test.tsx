import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { SignupPage } from "./SignupPage";

const signupApiMock = vi.fn();

vi.mock("@/features/auth/api/auth-api", () => ({
  signupApi: (...args: unknown[]) => signupApiMock(...args),
}));

vi.mock("@/features/auth/model", () => ({
  useAuth: () => ({ isAuthenticated: false }),
}));

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/signup"]}>
      <Routes>
        <Route path="/signup" element={<SignupPage />} />
        <Route path="/login" element={<p>login page</p>} />
      </Routes>
    </MemoryRouter>
  );
}

describe("SignupPage", () => {
  beforeEach(() => {
    signupApiMock.mockReset();
    signupApiMock.mockResolvedValue({ userId: 1, email: "new@test.com", role: "USER" });
  });

  it("requires mandatory agreements before signup", async () => {
    renderPage();

    fireEvent.change(screen.getByLabelText("이메일"), {
      target: { value: "new@test.com" },
    });
    fireEvent.change(screen.getByLabelText("비밀번호"), {
      target: { value: "Passw0rd!" },
    });
    fireEvent.click(screen.getByRole("button", { name: "회원가입" }));

    expect(await screen.findByText("서비스 이용약관에 동의해 주세요.")).toBeTruthy();
    expect(signupApiMock).not.toHaveBeenCalled();
  });

  it("submits signup with agreement payload", async () => {
    renderPage();

    fireEvent.change(screen.getByLabelText("이메일"), {
      target: { value: "new@test.com" },
    });
    fireEvent.change(screen.getByLabelText("비밀번호"), {
      target: { value: "Passw0rd!" },
    });
    fireEvent.click(screen.getByLabelText(/서비스 이용약관 동의/));
    fireEvent.click(screen.getByLabelText(/개인정보 처리방침 동의/));
    fireEvent.click(screen.getByLabelText(/마케팅 정보 수신 동의/));
    fireEvent.click(screen.getByRole("button", { name: "회원가입" }));

    await waitFor(() => {
      expect(signupApiMock).toHaveBeenCalledWith({
        email: "new@test.com",
        password: "Passw0rd!",
        termsAgreed: true,
        privacyPolicyAgreed: true,
        marketingAgreed: true,
      });
    });
  });
});
