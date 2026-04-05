import type { ReactNode } from "react";
import { describe, expect, it, vi } from "vitest";
import { renderHook } from "@testing-library/react";
import { AuthContext, type AuthContextValue } from "./auth-context-store";
import { useAuth } from "./use-auth";

function createAuthValue(): AuthContextValue {
  return {
    accessToken: "token",
    role: "USER",
    isAuthenticated: true,
    isInitializing: false,
    login: vi.fn(),
    logout: vi.fn(),
    refreshSession: vi.fn(async () => true),
  };
}

describe("useAuth", () => {
  it("returns auth context value inside provider", () => {
    const value = createAuthValue();
    const wrapper = ({ children }: { children: ReactNode }) => (
      <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
    );

    const { result } = renderHook(() => useAuth(), { wrapper });

    expect(result.current).toBe(value);
  });

  it("throws when used outside provider", () => {
    expect(() => renderHook(() => useAuth())).toThrowError(
      "AuthProvider 내부에서 useAuth를 사용해야 합니다."
    );
  });
});
