import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider } from "./auth-context";
import { useAuth } from "./use-auth";

const loginApiMock = vi.fn();
const logoutApiMock = vi.fn();
const refreshApiMock = vi.fn();
const setSessionAccessTokenMock = vi.fn();

let registeredRefreshHandler: (() => Promise<string | null>) | null = null;
let registeredAuthFailureHandler: (() => void) | null = null;

const setRefreshHandlerMock = vi.fn((handler: (() => Promise<string | null>) | null) => {
  registeredRefreshHandler = handler;
});

const setAuthFailureHandlerMock = vi.fn((handler: (() => void) | null) => {
  registeredAuthFailureHandler = handler;
});

vi.mock("@/features/auth/api/auth-api", () => ({
  loginApi: (payload: unknown) => loginApiMock(payload),
  logoutApi: () => logoutApiMock(),
  refreshApi: () => refreshApiMock(),
}));

vi.mock("@/shared/auth/session", () => ({
  setAccessToken: (token: string | null) => setSessionAccessTokenMock(token),
  setRefreshHandler: (handler: (() => Promise<string | null>) | null) => setRefreshHandlerMock(handler),
  setAuthFailureHandler: (handler: (() => void) | null) => setAuthFailureHandlerMock(handler),
}));

function Probe() {
  const auth = useAuth();

  return (
    <div>
      <p data-testid="token">{auth.accessToken ?? "null"}</p>
      <p data-testid="is-auth">{String(auth.isAuthenticated)}</p>
      <p data-testid="initializing">{String(auth.isInitializing)}</p>
      <button
        type="button"
        onClick={() => void auth.login({ email: "user@test.com", password: "Passw0rd!" })}
      >
        login
      </button>
      <button type="button" onClick={() => void auth.logout()}>
        logout
      </button>
    </div>
  );
}

describe("AuthProvider", () => {
  beforeEach(() => {
    loginApiMock.mockReset();
    logoutApiMock.mockReset();
    refreshApiMock.mockReset();
    setSessionAccessTokenMock.mockReset();
    setRefreshHandlerMock.mockClear();
    setAuthFailureHandlerMock.mockClear();
    registeredRefreshHandler = null;
    registeredAuthFailureHandler = null;
  });

  it("initializes session and handles login/logout", async () => {
    refreshApiMock.mockResolvedValueOnce({
      accessToken: "boot-token",
      tokenType: "Bearer",
      expiresIn: 3600,
    });
    loginApiMock.mockResolvedValueOnce({
      accessToken: "login-token",
      tokenType: "Bearer",
      expiresIn: 3600,
    });
    logoutApiMock.mockResolvedValueOnce(undefined);

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("initializing").textContent).toBe("false");
    });
    expect(screen.getByTestId("token").textContent).toBe("boot-token");

    fireEvent.click(screen.getByRole("button", { name: "login" }));
    await waitFor(() => {
      expect(screen.getByTestId("token").textContent).toBe("login-token");
    });

    fireEvent.click(screen.getByRole("button", { name: "logout" }));
    await waitFor(() => {
      expect(screen.getByTestId("token").textContent).toBe("null");
      expect(screen.getByTestId("is-auth").textContent).toBe("false");
    });

    expect(setSessionAccessTokenMock).toHaveBeenCalledWith("login-token");
    expect(setSessionAccessTokenMock).toHaveBeenLastCalledWith(null);
  });

  it("registers refresh/auth-failure handlers and cleans up", async () => {
    refreshApiMock
      .mockResolvedValueOnce({
        accessToken: "init-token",
        tokenType: "Bearer",
        expiresIn: 3600,
      })
      .mockResolvedValueOnce({
        accessToken: "refreshed-token",
        tokenType: "Bearer",
        expiresIn: 3600,
      });

    const { unmount } = render(
      <AuthProvider>
        <Probe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("initializing").textContent).toBe("false");
    });
    expect(registeredRefreshHandler).not.toBeNull();
    expect(registeredAuthFailureHandler).not.toBeNull();

    await act(async () => {
      const refreshed = await registeredRefreshHandler?.();
      expect(refreshed).toBe("refreshed-token");
    });

    await waitFor(() => {
      expect(screen.getByTestId("token").textContent).toBe("refreshed-token");
    });

    act(() => {
      registeredAuthFailureHandler?.();
    });

    await waitFor(() => {
      expect(screen.getByTestId("token").textContent).toBe("null");
    });

    unmount();
    expect(setRefreshHandlerMock).toHaveBeenLastCalledWith(null);
    expect(setAuthFailureHandlerMock).toHaveBeenLastCalledWith(null);
  });

  it("keeps unauthenticated state when initial refresh fails", async () => {
    refreshApiMock.mockRejectedValueOnce(new Error("refresh failed"));

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("initializing").textContent).toBe("false");
    });
    expect(screen.getByTestId("token").textContent).toBe("null");
    expect(screen.getByTestId("is-auth").textContent).toBe("false");
  });

  it("returns null and clears token when registered refresh handler fails", async () => {
    refreshApiMock
      .mockResolvedValueOnce({
        accessToken: "init-token",
        tokenType: "Bearer",
        expiresIn: 3600,
      })
      .mockRejectedValueOnce(new Error("refresh handler failed"));

    render(
      <AuthProvider>
        <Probe />
      </AuthProvider>
    );

    await waitFor(() => {
      expect(screen.getByTestId("initializing").textContent).toBe("false");
    });

    await act(async () => {
      const refreshed = await registeredRefreshHandler?.();
      expect(refreshed).toBeNull();
    });

    await waitFor(() => {
      expect(screen.getByTestId("token").textContent).toBe("null");
    });
  });
});
