import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  createAdminTrafficBlockApi,
  getAdminTrafficBlocksApi,
  releaseAdminTrafficBlockApi,
} from "./traffic-security-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("traffic security api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls traffic block list endpoint", async () => {
    requestMock.mockResolvedValueOnce({ blocks: [] });

    await getAdminTrafficBlocksApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/traffic/blocks", {
      auth: true,
    });
  });

  it("calls create and release endpoints", async () => {
    requestMock.mockResolvedValue({});

    await createAdminTrafficBlockApi({
      targetType: "IP",
      targetValue: "203.0.113.10",
      reason: "macro",
      expiresInSeconds: 300,
    });
    await releaseAdminTrafficBlockApi(7, { reason: "false positive" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/traffic/blocks", {
      method: "POST",
      body: {
        targetType: "IP",
        targetValue: "203.0.113.10",
        reason: "macro",
        expiresInSeconds: 300,
      },
      auth: true,
    });
    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/traffic/blocks/7/release", {
      method: "POST",
      body: { reason: "false positive" },
      auth: true,
    });
  });
});
