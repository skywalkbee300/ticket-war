import { beforeEach, describe, expect, it, vi } from "vitest";
import { request } from "@/shared/api/http-client";
import {
  adminCancelPaymentApi,
  adminCancelPaymentBatchApi,
  adminForceReleaseReservationApi,
  getAdminAuditLogsApi,
  getAdminMsaKafkaOpsApi,
  getAdminPaymentSagasApi,
  retryAdminPaymentSagaApi,
  compensateAdminPaymentSagaApi,
  retryAdminMsaKafkaFailedEventApi,
} from "./admin-ops-api";

vi.mock("@/shared/api/http-client", () => ({
  request: vi.fn(),
}));

describe("admin ops api", () => {
  const requestMock = vi.mocked(request);

  beforeEach(() => {
    requestMock.mockReset();
  });

  it("calls admin force release endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      adminId: 1,
      reservationId: 1001,
      gameId: 1,
      seatId: 101,
      reservationStatus: "FAILED",
      seatStatus: "AVAILABLE",
      reason: "결제 실패 복구",
      executedAt: "2026-04-05T12:40:00+09:00",
    });

    await adminForceReleaseReservationApi(1001, { reason: "결제 실패 복구" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/reservations/1001/force-release", {
      method: "POST",
      body: { reason: "결제 실패 복구" },
      auth: true,
    });
  });

  it("calls admin single payment cancel endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      paymentRequestId: "pay_1",
      paymentStatus: "CANCELLED",
      reservationStatus: "FAILED",
      seatStatus: "AVAILABLE",
      respondedAt: "2026-04-05T12:50:00+09:00",
    });

    await adminCancelPaymentApi("pay_1", { reason: "운영 보상" });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/payments/pay_1/cancel", {
      method: "POST",
      body: { reason: "운영 보상" },
      auth: true,
    });
  });

  it("calls admin payment batch cancel endpoint", async () => {
    requestMock.mockResolvedValueOnce({
      payments: [
        {
          paymentRequestId: "pay_1",
          paymentStatus: "CANCELLED",
          reservationStatus: "FAILED",
          seatStatus: "AVAILABLE",
          respondedAt: "2026-04-05T12:50:00+09:00",
        },
      ],
    });

    await adminCancelPaymentBatchApi({
      paymentRequestIds: ["pay_1", "pay_2"],
      reason: "웹훅 장애 보상",
    });

    expect(requestMock).toHaveBeenCalledWith("/api/v1/admin/payments/cancel/batch", {
      method: "POST",
      body: {
        paymentRequestIds: ["pay_1", "pay_2"],
        reason: "웹훅 장애 보상",
      },
      auth: true,
    });
  });

  it("calls admin audit log search endpoint with filters", async () => {
    requestMock.mockResolvedValueOnce({
      logs: [],
      page: 0,
      size: 20,
      totalElements: 0,
      totalPages: 0,
    });

    await getAdminAuditLogsApi({
      from: "2026-06-01T00:00:00.000Z",
      to: "2026-06-02T00:00:00.000Z",
      action: "ADMIN_PAYMENT_CANCELLED",
      keyword: "pay_1",
      page: 1,
      size: 10,
    });

    expect(requestMock).toHaveBeenCalledWith(
      "/api/v1/admin/audit-logs?from=2026-06-01T00%3A00%3A00.000Z&to=2026-06-02T00%3A00%3A00.000Z&action=ADMIN_PAYMENT_CANCELLED&keyword=pay_1&page=1&size=10",
      {
        auth: true,
      }
    );
  });

  it("calls Kafka operations overview and failed-event retry endpoints", async () => {
    requestMock.mockResolvedValueOnce({
      failedEvents: [],
      unavailableServices: [],
      consumerLag: { enabled: true, available: true, groups: [], error: null },
      observedAt: "2026-07-13T10:00:00+09:00",
    });
    requestMock.mockResolvedValueOnce({
      failedEventId: 3,
      eventId: "evt-3",
      consumerName: "ticket-service",
      status: "RESOLVED",
      processed: true,
      message: "Retry processed.",
    });

    await getAdminMsaKafkaOpsApi(25);
    await retryAdminMsaKafkaFailedEventApi("ticket/service", 3);

    expect(requestMock).toHaveBeenNthCalledWith(1, "/api/v1/admin/msa/kafka?limit=25", {
      auth: true,
    });
    expect(requestMock).toHaveBeenNthCalledWith(
      2,
      "/api/v1/admin/msa/kafka/failed-events/ticket%2Fservice/3/retry",
      { method: "POST", auth: true }
    );
  });

  it("calls payment Saga operations endpoints", async () => {
    requestMock.mockResolvedValueOnce({ items: [], observedAt: "2026-07-13T00:00:00Z" });
    requestMock.mockResolvedValueOnce(undefined);
    requestMock.mockResolvedValueOnce(undefined);

    await getAdminPaymentSagasApi("MANUAL_REQUIRED", 25);
    await retryAdminPaymentSagaApi("pay/1");
    await compensateAdminPaymentSagaApi("pay/1", "reservation failed");

    expect(requestMock).toHaveBeenNthCalledWith(
      1,
      "/api/v1/admin/msa/sagas?limit=25&status=MANUAL_REQUIRED",
      { auth: true }
    );
    expect(requestMock).toHaveBeenNthCalledWith(
      2,
      "/api/v1/admin/msa/sagas/pay%2F1/retry",
      { method: "POST", auth: true }
    );
    expect(requestMock).toHaveBeenNthCalledWith(
      3,
      "/api/v1/admin/msa/sagas/pay%2F1/compensate",
      { method: "POST", body: { reason: "reservation failed" }, auth: true }
    );
  });
});
