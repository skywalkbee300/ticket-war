import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { getAccessToken } from "@/shared/auth/session";
import {
  getQueueStatusApi,
  issueQueueTokenApi,
  releaseQueueSessionApi,
  releaseQueueSessionOnPageExitApi,
} from "./queue-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

vi.mock("@/shared/auth/session", () => ({
  getAccessToken: vi.fn(),
}));

vi.mock("@/shared/config/env", () => ({
  env: {
    apiBaseUrl: "http://localhost:8080",
    apiTimeoutMs: 10000,
    wsBaseUrl: "ws://localhost:8080/ws",
  },
}));

describe("queue api", () => {
  const requestMock = vi.mocked(request);
  const getAccessTokenMock = vi.mocked(getAccessToken);

  beforeEach(() => {
    requestMock.mockReset();
    getAccessTokenMock.mockReset();
    vi.unstubAllGlobals();
  });

  it("calls queue token issue endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      queueToken: "token-value",
      gameId: 1,
      expiresAt: "2026-04-05T00:00:30.000Z",
      activePermits: 10,
      maxConcurrentPermits: 300,
      queuePosition: 0,
      estimatedWaitSeconds: 0,
      tokenHeaderName: "X-Queue-Token",
    });

    await issueQueueTokenApi({ gameId: 1 });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/queue/token", {
      method: "POST",
      body: { gameId: 1 },
      auth: true,
    });
  });

  it("passes captcha header when provided", async () => {
    requestMock.mockResolvedValueOnce({
      queueToken: "token-value",
      gameId: 1,
      expiresAt: "2026-04-05T00:00:30.000Z",
      activePermits: 10,
      maxConcurrentPermits: 300,
      queuePosition: 0,
      estimatedWaitSeconds: 0,
      tokenHeaderName: "X-Queue-Token",
    });

    await issueQueueTokenApi({ gameId: 1 }, { captchaToken: "captcha-token-1" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/queue/token", {
      method: "POST",
      body: { gameId: 1 },
      headers: { "X-Captcha-Token": "captcha-token-1" },
      auth: true,
    });
  });

  it("calls queue status endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      gameId: 1,
      activePermits: 10,
      maxConcurrentPermits: 300,
      availablePermits: 290,
      queuePosition: 0,
      estimatedWaitSeconds: 0,
      tokenHeaderName: "X-Queue-Token",
    });

    await getQueueStatusApi(1);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/queue/status?gameId=1", {
      method: "GET",
      auth: true,
    });
  });

  it("calls queue session release endpoint", async () => {
    requestMock.mockResolvedValueOnce(undefined);

    await releaseQueueSessionApi(1);

    expect(requestMock).toHaveBeenCalledWith("/api/v1/queue/session?gameId=1", {
      method: "DELETE",
      auth: true,
    });
  });

  it("binds normal release to the originating queue session", async () => {
    requestMock.mockResolvedValueOnce(undefined);
    await releaseQueueSessionApi(1, "original-session");
    expect(requestMock).toHaveBeenCalledWith("/api/v1/queue/session?gameId=1", {
      method: "DELETE",
      auth: true,
      headers: { "X-Queue-Session": "original-session" },
    });
  });

  it("binds keepalive release to the originating queue session", () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));
    vi.stubGlobal("fetch", fetchMock);
    getAccessTokenMock.mockReturnValue("access-token-1");
    releaseQueueSessionOnPageExitApi(1, "original-session");
    expect(fetchMock).toHaveBeenCalledWith(expect.any(String), expect.objectContaining({
      headers: { Authorization: "Bearer access-token-1", "X-Queue-Session": "original-session" },
      keepalive: true,
    }));
  });

  it("releases queue session with keepalive on page exit", () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }));
    vi.stubGlobal("fetch", fetchMock);
    getAccessTokenMock.mockReturnValue("access-token-1");

    releaseQueueSessionOnPageExitApi(1);

    expect(fetchMock).toHaveBeenCalledWith("http://localhost:8080/api/v1/queue/session?gameId=1", {
      method: "DELETE",
      credentials: "include",
      headers: {
        Authorization: "Bearer access-token-1",
      },
      keepalive: true,
    });
  });
});
