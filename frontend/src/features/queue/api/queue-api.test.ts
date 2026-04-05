import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { issueQueueTokenApi } from "./queue-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("queue api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls queue token issue endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      queueToken: "token-value",
      gameId: 1,
      expiresAt: "2026-04-05T00:00:30.000Z",
      activePermits: 10,
      maxConcurrentPermits: 300,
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
});
