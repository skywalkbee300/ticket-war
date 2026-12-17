import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "./errors";
import { request } from "./http-client";

const getAccessTokenMock = vi.fn();
const refreshAccessTokenMock = vi.fn();
const notifyAuthFailureMock = vi.fn();

vi.mock("../config/env", () => ({
  env: {
    apiBaseUrl: "https://api.test",
    apiTimeoutMs: 5000,
    wsBaseUrl: "wss://api.test/ws",
  },
}));

vi.mock("../auth/session", () => ({
  getAccessToken: () => getAccessTokenMock(),
  refreshAccessToken: () => refreshAccessTokenMock(),
  notifyAuthFailure: () => notifyAuthFailureMock(),
}));

function jsonResponse(status: number, payload: unknown): Response {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "content-type": "application/json",
    },
  });
}

describe("http client", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    getAccessTokenMock.mockReset();
    refreshAccessTokenMock.mockReset();
    notifyAuthFailureMock.mockReset();
  });

  it("sends request with default GET and JSON headers", async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(jsonResponse(200, { ok: true }));
    vi.stubGlobal("fetch", fetchMock);

    const response = await request<{ ok: boolean }>("/health");

    expect(response).toEqual({ ok: true });
    expect(fetchMock).toHaveBeenCalledWith("https://api.test/health", {
      method: "GET",
      headers: { "Content-Type": "application/json" },
      credentials: "include",
      body: undefined,
      signal: expect.any(AbortSignal),
    });
  });

  it("attaches access token when auth is required", async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(jsonResponse(200, { ok: true }));
    vi.stubGlobal("fetch", fetchMock);
    getAccessTokenMock.mockReturnValue("session-token");

    await request<{ ok: boolean }>("/me", { auth: true });

    expect(fetchMock).toHaveBeenCalledWith("https://api.test/me", {
      method: "GET",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer session-token",
      },
      credentials: "include",
      body: undefined,
      signal: expect.any(AbortSignal),
    });
  });

  it("retries once when auth request receives 401 and refresh succeeds", async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(jsonResponse(401, { code: "COMMON_UNAUTHORIZED" }))
      .mockResolvedValueOnce(jsonResponse(200, { ok: true }));
    vi.stubGlobal("fetch", fetchMock);
    refreshAccessTokenMock.mockResolvedValueOnce("refreshed-token");

    const response = await request<{ ok: boolean }>("/secure", {
      auth: true,
    });

    expect(response).toEqual({ ok: true });
    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer refreshed-token",
      },
    });
  });

  it("propagates transient refresh failures without notifying session expiry", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValueOnce(jsonResponse(401, { detail: "unauthorized" })));
    refreshAccessTokenMock.mockRejectedValueOnce(new ApiError(503, "refresh unavailable"));
    await expect(request("/test", { auth: true })).rejects.toMatchObject({ status: 503 });
    expect(notifyAuthFailureMock).not.toHaveBeenCalled();
  });

  it("expires the session if the refreshed token is also rejected without refreshing again", async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(jsonResponse(401, {})).mockResolvedValueOnce(jsonResponse(401, {}));
    vi.stubGlobal("fetch", fetchMock);
    refreshAccessTokenMock.mockResolvedValue("refreshed-token");
    getAccessTokenMock.mockReturnValue("refreshed-token");
    await expect(request("/secure", { auth: true })).rejects.toMatchObject({ status: 401 });
    expect(notifyAuthFailureMock).toHaveBeenCalledOnce();
    expect(refreshAccessTokenMock).toHaveBeenCalledOnce();
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("does not expire a newer session when an older refreshed request is rejected", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValueOnce(jsonResponse(401, {})).mockResolvedValueOnce(jsonResponse(401, {})));
    refreshAccessTokenMock.mockResolvedValue("older-refreshed-token");
    getAccessTokenMock.mockReturnValue("new-account-token");
    await expect(request("/secure", { auth: true })).rejects.toMatchObject({ status: 401 });
    expect(notifyAuthFailureMock).not.toHaveBeenCalled();
  });

  it("does not expire the session for a permission error after refresh", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValueOnce(jsonResponse(401, {})).mockResolvedValueOnce(jsonResponse(403, {})));
    refreshAccessTokenMock.mockResolvedValue("refreshed-token");
    getAccessTokenMock.mockReturnValue("refreshed-token");
    await expect(request("/secure", { auth: true })).rejects.toMatchObject({ status: 403 });
    expect(notifyAuthFailureMock).not.toHaveBeenCalled();
  });

  it("notifies auth failure when refresh token is unavailable", async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(jsonResponse(401, { detail: "unauthorized" }));
    vi.stubGlobal("fetch", fetchMock);
    refreshAccessTokenMock.mockResolvedValueOnce(null);

    await expect(
      request("/secure", {
        auth: true,
      })
    ).rejects.toBeInstanceOf(ApiError);

    expect(notifyAuthFailureMock).toHaveBeenCalledTimes(1);
  });

  it("maps timeout abort error to 408 ApiError", async () => {
    const fetchMock = vi
      .fn()
      .mockRejectedValueOnce(new DOMException("request aborted", "AbortError"));
    vi.stubGlobal("fetch", fetchMock);

    await expect(request("/slow")).rejects.toMatchObject({
      status: 408,
      message: "요청 시간이 초과되었습니다.",
    });
  });

  it("maps unknown network errors to fallback ApiError", async () => {
    const fetchMock = vi.fn().mockRejectedValueOnce(new Error("network down"));
    vi.stubGlobal("fetch", fetchMock);

    await expect(request("/down")).rejects.toMatchObject({
      status: 0,
      message: "네트워크 오류가 발생했습니다.",
    });
  });

  it("passes through existing ApiError", async () => {
    const apiError = new ApiError(418, "teapot");
    const fetchMock = vi.fn().mockRejectedValueOnce(apiError);
    vi.stubGlobal("fetch", fetchMock);

    await expect(request("/teapot")).rejects.toBe(apiError);
  });

  it("returns null for non-json response body", async () => {
    const fetchMock = vi.fn().mockResolvedValueOnce(
      new Response("plain-text", {
        status: 200,
        headers: { "content-type": "text/plain" },
      })
    );
    vi.stubGlobal("fetch", fetchMock);

    const payload = await request<null>("/plain");
    expect(payload).toBeNull();
  });
});
