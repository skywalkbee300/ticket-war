import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import { getAdminOpsReportApi } from "./admin-report-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("admin report api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls ops report endpoint without filters", async () => {
    requestMock.mockResolvedValueOnce({ games: [] });

    await getAdminOpsReportApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/reports/ops", {
      auth: true,
    });
  });

  it("calls ops report endpoint with filters", async () => {
    requestMock.mockResolvedValueOnce({ games: [] });

    await getAdminOpsReportApi({
      from: "2026-06-01T00:00:00.000Z",
      to: "2026-06-30T14:59:59.000Z",
      status: "SCHEDULED",
    });

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/reports/ops?from=2026-06-01T00%3A00%3A00.000Z&to=2026-06-30T14%3A59%3A59.000Z&status=SCHEDULED",
      { auth: true }
    );
  });
});
