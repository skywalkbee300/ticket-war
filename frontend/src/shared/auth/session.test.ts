import { beforeEach, describe, expect, it, vi } from "vitest";
import {
  consumeAuthFailureReason,
  getAccessToken,
  notifyAuthFailure,
  refreshAccessToken,
  setAccessToken,
  setAuthFailureHandler,
  setRefreshHandler,
} from "./session";

describe("session", () => {
  beforeEach(() => {
    setAccessToken(null);
    setRefreshHandler(null);
    setAuthFailureHandler(null);
    consumeAuthFailureReason();
  });

  it("stores and returns access token", () => {
    expect(getAccessToken()).toBeNull();

    setAccessToken("access-token");

    expect(getAccessToken()).toBe("access-token");
  });

  it("notifies auth failure and consumes reason once", () => {
    const handler = vi.fn();
    setAuthFailureHandler(handler);

    notifyAuthFailure();

    expect(handler).toHaveBeenCalledTimes(1);
    expect(consumeAuthFailureReason()).toBe("SESSION_EXPIRED");
    expect(consumeAuthFailureReason()).toBeNull();
  });

  it("does not notify auth failure repeatedly before reason is consumed", () => {
    const handler = vi.fn();
    setAuthFailureHandler(handler);

    notifyAuthFailure();
    notifyAuthFailure();

    expect(handler).toHaveBeenCalledTimes(1);
    expect(consumeAuthFailureReason()).toBe("SESSION_EXPIRED");

    notifyAuthFailure();

    expect(handler).toHaveBeenCalledTimes(2);
  });

  it("clears auth failure reason when access token is restored", () => {
    notifyAuthFailure();

    setAccessToken("new-access-token");

    expect(consumeAuthFailureReason()).toBeNull();
  });

  it("returns null when no refresh handler is registered", async () => {
    await expect(refreshAccessToken()).resolves.toBeNull();
  });

  it("deduplicates concurrent refresh calls", async () => {
    let resolveRefresh: (value: string | null) => void = () => {};
    const pendingRefresh = new Promise<string | null>((resolve) => {
      resolveRefresh = resolve;
    });
    const handler = vi.fn(() => pendingRefresh);
    setRefreshHandler(handler);

    const first = refreshAccessToken();
    const second = refreshAccessToken();

    expect(handler).toHaveBeenCalledTimes(1);
    resolveRefresh("new-access-token");
    await expect(first).resolves.toBe("new-access-token");
    await expect(second).resolves.toBe("new-access-token");
  });

  it("retries refresh after a failed attempt", async () => {
    const handler = vi.fn(() => Promise.resolve<string | null>("retry-token"));
    handler.mockRejectedValueOnce(new Error("network"));
    handler.mockResolvedValueOnce("retry-token");
    setRefreshHandler(handler);

    await expect(refreshAccessToken()).rejects.toThrow("network");
    await expect(refreshAccessToken()).resolves.toBe("retry-token");
    expect(handler).toHaveBeenCalledTimes(2);
  });
});
