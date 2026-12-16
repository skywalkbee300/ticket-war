import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider } from "./auth-context";
import { useAuth } from "./use-auth";
import { ApiError } from "@/shared/api/errors";

const loginApiMock = vi.fn();
const logoutApiMock = vi.fn();
const refreshApiMock = vi.fn();
const setSessionAccessTokenMock = vi.fn();
const publishAuthChangeMock = vi.fn();
let externalAuthChange: ((type: "SIGNED_IN" | "SIGNED_OUT") => void) | null = null;
vi.mock("./auth-events", () => ({
  publishAuthChange: (type: string) => publishAuthChangeMock(type),
  subscribeAuthChanges: (callback: typeof externalAuthChange) => {
    externalAuthChange = callback;
    return () => { externalAuthChange = null; };
  },
}));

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
    publishAuthChangeMock.mockReset();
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
      expect(setSessionAccessTokenMock).toHaveBeenLastCalledWith(null);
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

  it("returns null and clears token when the refresh endpoint rejects authentication", async () => {
    refreshApiMock
      .mockResolvedValueOnce({
        accessToken: "init-token",
        tokenType: "Bearer",
        expiresIn: 3600,
      })
      .mockRejectedValueOnce(new ApiError(401, "expired"));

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

  it.each([new Error("offline"), new ApiError(503, "unavailable")])("preserves the session and booking draft during a transient refresh error: %s", async (error) => {
    refreshApiMock.mockResolvedValueOnce({ accessToken: "boot-token" }).mockRejectedValueOnce(error);
    render(<AuthProvider><Probe /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId("token").textContent).toBe("boot-token"));
    sessionStorage.setItem("ticket-war:checkout-draft:1", "private-draft");
    await act(async () => { await expect(registeredRefreshHandler!()).rejects.toBe(error); });
    expect(screen.getByTestId("token").textContent).toBe("boot-token");
    expect(sessionStorage.getItem("ticket-war:checkout-draft:1")).toBe("private-draft");
    expect(publishAuthChangeMock).not.toHaveBeenCalled();
    sessionStorage.removeItem("ticket-war:checkout-draft:1");
  });

  it("clears authentication on an external logout without rebroadcasting or calling logout again", async () => {
    refreshApiMock.mockResolvedValueOnce({ accessToken: "boot-token" });
    render(<AuthProvider><Probe /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId("token").textContent).toBe("boot-token"));
    sessionStorage.setItem("ticket-war:last-payment-checkout-summary", "private");
    act(() => externalAuthChange?.("SIGNED_OUT"));
    expect(sessionStorage.getItem("ticket-war:last-payment-checkout-summary")).toBeNull();
    expect(screen.getByTestId("token").textContent).toBe("null");
    expect(logoutApiMock).not.toHaveBeenCalled();
    expect(publishAuthChangeMock).not.toHaveBeenCalled();
  });

  it("revalidates an external login with the server rather than sharing tokens", async () => {
    refreshApiMock.mockRejectedValueOnce(new Error("guest")).mockResolvedValueOnce({ accessToken: "server-refreshed" });
    render(<AuthProvider><Probe /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId("initializing").textContent).toBe("false"));
    act(() => externalAuthChange?.("SIGNED_IN"));
    await waitFor(() => expect(screen.getByTestId("token").textContent).toBe("server-refreshed"));
    expect(refreshApiMock).toHaveBeenCalledTimes(2);
    expect(publishAuthChangeMock).not.toHaveBeenCalled();
  });

  it("does not resurrect a session when an old refresh finishes after external logout", async () => {
    refreshApiMock.mockResolvedValueOnce({ accessToken: "boot-token" });
    render(<AuthProvider><Probe /></AuthProvider>);
    await waitFor(() => expect(screen.getByTestId("token").textContent).toBe("boot-token"));
    let finish!: (value: { accessToken: string }) => void;
    refreshApiMock.mockReturnValueOnce(new Promise((resolve) => { finish = resolve; }));
    let refreshing!: Promise<string | null>;
    act(() => { refreshing = registeredRefreshHandler!(); });
    act(() => externalAuthChange?.("SIGNED_OUT"));
    await act(async () => { finish({ accessToken: "stale-token" }); expect(await refreshing).toBeNull(); });
    expect(screen.getByTestId("token").textContent).toBe("null");
  });

  it("keeps initialization pending until the newest external-login refresh completes", async () => {
    let finishInitial!: (value: { accessToken: string }) => void;
    let finishExternal!: (value: { accessToken: string }) => void;
    refreshApiMock.mockReturnValueOnce(new Promise((resolve) => { finishInitial = resolve; }))
      .mockReturnValueOnce(new Promise((resolve) => { finishExternal = resolve; }));
    render(<AuthProvider><Probe /></AuthProvider>);
    act(() => externalAuthChange?.("SIGNED_IN"));
    await act(async () => { finishInitial({ accessToken: "old-initial-token" }); });
    expect(screen.getByTestId("initializing").textContent).toBe("true");
    expect(screen.getByTestId("token").textContent).toBe("null");
    await act(async () => { finishExternal({ accessToken: "latest-token" }); });
    expect(screen.getByTestId("initializing").textContent).toBe("false");
    expect(screen.getByTestId("token").textContent).toBe("latest-token");
  });
});
