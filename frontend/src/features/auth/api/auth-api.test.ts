import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api";
import { loginApi, logoutApi, refreshApi, signupApi } from "./auth-api";
import { secureProbeApi } from "./secure-probe-api";

vi.mock("@/shared/api", () => ({
  request: vi.fn(),
}));

describe("auth api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls login endpoint with payload", async () => {
    requestMock.mockResolvedValueOnce({
      accessToken: "token-1",
      tokenType: "Bearer",
      expiresIn: 3600,
    });

    const response = await loginApi({
      email: "user@test.com",
      password: "Passw0rd!",
    });

    expect(response.accessToken).toBe("token-1");
    expect(requestMock).toHaveBeenCalledWith("/api/v1/auth/login", {
      method: "POST",
      body: { email: "user@test.com", password: "Passw0rd!" },
    });
  });

  it("calls refresh endpoint without auth refresh recursion", async () => {
    requestMock.mockResolvedValueOnce({
      accessToken: "token-2",
      tokenType: "Bearer",
      expiresIn: 3600,
    });

    await refreshApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/auth/refresh", {
      method: "POST",
      skipAuthRefresh: true,
    });
  });

  it("calls signup endpoint with payload", async () => {
    requestMock.mockResolvedValueOnce({
      userId: 1,
      email: "new@test.com",
      role: "USER",
    });

    await signupApi({
      email: "new@test.com",
      password: "Passw0rd!",
      termsAgreed: true,
      privacyPolicyAgreed: true,
      marketingAgreed: false,
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/auth/signup", {
      method: "POST",
      body: {
        email: "new@test.com",
        password: "Passw0rd!",
        termsAgreed: true,
        privacyPolicyAgreed: true,
        marketingAgreed: false,
      },
    });
  });

  it("calls logout endpoint", async () => {
    requestMock.mockResolvedValueOnce(null);

    await logoutApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/auth/logout", {
      method: "POST",
    });
  });

  it("calls secure probe endpoint with auth", async () => {
    requestMock.mockResolvedValueOnce({ message: "ok" });

    const response = await secureProbeApi();

    expect(response.message).toBe("ok");
    expect(requestMock).toHaveBeenCalledWith("/api/v1/secure/probe", {
      method: "GET",
      auth: true,
    });
  });
});
