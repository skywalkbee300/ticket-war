import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  closeAdminSettlementApi,
  getAdminOpsDashboardApi,
  getAdminOpsReportApi,
  reconcileAdminPaymentsApi,
  reopenAdminSettlementApi,
  validateAdminSettlementApi,
} from "./admin-report-api";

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

  it("calls ops dashboard endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      money: {},
      queue: {},
      failures: {},
      openStatuses: [],
      metrics: [],
    });

    await getAdminOpsDashboardApi();

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/reports/ops/dashboard", {
      auth: true,
    });
  });

  it("calls settlement action and reconciliation endpoints", async () => {
    requestMock.mockResolvedValue({});

    await validateAdminSettlementApi(1);
    await closeAdminSettlementApi(1, "마감");
    await reopenAdminSettlementApi(1, "재오픈");
    await reconcileAdminPaymentsApi({
      gameId: 1,
      providerTransactions: [
        {
          paymentRequestId: "pay_1",
          status: "PAID",
          amount: 100000,
          providerTransactionId: "tx_1",
        },
      ],
    });

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/reports/ops/settlements/1/validate",
      expect.objectContaining({ method: "POST", auth: true })
    );
    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/reports/ops/settlements/1/close",
      expect.objectContaining({ method: "POST", body: { reason: "마감" }, auth: true })
    );
    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/reports/ops/settlements/1/reopen",
      expect.objectContaining({ method: "POST", body: { reason: "재오픈" }, auth: true })
    );
    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/reports/ops/reconciliation",
      expect.objectContaining({ method: "POST", auth: true })
    );
  });
});
